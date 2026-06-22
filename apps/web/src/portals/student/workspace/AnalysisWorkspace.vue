<script setup lang="ts">
// ★财务分析实训工作区（S8a）：阅报表资料 → 逐比率填列（偿债/盈利/营运三大类）→ 提交确定性逐环节判分。
// 判分：确定性逐比率加权 + 隔离连环错（后端引擎 FinancialRatio/FinancialAnalysisGrading），AI 不计分。无过账/缴款。
import { ref, computed, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { accountingApi } from '@/modules/accounting'
import { analysisApi } from '@/modules/analysis'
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

// 题目（手工录入轨：给定报表数据，学生算比率）。锚定算例与后端 IT 一致（含发展能力对比项）。
const SAMPLE: analysisApi.FinancialAnalysisTaskDto = {
  period: period.value, title: '财务报表比率分析', mode: mode.value,
  currentAssets: 600000, inventory: 200000, accountsReceivable: 150000, totalAssets: 1000000,
  currentLiabilities: 300000, totalLiabilities: 400000, ownerEquity: 600000,
  revenue: 800000, operatingCost: 500000, netProfit: 120000,
  // 发展能力对比项（上期/期初）
  priorRevenue: 640000, priorNetProfit: 100000, priorTotalAssets: 800000, priorOwnerEquity: 500000,
}
// 报表资料展示行
const balanceSheetItems = [
  ['流动资产', 'currentAssets'], ['其中：存货', 'inventory'], ['　　　应收账款', 'accountsReceivable'],
  ['资产总额', 'totalAssets'], ['流动负债', 'currentLiabilities'], ['负债总额', 'totalLiabilities'],
  ['所有者权益', 'ownerEquity'],
] as const
const incomeItems = [
  ['营业收入', 'revenue'], ['营业成本', 'operatingCost'], ['净利润', 'netProfit'],
] as const
// 发展能力对比项（上期/期初）
const priorItems = [
  ['上期营业收入', 'priorRevenue'], ['上期净利润', 'priorNetProfit'],
  ['期初资产总额', 'priorTotalAssets'], ['期初所有者权益', 'priorOwnerEquity'],
] as const

// 报表数据（可被账上取数覆盖）；默认取样题。
const figures = reactive<analysisApi.FinancialAnalysisTaskDto>({ ...SAMPLE })
const fromBooks = ref(false) // 当前题是否由账上取数带出

const META = analysisApi.RATIO_META
const keys = META.map(m => m.key)
const families = ['SOLVENCY', 'PROFITABILITY', 'OPERATING', 'GROWTH'] as const
const metaByFamily = (f: string) => META.filter(m => m.family === f)
const familyLabel = analysisApi.FAMILY_LABEL
const unitSuffix = analysisApi.UNIT_SUFFIX

const steps = [
  { key: 'report', label: '阅报表资料' },
  { key: 'analyze', label: '比率填列·判分' },
]
const cur = ref(0)
const progress = computed(() => Math.round((cur.value / (steps.length - 1)) * 100))
const matOpen = ref(true)

const ans = reactive<Record<string, number | null>>(Object.fromEntries(keys.map(k => [k, null])))
const result = ref<analysisApi.AnalysisSubmitView | null>(null)
const standard = ref<analysisApi.AnalysisResultView | null>(null)
const stdByKey = computed(() => {
  const m: Record<string, analysisApi.RatioView> = {}
  standard.value?.ratios.forEach(r => { m[r.key] = r })
  return m
})
const lineByKey = computed(() => {
  const m: Record<string, analysisApi.AnalysisLineView> = {}
  result.value?.lines.forEach(l => { m[l.key] = l })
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
      session.setContext({ accountSetId: r!.id!, period: period.value })
    }
    Object.assign(figures, SAMPLE)
    fromBooks.value = false
    const t = await analysisApi.createAnalysisTask(setId.value!, { ...figures, period: period.value, mode: mode.value })
    taskId.value = t.id
    ElMessage.success(`题目已就绪（任务 #${t.id}）`)
    cur.value = 1
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// S8a-2 账上取数建题：从本账套（已记账账簿）自动归集报表项，带出后建题。发展能力对比项需多期，保留样题默认值。
async function prefillAndTask() {
  if (!session.accountSetId) { ElMessage.warning('账上取数需先在实训中建账记账（无当前账套）'); return }
  busy.value = true
  try {
    setId.value = session.accountSetId
    const p = await analysisApi.analysisPrefill(setId.value!, period.value)
    Object.assign(figures, p) // 覆盖 10 个报表项；发展能力对比项保留样题（多期数据不在账上取数范围）
    fromBooks.value = true
    const t = await analysisApi.createAnalysisTask(setId.value!, { ...figures, period: period.value, mode: mode.value })
    taskId.value = t.id
    ElMessage.success(`已从账上取数建题（任务 #${t.id}）`)
    cur.value = 1
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

async function submit() {
  if (!taskId.value) { ElMessage.warning('请先点「示例建题」'); return }
  busy.value = true
  try {
    const payload: Record<string, number> = {}
    keys.forEach(k => { if (ans[k] != null) payload[k] = ans[k] as number })
    result.value = await analysisApi.submitAnalysisAnswer(setId.value!, taskId.value, payload, crypto.randomUUID())
    if (mode.value === 'PRACTICE') standard.value = await analysisApi.analysisStandardAnswer(setId.value!, taskId.value)
    ElMessage.success(`判分完成：${money(result.value.score)} 分`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

const { remainText } = useExamCountdown(() => mode.value === 'EXAM' && !!taskId.value && !result.value, () => submit(), session.examDurationMinutes || 45)

onMounted(() => { if (session.accountSetId) setId.value = session.accountSetId })
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">📊 财务分析实训工作区 · 报表比率分析</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill">任务 #{{ taskId ?? '—' }}</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span v-if="mode === 'EXAM'" class="pill" style="background:#dc2626;color:#fff;border:none">⏱ {{ remainText }}</span>
      <span v-if="taskId" class="pill">{{ fromBooks ? '账上取数' : '手工录入' }}</span>
      <span class="sp" />
      <span class="pill">进度 {{ progress }}%</span>
      <el-button v-if="!taskId" size="small" type="primary" @click="ensureSetAndTask">示例建题</el-button>
      <el-button v-if="!taskId" size="small" @click="prefillAndTask">账上取数建题</el-button>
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
        <div class="mat-h">📂 报表资料 <span class="fold" @click="matOpen = false">«</span></div>
        <div class="note">💡 据下列报表数据，按口径公式计算各财务比率（结果保留 2 位）。比率分<b>偿债 / 盈利 / 营运</b>三类，逐项独立判分。</div>
        <h5>资产负债表（摘）</h5>
        <table class="vt mini">
          <tbody>
            <tr v-for="[label, k] in balanceSheetItems" :key="k"><td>{{ label }}</td><td class="num">{{ money((figures as any)[k]) }}</td></tr>
          </tbody>
        </table>
        <h5>利润表（摘）</h5>
        <table class="vt mini">
          <tbody>
            <tr v-for="[label, k] in incomeItems" :key="k"><td>{{ label }}</td><td class="num">{{ money((figures as any)[k]) }}</td></tr>
          </tbody>
        </table>
        <h5>发展能力对比项（上期/期初）</h5>
        <table class="vt mini">
          <tbody>
            <tr v-for="[label, k] in priorItems" :key="k"><td>{{ label }}</td><td class="num">{{ money((figures as any)[k]) }}</td></tr>
          </tbody>
        </table>
      </aside>
      <div v-else class="pane-l-collapsed" @click="matOpen = true">»</div>

      <main class="pane-r">
        <section v-show="steps[cur].key === 'report'">
          <div class="op-h">阅读左侧报表资料，确认数据后进入「比率填列·判分」。</div>
          <p class="legend">本题为<b>手工录入轨</b>——报表数据由教师给定；后续 S8a-2 支持从本账套账上自动取数预填。</p>
          <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="cur = 1">开始填列比率 ›</el-button>
        </section>

        <section v-show="steps[cur].key === 'analyze'">
          <div class="op-h">财务比率计算表（按口径公式逐项填列，逐比率判分）</div>
          <template v-for="f in families" :key="f">
            <div class="fam">{{ familyLabel[f] }}</div>
            <table class="vt" style="max-width:680px">
              <thead><tr><th style="width:170px">比率</th><th>计算口径</th><th style="width:150px">数值</th><th v-if="result" style="width:80px">判分</th></tr></thead>
              <tbody>
                <tr v-for="m in metaByFamily(f)" :key="m.key">
                  <td>{{ m.label }}</td>
                  <td class="formula">{{ m.formula }}</td>
                  <td>
                    <div class="incell">
                      <input v-model.number="ans[m.key]" type="number" step="0.01" class="cell num" placeholder="0.00" :data-testid="`in-${m.key}`" />
                      <span class="unit">{{ unitSuffix[m.unit] }}</span>
                    </div>
                  </td>
                  <td v-if="result" class="c"><el-tag size="small" :type="tagType(m.key)">{{ lineByKey[m.key]?.status }}</el-tag></td>
                </tr>
              </tbody>
            </table>
          </template>

          <div class="op-foot">
            <el-button type="primary" size="small" :disabled="!taskId" :title="!taskId ? '请先点上方「示例建题」' : ''" @click="submit">提交判分</el-button>
            <span v-if="result" class="score">得分 <b>{{ money(result.score) }}</b> / 100（{{ result.earnedWeight }}/{{ result.totalWeight }} 项）</span>
          </div>

          <div v-if="result && mode === 'PRACTICE' && standard" class="explain">
            <div class="exh">📘 标准答案精讲（练习模式）</div>
            <table class="vt" style="max-width:560px">
              <thead><tr><th>比率</th><th>口径</th><th>标准值</th></tr></thead>
              <tbody>
                <tr v-for="m in META" :key="m.key">
                  <td>{{ m.label }}</td>
                  <td class="formula">{{ m.formula }}</td>
                  <td class="num">{{ stdByKey[m.key] != null ? money(stdByKey[m.key].value) + unitSuffix[m.unit] : '—' }}</td>
                </tr>
              </tbody>
            </table>
          </div>
          <div v-else-if="result && mode === 'EXAM'" class="explain exam-note">考核模式：标准答案不展示，成绩以本次判分为准。</div>
        </section>
      </main>
    </div>
  </div>
</template>

<style scoped>
.ws { display: flex; flex-direction: column; }
.taskbar { display: flex; align-items: center; gap: 10px; background: linear-gradient(90deg, #155e4b, #1f9d6b); color: #fff; padding: 9px 16px; border-radius: 10px 10px 0 0; font-size: 13px; }
.taskbar .ttl { font-weight: 700; font-size: 14px; }
.taskbar .sp { flex: 1; }
.pill { background: rgba(255, 255, 255, .2); border: 1px solid rgba(255, 255, 255, .35); border-radius: 14px; padding: 2px 10px; font-size: 11.5px; }
.pill.practice { background: #ffd66b; color: #5a3d00; border: none; }
.pill.exam { background: #dc2626; color: #fff; border: none; }
.steps { display: flex; align-items: center; flex-wrap: wrap; background: #eaf6f0; padding: 9px 16px; border-bottom: 1px solid #cfe7db; }
.step { display: flex; align-items: center; gap: 6px; color: #8aa499; font-size: 12.5px; cursor: pointer; }
.step .dot { width: 18px; height: 18px; border-radius: 50%; background: #c0ddcf; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; }
.step.done { color: #0e9f6e; } .step.done .dot { background: #0e9f6e; }
.step.cur { color: #155e4b; font-weight: 700; } .step.cur .dot { background: #155e4b; }
.arr { margin: 0 10px; color: #b3d4c5; }
.body { display: flex; min-height: 440px; background: #fff; border: 1px solid #cfe7db; border-top: none; border-radius: 0 0 10px 10px; }
.pane-l { width: 248px; border-right: 1px solid #e3ece7; background: #f7fbf9; padding: 12px; font-size: 12.5px; }
.pane-l-collapsed { width: 22px; border-right: 1px solid #e3ece7; background: #eaf6f0; color: #7a9a8c; text-align: center; padding-top: 12px; cursor: pointer; }
.mat-h { font-weight: 600; color: #4a665b; margin-bottom: 8px; display: flex; justify-content: space-between; }
.fold { cursor: pointer; color: #90b0a2; }
.note { background: #e7f6ef; border: 1px solid #bfe6d3; border-radius: 8px; padding: 8px 10px; font-size: 12px; margin-bottom: 10px; color: #14503b; }
.note b { color: #0b4631; }
.pane-l h5 { margin: 10px 0 6px; font-size: 12px; color: #4a665b; }
.vt.mini th, .vt.mini td { padding: 3px 5px; font-size: 11.5px; }
.pane-r { flex: 1; padding: 14px; min-width: 0; }
.op-h { font-weight: 600; color: #0b4631; margin-bottom: 10px; display: flex; align-items: center; }
.fam { font-weight: 700; color: #155e4b; margin: 14px 0 6px; font-size: 13px; border-left: 3px solid #1f9d6b; padding-left: 8px; }
table.vt { width: 100%; border-collapse: collapse; font-size: 12.5px; margin-bottom: 4px; }
table.vt th { background: #e0f1e9; color: #0b4631; border: 1px solid #bfe0cf; padding: 6px 9px; text-align: center; }
table.vt td { border: 1px solid #dde9e3; padding: 4px 8px; }
.vt td.num { text-align: right; font-variant-numeric: tabular-nums; }
.vt td.c { text-align: center; }
.vt td.formula { color: #7a8a82; font-size: 11.5px; }
.incell { display: flex; align-items: center; gap: 4px; }
.cell { width: 100%; border: 1px solid #cfe0d7; border-radius: 4px; padding: 4px 6px; font-size: 12.5px; outline: none; }
.cell:focus { border-color: #1f9d6b; }
.cell.num { text-align: right; }
.unit { color: #8aa499; font-size: 11.5px; min-width: 14px; }
.op-foot { display: flex; align-items: center; gap: 14px; margin-top: 12px; font-size: 12.5px; flex-wrap: wrap; }
.score b { color: #155e4b; font-size: 14px; }
.legend { color: #8090a0; font-size: 11.5px; }
.explain { margin-top: 14px; background: #eef9f3; border: 1px solid #c6e8d6; border-radius: 8px; padding: 10px 12px; }
.explain .exh { font-weight: 700; color: #155e4b; margin-bottom: 6px; }
.explain.exam-note { color: #8a5a00; background: #fff7e6; border-color: #ffe0a3; }
</style>
