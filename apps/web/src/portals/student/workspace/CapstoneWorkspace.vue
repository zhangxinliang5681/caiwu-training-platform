<script setup lang="ts">
// ★分行业综合实训工作区（S8b-1）：选综合案例 → 阅业务事件清单（原始单据）→ 发布并进会计工作区逐笔做账
//  → 回来查综合成绩。S8b-1 综合成绩=会计环节得分（S2 期末余额判分）；纳税(S7)/财务分析(S8a)环节联动留 S8b-2。
//  红线：各域确定性引擎算子分、AI 不计分；行业无关（industry 为字段）。编排器在后端 com.finlab.capstone。
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { capstoneApi } from '@/modules/capstone'
import { trainingApi } from '@/modules/training'
import { errMsg } from '@/shared/utils/apiError'
import { useExitConfirm } from '@/shared/composables/useExitConfirm'

const router = useRouter()
const session = useSessionStore()
const busy = ref(false)
const money = (n?: number | null) => (n == null ? '—' : Number(n).toFixed(2))

// 跨页状态（学生进会计工作区做账后回来续查综合成绩）：记当前案例 + 已发布的会计任务 id。
const ACTIVE_KEY = 'finlab_capstone_active'
type Active = { caseId: number; accountingTaskId: number }
function loadActive(): Active | null {
  try { return JSON.parse(localStorage.getItem(ACTIVE_KEY) || 'null') } catch { return null }
}
function saveActive(a: Active | null) {
  if (a) localStorage.setItem(ACTIVE_KEY, JSON.stringify(a))
  else localStorage.removeItem(ACTIVE_KEY)
}

const cases = ref<capstoneApi.CapstoneCaseView[]>([])
const detail = ref<capstoneApi.CapstoneCaseDetailView | null>(null)
const active = ref<Active | null>(loadActive())
useExitConfirm(() => !!active.value)
const score = ref<capstoneApi.CompositeScoreView | null>(null)
const industryLabel = capstoneApi.INDUSTRY_LABEL

const steps = [
  { key: 'pick', label: '选案例' },
  { key: 'events', label: '阅业务事件' },
  { key: 'do', label: '会计做账' },
  { key: 'score', label: '综合成绩' },
]
const cur = ref(0)
const progress = computed(() => Math.round((cur.value / (steps.length - 1)) * 100))
const matOpen = ref(true)

async function loadCases() {
  busy.value = true
  try {
    cases.value = await capstoneApi.listCapstoneCases()
    if (cases.value.length === 0) ElMessage.info('暂无综合案例（教师/种子预置后出现）')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

async function openCase(c: capstoneApi.CapstoneCaseView) {
  busy.value = true
  try {
    detail.value = await capstoneApi.capstoneCaseDetail(c.id)
    cur.value = 1
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// 发布会计环节 → 建账套 → 进会计工作区逐笔做账。
async function publishAndStart() {
  if (!detail.value) return
  busy.value = true
  try {
    const caseId = detail.value.caseInfo.id
    const pub = await capstoneApi.publishCapstone(caseId)
    const set = await trainingApi.startTask(pub.accountingTaskId)
    session.setContext({
      accountSetId: set!.id ?? null, taskId: pub.accountingTaskId,
      period: detail.value.caseInfo.period ?? session.period,
      trainingMode: detail.value.caseInfo.mode === 'EXAM' ? 'EXAM' : 'PRACTICE',
    })
    active.value = { caseId, accountingTaskId: pub.accountingTaskId }
    saveActive(active.value)
    score.value = null
    ElMessage.success(`已发布会计环节并建账（账套 #${set!.id}），进入工作区做账`)
    router.push('/student/workspace')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// 学生做账提交后回来查综合成绩：从待做实训里按 accountingTaskId 匹配出 studentTaskId，
// 再传 accountSetId 让后端按本账套+案例期间读取税/分析环节最新分，三域合成（权重归一）。
async function refreshScore() {
  if (!active.value) { ElMessage.warning('请先发布并完成会计环节做账'); return }
  busy.value = true
  try {
    const mine = await trainingApi.listStudentTasks()
    const row = mine.find(r => r.taskId === active.value!.accountingTaskId)
    if (!row?.studentTaskId) { ElMessage.info('未找到会计环节作答记录，请先在工作区开始做账'); return }
    score.value = await capstoneApi.capstoneScore(active.value.caseId, row.studentTaskId, session.accountSetId)
    cur.value = 3
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

onMounted(loadCases)
</script>

<template>
  <div class="ws" v-loading="busy">
    <div class="taskbar">
      <span class="ttl">🎓 综合实训工作区 · 分行业整月业务包</span>
      <span class="pill">案例 #{{ detail?.caseInfo.id ?? '—' }}</span>
      <span v-if="detail" class="pill">{{ industryLabel[detail.caseInfo.industry] ?? detail.caseInfo.industry }}</span>
      <span v-if="active" class="pill">会计任务 #{{ active.accountingTaskId }}</span>
      <span class="sp" />
      <span class="pill">进度 {{ progress }}%</span>
      <el-button size="small" @click="loadCases">刷新案例</el-button>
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
        <div class="mat-h">📂 综合案例库 <span class="fold" @click="matOpen = false">«</span></div>
        <div class="note">💡 选一个行业整月业务包，按业务事件清单逐笔做账，系统<b>联动判分</b>（S8b-1 先会计环节）。</div>
        <ul class="caselist">
          <li v-for="c in cases" :key="c.id" :class="{ on: detail?.caseInfo.id === c.id }" @click="openCase(c)">
            <div class="ct">{{ c.title }}</div>
            <div class="cm">
              <span class="tag">{{ industryLabel[c.industry] ?? c.industry }}</span>
              <span class="tag">{{ c.period }}</span>
              <span class="tag">{{ c.eventCount }} 笔</span>
            </div>
          </li>
        </ul>
        <el-empty v-if="cases.length === 0" description="暂无综合案例" :image-size="60" />
      </aside>
      <div v-else class="pane-l-collapsed" @click="matOpen = true">»</div>

      <main class="pane-r">
        <section v-show="steps[cur].key === 'pick'">
          <div class="op-h">从左侧综合案例库选择一个行业整月业务包，进入业务事件清单。</div>
          <p class="legend">综合实训：在一个行业账套里走「建账→记账→报表（→S8b-2 纳税→财务分析）」全链路，系统按环节权重合成综合成绩。</p>
        </section>

        <template v-if="detail">
          <section v-show="steps[cur].key === 'events'">
            <div class="op-h">{{ detail.caseInfo.title }}</div>
            <p class="desc">{{ detail.caseInfo.businessDesc }}</p>
            <div class="weights">
              <div class="wcard on">会计环节<b>{{ detail.caseInfo.accountingWeight }}</b>%<span class="wt">本切片生效</span></div>
              <div class="wcard">纳税环节<b>{{ detail.caseInfo.taxWeight }}</b>%<span class="wt">S8b-2 联动</span></div>
              <div class="wcard">财务分析<b>{{ detail.caseInfo.analysisWeight }}</b>%<span class="wt">S8b-2 联动</span></div>
            </div>
            <div class="op-h sub">业务事件清单（原始单据，逐笔做账）</div>
            <table class="vt">
              <thead><tr><th style="width:48px">序</th><th style="width:104px">日期</th><th style="width:120px">单据类型</th><th>业务摘要</th><th style="width:120px">金额</th></tr></thead>
              <tbody>
                <tr v-for="e in detail.events" :key="e.seq">
                  <td class="c">{{ e.seq }}</td><td>{{ e.eventDate }}</td><td>{{ e.docType }}</td>
                  <td>{{ e.summary }}</td><td class="num">{{ money(e.amount) }}</td>
                </tr>
              </tbody>
            </table>
            <div class="op-foot">
              <el-button type="primary" size="small" @click="publishAndStart">发布并开始会计做账 ›</el-button>
              <span class="legend">点击后建账套并进入会计工作区，做完提交回此页查综合成绩。</span>
            </div>
          </section>

          <section v-show="steps[cur].key === 'do'">
            <div class="op-h">三环节做账（同一账套，逐环节判分后回此页合成综合成绩）</div>
            <ol class="stagelist">
              <li>
                <b>会计核算</b>（建账→录凭证→记账→报表→提交判分）
                <el-button type="primary" size="small" @click="router.push('/student/workspace')">去会计工作区</el-button>
              </li>
              <li>
                <b>纳税申报</b>（增值税：销项/进项→应纳税额→申报判分；对本账套本期）
                <el-button size="small" type="warning" plain @click="router.push('/student/tax')">去纳税申报</el-button>
              </li>
              <li>
                <b>财务分析</b>（可「账上取数」自动带出报表项→填比率→判分）
                <el-button size="small" type="success" plain @click="router.push('/student/analysis')">去财务分析</el-button>
              </li>
            </ol>
            <div class="op-foot">
              <el-button size="small" type="primary" @click="refreshScore">三环节已做完，查综合成绩 ›</el-button>
              <span class="legend">综合成绩按已完成环节权重归一——只做了会计也能先看会计分。</span>
            </div>
          </section>

          <section v-show="steps[cur].key === 'score'">
            <div class="op-h">综合成绩</div>
            <el-button size="small" type="primary" plain @click="refreshScore" style="margin-bottom:10px">刷新综合成绩</el-button>
            <div v-if="score" class="scoreboard">
              <div class="big">综合得分 <b>{{ money(score.compositeScore) }}</b> / 100</div>
              <table class="vt" style="max-width:480px">
                <thead><tr><th>环节</th><th style="width:90px">权重</th><th style="width:110px">得分</th></tr></thead>
                <tbody>
                  <tr :class="{ muted: score.accountingScore == null }"><td>会计核算</td><td class="c">{{ score.accountingWeight }}%</td><td class="num">{{ score.accountingScore ?? '未做' }}</td></tr>
                  <tr :class="{ muted: score.taxScore == null }"><td>纳税申报</td><td class="c">{{ score.taxWeight }}%</td><td class="num">{{ score.taxScore == null ? '未做' : money(score.taxScore) }}</td></tr>
                  <tr :class="{ muted: score.analysisScore == null }"><td>财务分析</td><td class="c">{{ score.analysisWeight }}%</td><td class="num">{{ score.analysisScore == null ? '未做' : money(score.analysisScore) }}</td></tr>
                </tbody>
              </table>
              <p class="legend">综合成绩 = Σ(各环节得分×权重) ÷ Σ已完成环节权重（未做环节不计入、不拉低）。各环节由对应域确定性引擎判分，AI 不计分。</p>
            </div>
            <el-empty v-else description="尚无综合成绩（请先完成会计环节做账并提交判分）" :image-size="70" />
          </section>
        </template>
      </main>
    </div>
  </div>
</template>

<style scoped>
.ws { display: flex; flex-direction: column; }
.taskbar { display: flex; align-items: center; gap: 10px; background: linear-gradient(90deg, #3730a3, #4f46e5); color: #fff; padding: 9px 16px; border-radius: 10px 10px 0 0; font-size: 13px; }
.taskbar .ttl { font-weight: 700; font-size: 14px; }
.taskbar .sp { flex: 1; }
.pill { background: rgba(255, 255, 255, .2); border: 1px solid rgba(255, 255, 255, .35); border-radius: 14px; padding: 2px 10px; font-size: 11.5px; }
.steps { display: flex; align-items: center; flex-wrap: wrap; background: #eef0fb; padding: 9px 16px; border-bottom: 1px solid #d3d8f3; }
.step { display: flex; align-items: center; gap: 6px; color: #9398bd; font-size: 12.5px; cursor: pointer; }
.step .dot { width: 18px; height: 18px; border-radius: 50%; background: #c5c9ec; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; }
.step.done { color: #4f46e5; } .step.done .dot { background: #4f46e5; }
.step.cur { color: #3730a3; font-weight: 700; } .step.cur .dot { background: #3730a3; }
.arr { margin: 0 10px; color: #b7bce6; }
.body { display: flex; min-height: 440px; background: #fff; border: 1px solid #d3d8f3; border-top: none; border-radius: 0 0 10px 10px; }
.pane-l { width: 252px; border-right: 1px solid #e7e9f6; background: #f8f9fe; padding: 12px; font-size: 12.5px; }
.pane-l-collapsed { width: 22px; border-right: 1px solid #e7e9f6; background: #eef0fb; color: #8a8fc0; text-align: center; padding-top: 12px; cursor: pointer; }
.mat-h { font-weight: 600; color: #4b4f7a; margin-bottom: 8px; display: flex; justify-content: space-between; }
.fold { cursor: pointer; color: #a4a8d6; }
.note { background: #eaecfb; border: 1px solid #cdd2f2; border-radius: 8px; padding: 8px 10px; font-size: 12px; margin-bottom: 10px; color: #2e2a6b; }
.note b { color: #1e1a52; }
.caselist { list-style: none; margin: 0; padding: 0; }
.caselist li { border: 1px solid #e1e4f4; border-radius: 8px; padding: 8px 10px; margin-bottom: 8px; cursor: pointer; background: #fff; }
.caselist li.on { border-color: #4f46e5; box-shadow: 0 0 0 2px #e0e0fb; }
.caselist .ct { font-weight: 600; color: #2e2a6b; font-size: 12.5px; margin-bottom: 4px; }
.caselist .cm { display: flex; gap: 5px; flex-wrap: wrap; }
.caselist .tag { background: #eef0fb; color: #4f46e5; border-radius: 10px; padding: 1px 8px; font-size: 11px; }
.pane-r { flex: 1; padding: 14px; min-width: 0; }
.op-h { font-weight: 600; color: #2e2a6b; margin-bottom: 10px; }
.op-h.sub { margin-top: 16px; font-size: 13px; }
.desc { color: #5a5f86; font-size: 12.5px; background: #f4f5fd; border: 1px solid #e1e4f4; border-radius: 8px; padding: 8px 10px; }
.weights { display: flex; gap: 12px; margin: 12px 0; flex-wrap: wrap; }
.wcard { background: #f4f5fd; border: 1px solid #e1e4f4; border-radius: 8px; padding: 8px 14px; font-size: 12.5px; color: #5a5f86; display: flex; align-items: baseline; gap: 4px; }
.wcard.on { background: #eef0fb; border-color: #4f46e5; color: #3730a3; }
.wcard b { font-size: 18px; color: #4f46e5; }
.wcard .wt { font-size: 10.5px; color: #9398bd; margin-left: 4px; }
table.vt { width: 100%; border-collapse: collapse; font-size: 12.5px; margin-bottom: 4px; }
table.vt th { background: #e7e9f8; color: #2e2a6b; border: 1px solid #cdd2f2; padding: 6px 9px; text-align: center; }
table.vt td { border: 1px solid #e4e7f5; padding: 4px 8px; }
.vt td.num { text-align: right; font-variant-numeric: tabular-nums; }
.vt td.c { text-align: center; }
.vt tr.muted td { color: #9398bd; }
.op-foot { display: flex; align-items: center; gap: 14px; margin-top: 12px; font-size: 12.5px; flex-wrap: wrap; }
.legend { color: #8a8fc0; font-size: 11.5px; }
.scoreboard .big { font-size: 14px; color: #2e2a6b; margin-bottom: 10px; }
.scoreboard .big b { font-size: 20px; color: #4f46e5; }
.stagelist { margin: 6px 0 10px; padding-left: 20px; }
.stagelist li { margin-bottom: 10px; font-size: 12.5px; color: #5a5f86; line-height: 1.9; }
.stagelist li b { color: #2e2a6b; margin-right: 6px; }
.stagelist .el-button { margin-left: 8px; }
</style>
