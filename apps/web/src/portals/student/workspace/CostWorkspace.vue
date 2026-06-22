<script setup lang="ts">
// ★成本核算实训工作区（S6a 品种法）：题目+制造费用分配 → 完工/在产品划分(约当产量法) → 产品成本计算单+提交判分 → 完工成本结转。
// 判分：确定性逐环节加权 + 隔离连环错（后端引擎），AI 不计分。结转走 S1 凭证引擎（借1405/贷5001）。
import { ref, computed, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { accountingApi, costApi } from '@/modules/accounting'
import { errMsg } from '@/shared/utils/apiError'
import { useExitConfirm } from '@/shared/composables/useExitConfirm'
import { useExamCountdown } from '@/shared/composables/useExamCountdown'

const session = useSessionStore()
const route = useRoute()
// S11 指派模式:教师指派的成本作业由「我的作业」startAssignment 建好账套+成本任务后,带 assignTask/setId 进来,加载底稿作答。
const assigned = ref(false)
const setId = ref<number | null>(session.accountSetId)
const period = ref(session.period || '2026-06')
const mode = ref<'PRACTICE' | 'EXAM'>(session.trainingMode)
const taskId = ref<number | null>(null)
useExitConfirm(() => !!taskId.value)
const busy = ref(false)
const money = (n?: number | null) => (n ?? 0).toFixed(2)

// 题目（品种法锚定算例，手工录入轨：业务数据给定，学生算分配/划分/成本）
const basis = ref('LABOR_HOURS')               // S6b 制造费用分配标准（建题前可选）
const wipMethod = ref('EQUIVALENT_UNITS')      // S6d 完工/在产品划分方法（建题前可选）
const SAMPLE = reactive<costApi.CostTaskDto>({
  period: period.value, title: '工业企业品种法成本核算', method: 'VARIETY', mode: mode.value,
  allocationBasis: 'LABOR_HOURS', wipMethod: 'EQUIVALENT_UNITS',
  totalOverhead: 40000,
  products: [
    { name: '甲', completedQuantity: 800, wipQuantity: 400, materialCompletionRate: 1, processingCompletionRate: 0.5, directMaterial: 60000, directLabor: 18000, laborHours: 6000, machineHours: 3000, fixedWipCost: 28400, priorWipCost: 0,
      completedQuotaMaterial: 800, wipQuotaMaterial: 200, completedQuotaHours: 800, wipQuotaHours: 100 },
    { name: '乙', completedQuantity: 580, wipQuantity: 0, materialCompletionRate: 1, processingCompletionRate: 0, directMaterial: 30000, directLabor: 12000, laborHours: 4000, machineHours: 1000, fixedWipCost: 0, priorWipCost: 0,
      completedQuotaMaterial: 580, wipQuotaMaterial: 0, completedQuotaHours: 580, wipQuotaHours: 0 },
  ],
})
const products = computed(() => SAMPLE.products)
const basisLabel = computed(() => costApi.BASIS_LABEL[basis.value] ?? basis.value)
const wipLabel = computed(() => costApi.WIP_METHOD_LABEL[wipMethod.value] ?? wipMethod.value)
const totalBase = computed(() => SAMPLE.products.reduce((s, p) => s + costApi.basisValue(basis.value, p), 0))
const basisVal = (p: costApi.CostProductDto) => costApi.basisValue(basis.value, p)

const steps = [
  { key: 'alloc', label: '制造费用分配' },
  { key: 'split', label: '完工·在产品划分' },
  { key: 'sheet', label: '成本计算单·判分' },
  { key: 'carry', label: '完工成本结转' },
]
const cur = ref(0)
const progress = computed(() => Math.round((cur.value / (steps.length - 1)) * 100))
const matOpen = ref(true)

// 学生答值（逐环节）
const ans = reactive<Record<string, number | null>>({
  OVERHEAD_RATE: null, CARRY: null,
  'OVERHEAD:甲': null, 'OVERHEAD:乙': null,
  'FINISHED:甲': null, 'FINISHED:乙': null,
  'WIP:甲': null, 'WIP:乙': null,
  'UNIT:甲': null, 'UNIT:乙': null,
})

const result = ref<costApi.CostSubmitView | null>(null)
const standard = ref<costApi.CostResultView | null>(null)
const carry = ref<costApi.CostCarryView | null>(null)
const ledger = ref<costApi.LedgerCollectView | null>(null)  // S6g 账上取数轨
const lineByKey = computed(() => {
  const m: Record<string, costApi.CostLineView> = {}
  result.value?.lines.forEach(l => { m[l.key] = l })
  return m
})
function tagType(key: string): 'success' | 'danger' | 'warning' | undefined {
  const l = lineByKey.value[key]
  if (!l) return undefined
  return l.status === 'CORRECT' ? 'success' : l.status === 'MISSING' ? 'warning' : 'danger'
}

// 建账 + 建题（无账套时一键示例，便于独立体验）
async function ensureSetAndTask() {
  busy.value = true
  try {
    if (!setId.value) {
      if (!session.userId) { ElMessage.warning('请先登录'); return }
      const r = await accountingApi.createAccountSet({ studentId: session.userId, caseId: 1, industry: 'MANUFACTURING', period: period.value })
      const id = r!.id!
      await accountingApi.setOpeningBalance(id, { accountCode: '1002', direction: 'DEBIT', amount: 100000 })
      await accountingApi.setOpeningBalance(id, { accountCode: '4001', direction: 'CREDIT', amount: 100000 })
      await accountingApi.activate(id)
      setId.value = id
      session.setContext({ accountSetId: id, period: period.value })
    }
    const t = await costApi.createCostTask(setId.value!, { ...SAMPLE, period: period.value, mode: mode.value, allocationBasis: basis.value, wipMethod: wipMethod.value })
    taskId.value = t.id
    ElMessage.success(`题目已就绪（任务 #${t.id}）`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

async function submit() {
  if (!taskId.value) { ElMessage.warning('请先点「示例建题」'); return }
  busy.value = true
  try {
    const payload: Record<string, number> = {}
    Object.entries(ans).forEach(([k, v]) => { if (v != null) payload[k] = v })
    result.value = await costApi.submitCostAnswer(setId.value!, taskId.value, payload, crypto.randomUUID())
    if (mode.value === 'PRACTICE') standard.value = await costApi.costStandardAnswer(setId.value!, taskId.value)
    ElMessage.success(`判分完成：${money(result.value.score)} 分`)
    if (cur.value < steps.length - 1) cur.value++
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

const { remainText } = useExamCountdown(() => mode.value === 'EXAM' && !!taskId.value && !result.value, () => submit(), session.examDurationMinutes || 45)

async function doCarry() {
  if (!taskId.value) { ElMessage.warning('请先建题'); return }
  busy.value = true
  try {
    carry.value = await costApi.carryForwardCost(setId.value!, taskId.value, crypto.randomUUID())
    ElMessage.success(carry.value.alreadyCarried ? '已结转（幂等返回原凭证）' : `结转完成，凭证 #${carry.value.voucherId}`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// S6g 账上取数轨：从已记账账簿读 5101 制造费用 / 5001 生产成本 本期借方发生额（归集额），
// 与"手工录入"并列的数据源；老师可让学生先做归集分录再据此分配。
async function collectLedger() {
  if (!setId.value) { ElMessage.warning('请先建账/建题'); return }
  busy.value = true
  try {
    ledger.value = await costApi.ledgerCollect(setId.value, period.value)
    ElMessage.success(`账上取数：制造费用 ${money(ledger.value.overheadCollected)} · 生产成本 ${money(ledger.value.productionCollected)}`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

onMounted(async () => {
  if (session.accountSetId) setId.value = session.accountSetId
  // S11 指派模式:带 assignTask/setId 进入 → 加载已建成本任务底稿,直接作答(不自助建题)。
  const at = Number(route.query.assignTask), sid = Number(route.query.setId)
  if (at && sid) {
    busy.value = true
    try {
      setId.value = sid
      const t = await costApi.getCostTask(sid, at)
      Object.assign(SAMPLE, t)            // 覆盖题目数据(reactive,products/totalBase 随动)
      basis.value = t.allocationBasis || basis.value
      wipMethod.value = t.wipMethod || wipMethod.value
      mode.value = t.mode === 'EXAM' ? 'EXAM' : 'PRACTICE'
      taskId.value = at
      assigned.value = true
      // 按指派产品重建答题键(模板用 OVERHEAD:/FINISHED:/WIP:/UNIT: + 产品名)
      ;(t.products ?? []).forEach(p => ['OVERHEAD', 'FINISHED', 'WIP', 'UNIT'].forEach(k => { ans[`${k}:${p.name}`] = null }))
    } catch (e) { ElMessage.error(`加载指派作业失败:${errMsg(e)}`) } finally { busy.value = false }
  }
})
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">🏭 成本核算实训工作区 · 品种法</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill">任务 #{{ taskId ?? '—' }}</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span v-if="mode === 'EXAM'" class="pill" style="background:#dc2626;color:#fff;border:none">⏱ {{ remainText }}</span>
      <span v-if="assigned" class="pill" style="background:#fde68a;color:#92400e;border:none">指派作业</span>
      <span class="sp" />
      <span class="pill">进度 {{ progress }}%</span>
      <select v-if="!taskId" v-model="basis" class="basis-sel" data-testid="basis-select">
        <option value="LABOR_HOURS">按生产工时</option>
        <option value="MACHINE_HOURS">按机器工时</option>
        <option value="OUTPUT">按产量</option>
        <option value="DIRECT_LABOR_COST">按直接人工成本</option>
        <option value="DIRECT_MATERIAL_COST">按直接材料成本</option>
      </select>
      <span v-else class="pill">分配标准 {{ basisLabel }}</span>
      <select v-if="!taskId" v-model="wipMethod" class="basis-sel" data-testid="wip-select">
        <option value="EQUIVALENT_UNITS">约当产量法</option>
        <option value="NOT_COUNT">不计在产品</option>
        <option value="MATERIAL_ONLY">在产品按所耗原材料</option>
        <option value="FIXED_WIP">在产品按固定成本</option>
        <option value="QUOTA_PROPORTION">定额比例法</option>
      </select>
      <span v-else class="pill">划分 {{ wipLabel }}</span>
      <el-button v-if="!taskId" size="small" type="primary" @click="ensureSetAndTask">示例建题</el-button>
      <el-button v-if="taskId" size="small" plain style="color:#143a78;border-color:#9ec1f5" data-testid="ledger-collect" @click="collectLedger">账上取数(5101/5001)</el-button>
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
        <div class="mat-h">📂 题目资料 <span class="fold" @click="matOpen = false">«</span></div>
        <div class="note">💡 品种法：① 制造费用按<b>生产工时</b>分配 ② 生产费用按<b>约当产量法</b>在完工/在产品间划分 ③ 算<b>单位成本</b> ④ 完工成本结转 <b>借库存商品/贷生产成本</b>。</div>
        <h5>已归集生产费用</h5>
        <table class="vt mini">
          <thead><tr><th>产品</th><th>材料</th><th>人工</th><th>{{ basisLabel }}</th></tr></thead>
          <tbody>
            <tr v-for="p in products" :key="p.name">
              <td class="c">{{ p.name }}</td><td class="num">{{ money(p.directMaterial) }}</td>
              <td class="num">{{ money(p.directLabor) }}</td><td class="num">{{ basisVal(p) }}</td>
            </tr>
          </tbody>
        </table>
        <div class="quick">待分配制造费用：<b>{{ money(SAMPLE.totalOverhead) }}</b>（手工录入轨）</div>
        <div class="quick">分配标准（{{ basisLabel }}）合计：<b>{{ totalBase }}</b></div>
        <div v-if="ledger" class="quick ledger" data-testid="ledger-readout">
          📚 账上取数轨（{{ ledger.period }}）：制造费用 {{ ledger.overheadAccount }} 归集
          <b data-testid="ledger-oh">{{ money(ledger.overheadCollected) }}</b> ·
          生产成本 {{ ledger.productionAccount }} 归集 <b data-testid="ledger-prod">{{ money(ledger.productionCollected) }}</b>
        </div>
        <h5>月末在产品（划分：{{ wipLabel }}）</h5>
        <div class="quick" v-for="p in products" :key="p.name">{{ p.name }}：完工 {{ p.completedQuantity }} · 在产 {{ p.wipQuantity }}（材料{{ p.materialCompletionRate * 100 }}%·加工{{ p.processingCompletionRate * 100 }}%）</div>
        <template v-if="wipMethod === 'FIXED_WIP'">
          <h5>在产品固定成本（建题前可改）</h5>
          <div class="quick" v-for="p in products" :key="'fx' + p.name">{{ p.name }}：
            <input v-if="!taskId" v-model.number="p.fixedWipCost" type="number" class="mini-ipt" :data-testid="`fix-${p.name}`" />
            <b v-else>{{ money(p.fixedWipCost) }}</b>
          </div>
        </template>
        <template v-if="wipMethod === 'QUOTA_PROPORTION'">
          <h5>定额（材料按定额材料、加工费按定额工时分配）</h5>
          <table class="vt mini">
            <thead><tr><th>产品</th><th>完工定额材料</th><th>在产定额材料</th><th>完工定额工时</th><th>在产定额工时</th></tr></thead>
            <tbody>
              <tr v-for="p in products" :key="'q' + p.name">
                <td class="c">{{ p.name }}</td>
                <td><input v-if="!taskId" v-model.number="p.completedQuotaMaterial" type="number" class="mini-ipt" :data-testid="`qcm-${p.name}`" /><b v-else>{{ p.completedQuotaMaterial }}</b></td>
                <td><input v-if="!taskId" v-model.number="p.wipQuotaMaterial" type="number" class="mini-ipt" :data-testid="`qwm-${p.name}`" /><b v-else>{{ p.wipQuotaMaterial }}</b></td>
                <td><input v-if="!taskId" v-model.number="p.completedQuotaHours" type="number" class="mini-ipt" :data-testid="`qch-${p.name}`" /><b v-else>{{ p.completedQuotaHours }}</b></td>
                <td><input v-if="!taskId" v-model.number="p.wipQuotaHours" type="number" class="mini-ipt" :data-testid="`qwh-${p.name}`" /><b v-else>{{ p.wipQuotaHours }}</b></td>
              </tr>
            </tbody>
          </table>
        </template>
      </aside>
      <div v-else class="pane-l-collapsed" @click="matOpen = true">»</div>

      <main class="pane-r">
        <!-- 步骤1 制造费用分配 -->
        <section v-show="steps[cur].key === 'alloc'">
          <div class="op-h">制造费用分配（分配率 = 制造费用总额 ÷ Σ{{ basisLabel }}）</div>
          <div class="frm">
            <label>制造费用分配率<input v-model.number="ans.OVERHEAD_RATE" type="number" class="ipt num" :placeholder="`元/${basisLabel}`" data-testid="in-OVERHEAD_RATE" />
              <el-tag v-if="lineByKey.OVERHEAD_RATE" size="small" :type="tagType('OVERHEAD_RATE')">{{ lineByKey.OVERHEAD_RATE.status }}</el-tag>
            </label>
          </div>
          <table class="vt">
            <thead><tr><th>产品</th><th>{{ basisLabel }}</th><th>分得制造费用</th><th v-if="result">判分</th></tr></thead>
            <tbody>
              <tr v-for="p in products" :key="p.name">
                <td class="c">{{ p.name }}</td><td class="num">{{ basisVal(p) }}</td>
                <td><input v-model.number="ans[`OVERHEAD:${p.name}`]" type="number" class="cell num" placeholder="0.00" :data-testid="`in-OVERHEAD-${p.name}`" /></td>
                <td v-if="result" class="c"><el-tag size="small" :type="tagType(`OVERHEAD:${p.name}`)">{{ lineByKey[`OVERHEAD:${p.name}`]?.status }}</el-tag></td>
              </tr>
            </tbody>
          </table>
        </section>

        <!-- 步骤2 完工/在产品划分 -->
        <section v-show="steps[cur].key === 'split'">
          <div class="op-h">{{ wipLabel }}：完工产品成本 + 月末在产品成本（{{ wipMethod === 'QUOTA_PROPORTION' ? '材料按定额材料、加工费按定额工时分配' : '在产品按完工程度折约当产量' }}）</div>
          <table class="vt">
            <thead><tr><th>产品</th><th>完工产品成本</th><th>月末在产品成本</th><th v-if="result">判分</th></tr></thead>
            <tbody>
              <tr v-for="p in products" :key="p.name">
                <td class="c">{{ p.name }}</td>
                <td><input v-model.number="ans[`FINISHED:${p.name}`]" type="number" class="cell num" placeholder="0.00" :data-testid="`in-FINISHED-${p.name}`" /></td>
                <td><input v-model.number="ans[`WIP:${p.name}`]" type="number" class="cell num" placeholder="0.00" :data-testid="`in-WIP-${p.name}`" /></td>
                <td v-if="result" class="c">
                  <el-tag size="small" :type="tagType(`FINISHED:${p.name}`)">完工{{ lineByKey[`FINISHED:${p.name}`]?.status }}</el-tag>
                  <el-tag size="small" :type="tagType(`WIP:${p.name}`)" style="margin-left:4px">在产{{ lineByKey[`WIP:${p.name}`]?.status }}</el-tag>
                </td>
              </tr>
            </tbody>
          </table>
        </section>

        <!-- 步骤3 成本计算单 + 提交 -->
        <section v-show="steps[cur].key === 'sheet'">
          <div class="op-h">产品成本计算单（完工单位成本 = 完工产品成本 ÷ 完工产量）</div>
          <table class="vt">
            <thead><tr><th>产品</th><th>完工产量</th><th>完工单位成本</th><th v-if="result">判分</th></tr></thead>
            <tbody>
              <tr v-for="p in products" :key="p.name">
                <td class="c">{{ p.name }}</td><td class="num">{{ p.completedQuantity }}</td>
                <td><input v-model.number="ans[`UNIT:${p.name}`]" type="number" class="cell num" placeholder="0.00" :data-testid="`in-UNIT-${p.name}`" /></td>
                <td v-if="result" class="c"><el-tag size="small" :type="tagType(`UNIT:${p.name}`)">{{ lineByKey[`UNIT:${p.name}`]?.status }}</el-tag></td>
              </tr>
            </tbody>
          </table>
          <div class="frm" style="margin-top:10px">
            <label>完工产品成本结转合计<input v-model.number="ans.CARRY" type="number" class="ipt num" placeholder="0.00" data-testid="in-CARRY" />
              <el-tag v-if="lineByKey.CARRY" size="small" :type="tagType('CARRY')">{{ lineByKey.CARRY.status }}</el-tag>
            </label>
          </div>
          <div class="op-foot">
            <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="submit">提交判分</el-button>
            <span v-if="result" class="score">得分 <b>{{ money(result.score) }}</b> / 100（{{ result.earnedWeight }}/{{ result.totalWeight }} 环节）</span>
          </div>

          <!-- 练习模式：交卷后精讲（标准答案）。考核模式不展示标答（守红线） -->
          <div v-if="result && mode === 'PRACTICE' && standard" class="explain">
            <div class="exh">📘 标准答案精讲（练习模式）</div>
            <p>制造费用分配率 <b>{{ standard.overheadRate }}</b> 元/工时 · 完工成本结转合计 <b>{{ money(standard.carryForwardAmount) }}</b></p>
            <table class="vt">
              <thead><tr><th>产品</th><th>分得制造费用</th><th>完工产品成本</th><th>月末在产品</th><th>单位成本</th></tr></thead>
              <tbody>
                <tr v-for="p in standard.products" :key="p.name">
                  <td class="c">{{ p.name }}</td><td class="num">{{ money(p.allocatedOverhead) }}</td>
                  <td class="num">{{ money(p.finishedTotal) }}</td><td class="num">{{ money(p.wipTotal) }}</td>
                  <td class="num">{{ money(p.unitCost) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
          <div v-else-if="result && mode === 'EXAM'" class="explain exam-note">考核模式：标准答案不展示，成绩以本次判分为准。</div>
        </section>

        <!-- 步骤4 结转 -->
        <section v-show="steps[cur].key === 'carry'">
          <div class="op-h">完工产品成本结转（走凭证引擎过账）</div>
          <p class="legend">结转分录：<b>借 库存商品(1405)</b> / <b>贷 生产成本(5001)</b>，金额 = 完工产品成本合计。已结转再点为幂等返回原凭证。</p>
          <div class="op-foot">
            <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="doCarry">完工成本结转过账</el-button>
            <span v-if="carry" class="score">凭证 #{{ carry.voucherId }} · 金额 {{ money(carry.amount) }}{{ carry.alreadyCarried ? '（幂等）' : '' }}</span>
          </div>
          <table v-if="carry" class="vt" style="margin-top:10px;max-width:460px">
            <thead><tr><th>摘要</th><th>会计科目</th><th>借方</th><th>贷方</th></tr></thead>
            <tbody>
              <tr><td>完工产品成本结转</td><td>库存商品 1405</td><td class="num">{{ money(carry.amount) }}</td><td class="num" /></tr>
              <tr><td>完工产品成本结转</td><td>生产成本 5001</td><td class="num" /><td class="num">{{ money(carry.amount) }}</td></tr>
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
.mini-ipt { width: 90px; border: 1px solid #cfdcef; border-radius: 4px; padding: 2px 5px; font-size: 12px; text-align: right; }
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
.quick { color: #4a5568; padding: 2px 0; }
.quick.ledger { margin-top: 6px; background: #eef6ee; border: 1px solid #cfe6cf; border-radius: 6px; padding: 6px 8px; color: #1f6b35; font-size: 11.5px; }
.quick.ledger b { color: #0e7a3a; }
.vt.mini th, .vt.mini td { padding: 3px 5px; font-size: 11.5px; }
.pane-r { flex: 1; padding: 14px; min-width: 0; }
.op-h { font-weight: 600; color: #143a78; margin-bottom: 10px; display: flex; align-items: center; }
.frm { display: flex; flex-wrap: wrap; align-items: flex-end; gap: 10px 14px; margin-bottom: 10px; }
.frm label { display: flex; align-items: center; gap: 6px; font-size: 11.5px; color: #6b7a8d; }
.ipt { border: 1px solid #cfdcef; border-radius: 5px; padding: 5px 7px; font-size: 12.5px; min-width: 130px; }
.ipt.num { text-align: right; }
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
