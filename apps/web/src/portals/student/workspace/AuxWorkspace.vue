<script setup lang="ts">
// ★辅助生产费用分配实训（S6c）：直接/交互/代数/计划成本 四法。学生按选定方法把辅助车间费用分给基本受益单位。
// 判分：确定性逐项加权（ALLOC:辅助:受益、VARIANCE:辅助），AI 不计分。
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
const method = ref('DIRECT')
const money = (n?: number | null) => (n ?? 0).toFixed(2)

const DEPTS = [
  { name: '供电', directCost: 4000, totalSupply: 10000, plannedUnitPrice: 0.45 },
  { name: '供水', directCost: 1080, totalSupply: 100, plannedUnitPrice: 12 },
]
const BASICS = ['基本车间', '管理']
const CONSUMPTION: Record<string, Record<string, number>> = {
  供电: { 供水: 2000, 基本车间: 7000, 管理: 1000 },
  供水: { 供电: 20, 基本车间: 72, 管理: 8 },
}
const methodLabel = computed(() => costApi.AUX_METHOD_LABEL[method.value] ?? method.value)
const isPlanned = computed(() => method.value === 'PLANNED')

// 学生答值：ALLOC:辅助:受益 + VARIANCE:辅助
const ans = reactive<Record<string, number | null>>({})
function ansKey(aux: string, basic: string) { return `ALLOC:${aux}:${basic}` }
function varKey(aux: string) { return `VARIANCE:${aux}` }
DEPTS.forEach(d => { BASICS.forEach(b => (ans[ansKey(d.name, b)] = null)); ans[varKey(d.name)] = null })

const result = ref<costApi.CostSubmitView | null>(null)
const standard = ref<costApi.AuxResultView | null>(null)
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
    const t = await costApi.createAuxTask(setId.value!, {
      period: period.value, title: '辅助生产费用分配', method: method.value, mode: mode.value,
      depts: DEPTS, basicConsumers: BASICS, consumption: CONSUMPTION,
    })
    taskId.value = t.id
    ElMessage.success(`题目已就绪（${methodLabel.value} · 任务 #${t.id}）`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

async function submit() {
  if (!taskId.value) { ElMessage.warning('请先点「示例建题」'); return }
  busy.value = true
  try {
    const payload: Record<string, number> = {}
    Object.entries(ans).forEach(([k, v]) => { if (v != null) payload[k] = v })
    result.value = await costApi.submitAuxAnswer(setId.value!, taskId.value, payload, crypto.randomUUID())
    if (mode.value === 'PRACTICE') standard.value = await costApi.auxStandardAnswer(setId.value!, taskId.value)
    ElMessage.success(`判分完成：${money(result.value.score)} 分`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

const { remainText } = useExamCountdown(() => mode.value === 'EXAM' && !!taskId.value && !result.value, () => submit(), session.examDurationMinutes || 45)
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">⚡ 辅助生产费用分配实训</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span v-if="mode === 'EXAM'" class="pill" style="background:#dc2626;color:#fff;border:none">⏱ {{ remainText }}</span>
      <span class="sp" />
      <select v-if="!taskId" v-model="method" class="basis-sel" data-testid="aux-method">
        <option value="DIRECT">直接分配法</option>
        <option value="RECIPROCAL">交互分配法</option>
        <option value="ALGEBRAIC">代数分配法</option>
        <option value="PLANNED">计划成本分配法</option>
      </select>
      <span v-else class="pill">方法 {{ methodLabel }}</span>
      <el-button v-if="!taskId" size="small" type="primary" @click="ensureSetAndTask">示例建题</el-button>
    </div>

    <div class="body">
      <aside class="pane-l">
        <div class="note">💡 辅助车间（供电/供水）的费用按选定方法分给基本受益单位。直接法忽略辅助互供；交互/代数法考虑互供；计划成本法按计划单价分配、差异转管理费用。</div>
        <h5>辅助车间</h5>
        <table class="vt mini">
          <thead><tr><th>车间</th><th>归集费用</th><th>总供应</th><th v-if="isPlanned">计划单价</th></tr></thead>
          <tbody>
            <tr v-for="d in DEPTS" :key="d.name">
              <td class="c">{{ d.name }}</td><td class="num">{{ money(d.directCost) }}</td>
              <td class="num">{{ d.totalSupply }}</td><td v-if="isPlanned" class="num">{{ d.plannedUnitPrice }}</td>
            </tr>
          </tbody>
        </table>
        <h5>耗用矩阵（供给量）</h5>
        <table class="vt mini">
          <thead><tr><th>供↓ / 受→</th><th v-for="d in DEPTS" :key="d.name">{{ d.name }}</th><th v-for="b in BASICS" :key="b">{{ b }}</th></tr></thead>
          <tbody>
            <tr v-for="from in DEPTS" :key="from.name">
              <td class="c">{{ from.name }}</td>
              <td v-for="d in DEPTS" :key="d.name" class="num">{{ CONSUMPTION[from.name]?.[d.name] ?? '—' }}</td>
              <td v-for="b in BASICS" :key="b" class="num">{{ CONSUMPTION[from.name]?.[b] ?? '—' }}</td>
            </tr>
          </tbody>
        </table>
      </aside>

      <main class="pane-r">
        <div class="op-h">把各辅助车间费用分配给基本受益单位（{{ methodLabel }}）</div>
        <table class="vt">
          <thead>
            <tr><th>辅助车间</th><th v-for="b in BASICS" :key="b">分给 {{ b }}</th><th v-if="isPlanned">差异(转管理费用)</th></tr>
          </thead>
          <tbody>
            <tr v-for="d in DEPTS" :key="d.name">
              <td class="c">{{ d.name }}</td>
              <td v-for="b in BASICS" :key="b">
                <input v-model.number="ans[ansKey(d.name, b)]" type="number" class="cell num" placeholder="0.00" :data-testid="`a-${d.name}-${b}`" />
                <el-tag v-if="lineByKey[ansKey(d.name, b)]" size="small" :type="tagType(ansKey(d.name, b))">{{ lineByKey[ansKey(d.name, b)].status }}</el-tag>
              </td>
              <td v-if="isPlanned">
                <input v-model.number="ans[varKey(d.name)]" type="number" class="cell num" placeholder="0.00" :data-testid="`v-${d.name}`" />
                <el-tag v-if="lineByKey[varKey(d.name)]" size="small" :type="tagType(varKey(d.name))">{{ lineByKey[varKey(d.name)].status }}</el-tag>
              </td>
            </tr>
          </tbody>
        </table>
        <div class="op-foot">
          <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="submit">提交判分</el-button>
          <span v-if="result" class="score">得分 <b>{{ money(result.score) }}</b> / 100（{{ result.earnedWeight }}/{{ result.totalWeight }} 项）</span>
        </div>

        <div v-if="result && mode === 'PRACTICE' && standard" class="explain">
          <div class="exh">📘 标准答案精讲（练习模式）· 对外分配合计 {{ money(standard.totalToBasic) }}</div>
          <table class="vt">
            <thead><tr><th>辅助车间</th><th v-for="b in BASICS" :key="b">{{ b }}</th><th v-if="isPlanned">差异</th></tr></thead>
            <tbody>
              <tr v-for="a in standard.allocations" :key="a.auxName">
                <td class="c">{{ a.auxName }}</td>
                <td v-for="b in BASICS" :key="b" class="num">{{ money(a.toBasic[b]) }}</td>
                <td v-if="isPlanned" class="num">{{ money(a.variance) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <div v-else-if="result && mode === 'EXAM'" class="explain exam-note">考核模式：标准答案不展示，成绩以本次判分为准。</div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.ws { display: flex; flex-direction: column; }
.taskbar { display: flex; align-items: center; gap: 10px; background: linear-gradient(90deg, #6d28d9, #8b5cf6); color: #fff; padding: 9px 16px; border-radius: 10px 10px 0 0; font-size: 13px; }
.taskbar .ttl { font-weight: 700; font-size: 14px; }
.taskbar .sp { flex: 1; }
.pill { background: rgba(255, 255, 255, .2); border: 1px solid rgba(255, 255, 255, .35); border-radius: 14px; padding: 2px 10px; font-size: 11.5px; }
.pill.practice { background: #ffd66b; color: #5a3d00; border: none; }
.pill.exam { background: #dc2626; color: #fff; border: none; }
.basis-sel { border: none; border-radius: 14px; padding: 3px 8px; font-size: 11.5px; background: #ffd66b; color: #5a3d00; cursor: pointer; }
.body { display: flex; min-height: 420px; background: #fff; border: 1px solid #e0d7f0; border-top: none; border-radius: 0 0 10px 10px; }
.pane-l { width: 270px; border-right: 1px solid #ece6f6; background: #faf8fe; padding: 12px; font-size: 12.5px; }
.note { background: #f1ebfd; border: 1px solid #d9c9f7; border-radius: 8px; padding: 8px 10px; font-size: 12px; margin-bottom: 10px; color: #4c1d95; }
.pane-l h5 { margin: 10px 0 6px; font-size: 12px; color: #5a6678; }
.vt.mini th, .vt.mini td { padding: 3px 5px; font-size: 11px; }
.pane-r { flex: 1; padding: 14px; min-width: 0; }
.op-h { font-weight: 600; color: #5b21b6; margin-bottom: 10px; }
table.vt { width: 100%; border-collapse: collapse; font-size: 12.5px; }
table.vt th { background: #efe9fb; color: #5b21b6; border: 1px solid #d9c9f7; padding: 6px 9px; text-align: center; }
table.vt td { border: 1px solid #ece6f6; padding: 4px 8px; }
.vt td.num { text-align: right; font-variant-numeric: tabular-nums; }
.vt td.c { text-align: center; }
.cell { width: 96px; border: 1px solid #d9c9f7; border-radius: 4px; padding: 4px 6px; font-size: 12.5px; outline: none; }
.cell:focus { border-color: #8b5cf6; }
.cell.num { text-align: right; }
.op-foot { display: flex; align-items: center; gap: 14px; margin-top: 12px; font-size: 12.5px; }
.score b { color: #5b21b6; font-size: 14px; }
.explain { margin-top: 14px; background: #f6f2ff; border: 1px solid #ddd0f7; border-radius: 8px; padding: 10px 12px; }
.explain .exh { font-weight: 700; color: #5b21b6; margin-bottom: 6px; }
.explain.exam-note { color: #8a5a00; background: #fff7e6; border-color: #ffe0a3; }
</style>
