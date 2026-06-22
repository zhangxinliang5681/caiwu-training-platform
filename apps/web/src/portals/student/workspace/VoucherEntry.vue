<script setup lang="ts">
// 仿真凭证录入屏（财务深蓝表头 + 凭证头 + 分录 + F7 + 实时借贷校验 + 大写金额，不平禁保存）。
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { accountingApi, catalogApi } from '@/modules/accounting'
import { rmbUpper } from '@/shared/utils/rmb'
import { useSessionStore } from '@/stores/session'
import F7Dialog, { type Acct } from './F7Dialog.vue'
import { errMsg } from '@/shared/utils/apiError'

const session = useSessionStore()

const props = defineProps<{ setId: number; accounts: Acct[]; period: string }>()
const emit = defineEmits<{ (e: 'posted'): void }>()

interface EntryRow { summary: string; accountCode: string; accountName: string; debit: number | null; credit: number | null; cashFlowItemId: number | null }
const blank = (): EntryRow => ({ summary: '', accountCode: '', accountName: '', debit: null, credit: null, cashFlowItemId: null })
const entries = ref<EntryRow[]>([blank(), blank()])

// 现金流量项目字典（触及现金类科目的分录须强制挂接，否则后端拒绝过账 VOUCHER_CASHFLOW_UNTAGGED）
const CASH_CODES = ['1001', '1002']
const isCash = (code: string) => CASH_CODES.includes((code || '').trim())
const cashFlowItems = ref<Awaited<ReturnType<typeof catalogApi.cashFlowItems>>>([])
onMounted(async () => { try { cashFlowItems.value = await catalogApi.cashFlowItems() } catch { /* 字典不可用时不阻塞录入 */ } })

const voucherNo = ref(1)
const voucherDate = ref(`${props.period}-01`)
const attachmentCount = ref(1)
const posting = ref(false)

const totalDebit = computed(() => entries.value.reduce((s, e) => s + (e.debit || 0), 0))
const totalCredit = computed(() => entries.value.reduce((s, e) => s + (e.credit || 0), 0))
const diff = computed(() => Math.round((totalDebit.value - totalCredit.value) * 100) / 100)
const balanced = computed(() => diff.value === 0 && totalDebit.value > 0)
const upper = computed(() => rmbUpper(Math.max(totalDebit.value, totalCredit.value)))
const money = (n: number) => n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

function addRow() { entries.value.push(blank()) }
function delRow(i: number) { if (entries.value.length > 1) entries.value.splice(i, 1) }
// 借贷二选一：填一边自动清另一边
function onDebit(r: EntryRow) { if (r.debit) r.credit = null }
function onCredit(r: EntryRow) { if (r.credit) r.debit = null }

// F7
const f7open = ref(false)
const f7row = ref(-1)
function openF7(i: number) { f7row.value = i; f7open.value = true }
function onPick(a: Acct) {
  const r = entries.value[f7row.value]
  if (r) { r.accountCode = a.code ?? ''; r.accountName = a.name ?? '' }
}
// 直接输编码时回填名称
function syncName(r: EntryRow) {
  const a = props.accounts.find((x) => x.code === r.accountCode.trim())
  r.accountName = a?.name ?? ''
}

async function save() {
  const valid = entries.value.filter((e) => e.accountCode && ((e.debit || 0) > 0 || (e.credit || 0) > 0))
  // 现金流量强制：非纯现金划转时，现金类分录必须挂现金流量项目（与后端校验一致，前端先拦友好提示）
  const allCash = valid.length > 0 && valid.every((e) => isCash(e.accountCode))
  const untagged = allCash ? [] : valid.filter((e) => isCash(e.accountCode) && e.cashFlowItemId == null)
  if (untagged.length) {
    ElMessage.error(`现金类分录须选择现金流量项目：科目 ${untagged.map((e) => e.accountCode.trim()).join('、')}`)
    return
  }
  const es = valid.map((e) => ({
    summary: e.summary || '业务', accountCode: e.accountCode.trim(),
    debitAmount: e.debit || undefined, creditAmount: e.credit || undefined,
    cashFlowItemId: e.cashFlowItemId ?? undefined,
  }))
  if (es.length < 2) { ElMessage.warning('至少两条有效分录'); return }
  if (!balanced.value) { ElMessage.error('借贷不平衡，不能保存'); return }
  posting.value = true
  try {
    await accountingApi.postVoucher(props.setId, {
      voucherWord: '记', voucherNo: voucherNo.value,
      voucherDate: voucherDate.value, attachmentCount: attachmentCount.value, entries: es,
    })
    ElMessage.success(`记-${String(voucherNo.value).padStart(4, '0')} 已保存并过账`)
    voucherNo.value += 1
    entries.value = [blank(), blank()]
    emit('posted')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { posting.value = false }
}
</script>

<template>
  <div class="fin">
    <div class="fin-h">📝 填制记账凭证 <span class="sp" /><span class="seq">记账凭证</span></div>
    <div class="fin-sub">
      凭证字：<b>记</b> ｜ 凭证号：<input v-model.number="voucherNo" class="mini" type="number" /> ｜
      日期：<input v-model="voucherDate" class="mini date" /> ｜ 附单据：<input v-model.number="attachmentCount" class="mini" type="number" /> 张
    </div>

    <!-- 仿用友/金蝶 常用功能工具栏 -->
    <div class="fin-bar">
      <button class="fb" @click="addRow">➕ 增行</button>
      <button class="fb" :disabled="entries.length <= 1" @click="delRow(entries.length - 1)">➖ 删行</button>
      <button class="fb primary" :disabled="!balanced || posting" @click="save">💾 保存</button>
      <button class="fb" disabled title="教学演示：审核由审核岗/教师完成（不相容职务分离）">✔ 审核</button>
      <button class="fb" disabled title="教学演示：凭证打印">🖨 打印</button>
      <span class="sp" />
      <span class="fb-hint">F7 科目参照 · 借贷必平方可保存</span>
    </div>

    <table class="vt">
      <thead>
        <tr><th style="width:30px">#</th><th>摘要</th><th>会计科目</th><th style="width:130px">借方金额</th><th style="width:130px">贷方金额</th><th style="width:34px" /></tr>
      </thead>
      <tbody>
        <tr v-for="(r, i) in entries" :key="i">
          <td class="c">{{ i + 1 }}</td>
          <td><input v-model="r.summary" class="cell" placeholder="摘要" /></td>
          <td>
            <div class="acct">
              <input v-model="r.accountCode" class="cell code" placeholder="编码" @blur="syncName(r)" />
              <span class="aname">{{ r.accountName }}</span>
              <span class="f7btn" @click="openF7(i)">F7</span>
            </div>
            <div v-if="isCash(r.accountCode)" class="cf">
              <span class="cf-l">现金流量</span>
              <select v-model="r.cashFlowItemId" class="cf-sel" :class="{ miss: r.cashFlowItemId == null }">
                <option :value="null">— 选择项目（必填）—</option>
                <option v-for="it in cashFlowItems" :key="it.id!" :value="it.id!">{{ it.code }} {{ it.name }}</option>
              </select>
            </div>
          </td>
          <td><input v-model.number="r.debit" class="cell num" type="number" placeholder="0.00" @input="onDebit(r)" /></td>
          <td><input v-model.number="r.credit" class="cell num" type="number" placeholder="0.00" @input="onCredit(r)" /></td>
          <td class="c"><span class="del" @click="delRow(i)">✕</span></td>
        </tr>
        <tr class="addrow" @click="addRow"><td class="c">＋</td><td colspan="5">＋ 增加分录行</td></tr>
      </tbody>
    </table>

    <div class="fin-foot">
      <span>合计（大写）：<b>{{ upper }}</b></span>
      <span class="sp" />
      <span>借 <b>{{ money(totalDebit) }}</b></span>
      <span>贷 <b>{{ money(totalCredit) }}</b></span>
      <span v-if="balanced" class="bal-ok">● 借贷平衡 ✓</span>
      <span v-else class="bal-no">● 借贷不平 差额 {{ money(Math.abs(diff)) }} ✗</span>
      <el-button type="primary" size="small" :loading="posting" :disabled="!balanced" @click="save">保存凭证</el-button>
    </div>

    <!-- 仿用友/金蝶 凭证签字行（呼应不相容职务分离：制单≠审核≠记账） -->
    <div class="fin-sign">
      <span>制单：<b>{{ session.userName || '—' }}</b></span>
      <span>审核：<b class="pend">—</b></span>
      <span>出纳：<b class="pend">—</b></span>
      <span>记账：<b class="pend">—</b></span>
      <span class="sp" />
      <span class="sim-tag">电算化仿真 · 记账凭证</span>
    </div>

    <F7Dialog v-model:open="f7open" :accounts="accounts" @select="onPick" />
  </div>
</template>

<style scoped>
.fin { border: 1px solid #bcd3ee; border-radius: 8px; overflow: hidden; background: #fff; }
.fin-h { background: #0a4a8f; color: #fff; padding: 7px 14px; font-size: 13px; font-weight: 600; display: flex; align-items: center; }
.fin-h .sp { flex: 1; }
.fin-h .seq { font-weight: 400; font-size: 11.5px; opacity: .9; }
.fin-sub { background: #eaf2fb; border-bottom: 1px solid #bcd3ee; padding: 7px 14px; font-size: 12.5px; color: #2a4a72; }
/* 仿用友/金蝶 工具栏 */
.fin-bar { display: flex; align-items: center; gap: 6px; background: linear-gradient(#f7fbff, #e9f2fc); border-bottom: 1px solid #bcd3ee; padding: 6px 10px; }
.fin-bar .sp { flex: 1; }
.fb { display: inline-flex; align-items: center; gap: 3px; font-size: 12px; color: #1a3a60; background: #fff; border: 1px solid #bcd3ee; border-radius: 4px; padding: 3px 10px; cursor: pointer; }
.fb:hover:not(:disabled) { background: #dcebfb; border-color: #7aa3d0; }
.fb.primary { color: #fff; background: #0a4a8f; border-color: #0a4a8f; }
.fb.primary:hover:not(:disabled) { background: #0c5aa8; }
.fb:disabled { color: #aebccd; background: #f4f7fb; cursor: not-allowed; }
.fb-hint { font-size: 11.5px; color: #7a8aa0; }
/* 仿用友/金蝶 签字行 */
.fin-sign { display: flex; align-items: center; gap: 22px; background: #fff; border-top: 1px dashed #cdddf0; padding: 7px 14px; font-size: 12px; color: #34506f; }
.fin-sign .sp { flex: 1; }
.fin-sign b { color: #0a4a8f; }
.fin-sign b.pend { color: #b0bccb; font-weight: 400; }
.sim-tag { font-size: 11px; color: #6b86a8; border: 1px solid #cdddf0; border-radius: 3px; padding: 1px 8px; background: #f5f9fe; }
.mini { width: 64px; border: 1px solid #bcd3ee; border-radius: 4px; padding: 1px 6px; font-size: 12px; }
.mini.date { width: 96px; }
table.vt { width: 100%; border-collapse: collapse; font-size: 12.5px; }
table.vt th { background: #dcebfb; color: #1a3a60; border: 1px solid #bcd3ee; padding: 6px 9px; text-align: center; }
table.vt td { border: 1px solid #dde8f4; padding: 2px 6px; }
table.vt td.c { text-align: center; color: #7a8aa0; }
.cell { width: 100%; border: 1px solid transparent; border-radius: 4px; padding: 4px 6px; font-size: 12.5px; outline: none; background: transparent; }
.cell:focus { border-color: #0a4a8f; background: #fafdff; }
.cell.num { text-align: right; font-variant-numeric: tabular-nums; }
.acct { display: flex; align-items: center; gap: 4px; }
.cf { display: flex; align-items: center; gap: 6px; margin-top: 3px; }
.cf-l { font-size: 10.5px; color: #b06a00; background: #fff5e6; border: 1px solid #ffd591; border-radius: 3px; padding: 0 4px; }
.cf-sel { font-size: 11.5px; border: 1px solid #bcd3ee; border-radius: 4px; padding: 1px 4px; max-width: 230px; }
.cf-sel.miss { border-color: #dc2626; background: #fff5f5; }
.cell.code { width: 78px; flex: none; }
.aname { flex: 1; color: #1a3a60; font-size: 12px; }
.f7btn { color: #1f5fc4; font-size: 10px; border: 1px solid #1f5fc4; border-radius: 3px; padding: 0 4px; cursor: pointer; }
.del { color: #c0c8d4; cursor: pointer; }
.del:hover { color: #dc2626; }
.addrow { cursor: pointer; color: #7aa3d0; }
.addrow:hover td { background: #f3f8ff; }
.fin-foot { display: flex; align-items: center; gap: 16px; background: #eaf2fb; border-top: 1px solid #bcd3ee; padding: 8px 14px; font-size: 12.5px; }
.fin-foot .sp { flex: 1; }
.bal-ok { color: #0a7a4a; font-weight: 700; }
.bal-no { color: #dc2626; font-weight: 700; }
</style>
