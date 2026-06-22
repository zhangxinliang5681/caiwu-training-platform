<script setup lang="ts">
// 教师成本核算出题：录入题目参数 → 引擎实时算标准答案（标准答案引擎算 + 教师复核可改）。
// 预览为纯计算（不建账不落库），覆盖品种法/分批法（产品/批次表）与分步法（逐步结转表）。
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { costApi } from '@/modules/accounting'
import { errMsg } from '@/shared/utils/apiError'

const method = ref<'VARIETY' | 'BATCH' | 'STEP'>('VARIETY')
const busy = ref(false)
const money = (n?: number | null) => (n ?? 0).toFixed(2)

// —— 品种/分批法：产品（批次）参数 ——
const basis = ref('LABOR_HOURS')
const wipMethod = ref('EQUIVALENT_UNITS')
const totalOverhead = ref(40000)
const products = ref<costApi.CostProductDto[]>([
  { name: '甲', completedQuantity: 800, wipQuantity: 400, materialCompletionRate: 1, processingCompletionRate: 0.5, directMaterial: 60000, directLabor: 18000, laborHours: 6000, machineHours: 3000, fixedWipCost: 28400, priorWipCost: 0 },
  { name: '乙', completedQuantity: 580, wipQuantity: 0, materialCompletionRate: 1, processingCompletionRate: 0, directMaterial: 30000, directLabor: 12000, laborHours: 4000, machineHours: 1000, fixedWipCost: 0, priorWipCost: 0 },
])
const blankProduct = (): costApi.CostProductDto => ({ name: '', completedQuantity: 0, wipQuantity: 0, materialCompletionRate: 1, processingCompletionRate: 0, directMaterial: 0, directLabor: 0, laborHours: 0, machineHours: 0, fixedWipCost: 0, priorWipCost: 0 })

// —— 分步法：步骤参数 ——
const steps = ref<costApi.StepDto[]>([
  { name: '车间一', directMaterial: 20000, directLabor: 8000, manufacturingOverhead: 4000, completedQuantity: 100, wipQuantity: 0, wipCompletionRate: 1 },
  { name: '车间二', directMaterial: 0, directLabor: 6000, manufacturingOverhead: 2000, completedQuantity: 80, wipQuantity: 20, wipCompletionRate: 0.5 },
])
const blankStep = (): costApi.StepDto => ({ name: '', directMaterial: 0, directLabor: 0, manufacturingOverhead: 0, completedQuantity: 0, wipQuantity: 0, wipCompletionRate: 1 })

const std = ref<costApi.CostResultView | null>(null)
const stepStd = ref<costApi.StepResultView | null>(null)
const isStep = computed(() => method.value === 'STEP')

async function computeStandard() {
  busy.value = true
  std.value = null; stepStd.value = null
  try {
    if (isStep.value) {
      stepStd.value = await costApi.previewStepStandard({ period: '2026-03', title: '分步法出题', mode: 'PRACTICE', steps: steps.value })
    } else {
      std.value = await costApi.previewCostStandard({
        period: '2026-03', title: method.value === 'BATCH' ? '分批法出题' : '品种法出题',
        method: method.value, mode: 'PRACTICE', allocationBasis: basis.value, wipMethod: wipMethod.value,
        totalOverhead: totalOverhead.value, products: products.value,
      })
    }
    ElMessage.success('标准答案已由引擎算出，请复核')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}
</script>

<template>
  <el-card v-loading="busy">
    <template #header>
      <b>成本核算出题</b>
      <span style="color:#909399;font-size:12px;margin-left:10px">录入题目参数 → 引擎实时算标准答案，教师复核（不建账不落库）</span>
    </template>

    <el-radio-group v-model="method" style="margin-bottom:12px" data-testid="method-group">
      <el-radio-button label="VARIETY">品种法</el-radio-button>
      <el-radio-button label="BATCH">分批法</el-radio-button>
      <el-radio-button label="STEP">分步法</el-radio-button>
    </el-radio-group>

    <!-- 品种/分批法参数 -->
    <div v-if="!isStep">
      <div class="row">
        <span>分配标准</span>
        <el-select v-model="basis" style="width:160px" data-testid="t-basis">
          <el-option label="按生产工时" value="LABOR_HOURS" /><el-option label="按机器工时" value="MACHINE_HOURS" />
          <el-option label="按产量" value="OUTPUT" /><el-option label="按直接人工成本" value="DIRECT_LABOR_COST" />
          <el-option label="按直接材料成本" value="DIRECT_MATERIAL_COST" />
        </el-select>
        <span>完工/在产划分</span>
        <el-select v-model="wipMethod" style="width:170px" data-testid="t-wip">
          <el-option label="约当产量法" value="EQUIVALENT_UNITS" /><el-option label="不计在产品" value="NOT_COUNT" />
          <el-option label="在产品按所耗原材料" value="MATERIAL_ONLY" /><el-option label="在产品按固定成本" value="FIXED_WIP" />
        </el-select>
        <span>待分配制造费用</span>
        <el-input v-model.number="totalOverhead" type="number" style="width:120px" data-testid="t-overhead" />
      </div>
      <el-table :data="products" size="small" border style="margin-top:8px">
        <el-table-column label="产品/批次" width="110"><template #default="{ row }"><el-input v-model="row.name" /></template></el-table-column>
        <el-table-column label="完工量" width="92"><template #default="{ row }"><el-input v-model.number="row.completedQuantity" type="number" /></template></el-table-column>
        <el-table-column label="在产量" width="92"><template #default="{ row }"><el-input v-model.number="row.wipQuantity" type="number" /></template></el-table-column>
        <el-table-column label="加工完工度" width="106"><template #default="{ row }"><el-input v-model.number="row.processingCompletionRate" type="number" /></template></el-table-column>
        <el-table-column label="直接材料" width="106"><template #default="{ row }"><el-input v-model.number="row.directMaterial" type="number" /></template></el-table-column>
        <el-table-column label="直接人工" width="106"><template #default="{ row }"><el-input v-model.number="row.directLabor" type="number" /></template></el-table-column>
        <el-table-column label="生产工时" width="92"><template #default="{ row }"><el-input v-model.number="row.laborHours" type="number" /></template></el-table-column>
        <el-table-column width="46"><template #default="{ $index }"><el-button link type="danger" @click="products.splice($index, 1)">删</el-button></template></el-table-column>
      </el-table>
      <el-button size="small" style="margin-top:6px" @click="products.push(blankProduct())">+ 增加产品/批次</el-button>
    </div>

    <!-- 分步法参数 -->
    <div v-else>
      <el-table :data="steps" size="small" border>
        <el-table-column label="步骤(工序/车间)" width="130"><template #default="{ row }"><el-input v-model="row.name" /></template></el-table-column>
        <el-table-column label="直接材料" width="106"><template #default="{ row }"><el-input v-model.number="row.directMaterial" type="number" /></template></el-table-column>
        <el-table-column label="直接人工" width="106"><template #default="{ row }"><el-input v-model.number="row.directLabor" type="number" /></template></el-table-column>
        <el-table-column label="制造费用" width="106"><template #default="{ row }"><el-input v-model.number="row.manufacturingOverhead" type="number" /></template></el-table-column>
        <el-table-column label="完工量" width="92"><template #default="{ row }"><el-input v-model.number="row.completedQuantity" type="number" /></template></el-table-column>
        <el-table-column label="在产量" width="92"><template #default="{ row }"><el-input v-model.number="row.wipQuantity" type="number" /></template></el-table-column>
        <el-table-column label="加工完工度" width="106"><template #default="{ row }"><el-input v-model.number="row.wipCompletionRate" type="number" /></template></el-table-column>
        <el-table-column width="46"><template #default="{ $index }"><el-button link type="danger" @click="steps.splice($index, 1)">删</el-button></template></el-table-column>
      </el-table>
      <el-button size="small" style="margin-top:6px" @click="steps.push(blankStep())">+ 增加步骤</el-button>
    </div>

    <div style="margin-top:12px">
      <el-button type="primary" @click="computeStandard" data-testid="compute-standard">算标准答案（引擎）</el-button>
    </div>

    <!-- 标准答案：品种/分批 -->
    <div v-if="std" class="std" data-testid="std-variety">
      <div class="hd">📘 引擎标准答案 · 制造费用分配率 <b data-testid="std-rate">{{ std.overheadRate }}</b> · 完工成本结转合计 <b data-testid="std-carry">{{ money(std.carryForwardAmount) }}</b></div>
      <el-table :data="std.products" size="small" border>
        <el-table-column label="产品/批次" prop="name" />
        <el-table-column label="分得制造费用"><template #default="{ row }">{{ money(row.allocatedOverhead) }}</template></el-table-column>
        <el-table-column label="完工产品成本"><template #default="{ row }">{{ money(row.finishedTotal) }}</template></el-table-column>
        <el-table-column label="月末在产品"><template #default="{ row }">{{ money(row.wipTotal) }}</template></el-table-column>
        <el-table-column label="完工单位成本"><template #default="{ row }">{{ money(row.unitCost) }}</template></el-table-column>
      </el-table>
    </div>

    <!-- 标准答案：分步 -->
    <div v-if="stepStd" class="std" data-testid="std-step">
      <div class="hd">📘 引擎标准答案 · 产成品总成本 <b data-testid="std-fg">{{ money(stepStd.finishedGoodsCost) }}</b> · 单位成本 <b data-testid="std-fu">{{ money(stepStd.finishedUnitCost) }}</b></div>
      <el-table :data="stepStd.steps" size="small" border>
        <el-table-column label="步骤" prop="name" />
        <el-table-column label="上步转入"><template #default="{ row }">{{ money(row.transferIn) }}</template></el-table-column>
        <el-table-column label="本步费用"><template #default="{ row }">{{ money(row.stepCost) }}</template></el-table-column>
        <el-table-column label="成本池"><template #default="{ row }">{{ money(row.totalPool) }}</template></el-table-column>
        <el-table-column label="本步完工"><template #default="{ row }">{{ money(row.finishedCost) }}</template></el-table-column>
        <el-table-column label="月末在产"><template #default="{ row }">{{ money(row.wipCost) }}</template></el-table-column>
        <el-table-column label="单位结转"><template #default="{ row }">{{ money(row.unitTransfer) }}</template></el-table-column>
      </el-table>
    </div>
  </el-card>
</template>

<style scoped>
.row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 13px; color: #5a6678; }
.std { margin-top: 16px; background: #f0f6ff; border: 1px solid #c9deff; border-radius: 8px; padding: 12px; }
.std .hd { font-weight: 700; color: #1a4d8f; margin-bottom: 8px; }
</style>
