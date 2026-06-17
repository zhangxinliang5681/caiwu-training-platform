<script setup lang="ts">
// ★分步法成本核算实训（S6f，逐步结转法）：多工序顺序生产，上一步完工半成品逐步结转到下一步。
// 每步成本池 = 上步转入 + 本步费用；约当分两层（转入+材料按完工度1，加工费按在产品加工完工度）划分完工/在产。
// 末步完工 = 产成品。判分复用成本判分引擎（确定性、隔离连环错）。
import { ref, reactive, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { accountingApi, costApi } from '@/modules/accounting'

const session = useSessionStore()
const setId = ref<number | null>(session.accountSetId)
const period = ref(session.period || '2026-06')
const mode = ref<'PRACTICE' | 'EXAM'>(session.trainingMode)
const taskId = ref<number | null>(null)
const busy = ref(false)
const money = (n?: number | null) => (n ?? 0).toFixed(2)

// 两步顺序结转：车间一全部完工转出 32000；车间二转入 32000 + 本步加工 8000，末月留在产 20 件(加工 50%)
const STEPS: costApi.StepDto[] = [
  { name: '车间一', directMaterial: 20000, directLabor: 8000, manufacturingOverhead: 4000, completedQuantity: 100, wipQuantity: 0, wipCompletionRate: 1 },
  { name: '车间二', directMaterial: 0, directLabor: 6000, manufacturingOverhead: 2000, completedQuantity: 80, wipQuantity: 20, wipCompletionRate: 0.5 },
]
const lastStep = computed(() => STEPS[STEPS.length - 1].name)

const ans = reactive<Record<string, number | null>>({ FINISHED_GOODS: null, FINISHED_UNIT: null })
STEPS.forEach(s => { ans[`TRANSFER:${s.name}`] = null; ans[`FINISHED:${s.name}`] = null; ans[`WIP:${s.name}`] = null; ans[`UNIT:${s.name}`] = null })

const result = ref<costApi.CostSubmitView | null>(null)
const standard = ref<costApi.StepResultView | null>(null)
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
    const t = await costApi.createStepTask(setId.value!, {
      period: period.value, title: '分步法成本核算', mode: mode.value, steps: STEPS,
    })
    taskId.value = t.id
    ElMessage.success(`题目已就绪（分步法 · 任务 #${t.id}）`)
  } catch (e) { ElMessage.error(String(e)) } finally { busy.value = false }
}

async function submit() {
  if (!taskId.value) { ElMessage.warning('请先点「示例建题」'); return }
  busy.value = true
  try {
    const payload: Record<string, number> = {}
    Object.entries(ans).forEach(([k, v]) => { if (v != null) payload[k] = v })
    result.value = await costApi.submitStepAnswer(setId.value!, taskId.value, payload, crypto.randomUUID())
    if (mode.value === 'PRACTICE') standard.value = await costApi.stepStandardAnswer(setId.value!, taskId.value)
    ElMessage.success(`判分完成：${money(result.value.score)} 分`)
  } catch (e) { ElMessage.error(String(e)) } finally { busy.value = false }
}
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">🏭 分步法成本核算实训</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span class="sp" />
      <el-button v-if="!taskId" size="small" type="primary" @click="ensureSetAndTask">示例建题</el-button>
    </div>

    <div class="body">
      <aside class="pane-l">
        <div class="note">💡 分步法（逐步结转）：多工序顺序生产。每步<b>成本池 = 上步转入半成品 + 本步费用</b>，按约当产量分两层（转入+材料按完工度 1、加工费按在产品加工完工度）划分完工/在产；本步完工转下一步，<b>末步完工 = 产成品</b>。</div>
        <h5>各步资料</h5>
        <table class="vt mini">
          <thead><tr><th>步骤</th><th>材料</th><th>人工</th><th>制费</th><th>完工</th><th>在产/完工度</th></tr></thead>
          <tbody>
            <tr v-for="s in STEPS" :key="s.name">
              <td class="c">{{ s.name }}</td>
              <td class="num">{{ money(s.directMaterial) }}</td><td class="num">{{ money(s.directLabor) }}</td>
              <td class="num">{{ money(s.manufacturingOverhead) }}</td>
              <td class="num">{{ s.completedQuantity }}</td>
              <td class="num">{{ s.wipQuantity }} / {{ s.wipCompletionRate }}</td>
            </tr>
          </tbody>
        </table>
      </aside>

      <main class="pane-r">
        <div class="op-h">逐步结转计算（按结转顺序：上步完工成本转入下一步，末步完工=产成品）</div>
        <table class="vt">
          <thead><tr><th>步骤</th><th>上步转入</th><th>本步完工(转出)</th><th>月末在产品</th><th>单位结转成本</th><th v-if="result">判分</th></tr></thead>
          <tbody>
            <tr v-for="s in STEPS" :key="s.name">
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
        <div class="frm" style="margin-top:10px">
          <label>产成品总成本（{{ lastStep }} 完工）<input v-model.number="ans.FINISHED_GOODS" type="number" class="ipt num" data-testid="s-fg" />
            <el-tag v-if="lineByKey.FINISHED_GOODS" size="small" :type="tagType('FINISHED_GOODS')">{{ lineByKey.FINISHED_GOODS.status }}</el-tag>
          </label>
          <label>产成品单位成本<input v-model.number="ans.FINISHED_UNIT" type="number" class="ipt num" data-testid="s-fu" />
            <el-tag v-if="lineByKey.FINISHED_UNIT" size="small" :type="tagType('FINISHED_UNIT')">{{ lineByKey.FINISHED_UNIT.status }}</el-tag>
          </label>
        </div>
        <div class="op-foot">
          <el-button type="primary" size="small" :disabled="!taskId" @click="submit">提交判分</el-button>
          <span v-if="result" class="score">得分 <b data-testid="s-score">{{ money(result.score) }}</b> / 100（{{ result.earnedWeight }}/{{ result.totalWeight }} 项）</span>
        </div>

        <div v-if="result && mode === 'PRACTICE' && standard" class="explain">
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
