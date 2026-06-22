<script setup lang="ts">
// 对应客户确认 demo: docs/customer-demos/S5-cashier-v20260616.html
// ★出纳实训工作区（S5a）：收付录入 → 出纳日记账(三栏+账账核对) → 银行对账(勾对/未达四分类/余额调节表)。
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { accountingApi, cashierApi } from '@/modules/accounting'
import { errMsg } from '@/shared/utils/apiError'
import { useExitConfirm } from '@/shared/composables/useExitConfirm'

const session = useSessionStore()
const route = useRoute()
const assigned = ref(false)   // S11 指派模式：教师指派的出纳作业（账套数据由编排器预置，学生对账+提交判分）
const reconResult = ref<cashierApi.ReconSubmitView | null>(null)
const setId = ref<number | null>(session.accountSetId)
useExitConfirm(() => !!setId.value)
const period = ref(session.period || '2026-06')
const mode = ref<'PRACTICE' | 'EXAM'>(session.trainingMode)

const steps = [
  { key: 'entry', label: '出纳收付录入' },
  { key: 'journal', label: '出纳日记账' },
  { key: 'recon', label: '银行对账·调节表' },
]
const cur = ref(0)
const progress = computed(() => Math.round((cur.value / (steps.length - 1)) * 100))
const matOpen = ref(true)
const money = (n?: number | null) => (n ?? 0).toFixed(2)

// —— 建账保障（无账套时一键示例建账激活，便于独立体验）——
const busy = ref(false)
async function ensureSet() {
  if (setId.value) return
  if (!session.userId) { ElMessage.warning('请先登录'); return }
  busy.value = true
  try {
    const r = await accountingApi.createAccountSet({ studentId: session.userId, caseId: 1, industry: 'MANUFACTURING', period: period.value })
    const id = r!.id!
    await accountingApi.setOpeningBalance(id, { accountCode: '1002', direction: 'DEBIT', amount: 100000 })
    await accountingApi.setOpeningBalance(id, { accountCode: '4001', direction: 'CREDIT', amount: 100000 })
    await accountingApi.activate(id)
    setId.value = id
    session.setContext({ accountSetId: id, period: period.value })
    ElMessage.success('示例账套已建账并激活（银行存款期初 100,000）')
    await reloadJournals()
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// —— 收付录入 ——
const form = ref({ kind: 'BANK', direction: 'RECEIPT', date: period.value + '-18', summary: '', amount: null as number | null, counterparty: '', settleMethod: '转账支票', billNo: '' })
async function record() {
  if (!setId.value) { ElMessage.warning('请先建账激活'); return }
  if (!form.value.amount || form.value.amount <= 0) { ElMessage.warning('金额须为正'); return }
  if (!form.value.summary.trim()) { ElMessage.warning('请填摘要'); return }
  busy.value = true
  try {
    await cashierApi.recordReceiptPayment(setId.value, period.value, {
      kind: form.value.kind, direction: form.value.direction, date: form.value.date,
      summary: form.value.summary.trim(), amount: form.value.amount!,
      counterparty: form.value.counterparty, settleMethod: form.value.settleMethod, billNo: form.value.billNo,
    })
    ElMessage.success('收付单已登记')
    form.value.summary = ''; form.value.amount = null
    await reloadJournals()
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// —— 出纳日记账（三栏）+ 账账核对 ——
const journalKind = ref<'CASH' | 'BANK'>('BANK')
const journals = ref<Record<string, any>>({})
const bookCheck = ref<any>(null)
const journal = computed(() => journals.value[journalKind.value])
async function reloadJournals() {
  if (!setId.value) return
  const s = setId.value, p = period.value
  const [cash, bank, chk] = await Promise.all([
    cashierApi.cashierJournal(s, p, 'CASH'),
    cashierApi.cashierJournal(s, p, 'BANK'),
    cashierApi.bankBookCheck(s, p),
  ])
  journals.value = { CASH: cash, BANK: bank }
  bookCheck.value = chk
}

// —— 银行对账单录入 ——
interface SLine { date: string; summary: string; direction: 'RECEIPT' | 'PAYMENT'; amount: number | null }
const stmt = ref({ endingBalance: null as number | null, lines: [{ date: period.value + '-30', summary: '', direction: 'RECEIPT' as 'RECEIPT' | 'PAYMENT', amount: null as number | null }] as SLine[] })
function addLine() { stmt.value.lines.push({ date: period.value + '-30', summary: '', direction: 'RECEIPT', amount: null }) }
async function saveStatement() {
  if (!setId.value) { ElMessage.warning('请先建账激活'); return }
  if (stmt.value.endingBalance == null) { ElMessage.warning('请填对账单期末余额'); return }
  busy.value = true
  try {
    await cashierApi.recordBankStatement(setId.value, {
      period: period.value, endingBalance: stmt.value.endingBalance!, source: 'MANUAL',
      lines: stmt.value.lines.filter(l => l.amount && l.amount > 0).map(l => ({
        date: l.date, summary: l.summary, direction: l.direction, amount: l.amount!, counterparty: '',
      })),
    })
    ElMessage.success('银行对账单已保存')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// —— 对账 + 余额调节表 ——
const recon = ref<any>(null)
const OUT_LABEL: Record<string, string> = {
  COMPANY_RECEIVED_BANK_NOT: '企业已收、银行未收', COMPANY_PAID_BANK_NOT: '企业已付、银行未付',
  BANK_RECEIVED_COMPANY_NOT: '银行已收、企业未收', BANK_PAID_COMPANY_NOT: '银行已付、企业未付',
}
const OUT_SIGN: Record<string, number> = {
  COMPANY_RECEIVED_BANK_NOT: 1, COMPANY_PAID_BANK_NOT: -1, BANK_RECEIVED_COMPANY_NOT: 1, BANK_PAID_COMPANY_NOT: -1,
}
const companyAdj = computed(() => (recon.value?.outstanding ?? []).filter((o: any) => o.side === 'COMPANY'))
const bankAdj = computed(() => (recon.value?.outstanding ?? []).filter((o: any) => o.side === 'BANK'))
const signed = (o: any) => (OUT_SIGN[o.type] > 0 ? '+ ' : '− ') + money(o.amount)
async function doReconcile() {
  if (!setId.value) { ElMessage.warning('请先建账激活'); return }
  busy.value = true
  try {
    recon.value = await cashierApi.reconcile(setId.value, period.value)
    ElMessage.success(recon.value.balanced ? '对账完成，调节表已调平 ✓' : `调节表未平，差额 ${money(recon.value.difference)}`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// S11 指派模式：提交对账判分（按学生数据 vs 标准答案确定性比对，需先对账）。
async function doGrade() {
  if (!setId.value) { ElMessage.warning('请先建账激活'); return }
  busy.value = true
  try {
    reconResult.value = await cashierApi.gradeReconciliation(setId.value, period.value, crypto.randomUUID())
    ElMessage.success(`对账判分完成：${money(reconResult.value.score)} 分`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

onMounted(async () => {
  // S11 指派模式：带 setId 进入 → 账套数据由编排器预置，直接对账+判分。
  const sid = Number(route.query.setId)
  if (sid) { setId.value = sid; assigned.value = true; session.setContext({ accountSetId: sid }) }
  await reloadJournals()
})
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">💰 出纳实训工作区</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill">岗位 出纳 CASHIER</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span v-if="assigned" class="pill" style="background:#fde68a;color:#92400e;border:none">指派作业</span>
      <span class="sp" />
      <span class="pill">进度 {{ progress }}%</span>
      <el-button v-if="!setId" size="small" type="primary" @click="ensureSet">示例建账并激活</el-button>
    </div>

    <div class="steps">
      <template v-for="(s, i) in steps" :key="s.key">
        <div class="step" :class="i === cur ? 'cur' : i < cur ? 'done' : 'todo'" @click="cur = i">
          <span class="dot">{{ i < cur ? '✓' : i + 1 }}</span>{{ s.label }}
        </div>
        <span v-if="i < steps.length - 1" class="arr">›</span>
      </template>
    </div>

    <div class="body">
      <aside v-if="matOpen" class="pane-l">
        <div class="mat-h">📂 实训资料 <span class="fold" @click="matOpen = false">«</span></div>
        <div class="note">💡 出纳记<b>日记账</b>，会计记<b>总账</b>；月末<b>账账核对</b>。出纳与银行对账单的差异即<b>未达账项</b>（四类），编<b>余额调节表</b>调平。</div>
        <h5>四类未达账项</h5>
        <div class="quick">① 企业已收银行未收（银行方+）</div>
        <div class="quick">② 企业已付银行未付（银行方−）</div>
        <div class="quick">③ 银行已收企业未收（企业方+）</div>
        <div class="quick">④ 银行已付企业未付（企业方−）</div>
      </aside>
      <div v-else class="pane-l-collapsed" @click="matOpen = true">»</div>

      <main class="pane-r">
        <!-- 步骤1 收付录入 -->
        <section v-show="steps[cur].key === 'entry'">
          <div class="op-h">出纳收付单录入</div>
          <div class="frm">
            <label>类别<select v-model="form.kind" class="ipt"><option value="BANK">银行存款</option><option value="CASH">现金</option></select></label>
            <label>方向<select v-model="form.direction" class="ipt"><option value="RECEIPT">收款</option><option value="PAYMENT">付款</option></select></label>
            <label>日期<input v-model="form.date" class="ipt" /></label>
            <label>金额<input v-model.number="form.amount" type="number" class="ipt num" placeholder="0.00" /></label>
            <label>对方单位<input v-model="form.counterparty" class="ipt" /></label>
            <label>结算方式<input v-model="form.settleMethod" class="ipt" /></label>
            <label>票据号<input v-model="form.billNo" class="ipt" /></label>
            <label class="grow">摘要<input v-model="form.summary" class="ipt" placeholder="如 收销货款" /></label>
            <el-button type="primary" size="small" :disabled="!setId" @click="record">登记</el-button>
          </div>
          <p class="legend">收付单只生成<b>出纳日记账</b>（默认不联动凭证；总账由会计端处理）。本期已录：现金 {{ journals.CASH?.rows?.length ?? 0 }} 笔 · 银行 {{ journals.BANK?.rows?.length ?? 0 }} 笔。</p>
        </section>

        <!-- 步骤2 出纳日记账 + 账账核对 -->
        <section v-show="steps[cur].key === 'journal'">
          <div class="op-h">出纳日记账 · 三栏日清月结
            <el-radio-group v-model="journalKind" size="small" style="margin-left:12px">
              <el-radio-button label="BANK">银行存款</el-radio-button>
              <el-radio-button label="CASH">现金</el-radio-button>
            </el-radio-group>
            <el-button size="small" style="margin-left:8px" @click="reloadJournals">刷新</el-button>
          </div>
          <table v-if="journal" class="vt">
            <thead><tr><th>日期</th><th>摘要</th><th>收入(借)</th><th>支出(贷)</th><th>结余</th></tr></thead>
            <tbody>
              <tr class="opening"><td colspan="4">期初余额</td><td class="num">{{ money(journal.opening) }}</td></tr>
              <tr v-for="(r, i) in journal.rows" :key="i">
                <td class="c">{{ r.date }}</td><td>{{ r.summary }}</td>
                <td class="num">{{ r.receipt ? money(r.receipt) : '' }}</td>
                <td class="num">{{ r.payment ? money(r.payment) : '' }}</td>
                <td class="num">{{ money(r.balance) }}</td>
              </tr>
              <tr class="sum"><td colspan="4">期末余额</td><td class="num">{{ money(journal.closing) }}</td></tr>
            </tbody>
          </table>
          <div v-if="bookCheck" class="op-foot">
            <span>账账核对：出纳银行日记账期末 <b>{{ money(bookCheck.cashierJournalClosing) }}</b> · 总账 1002 期末 <b>{{ money(bookCheck.generalLedgerClosing) }}</b></span>
            <el-tag :type="bookCheck.reconciled ? 'success' : 'danger'">{{ bookCheck.reconciled ? '账账相符 ✓' : '账账不符 ✗' }}</el-tag>
          </div>
        </section>

        <!-- 步骤3 银行对账 + 调节表 -->
        <section v-show="steps[cur].key === 'recon'">
          <div class="op-h">银行对账单录入</div>
          <div class="frm">
            <label>期末余额<input v-model.number="stmt.endingBalance" type="number" class="ipt num" placeholder="0.00" /></label>
            <el-button size="small" @click="saveStatement" :disabled="!setId">保存对账单</el-button>
          </div>
          <table class="vt">
            <thead><tr><th style="width:120px">日期</th><th>摘要</th><th style="width:90px">方向</th><th style="width:140px">金额</th><th style="width:36px" /></tr></thead>
            <tbody>
              <tr v-for="(l, i) in stmt.lines" :key="i">
                <td><input v-model="l.date" class="cell" /></td>
                <td><input v-model="l.summary" class="cell" placeholder="如 进账/代扣手续费" /></td>
                <td><select v-model="l.direction" class="cell"><option value="RECEIPT">进账(收)</option><option value="PAYMENT">扣款(付)</option></select></td>
                <td><input v-model.number="l.amount" type="number" class="cell num" placeholder="0.00" /></td>
                <td class="c"><span class="del" @click="stmt.lines.splice(i, 1)">✕</span></td>
              </tr>
              <tr class="addrow" @click="addLine"><td colspan="5">＋ 增加对账单行</td></tr>
            </tbody>
          </table>

          <div class="op-foot">
            <el-button type="primary" size="small" :disabled="!setId" @click="doReconcile">银行对账 · 编余额调节表</el-button>
            <el-button v-if="assigned" size="small" :disabled="!recon" @click="doGrade">提交对账判分</el-button>
            <span v-if="recon" class="legend">未达账项 {{ recon.outstanding.length }} 笔 · 企业方期末 {{ money(recon.companyBalance) }} / 银行方期末 {{ money(recon.bankBalance) }}</span>
            <span v-if="reconResult" class="legend">判分 <b style="color:#155e4b">{{ money(reconResult.score) }}</b> / 100（{{ reconResult.earnedWeight }}/{{ reconResult.totalWeight }} 权重）</span>
          </div>

          <div v-if="recon" class="recon">
            <div class="rcol">
              <div class="rh">企业方</div>
              <table class="vt"><tbody>
                <tr><td>企业日记账余额</td><td class="num">{{ money(recon.companyBalance) }}</td></tr>
                <tr v-for="(o, i) in companyAdj" :key="i"><td>加/减：{{ OUT_LABEL[o.type] }}（{{ o.ref }}）</td><td class="num">{{ signed(o) }}</td></tr>
                <tr class="sum"><td>调节后余额</td><td class="num">{{ money(recon.companyAdjusted) }}</td></tr>
              </tbody></table>
            </div>
            <div class="rcol">
              <div class="rh">银行方</div>
              <table class="vt"><tbody>
                <tr><td>银行对账单余额</td><td class="num">{{ money(recon.bankBalance) }}</td></tr>
                <tr v-for="(o, i) in bankAdj" :key="i"><td>加/减：{{ OUT_LABEL[o.type] }}（{{ o.ref }}）</td><td class="num">{{ signed(o) }}</td></tr>
                <tr class="sum"><td>调节后余额</td><td class="num">{{ money(recon.bankAdjusted) }}</td></tr>
              </tbody></table>
            </div>
          </div>
          <el-tag v-if="recon" :type="recon.balanced ? 'success' : 'danger'" style="margin-top:10px" effect="dark">
            {{ recon.balanced ? `两侧调节后均 ${money(recon.companyAdjusted)}，已调平 ✓` : `未调平，差额 ${money(recon.difference)} ✗` }}
          </el-tag>
        </section>
      </main>
    </div>
  </div>
</template>

<style scoped>
.ws { display: flex; flex-direction: column; }
.taskbar { display: flex; align-items: center; gap: 10px; background: linear-gradient(90deg, #16786c, #1f9e8f); color: #fff; padding: 9px 16px; border-radius: 10px 10px 0 0; font-size: 13px; }
.taskbar .ttl { font-weight: 700; font-size: 14px; }
.taskbar .sp { flex: 1; }
.pill { background: rgba(255, 255, 255, .2); border: 1px solid rgba(255, 255, 255, .35); border-radius: 14px; padding: 2px 10px; font-size: 11.5px; }
.pill.practice { background: #ffd66b; color: #5a3d00; border: none; }
.pill.exam { background: #dc2626; color: #fff; border: none; }
.steps { display: flex; align-items: center; flex-wrap: wrap; background: #eef6f4; padding: 9px 16px; border-bottom: 1px solid #d7e6e2; }
.step { display: flex; align-items: center; gap: 6px; color: #8aa39d; font-size: 12.5px; cursor: pointer; }
.step .dot { width: 18px; height: 18px; border-radius: 50%; background: #c6dad5; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; }
.step.done { color: #0e9f6e; } .step.done .dot { background: #0e9f6e; }
.step.cur { color: #16786c; font-weight: 700; } .step.cur .dot { background: #16786c; }
.arr { margin: 0 10px; color: #b9cdc8; }
.body { display: flex; min-height: 420px; background: #fff; border: 1px solid #d7e6e2; border-top: none; border-radius: 0 0 10px 10px; }
.pane-l { width: 240px; border-right: 1px solid #e3e8f0; background: #f8fbfa; padding: 12px; font-size: 12.5px; }
.pane-l-collapsed { width: 22px; border-right: 1px solid #e3e8f0; background: #eef6f4; color: #7a8aa0; text-align: center; padding-top: 12px; cursor: pointer; }
.mat-h { font-weight: 600; color: #5a6678; margin-bottom: 8px; display: flex; justify-content: space-between; }
.fold { cursor: pointer; color: #90a0b8; }
.note { background: #e9f7f4; border: 1px solid #bfe6df; border-radius: 8px; padding: 8px 10px; font-size: 12px; margin-bottom: 10px; color: #155; }
.note b { color: #0d5b51; }
.pane-l h5 { margin: 10px 0 6px; font-size: 12px; color: #5a6678; }
.quick { color: #466; padding: 2px 0; }
.legend { color: #8090a0; font-size: 11.5px; margin-top: 6px; }
.pane-r { flex: 1; padding: 14px; min-width: 0; }
.op-h { font-weight: 600; color: #0d5b51; margin-bottom: 10px; display: flex; align-items: center; }
.frm { display: flex; flex-wrap: wrap; align-items: flex-end; gap: 10px 14px; margin-bottom: 10px; }
.frm label { display: flex; flex-direction: column; font-size: 11.5px; color: #6b7a8d; gap: 3px; }
.frm label.grow { flex: 1; min-width: 160px; }
.ipt { border: 1px solid #cfdcef; border-radius: 5px; padding: 5px 7px; font-size: 12.5px; min-width: 110px; }
.ipt.num { text-align: right; }
table.vt { width: 100%; border-collapse: collapse; font-size: 12.5px; }
table.vt th { background: #def0ec; color: #0d5b51; border: 1px solid #bfe0d9; padding: 6px 9px; text-align: center; }
table.vt td { border: 1px solid #dde8f4; padding: 4px 8px; }
.vt td.num { text-align: right; font-variant-numeric: tabular-nums; }
.vt td.c { text-align: center; }
.vt tr.opening td, .vt tr.sum td { background: #f3faf8; font-weight: 700; color: #0d5b51; }
.cell { width: 100%; border: 1px solid transparent; border-radius: 4px; padding: 4px 6px; font-size: 12.5px; outline: none; background: transparent; }
.cell:focus { border-color: #16786c; }
.cell.num { text-align: right; }
.addrow { cursor: pointer; color: #5fa99c; } .addrow td { text-align: center; } .addrow:hover td { background: #f0faf8; }
.del { color: #c0c8d4; cursor: pointer; } .del:hover { color: #dc2626; }
.op-foot { display: flex; align-items: center; gap: 14px; margin-top: 12px; font-size: 12.5px; flex-wrap: wrap; }
.recon { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-top: 12px; }
.rcol .rh { font-weight: 700; color: #0d5b51; margin-bottom: 5px; }
@media (max-width: 860px) { .recon { grid-template-columns: 1fr; } }
</style>
