<script setup lang="ts">
// ★分批法成本核算实训（S6e）：成本对象=生产批次/订单；跨期累计（期初在产品=上期转入）。
// 完工批次成本含期初累计并结转；未完工批次本期+期初全部留存转下期。判分复用成本判分引擎。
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
const taskId = ref<number | null>(null)
useExitConfirm(() => !!taskId.value)
const busy = ref(false)
const money = (n?: number | null) => (n ?? 0).toFixed(2)

// 批次（成本对象）：批#001 完工(含期初5000)、批#002 未完工(本期+期初3000 留存)
const BATCHES: costApi.CostProductDto[] = [
  { name: '批#001', completedQuantity: 100, wipQuantity: 0, materialCompletionRate: 1, processingCompletionRate: 0, directMaterial: 30000, directLabor: 10000, laborHours: 6000, machineHours: 0, fixedWipCost: 0, priorWipCost: 5000 },
  { name: '批#002', completedQuantity: 0, wipQuantity: 50, materialCompletionRate: 1, processingCompletionRate: 0.5, directMaterial: 8000, directLabor: 2000, laborHours: 4000, machineHours: 0, fixedWipCost: 0, priorWipCost: 3000 },
]
const totalOverhead = 10000
const finishedBatch = (b: costApi.CostProductDto) => b.wipQuantity === 0

const ans = reactive<Record<string, number | null>>({ OVERHEAD_RATE: null, CARRY: null })
BATCHES.forEach(b => { ans[`OVERHEAD:${b.name}`] = null; ans[`FINISHED:${b.name}`] = null; ans[`WIP:${b.name}`] = null; ans[`UNIT:${b.name}`] = null })

const result = ref<costApi.CostSubmitView | null>(null)
const standard = ref<costApi.CostResultView | null>(null)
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
    const t = await costApi.createCostTask(setId.value!, {
      period: period.value, title: '分批法成本核算', method: 'BATCH', mode: mode.value,
      allocationBasis: 'LABOR_HOURS', wipMethod: 'EQUIVALENT_UNITS', totalOverhead, products: BATCHES,
    })
    taskId.value = t.id
    ElMessage.success(`题目已就绪（分批法 · 任务 #${t.id}）`)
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
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

const { remainText } = useExamCountdown(() => mode.value === 'EXAM' && !!taskId.value && !result.value, () => submit(), session.examDurationMinutes || 45)
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">📦 分批法成本核算实训</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span v-if="mode === 'EXAM'" class="pill" style="background:#dc2626;color:#fff;border:none">⏱ {{ remainText }}</span>
      <span class="sp" />
      <el-button v-if="!taskId" size="small" type="primary" @click="ensureSetAndTask">示例建题</el-button>
    </div>

    <div class="body">
      <aside class="pane-l">
        <div class="note">💡 分批法：成本对象是<b>生产批次/订单</b>。制造费用按工时分配到各批次；<b>完工批次</b>成本含期初累计并结转，<b>未完工批次</b>本期+期初全部留存转下期。</div>
        <h5>批次资料（待分配制造费用 {{ money(totalOverhead) }}）</h5>
        <table class="vt mini">
          <thead><tr><th>批次</th><th>状态</th><th>材料</th><th>人工</th><th>工时</th><th>期初在产</th></tr></thead>
          <tbody>
            <tr v-for="b in BATCHES" :key="b.name">
              <td class="c">{{ b.name }}</td>
              <td class="c">{{ finishedBatch(b) ? '完工' : '在产' }}</td>
              <td class="num">{{ money(b.directMaterial) }}</td><td class="num">{{ money(b.directLabor) }}</td>
              <td class="num">{{ b.laborHours }}</td><td class="num">{{ money(b.priorWipCost) }}</td>
            </tr>
          </tbody>
        </table>
      </aside>

      <main class="pane-r">
        <div class="op-h">分批法成本计算（分配率 = 制造费用 ÷ Σ工时；完工批次结转、未完工留存）</div>
        <div class="frm">
          <label>制造费用分配率<input v-model.number="ans.OVERHEAD_RATE" type="number" class="ipt num" data-testid="b-rate" />
            <el-tag v-if="lineByKey.OVERHEAD_RATE" size="small" :type="tagType('OVERHEAD_RATE')">{{ lineByKey.OVERHEAD_RATE.status }}</el-tag>
          </label>
        </div>
        <table class="vt">
          <thead><tr><th>批次</th><th>分得制造费用</th><th>完工成本(结转)</th><th>在产品成本(留存)</th><th>完工单位成本</th><th v-if="result">判分</th></tr></thead>
          <tbody>
            <tr v-for="b in BATCHES" :key="b.name">
              <td class="c">{{ b.name }}</td>
              <td><input v-model.number="ans[`OVERHEAD:${b.name}`]" type="number" class="cell num" :data-testid="`b-oh-${b.name}`" /></td>
              <td><input v-model.number="ans[`FINISHED:${b.name}`]" type="number" class="cell num" :data-testid="`b-fin-${b.name}`" /></td>
              <td><input v-model.number="ans[`WIP:${b.name}`]" type="number" class="cell num" :data-testid="`b-wip-${b.name}`" /></td>
              <td><input v-model.number="ans[`UNIT:${b.name}`]" type="number" class="cell num" :data-testid="`b-unit-${b.name}`" /></td>
              <td v-if="result" class="c">
                <el-tag size="small" :type="tagType(`FINISHED:${b.name}`)">完工{{ lineByKey[`FINISHED:${b.name}`]?.status }}</el-tag>
              </td>
            </tr>
          </tbody>
        </table>
        <div class="frm" style="margin-top:10px">
          <label>完工批次成本结转合计<input v-model.number="ans.CARRY" type="number" class="ipt num" data-testid="b-carry" />
            <el-tag v-if="lineByKey.CARRY" size="small" :type="tagType('CARRY')">{{ lineByKey.CARRY.status }}</el-tag>
          </label>
        </div>
        <div class="op-foot">
          <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="submit">提交判分</el-button>
          <span v-if="result" class="score">得分 <b>{{ money(result.score) }}</b> / 100（{{ result.earnedWeight }}/{{ result.totalWeight }} 项）</span>
        </div>

        <div v-if="result && mode === 'PRACTICE' && standard" class="explain">
          <div class="exh">📘 标准答案精讲 · 分配率 {{ standard.overheadRate }} · 结转合计 {{ money(standard.carryForwardAmount) }}</div>
          <table class="vt">
            <thead><tr><th>批次</th><th>分得制造费用</th><th>完工成本</th><th>在产品(留存)</th><th>单位成本</th></tr></thead>
            <tbody>
              <tr v-for="p in standard.products" :key="p.name">
                <td class="c">{{ p.name }}</td><td class="num">{{ money(p.allocatedOverhead) }}</td>
                <td class="num">{{ money(p.finishedTotal) }}</td><td class="num">{{ money(p.wipTotal) }}</td>
                <td class="num">{{ money(p.unitCost) }}</td>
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
.taskbar { display: flex; align-items: center; gap: 10px; background: linear-gradient(90deg, #0e7490, #06b6d4); color: #fff; padding: 9px 16px; border-radius: 10px 10px 0 0; font-size: 13px; }
.taskbar .ttl { font-weight: 700; font-size: 14px; }
.taskbar .sp { flex: 1; }
.pill { background: rgba(255, 255, 255, .2); border: 1px solid rgba(255, 255, 255, .35); border-radius: 14px; padding: 2px 10px; font-size: 11.5px; }
.pill.practice { background: #ffd66b; color: #5a3d00; border: none; }
.pill.exam { background: #dc2626; color: #fff; border: none; }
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
