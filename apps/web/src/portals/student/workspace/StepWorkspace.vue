<script setup lang="ts">
// ★分步法成本核算实训（S6f 逐步结转法 + S6h 平行结转法，建题前可选）。
// 逐步结转：上一步完工半成品逐步结转到下一步，末步完工=产成品。
// 平行结转：各步不结转半成品，只算本步费用计入产成品份额，平行汇总得产成品成本。
// 判分复用成本判分引擎（确定性、隔离连环错）；后端按任务存储的 method 自动选引擎。
import { ref, reactive, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { accountingApi, costApi } from '@/modules/accounting'
import { errMsg } from '@/shared/utils/apiError'
import { useExitConfirm } from '@/shared/composables/useExitConfirm'
import { useExamCountdown } from '@/shared/composables/useExamCountdown'

const session = useSessionStore()
const setId = ref<number | null>(session.accountSetId)
const period = ref(session.period || '2026-06')
const mode = ref<'PRACTICE' | 'EXAM'>(session.trainingMode)
const method = ref<'SEQUENTIAL' | 'PARALLEL'>('SEQUENTIAL')
const isParallel = computed(() => method.value === 'PARALLEL')
const taskId = ref<number | null>(null)
useExitConfirm(() => !!taskId.value)
const busy = ref(false)
const money = (n?: number | null) => (n ?? 0).toFixed(2)

// 逐步结转样例：车间一全部完工转出；车间二转入 + 本步加工，末月留在产 20 件(加工 50%)
const SEQ_STEPS: costApi.StepDto[] = [
  { name: '车间一', directMaterial: 20000, directLabor: 8000, manufacturingOverhead: 4000, completedQuantity: 100, wipQuantity: 0, wipCompletionRate: 1 },
  { name: '车间二', directMaterial: 0, directLabor: 6000, manufacturingOverhead: 2000, completedQuantity: 80, wipQuantity: 20, wipCompletionRate: 0.5 },
]
// 平行结转样例：产成品 100 件；各步给本步费用 + 广义在产品两层约当（材料层/加工层）
const PAR_STEPS: costApi.StepDto[] = [
  { name: '车间一', directMaterial: 30000, directLabor: 8000, manufacturingOverhead: 4000, completedQuantity: 0, wipQuantity: 0, wipCompletionRate: 1, broadWipMaterialEquiv: 20, broadWipProcessingEquiv: 10 },
  { name: '车间二', directMaterial: 0, directLabor: 6000, manufacturingOverhead: 3000, completedQuantity: 0, wipQuantity: 0, wipCompletionRate: 1, broadWipMaterialEquiv: 0, broadWipProcessingEquiv: 5 },
]
const PAR_FG_QTY = 100
const steps = computed(() => (isParallel.value ? PAR_STEPS : SEQ_STEPS))
const lastStep = computed(() => SEQ_STEPS[SEQ_STEPS.length - 1].name)

// 预置两法所有判分键（车间名相同但键前缀不同，互不干扰）
const ans = reactive<Record<string, number | null>>({ FINISHED_GOODS: null, FINISHED_UNIT: null })
SEQ_STEPS.forEach(s => { ans[`TRANSFER:${s.name}`] = null; ans[`FINISHED:${s.name}`] = null; ans[`WIP:${s.name}`] = null; ans[`UNIT:${s.name}`] = null })
PAR_STEPS.forEach(s => { ans[`STEP_FINISHED:${s.name}`] = null; ans[`STEP_WIP:${s.name}`] = null })

const result = ref<costApi.CostSubmitView | null>(null)
const standard = ref<costApi.StepResultView | null>(null)
const parStandard = ref<costApi.ParallelResultView | null>(null)
const lineByKey = computed(() => {
  const m: Record<string, costApi.CostLineView> = {}
  result.value?.lines.forEach(l => (m[l.key] = l))
  return m
})
function tagType(key: string): 'success' | 'danger' | 'warning' | undefined {
  const l = lineByKey.value[key]
  if (!l) return undefined
  return l.status === 'CORRECT' ? 'success' : l.status === 'MISSING' ? 'warning' : 'danger'
}

async function ensureSetAndTask() {
  busy.value = true
  try {
    if (!setId.value) {
      if (!session.userId) { ElMessage.warning('请先登录'); return }
      const r = await accountingApi.createAccountSet({ studentId: session.userId, caseId: 1, industry: 'MANUFACTURING', period: period.value })
      setId.value = r!.id!
      session.setContext({ accountSetId: setId.value, period: period.value })
    }
    const dto: costApi.StepTaskDto = isParallel.value
      ? { period: period.value, title: '平行结转分步法成本核算', mode: mode.value, steps: PAR_STEPS, method: 'PARALLEL', finishedGoodsQuantity: PAR_FG_QTY }
      : { period: period.value, title: '分步法成本核算', mode: mode.value, steps: SEQ_STEPS }
    const t = await costApi.createStepTask(setId.value!, dto)
    taskId.value = t.id
    ElMessage.success(`题目已就绪（${isParallel.value ? '平行结转' : '逐步结转'} · 任务 #${t.id}）`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

async function submit() {
  if (!taskId.value) { ElMessage.warning('请先点「示例建题」'); return }
  busy.value = true
  try {
    const payload: Record<string, number> = {}
    const active = isParallel.value
      ? ['FINISHED_GOODS', 'FINISHED_UNIT', ...PAR_STEPS.flatMap(s => [`STEP_FINISHED:${s.name}`, `STEP_WIP:${s.name}`])]
      : ['FINISHED_GOODS', 'FINISHED_UNIT', ...SEQ_STEPS.flatMap(s => [`TRANSFER:${s.name}`, `FINISHED:${s.name}`, `WIP:${s.name}`, `UNIT:${s.name}`])]
    active.forEach(k => { if (ans[k] != null) payload[k] = ans[k] as number })
    result.value = await costApi.submitStepAnswer(setId.value!, taskId.value, payload, crypto.randomUUID())
    if (mode.value === 'PRACTICE') {
      if (isParallel.value) parStandard.value = await costApi.parallelStandardAnswer(setId.value!, taskId.value)
      else standard.value = await costApi.stepStandardAnswer(setId.value!, taskId.value)
    }
    ElMessage.success(`判分完成：${money(result.value.score)} 分`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

const { remainText } = useExamCountdown(() => mode.value === 'EXAM' && !!taskId.value && !result.value, () => submit(), session.examDurationMinutes || 45)
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">🏭 分步法成本核算实训</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span v-if="mode === 'EXAM'" class="pill" style="background:#dc2626;color:#fff;border:none">⏱ {{ remainText }}</span>
      <span v-if="taskId" class="pill">{{ isParallel ? '平行结转法' : '逐步结转法' }}</span>
      <span class="sp" />
      <select v-if="!taskId" v-model="method" class="basis-sel" data-testid="step-method-select">
        <option value="SEQUENTIAL">逐步结转法</option>
        <option value="PARALLEL">平行结转法</option>
      </select>
      <el-button v-if="!taskId" size="small" type="primary" @click="ensureSetAndTask">示例建题</el-button>
    </div>

    <div class="body">
      <aside class="pane-l">
        <div v-if="!isParallel" class="note">💡 <b>逐步结转法</b>：多工序顺序生产。每步<b>成本池 = 上步转入半成品 + 本步费用</b>，按约当产量分两层（转入+材料按完工度 1、加工费按在产品加工完工度）划分完工/在产；本步完工转下一步，<b>末步完工 = 产成品</b>。</div>
        <div v-else class="note">💡 <b>平行结转法</b>：各步<b>不结转半成品</b>，只算本步费用<b>计入产成品的份额</b> = 本步费用 × 产成品产量 ÷ (产成品产量 + 本步广义在产品约当)；各步份额<b>平行汇总</b>得产成品成本。产成品产量 <b>{{ PAR_FG_QTY }}</b> 件。</div>
        <h5>各步资料</h5>
        <table v-if="!isParallel" class="vt mini">
          <thead><tr><th>步骤</th><th>材料</th><th>人工</th><th>制费</th><th>完工</th><th>在产/完工度</th></tr></thead>
          <tbody>
            <tr v-for="s in steps" :key="s.name">
              <td class="c">{{ s.name }}</td>
              <td class="num">{{ money(s.directMaterial) }}</td><td class="num">{{ money(s.directLabor) }}</td>
              <td class="num">{{ money(s.manufacturingOverhead) }}</td>
              <td class="num">{{ s.completedQuantity }}</td>
              <td class="num">{{ s.wipQuantity }} / {{ s.wipCompletionRate }}</td>
            </tr>
          </tbody>
        </table>
        <table v-else class="vt mini">
          <thead><tr><th>步骤</th><th>材料</th><th>人工</th><th>制费</th><th>广义在产约当<br>材料/加工</th></tr></thead>
          <tbody>
            <tr v-for="s in steps" :key="s.name">
              <td class="c">{{ s.name }}</td>
              <td class="num">{{ money(s.directMaterial) }}</td><td class="num">{{ money(s.directLabor) }}</td>
              <td class="num">{{ money(s.manufacturingOverhead) }}</td>
              <td class="num">{{ s.broadWipMaterialEquiv }} / {{ s.broadWipProcessingEquiv }}</td>
            </tr>
          </tbody>
        </table>
      </aside>

      <main class="pane-r">
        <!-- 逐步结转法作答 -->
        <template v-if="!isParallel">
          <div class="op-h">逐步结转计算（上步完工成本转入下一步，末步完工=产成品）</div>
          <table class="vt">
            <thead><tr><th>步骤</th><th>上步转入</th><th>本步完工(转出)</th><th>月末在产品</th><th>单位结转成本</th><th v-if="result">判分</th></tr></thead>
            <tbody>
              <tr v-for="s in steps" :key="s.name">
                <td class="c">{{ s.name }}</td>
                <td><input v-model.number="ans[`TRANSFER:${s.name}`]" type="number" class="cell num" :data-testid="`s-tin-${s.name}`" /></td>
                <td><input v-model.number="ans[`FINISHED:${s.name}`]" type="number" class="cell num" :data-testid="`s-fin-${s.name}`" /></td>
                <td><input v-model.number="ans[`WIP:${s.name}`]" type="number" class="cell num" :data-testid="`s-wip-${s.name}`" /></td>
                <td><input v-model.number="ans[`UNIT:${s.name}`]" type="number" class="cell num" :data-testid="`s-unit-${s.name}`" /></td>
                <td v-if="result" class="c">
                  <el-tag size="small" :type="tagType(`FINISHED:${s.name}`)">完工{{ lineByKey[`FINISHED:${s.name}`]?.status }}</el-tag>
                </td>
              </tr>
            </tbody>
          </table>
        </template>

        <!-- 平行结转法作答 -->
        <template v-else>
          <div class="op-h">平行结转计算（各步本步费用计入产成品份额 + 留存广义在产品；平行汇总产成品成本）</div>
          <table class="vt">
            <thead><tr><th>步骤</th><th>计入产成品份额</th><th>留存广义在产品</th><th v-if="result">判分</th></tr></thead>
            <tbody>
              <tr v-for="s in steps" :key="s.name">
                <td class="c">{{ s.name }}</td>
                <td><input v-model.number="ans[`STEP_FINISHED:${s.name}`]" type="number" class="cell num" :data-testid="`p-fin-${s.name}`" /></td>
                <td><input v-model.number="ans[`STEP_WIP:${s.name}`]" type="number" class="cell num" :data-testid="`p-wip-${s.name}`" /></td>
                <td v-if="result" class="c">
                  <el-tag size="small" :type="tagType(`STEP_FINISHED:${s.name}`)">份额{{ lineByKey[`STEP_FINISHED:${s.name}`]?.status }}</el-tag>
                </td>
              </tr>
            </tbody>
          </table>
        </template>

        <div class="frm" style="margin-top:10px">
          <label>产成品总成本{{ isParallel ? '（各步份额汇总）' : `（${lastStep} 完工）` }}<input v-model.number="ans.FINISHED_GOODS" type="number" class="ipt num" data-testid="s-fg" />
            <el-tag v-if="lineByKey.FINISHED_GOODS" size="small" :type="tagType('FINISHED_GOODS')">{{ lineByKey.FINISHED_GOODS.status }}</el-tag>
          </label>
          <label>产成品单位成本<input v-model.number="ans.FINISHED_UNIT" type="number" class="ipt num" data-testid="s-fu" />
            <el-tag v-if="lineByKey.FINISHED_UNIT" size="small" :type="tagType('FINISHED_UNIT')">{{ lineByKey.FINISHED_UNIT.status }}</el-tag>
          </label>
        </div>
        <div class="op-foot">
          <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="submit">提交判分</el-button>
          <span v-if="result" class="score">得分 <b data-testid="s-score">{{ money(result.score) }}</b> / 100（{{ result.earnedWeight }}/{{ result.totalWeight }} 项）</span>
        </div>

        <!-- 逐步结转法 精讲 -->
        <div v-if="result && mode === 'PRACTICE' && !isParallel && standard" class="explain">
          <div class="exh">📘 标准答案精讲 · 产成品总成本 {{ money(standard.finishedGoodsCost) }} · 单位成本 {{ money(standard.finishedUnitCost) }}</div>
          <table class="vt">
            <thead><tr><th>步骤</th><th>上步转入</th><th>本步费用</th><th>成本池</th><th>本步完工</th><th>月末在产</th><th>单位结转</th></tr></thead>
            <tbody>
              <tr v-for="s in standard.steps" :key="s.name">
                <td class="c">{{ s.name }}</td><td class="num">{{ money(s.transferIn) }}</td>
                <td class="num">{{ money(s.stepCost) }}</td><td class="num">{{ money(s.totalPool) }}</td>
                <td class="num">{{ money(s.finishedCost) }}</td><td class="num">{{ money(s.wipCost) }}</td>
                <td class="num">{{ money(s.unitTransfer) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <!-- 平行结转法 精讲 -->
        <div v-else-if="result && mode === 'PRACTICE' && isParallel && parStandard" class="explain">
          <div class="exh">📘 标准答案精讲 · 产成品总成本 {{ money(parStandard.finishedGoodsCost) }} · 单位成本 {{ money(parStandard.finishedUnitCost) }}</div>
          <table class="vt">
            <thead><tr><th>步骤</th><th>材料层计入产成品</th><th>加工层计入产成品</th><th>本步份额合计</th><th>留存广义在产品</th></tr></thead>
            <tbody>
              <tr v-for="s in parStandard.steps" :key="s.name">
                <td class="c">{{ s.name }}</td><td class="num">{{ money(s.toFinishedMaterial) }}</td>
                <td class="num">{{ money(s.toFinishedProcessing) }}</td><td class="num">{{ money(s.toFinishedShare) }}</td>
                <td class="num">{{ money(s.broadWipCost) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <div v-else-if="result && mode === 'EXAM'" class="explain exam-note">考核模式：标准答案不展示。</div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.ws { display: flex; flex-direction: column; }
.taskbar { display: flex; align-items: center; gap: 10px; background: linear-gradient(90deg, #155e75, #0891b2); color: #fff; padding: 9px 16px; border-radius: 10px 10px 0 0; font-size: 13px; }
.taskbar .ttl { font-weight: 700; font-size: 14px; }
.taskbar .sp { flex: 1; }
.pill { background: rgba(255, 255, 255, .2); border: 1px solid rgba(255, 255, 255, .35); border-radius: 14px; padding: 2px 10px; font-size: 11.5px; }
.pill.practice { background: #ffd66b; color: #5a3d00; border: none; }
.pill.exam { background: #dc2626; color: #fff; border: none; }
.basis-sel { border: none; border-radius: 14px; padding: 3px 8px; font-size: 11.5px; background: #ffd66b; color: #5a3d00; cursor: pointer; }
.body { display: flex; min-height: 420px; background: #fff; border: 1px solid #cfe9ef; border-top: none; border-radius: 0 0 10px 10px; }
.pane-l { width: 280px; border-right: 1px solid #e0eff3; background: #f7fcfd; padding: 12px; font-size: 12.5px; }
.note { background: #e6f7fb; border: 1px solid #b8e6f0; border-radius: 8px; padding: 8px 10px; font-size: 12px; margin-bottom: 10px; color: #0c4a5e; }
.pane-l h5 { margin: 10px 0 6px; font-size: 12px; color: #5a6678; }
.vt.mini th, .vt.mini td { padding: 3px 4px; font-size: 11px; }
.pane-r { flex: 1; padding: 14px; min-width: 0; }
.op-h { font-weight: 600; color: #0c5a6e; margin-bottom: 10px; }
.frm { display: flex; flex-wrap: wrap; align-items: center; gap: 10px 14px; }
.frm label { display: flex; align-items: center; gap: 6px; font-size: 11.5px; color: #6b7a8d; }
.ipt { border: 1px solid #c5e3eb; border-radius: 5px; padding: 5px 7px; font-size: 12.5px; min-width: 120px; text-align: right; }
table.vt { width: 100%; border-collapse: collapse; font-size: 12.5px; }
table.vt th { background: #e0f3f8; color: #0c5a6e; border: 1px solid #bce3ed; padding: 6px 9px; text-align: center; }
table.vt td { border: 1px solid #e0eff3; padding: 4px 8px; }
.vt td.num { text-align: right; font-variant-numeric: tabular-nums; }
.vt td.c { text-align: center; }
.cell { width: 100px; border: 1px solid #c5e3eb; border-radius: 4px; padding: 4px 6px; font-size: 12.5px; outline: none; text-align: right; }
.cell:focus { border-color: #06b6d4; }
.op-foot { display: flex; align-items: center; gap: 14px; margin-top: 12px; font-size: 12.5px; }
.score b { color: #0c5a6e; font-size: 14px; }
.explain { margin-top: 14px; background: #ecfbff; border: 1px solid #c0e8f2; border-radius: 8px; padding: 10px 12px; }
.explain .exh { font-weight: 700; color: #0c5a6e; margin-bottom: 6px; }
.explain.exam-note { color: #8a5a00; background: #fff7e6; border-color: #ffe0a3; }
</style>
