<script setup lang="ts">
// ★纳税申报实训工作区（S7c 企业所得税）：申报表填列（应纳税所得额/应纳所得税额）→ 提交判分 → 缴款过账完税。
// 判分：确定性逐环节加权 + 隔离连环错（后端引擎），AI 不计分。缴款走 S1 凭证引擎（借2221/贷1002 挂 C06）。
import { ref, computed, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { accountingApi } from '@/modules/accounting'
import { taxApi } from '@/modules/tax'
import { errMsg } from '@/shared/utils/apiError'
import { useExitConfirm } from '@/shared/composables/useExitConfirm'
import { useExamCountdown } from '@/shared/composables/useExamCountdown'

const session = useSessionStore()
const setId = ref<number | null>(session.accountSetId)
const period = ref(session.period || '2026-06')
const mode = ref<'PRACTICE' | 'EXAM'>(session.trainingMode)
const taskId = ref<number | null>(null)
useExitConfirm(() => !!taskId.value)
const busy = ref(false)
const money = (n?: number | null) => (n ?? 0).toFixed(2)

// 题目（手工录入轨：利润总额 + 纳税调整给定，学生算应纳税所得额/应纳所得税额）
const SAMPLE: taxApi.CitTaskDto = {
  period: period.value, title: '企业所得税年度汇算清缴', mode: mode.value,
  profitTotal: 800000, adjustIncrease: 50000, adjustDecrease: 30000, taxRate: 0.25,
}
// 数据源（双轨）：手工录入 / 账上取数（利润总额取自利润表）
const dataSource = ref<'MANUAL' | 'LEDGER'>('MANUAL')
// 账上取数样例 P&L：确认收入 100000 + 结转成本 40000 → 利润表 netProfit 60000
const LEDGER_REVENUE = 100000, LEDGER_COST = 40000
const ledgerProfit = computed(() => LEDGER_REVENUE - LEDGER_COST)
const isLedger = computed(() => dataSource.value === 'LEDGER')
// 资料区展示的利润总额：手工=SAMPLE.profitTotal；账上取数=利润表 netProfit
const shownProfit = computed(() => (isLedger.value ? ledgerProfit.value : SAMPLE.profitTotal))

const keys = ['TAXABLE_INCOME', 'TAX_PAYABLE']
const steps = [
  { key: 'declare', label: '所得税申报表填列·判分' },
  { key: 'pay', label: '缴款·完税' },
]
const cur = ref(0)
const progress = computed(() => Math.round((cur.value / (steps.length - 1)) * 100))
const matOpen = ref(true)

const ans = reactive<Record<string, number | null>>({ TAXABLE_INCOME: null, TAX_PAYABLE: null })
const result = ref<taxApi.CitSubmitView | null>(null)
const standard = ref<taxApi.CitResultView | null>(null)
const payment = ref<taxApi.CitPaymentView | null>(null)
const lineByKey = computed(() => {
  const m: Record<string, taxApi.CitLineView> = {}
  result.value?.lines.forEach(l => { m[l.key] = l })
  return m
})
function tagType(key: string): 'success' | 'danger' | 'warning' | undefined {
  const l = lineByKey.value[key]
  if (!l) return undefined
  return l.status === 'CORRECT' ? 'success' : l.status === 'MISSING' ? 'warning' : 'danger'
}
const lineLabel = taxApi.citLineLabel

async function ensureSetAndTask() {
  busy.value = true
  try {
    if (!setId.value) {
      if (!session.userId) { ElMessage.warning('请先登录'); return }
      const r = await accountingApi.createAccountSet({ studentId: session.userId, caseId: 1, industry: 'COMMERCE', period: period.value })
      const id = r!.id!
      await accountingApi.setOpeningBalance(id, { accountCode: '1002', direction: 'DEBIT', amount: 1000000 })
      await accountingApi.setOpeningBalance(id, { accountCode: '4001', direction: 'CREDIT', amount: 1000000 })
      await accountingApi.activate(id)
      setId.value = id
      session.setContext({ accountSetId: id, period: period.value })
    }
    // 账上取数：先做账（确认收入 借1122/贷6001 + 结转成本 借6401/贷1405），利润表 netProfit 即利润总额
    if (isLedger.value) {
      // 凭证号取高位 90001/90002，避开 CIT 缴款凭证号(taskId%100000，通常为小数)撞号
      await accountingApi.postVoucher(setId.value!, { voucherWord: '记', voucherNo: 90001, voucherDate: `${period.value}-28`, attachmentCount: 0,
        entries: [
          { summary: '确认收入', accountCode: '1122', debitAmount: LEDGER_REVENUE, creditAmount: 0 },
          { summary: '确认收入', accountCode: '6001', debitAmount: 0, creditAmount: LEDGER_REVENUE },
        ] } as any)
      await accountingApi.postVoucher(setId.value!, { voucherWord: '记', voucherNo: 90002, voucherDate: `${period.value}-28`, attachmentCount: 0,
        entries: [
          { summary: '结转成本', accountCode: '6401', debitAmount: LEDGER_COST, creditAmount: 0 },
          { summary: '结转成本', accountCode: '1405', debitAmount: 0, creditAmount: LEDGER_COST },
        ] } as any)
    }
    const t = await taxApi.createCitTask(setId.value!, {
      ...SAMPLE, period: period.value, mode: mode.value, dataSource: dataSource.value,
      title: isLedger.value ? '企业所得税(账上取数)' : SAMPLE.title,
    })
    taskId.value = t.id
    ElMessage.success(`题目已就绪（任务 #${t.id}）`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

async function submit() {
  if (!taskId.value) { ElMessage.warning('请先点「示例建题」'); return }
  busy.value = true
  try {
    const payload: Record<string, number> = {}
    keys.forEach(k => { if (ans[k] != null) payload[k] = ans[k] as number })
    result.value = await taxApi.submitCitAnswer(setId.value!, taskId.value, payload, crypto.randomUUID())
    if (mode.value === 'PRACTICE') standard.value = await taxApi.citStandardAnswer(setId.value!, taskId.value)
    ElMessage.success(`判分完成：${money(result.value.score)} 分`)
    if (cur.value < steps.length - 1) cur.value++
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

const { remainText } = useExamCountdown(() => mode.value === 'EXAM' && !!taskId.value && !result.value, () => submit(), session.examDurationMinutes || 45)

async function doPay() {
  if (!taskId.value) { ElMessage.warning('请先建题'); return }
  busy.value = true
  try {
    payment.value = await taxApi.payCitTax(setId.value!, taskId.value, crypto.randomUUID())
    if (payment.value.noTaxDue) ElMessage.info('本期应纳税额为 0（亏损/无税），无需缴款')
    else ElMessage.success(payment.value.alreadyPaid ? '已缴款（幂等返回原凭证）' : `缴款完成，凭证 #${payment.value.voucherId}`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

onMounted(() => { if (session.accountSetId) setId.value = session.accountSetId })
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">🧾 纳税申报实训工作区 · 企业所得税</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill">任务 #{{ taskId ?? '—' }}</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span v-if="mode === 'EXAM'" class="pill" style="background:#dc2626;color:#fff;border:none">⏱ {{ remainText }}</span>
      <span class="sp" />
      <span class="pill">进度 {{ progress }}%</span>
      <select v-if="!taskId" v-model="dataSource" class="basis-sel" data-testid="datasource-select">
        <option value="MANUAL">手工录入</option>
        <option value="LEDGER">账上取数</option>
      </select>
      <span v-else class="pill">{{ isLedger ? '账上取数' : '手工录入' }}</span>
      <el-button v-if="!taskId" size="small" type="primary" @click="ensureSetAndTask">示例建题</el-button>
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
        <div class="mat-h">📂 汇算清缴资料 <span class="fold" @click="matOpen = false">«</span></div>
        <div class="note">💡 企业所得税：<b>应纳税所得额 = 利润总额 + 纳税调整增加额 − 纳税调整减少额</b>；<b>应纳所得税额 = 应纳税所得额 × 税率</b>。亏损（负）按 0 计税。</div>
        <div v-if="isLedger" class="note" style="background:#eafaf0;border-color:#b7e4c7;color:#1b5e36">
          📒 账上取数：利润总额取自<b>利润表</b>（确认收入 {{ money(LEDGER_REVENUE) }} − 结转成本 {{ money(LEDGER_COST) }} = <b>{{ money(ledgerProfit) }}</b>），非手工录入。
        </div>
        <h5>账载/调整资料</h5>
        <table class="vt mini">
          <tbody>
            <tr><td>利润总额{{ isLedger ? '(账上取数)' : '' }}</td><td class="num">{{ money(shownProfit) }}</td></tr>
            <tr><td>纳税调整增加额</td><td class="num">{{ money(SAMPLE.adjustIncrease) }}</td></tr>
            <tr><td>纳税调整减少额</td><td class="num">{{ money(SAMPLE.adjustDecrease) }}</td></tr>
            <tr><td>适用税率</td><td class="num">{{ ((SAMPLE.taxRate ?? 0.25) * 100).toFixed(0) }}%</td></tr>
          </tbody>
        </table>
      </aside>
      <div v-else class="pane-l-collapsed" @click="matOpen = true">»</div>

      <main class="pane-r">
        <!-- 步骤1 申报表填列 + 判分 -->
        <section v-show="steps[cur].key === 'declare'">
          <div class="op-h">企业所得税年度纳税申报表（按资料计算各栏，逐环节判分）</div>
          <table class="vt" style="max-width:520px">
            <thead><tr><th>申报栏次</th><th>金额</th><th v-if="result">判分</th></tr></thead>
            <tbody>
              <tr v-for="k in keys" :key="k">
                <td>{{ lineLabel(k) }}</td>
                <td><input v-model.number="ans[k]" type="number" class="cell num" placeholder="0.00" :data-testid="`in-${k}`" /></td>
                <td v-if="result" class="c"><el-tag size="small" :type="tagType(k)">{{ lineByKey[k]?.status }}</el-tag></td>
              </tr>
            </tbody>
          </table>
          <div class="op-foot">
            <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="submit">提交判分</el-button>
            <span v-if="result" class="score">得分 <b>{{ money(result.score) }}</b> / 100（{{ result.earnedWeight }}/{{ result.totalWeight }} 环节）</span>
          </div>

          <div v-if="result && mode === 'PRACTICE' && standard" class="explain">
            <div class="exh">📘 标准答案精讲（练习模式）</div>
            <table class="vt" style="max-width:420px">
              <thead><tr><th>栏次</th><th>标准值</th></tr></thead>
              <tbody>
                <tr v-for="k in keys" :key="k"><td>{{ lineLabel(k) }}</td><td class="num">{{ money(standard.expectedAnswers[k]) }}</td></tr>
              </tbody>
            </table>
          </div>
          <div v-else-if="result && mode === 'EXAM'" class="explain exam-note">考核模式：标准答案不展示，成绩以本次判分为准。</div>
        </section>

        <!-- 步骤2 缴款完税 -->
        <section v-show="steps[cur].key === 'pay'">
          <div class="op-h">缴纳企业所得税（走凭证引擎过账）</div>
          <p class="legend">缴款分录：<b>借 应交税费(2221)</b> / <b>贷 银行存款(1002)</b>，金额 = 应纳所得税额；现金类科目须挂现金流量项目 <b>C06 支付的各项税费</b>。亏损/无税则无需缴款。已缴款再点为幂等返回原凭证。</p>
          <div class="op-foot">
            <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="doPay">缴款过账完税</el-button>
            <span v-if="payment" class="score">
              <template v-if="payment.noTaxDue">本期应纳税额 0 · 无需缴款（{{ taxApi.FILING_STATUS_LABEL[payment.filingStatus] }}）</template>
              <template v-else>凭证 #{{ payment.voucherId }} · 金额 {{ money(payment.amount) }} · {{ taxApi.FILING_STATUS_LABEL[payment.filingStatus] }}{{ payment.alreadyPaid ? '（幂等）' : '' }}</template>
            </span>
          </div>
          <table v-if="payment && !payment.noTaxDue" class="vt" style="margin-top:10px;max-width:520px">
            <thead><tr><th>摘要</th><th>会计科目</th><th>借方</th><th>贷方</th><th>现金流量项目</th></tr></thead>
            <tbody>
              <tr><td>缴纳企业所得税</td><td>应交税费 2221</td><td class="num">{{ money(payment.amount) }}</td><td class="num" /><td /></tr>
              <tr><td>缴纳企业所得税</td><td>银行存款 1002</td><td class="num" /><td class="num">{{ money(payment.amount) }}</td><td>C06 支付的各项税费</td></tr>
            </tbody>
          </table>
        </section>
      </main>
    </div>
  </div>
</template>

<style scoped>
.ws { display: flex; flex-direction: column; }
.taskbar { display: flex; align-items: center; gap: 10px; background: linear-gradient(90deg, #1a4d8f, #2563c9); color: #fff; padding: 9px 16px; border-radius: 10px 10px 0 0; font-size: 13px; }
.taskbar .ttl { font-weight: 700; font-size: 14px; }
.taskbar .sp { flex: 1; }
.pill { background: rgba(255, 255, 255, .2); border: 1px solid rgba(255, 255, 255, .35); border-radius: 14px; padding: 2px 10px; font-size: 11.5px; }
.pill.practice { background: #ffd66b; color: #5a3d00; border: none; }
.pill.exam { background: #dc2626; color: #fff; border: none; }
.basis-sel { border: none; border-radius: 14px; padding: 3px 8px; font-size: 11.5px; background: #ffd66b; color: #5a3d00; cursor: pointer; }
.steps { display: flex; align-items: center; flex-wrap: wrap; background: #eef3fb; padding: 9px 16px; border-bottom: 1px solid #d7e0ee; }
.step { display: flex; align-items: center; gap: 6px; color: #8a97ac; font-size: 12.5px; cursor: pointer; }
.step .dot { width: 18px; height: 18px; border-radius: 50%; background: #c6d2e6; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; }
.step.done { color: #0e9f6e; } .step.done .dot { background: #0e9f6e; }
.step.cur { color: #1a4d8f; font-weight: 700; } .step.cur .dot { background: #1a4d8f; }
.arr { margin: 0 10px; color: #b9c5da; }
.body { display: flex; min-height: 420px; background: #fff; border: 1px solid #d7e0ee; border-top: none; border-radius: 0 0 10px 10px; }
.pane-l { width: 248px; border-right: 1px solid #e3e8f0; background: #f8fafd; padding: 12px; font-size: 12.5px; }
.pane-l-collapsed { width: 22px; border-right: 1px solid #e3e8f0; background: #eef3fb; color: #7a8aa0; text-align: center; padding-top: 12px; cursor: pointer; }
.mat-h { font-weight: 600; color: #5a6678; margin-bottom: 8px; display: flex; justify-content: space-between; }
.fold { cursor: pointer; color: #90a0b8; }
.note { background: #eaf2fe; border: 1px solid #c3dafb; border-radius: 8px; padding: 8px 10px; font-size: 12px; margin-bottom: 10px; color: #1a3a66; }
.note b { color: #143a78; }
.pane-l h5 { margin: 10px 0 6px; font-size: 12px; color: #5a6678; }
.vt.mini th, .vt.mini td { padding: 3px 5px; font-size: 11.5px; }
.pane-r { flex: 1; padding: 14px; min-width: 0; }
.op-h { font-weight: 600; color: #143a78; margin-bottom: 10px; display: flex; align-items: center; }
table.vt { width: 100%; border-collapse: collapse; font-size: 12.5px; }
table.vt th { background: #e3edfb; color: #143a78; border: 1px solid #c3d6f0; padding: 6px 9px; text-align: center; }
table.vt td { border: 1px solid #dde6f4; padding: 4px 8px; }
.vt td.num { text-align: right; font-variant-numeric: tabular-nums; }
.vt td.c { text-align: center; }
.cell { width: 100%; border: 1px solid #cfdcef; border-radius: 4px; padding: 4px 6px; font-size: 12.5px; outline: none; }
.cell:focus { border-color: #2563c9; }
.cell.num { text-align: right; }
.op-foot { display: flex; align-items: center; gap: 14px; margin-top: 12px; font-size: 12.5px; flex-wrap: wrap; }
.score b { color: #1a4d8f; font-size: 14px; }
.legend { color: #8090a0; font-size: 11.5px; }
.explain { margin-top: 14px; background: #f0f6ff; border: 1px solid #c9deff; border-radius: 8px; padding: 10px 12px; }
.explain .exh { font-weight: 700; color: #1a4d8f; margin-bottom: 6px; }
.explain.exam-note { color: #8a5a00; background: #fff7e6; border-color: #ffe0a3; }
</style>
