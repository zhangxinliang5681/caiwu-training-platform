<script setup lang="ts">
// 仿真凭证录入屏（财务深蓝表头 + 凭证头 + 分录 + F7 + 实时借贷校验 + 大写金额，不平禁保存）。
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { accountingApi } from '@/modules/accounting'
import { rmbUpper } from '@/shared/utils/rmb'
import F7Dialog, { type Acct } from './F7Dialog.vue'

const props = defineProps<{ setId: number; accounts: Acct[]; period: string }>()
const emit = defineEmits<{ (e: 'posted'): void }>()

interface EntryRow { summary: string; accountCode: string; accountName: string; debit: number | null; credit: number | null }
const blank = (): EntryRow => ({ summary: '', accountCode: '', accountName: '', debit: null, credit: null })
const entries = ref<EntryRow[]>([blank(), blank()])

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
  const es = entries.value
    .filter((e) => e.accountCode && ((e.debit || 0) > 0 || (e.credit || 0) > 0))
    .map((e) => ({ summary: e.summary || '业务', accountCode: e.accountCode.trim(), debitAmount: e.debit || undefined, creditAmount: e.credit || undefined }))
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
  } catch (e) { ElMessage.error(String(e)) } finally { posting.value = false }
}
</script>

<template>
  <div class="fin">
    <div class="fin-h">📝 填制记账凭证 <span class="sp" /><span class="seq">记账凭证</span></div>
    <div class="fin-sub">
      凭证字：<b>记</b> ｜ 凭证号：<input v-model.number="voucherNo" class="mini" type="number" /> ｜
      日期：<input v-model="voucherDate" class="mini date" /> ｜ 附单据：<input v-model.number="attachmentCount" class="mini" type="number" /> 张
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

    <F7Dialog v-model:open="f7open" :accounts="accounts" @select="onPick" />
  </div>
</template>

<style scoped>
.fin { border: 1px solid #bcd3ee; border-radius: 8px; overflow: hidden; background: #fff; }
.fin-h { background: #0a4a8f; color: #fff; padding: 7px 14px; font-size: 13px; font-weight: 600; display: flex; align-items: center; }
.fin-h .sp { flex: 1; }
.fin-h .seq { font-weight: 400; font-size: 11.5px; opacity: .9; }
.fin-sub { background: #eaf2fb; border-bottom: 1px solid #bcd3ee; padding: 7px 14px; font-size: 12.5px; color: #2a4a72; }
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
