<script setup lang="ts">
// S11 教师域作业：发布出纳/成本/纳税作业（S11-1 仅纳税）+ 列表 + 软删 + 批改看板（读各域引擎实时得分）。
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { assignmentApi } from '@/modules/assignment'
import { errMsg } from '@/shared/utils/apiError'

const busy = ref(false)
const list = ref<assignmentApi.AssignmentView[]>([])
const domainLabel = assignmentApi.DOMAIN_LABEL
const statusLabel = assignmentApi.ASSIGN_STATUS_LABEL

async function load() {
  busy.value = true
  try { list.value = await assignmentApi.listAssignments() }
  catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// ---- 发布表单 ----
const domain = ref<'TAX' | 'COST' | 'CASHIER'>('TAX')
const form = ref({ title: '', industry: 'MANUFACTURING', period: '2026-06', mode: 'PRACTICE', taxpayerType: 'GENERAL', openingBank: 1000000, priorCredit: 0 })
// 纳税
const sales = ref<assignmentApi.TaxSalesParam[]>([{ name: '销售产品（13%）', exclAmount: 100000, rate: 0.13 }])
const inputs = ref<assignmentApi.TaxInputParam[]>([{ name: '采购原材料', deductibleVat: 5000 }])
const addSale = () => sales.value.push({ name: '', exclAmount: 0, rate: 0.13 })
const delSale = (i: number) => sales.value.splice(i, 1)
const addInput = () => inputs.value.push({ name: '', deductibleVat: 0 })
const delInput = (i: number) => inputs.value.splice(i, 1)
// 成本（品种法）
const cost = ref({ allocationBasis: 'LABOR_HOURS', wipMethod: 'EQUIVALENT_UNITS', totalOverhead: 40000 })
const blankProduct = (): assignmentApi.CostProductParam =>
  ({ name: '', completedQuantity: 0, wipQuantity: 0, materialCompletionRate: 1, processingCompletionRate: 0, directMaterial: 0, directLabor: 0, laborHours: 0, machineHours: 0, fixedWipCost: 0, priorWipCost: 0 })
const cproducts = ref<assignmentApi.CostProductParam[]>([
  { name: '甲', completedQuantity: 800, wipQuantity: 400, materialCompletionRate: 1, processingCompletionRate: 0.5, directMaterial: 60000, directLabor: 18000, laborHours: 6000, machineHours: 3000, fixedWipCost: 28400, priorWipCost: 0 },
])
const addProduct = () => cproducts.value.push(blankProduct())
const delProduct = (i: number) => cproducts.value.splice(i, 1)
// 出纳（银行对账）：默认简单全调平案例（无未达），教师可改
const cash = ref({ openingBank: 100000, endingBalance: 150000, expectBalanced: true, expectedAdjusted: 150000, balanceWeight: 100 })
const crps = ref<assignmentApi.CashierRpParam[]>([{ kind: 'BANK', direction: 'RECEIPT', date: '2026-06-10', summary: '收货款', amount: 50000 }])
const blines = ref<assignmentApi.BankLineParam[]>([{ date: '2026-06-10', summary: '收货款', direction: 'RECEIPT', amount: 50000 }])
const couts = ref<assignmentApi.OutstandingParam[]>([])
const outTypes = assignmentApi.OUTSTANDING_TYPES
const addRp = () => crps.value.push({ kind: 'BANK', direction: 'RECEIPT', date: cash.value.endingBalance ? '2026-06-15' : '', summary: '', amount: 0 })
const delRp = (i: number) => crps.value.splice(i, 1)
const addBl = () => blines.value.push({ date: '2026-06-15', summary: '', direction: 'RECEIPT', amount: 0 })
const delBl = (i: number) => blines.value.splice(i, 1)
const addOut = () => couts.value.push({ type: 'COMPANY_PAID_BANK_NOT', amount: 0, weight: 20 })
const delOut = (i: number) => couts.value.splice(i, 1)

async function publish() {
  if (!form.value.title.trim()) { ElMessage.warning('请填作业标题'); return }
  busy.value = true
  try {
    let params: unknown
    if (domain.value === 'TAX') {
      params = {
        taxpayerType: form.value.taxpayerType, openingBank: Number(form.value.openingBank) || 0,
        sales: sales.value.map(s => ({ ...s, exclAmount: Number(s.exclAmount) || 0, rate: Number(s.rate) || 0 })),
        inputs: form.value.taxpayerType === 'GENERAL' ? inputs.value.map(i => ({ ...i, deductibleVat: Number(i.deductibleVat) || 0 })) : [],
        priorCredit: Number(form.value.priorCredit) || 0,
      } as assignmentApi.TaxAssignmentParams
    } else if (domain.value === 'COST') {
      const num = (v: number) => Number(v) || 0
      params = {
        method: 'VARIETY', allocationBasis: cost.value.allocationBasis, wipMethod: cost.value.wipMethod,
        totalOverhead: num(cost.value.totalOverhead),
        products: cproducts.value.map(p => ({
          name: p.name, completedQuantity: num(p.completedQuantity), wipQuantity: num(p.wipQuantity),
          materialCompletionRate: num(p.materialCompletionRate), processingCompletionRate: num(p.processingCompletionRate),
          directMaterial: num(p.directMaterial), directLabor: num(p.directLabor), laborHours: num(p.laborHours),
          machineHours: num(p.machineHours), fixedWipCost: num(p.fixedWipCost), priorWipCost: num(p.priorWipCost),
        })),
      } as assignmentApi.CostAssignmentParams
    } else {
      const num = (v: number) => Number(v) || 0
      params = {
        openingBank: num(cash.value.openingBank),
        receiptPayments: crps.value.map(r => ({ ...r, amount: num(r.amount) })),
        bankStatement: { endingBalance: num(cash.value.endingBalance), lines: blines.value.map(b => ({ ...b, amount: num(b.amount) })) },
        standard: {
          expectBalanced: cash.value.expectBalanced, expectedAdjusted: num(cash.value.expectedAdjusted),
          balanceWeight: num(cash.value.balanceWeight),
          outstanding: couts.value.map(o => ({ type: o.type, amount: num(o.amount), weight: num(o.weight) })),
        },
      } as assignmentApi.CashierAssignmentParams
    }
    const r = await assignmentApi.publishAssignment({
      domain: domain.value, title: form.value.title, industry: form.value.industry,
      period: form.value.period, mode: form.value.mode, params,
    })
    ElMessage.success(`已发布${domainLabel[domain.value] ?? domain.value}作业（#${r.id}）`)
    await load()
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

async function remove(a: assignmentApi.AssignmentView) {
  try { await ElMessageBox.confirm(`删除作业「${a.title}」？（软删）`, '删除确认', { type: 'warning' }) } catch { return }
  busy.value = true
  try { await assignmentApi.deleteAssignment(a.id); ElMessage.success('已删除'); await load() }
  catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// ---- 批改看板 ----
const boardOpen = ref(false)
const boardTitle = ref('')
const board = ref<assignmentApi.GradeRow[]>([])
async function openBoard(a: assignmentApi.AssignmentView) {
  busy.value = true
  try {
    board.value = await assignmentApi.assignmentSubmissions(a.id)
    boardTitle.value = a.title
    boardOpen.value = true
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

onMounted(load)
</script>

<template>
  <div v-loading="busy">
    <el-card style="margin-bottom:14px">
      <template #header>
        <b>域作业库</b>
        <el-button size="small" style="float:right" @click="load">刷新</el-button>
      </template>
      <el-table :data="list" stripe size="small">
        <el-table-column prop="id" label="#" width="60" />
        <el-table-column prop="title" label="作业标题" min-width="200" />
        <el-table-column label="域" width="80"><template #default="{ row }"><el-tag size="small">{{ domainLabel[row.domain] ?? row.domain }}</el-tag></template></el-table-column>
        <el-table-column prop="period" label="期间" width="100" />
        <el-table-column label="模式" width="80"><template #default="{ row }">{{ row.mode === 'EXAM' ? '考核' : '练习' }}</template></el-table-column>
        <el-table-column label="已作答" width="80"><template #default="{ row }">{{ row.submissionCount }}</template></el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button size="small" @click="openBoard(row as assignmentApi.AssignmentView)">批改看板</el-button>
            <el-button size="small" type="danger" plain @click="remove(row as assignmentApi.AssignmentView)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!busy && list.length === 0" description="暂无域作业，下方发布" :image-size="56" />
    </el-card>

    <el-card>
      <template #header><b>发布域作业</b><span class="hint">纳税 / 成本 / 出纳 三域</span></template>
      <el-form :model="form" label-width="92px" size="small">
        <el-row :gutter="12">
          <el-col :span="5"><el-form-item label="作业域">
            <el-select v-model="domain"><el-option label="纳税申报" value="TAX" /><el-option label="成本核算" value="COST" /><el-option label="出纳对账" value="CASHIER" /></el-select>
          </el-form-item></el-col>
          <el-col :span="7"><el-form-item label="作业标题"><el-input v-model="form.title" placeholder="如 6月增值税申报作业" /></el-form-item></el-col>
          <el-col :span="4"><el-form-item label="期间"><el-input v-model="form.period" placeholder="2026-06" /></el-form-item></el-col>
          <el-col :span="4"><el-form-item label="模式">
            <el-select v-model="form.mode"><el-option label="练习" value="PRACTICE" /><el-option label="考核" value="EXAM" /></el-select>
          </el-form-item></el-col>
        </el-row>
        <el-row v-if="domain === 'TAX'" :gutter="12">
          <el-col :span="5"><el-form-item label="纳税人">
            <el-select v-model="form.taxpayerType"><el-option label="一般纳税人" value="GENERAL" /><el-option label="小规模纳税人" value="SMALL_SCALE" /></el-select>
          </el-form-item></el-col>
          <el-col :span="6"><el-form-item label="期初银行存款"><el-input-number v-model="form.openingBank" :min="0" :controls="false" style="width:100%" /></el-form-item></el-col>
          <el-col v-if="form.taxpayerType === 'GENERAL'" :span="6"><el-form-item label="上期留抵"><el-input-number v-model="form.priorCredit" :min="0" :controls="false" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-row v-else-if="domain === 'COST'" :gutter="12">
          <el-col :span="6"><el-form-item label="分配标准">
            <el-select v-model="cost.allocationBasis"><el-option label="生产工时" value="LABOR_HOURS" /><el-option label="机器工时" value="MACHINE_HOURS" /><el-option label="产量" value="OUTPUT" /><el-option label="直接人工" value="DIRECT_LABOR_COST" /><el-option label="直接材料" value="DIRECT_MATERIAL_COST" /></el-select>
          </el-form-item></el-col>
          <el-col :span="6"><el-form-item label="在产品法">
            <el-select v-model="cost.wipMethod"><el-option label="约当产量" value="EQUIVALENT_UNITS" /><el-option label="不计在产品" value="NOT_COUNT" /><el-option label="只计材料" value="MATERIAL_ONLY" /><el-option label="固定成本" value="FIXED_WIP" /></el-select>
          </el-form-item></el-col>
          <el-col :span="6"><el-form-item label="待分配制造费用"><el-input-number v-model="cost.totalOverhead" :min="0" :controls="false" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-row v-else :gutter="12">
          <el-col :span="5"><el-form-item label="期初银行"><el-input-number v-model="cash.openingBank" :min="0" :controls="false" style="width:100%" /></el-form-item></el-col>
          <el-col :span="5"><el-form-item label="对账单期末"><el-input-number v-model="cash.endingBalance" :min="0" :controls="false" style="width:100%" /></el-form-item></el-col>
          <el-col :span="5"><el-form-item label="标准调节后"><el-input-number v-model="cash.expectedAdjusted" :min="0" :controls="false" style="width:100%" /></el-form-item></el-col>
          <el-col :span="4"><el-form-item label="调平权重"><el-input-number v-model="cash.balanceWeight" :min="0" :controls="false" style="width:100%" /></el-form-item></el-col>
        </el-row>
      </el-form>

      <template v-if="domain === 'TAX'">
      <div class="sec-h">销项明细（不含税销售额 × 税率/征收率）<el-button size="small" @click="addSale">+ 加一行</el-button></div>
      <el-table :data="sales" size="small" border>
        <el-table-column label="项目"><template #default="{ row }"><el-input v-model="row.name" size="small" /></template></el-table-column>
        <el-table-column label="不含税销售额" width="160"><template #default="{ row }"><el-input-number v-model="row.exclAmount" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="税率" width="120"><template #default="{ row }"><el-input-number v-model="row.rate" :min="0" :max="1" :step="0.01" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="" width="50"><template #default="{ $index }"><el-button size="small" type="danger" link @click="delSale($index)">删</el-button></template></el-table-column>
      </el-table>

      <template v-if="form.taxpayerType === 'GENERAL'">
        <div class="sec-h">进项明细（可抵扣进项税额）<el-button size="small" @click="addInput">+ 加一行</el-button></div>
        <el-table :data="inputs" size="small" border>
          <el-table-column label="项目"><template #default="{ row }"><el-input v-model="row.name" size="small" /></template></el-table-column>
          <el-table-column label="进项税额" width="160"><template #default="{ row }"><el-input-number v-model="row.deductibleVat" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
          <el-table-column label="" width="50"><template #default="{ $index }"><el-button size="small" type="danger" link @click="delInput($index)">删</el-button></template></el-table-column>
        </el-table>
      </template>
      </template>

      <template v-else-if="domain === 'COST'">
      <div class="sec-h">产品集（品种法逐产品成本资料）<el-button size="small" @click="addProduct">+ 加产品</el-button></div>
      <el-table :data="cproducts" size="small" border>
        <el-table-column label="产品" width="80"><template #default="{ row }"><el-input v-model="row.name" size="small" /></template></el-table-column>
        <el-table-column label="完工量" width="90"><template #default="{ row }"><el-input-number v-model="row.completedQuantity" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="在产量" width="90"><template #default="{ row }"><el-input-number v-model="row.wipQuantity" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="材料完工度" width="100"><template #default="{ row }"><el-input-number v-model="row.materialCompletionRate" :min="0" :max="1" :step="0.1" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="加工完工度" width="100"><template #default="{ row }"><el-input-number v-model="row.processingCompletionRate" :min="0" :max="1" :step="0.1" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="直接材料" width="110"><template #default="{ row }"><el-input-number v-model="row.directMaterial" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="直接人工" width="110"><template #default="{ row }"><el-input-number v-model="row.directLabor" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="生产工时" width="90"><template #default="{ row }"><el-input-number v-model="row.laborHours" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="机器工时" width="90"><template #default="{ row }"><el-input-number v-model="row.machineHours" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="" width="46"><template #default="{ $index }"><el-button size="small" type="danger" link @click="delProduct($index)">删</el-button></template></el-table-column>
      </el-table>
      <p class="hint2">在产品固定成本/期初成本（FIXED_WIP / 分批跨期用）默认 0，按需在题目调整。</p>
      </template>

      <template v-else>
      <div class="sec-h">企业方收付单（出纳银行日记账资料）<el-button size="small" @click="addRp">+ 加一笔</el-button></div>
      <el-table :data="crps" size="small" border>
        <el-table-column label="日期" width="130"><template #default="{ row }"><el-input v-model="row.date" size="small" /></template></el-table-column>
        <el-table-column label="收/付" width="100"><template #default="{ row }"><el-select v-model="row.direction" size="small"><el-option label="收" value="RECEIPT" /><el-option label="付" value="PAYMENT" /></el-select></template></el-table-column>
        <el-table-column label="摘要"><template #default="{ row }"><el-input v-model="row.summary" size="small" /></template></el-table-column>
        <el-table-column label="金额" width="130"><template #default="{ row }"><el-input-number v-model="row.amount" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="" width="46"><template #default="{ $index }"><el-button size="small" type="danger" link @click="delRp($index)">删</el-button></template></el-table-column>
      </el-table>

      <div class="sec-h">银行对账单明细（资料）<el-button size="small" @click="addBl">+ 加一行</el-button></div>
      <el-table :data="blines" size="small" border>
        <el-table-column label="日期" width="130"><template #default="{ row }"><el-input v-model="row.date" size="small" /></template></el-table-column>
        <el-table-column label="收/付" width="100"><template #default="{ row }"><el-select v-model="row.direction" size="small"><el-option label="收" value="RECEIPT" /><el-option label="付" value="PAYMENT" /></el-select></template></el-table-column>
        <el-table-column label="摘要"><template #default="{ row }"><el-input v-model="row.summary" size="small" /></template></el-table-column>
        <el-table-column label="金额" width="130"><template #default="{ row }"><el-input-number v-model="row.amount" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="" width="46"><template #default="{ $index }"><el-button size="small" type="danger" link @click="delBl($index)">删</el-button></template></el-table-column>
      </el-table>

      <div class="sec-h">标准答案·未达账项（空=全调平无未达）<el-button size="small" @click="addOut">+ 加一项</el-button></div>
      <el-table :data="couts" size="small" border>
        <el-table-column label="未达类别"><template #default="{ row }"><el-select v-model="row.type" size="small" style="width:100%"><el-option v-for="t in outTypes" :key="t.value" :label="t.label" :value="t.value" /></el-select></template></el-table-column>
        <el-table-column label="金额" width="130"><template #default="{ row }"><el-input-number v-model="row.amount" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="权重" width="90"><template #default="{ row }"><el-input-number v-model="row.weight" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="" width="46"><template #default="{ $index }"><el-button size="small" type="danger" link @click="delOut($index)">删</el-button></template></el-table-column>
      </el-table>
      <p class="hint2">出纳作业：编排器预置上述资料到学生账套，学生在工作区对账+提交判分（判分按学生数据 vs 标准未达项/调节后余额比对）。</p>
      </template>

      <div class="foot"><el-button type="primary" @click="publish">发布作业</el-button></div>
    </el-card>

    <el-dialog v-model="boardOpen" :title="`批改看板 · ${boardTitle}`" width="560px">
      <el-table :data="board" size="small" stripe>
        <el-table-column prop="studentId" label="学生 id" width="120" />
        <el-table-column label="账套" width="100"><template #default="{ row }">#{{ row.accountSetId ?? '—' }}</template></el-table-column>
        <el-table-column label="状态" width="100"><template #default="{ row }">{{ statusLabel[row.status] ?? row.status }}</template></el-table-column>
        <el-table-column label="得分"><template #default="{ row }">
          <el-tag v-if="row.score != null" :type="row.score >= 60 ? 'success' : 'danger'">{{ row.score }}</el-tag>
          <span v-else>—</span>
        </template></el-table-column>
      </el-table>
      <el-empty v-if="board.length === 0" description="暂无学生作答" :image-size="56" />
    </el-dialog>
  </div>
</template>

<style scoped>
.hint { float: right; color: #9398bd; font-size: 11.5px; }
.sec-h { margin: 16px 0 8px; font-weight: 600; color: #143a78; font-size: 13px; display: flex; align-items: center; gap: 10px; }
.foot { margin-top: 16px; }
.hint2 { color: #9398bd; font-size: 11.5px; margin: 6px 0 0; }
</style>
