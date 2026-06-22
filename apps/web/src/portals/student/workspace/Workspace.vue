<script setup lang="ts">
// 对应客户确认设计文档: docs/design/财务实训平台_界面设计文档.html
// ★实训操作工作区：外层教学壳（任务条 + 步骤导航 + 左资料区）+ 仿真操作区里子。练习/考核双模式。
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { accountingApi } from '@/modules/accounting'
import { trainingApi } from '@/modules/training'
import type { GradingResultView } from '@/modules/grading'
import VoucherEntry from './VoucherEntry.vue'
import type { Acct } from './F7Dialog.vue'
import { ChatPanel } from '@/modules/assistant'
import { errMsg } from '@/shared/utils/apiError'
import { useExitConfirm } from '@/shared/composables/useExitConfirm'

const session = useSessionStore()
const setId = ref<number | null>(session.accountSetId)
useExitConfirm(() => !!setId.value)
const period = ref(session.period || '2026-03')
const mode = ref<'PRACTICE' | 'EXAM'>(session.trainingMode)
const taskTitle = ref('实训工作区')

// —— BizClaw 助手 ——
const assistantOpen = ref(false)
const studentTaskId = ref<number | null>(null)
const taskStatus = ref<string>('IN_PROGRESS')

// —— 步骤 ——
const steps = [
  { key: 'build', label: '建账' },
  { key: 'opening', label: '期初·激活' },
  { key: 'voucher', label: '填制凭证·记账' },
  { key: 'report', label: '账簿报表' },
  { key: 'submit', label: '提交判分' },
]
const activated = ref(false)
const cur = ref(1) // 进入时账套已由"开始"建好，落在期初步
function stepState(i: number): 'done' | 'cur' | 'todo' | 'lock' {
  if (i === cur.value) return 'cur'
  if (i === 0) return 'done'              // 建账已完成
  if (i === 1) return activated.value ? 'done' : 'todo'
  if ((i === 3 || i === 4) && !activated.value) return 'lock' // 未激活不能看报表/提交
  return i < cur.value ? 'done' : 'todo'
}
function go(i: number) {
  if (stepState(i) === 'lock') { ElMessage.warning('请先完成期初并激活账套'); return }
  cur.value = i
  if (steps[i].key === 'report') loadReports()
}
const progress = computed(() => Math.round((cur.value / (steps.length - 1)) * 100))

// —— 资料区折叠 ——
const matOpen = ref(true)

// —— 科目（F7 数据源）——
const accounts = ref<Acct[]>([])
async function loadAccounts() { if (setId.value) accounts.value = await accountingApi.listAccounts(setId.value) }

// —— 期初·激活 ——
interface OpenRow { code: string; direction: 'DEBIT' | 'CREDIT'; amount: number | null }
const openings = ref<OpenRow[]>([{ code: '1002', direction: 'DEBIT', amount: null }, { code: '4001', direction: 'CREDIT', amount: null }])
const openDebit = computed(() => openings.value.filter(o => o.direction === 'DEBIT').reduce((s, o) => s + (o.amount || 0), 0))
const openCredit = computed(() => openings.value.filter(o => o.direction === 'CREDIT').reduce((s, o) => s + (o.amount || 0), 0))
const openBalanced = computed(() => Math.round((openDebit.value - openCredit.value) * 100) === 0)
function addOpen() { openings.value.push({ code: '', direction: 'DEBIT', amount: null }) }

async function activate(seed = false) {
  if (!setId.value) return
  try {
    const rows = seed
      ? [{ code: '1002', direction: 'DEBIT' as const, amount: 100000 }, { code: '4001', direction: 'CREDIT' as const, amount: 100000 }]
      : openings.value.filter(o => o.code && (o.amount || 0) > 0)
    for (const o of rows) await accountingApi.setOpeningBalance(setId.value, { accountCode: o.code.trim(), direction: o.direction, amount: o.amount! })
    await accountingApi.activate(setId.value)
    activated.value = true
    ElMessage.success('期初已录入并激活账套')
    cur.value = 2
  } catch (e) { ElMessage.error(errMsg(e)) }
}

// —— 账簿报表 ——
const tab = ref('tb')
const tb = ref<any>(null), bs = ref<any>(null), is = ref<any>(null), cf = ref<any>(null)
const ledgerCode = ref('1002'), ledger = ref<any>(null)
async function loadReports() {
  if (!setId.value) return
  const s = setId.value, p = period.value
  ;[tb.value, bs.value, is.value, cf.value] = await Promise.all([
    accountingApi.trialBalance(s, p), accountingApi.balanceSheet(s, p),
    accountingApi.incomeStatement(s, p), accountingApi.cashFlowStatement(s, p),
  ])
}
async function loadLedger() { if (setId.value) ledger.value = await accountingApi.subsidiaryLedger(setId.value, period.value, ledgerCode.value) }
function onPosted() { /* 记账成功后报表数据已变，切到报表时刷新 */ }

// —— 报表导出（S9a，xlsx）——
const exporting = ref(false)
async function doExport(report: string, accountCode?: string) {
  if (!setId.value) return
  exporting.value = true
  try {
    await accountingApi.exportReport(setId.value, period.value, report, accountCode)
    ElMessage.success('已导出 xlsx')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { exporting.value = false }
}
async function doExportWorkbook() {
  if (!setId.value) return
  exporting.value = true
  try {
    await accountingApi.exportWorkbook(setId.value, period.value)
    ElMessage.success('已导出全套账表 xlsx')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { exporting.value = false }
}

// —— 用友/金蝶风 业务导航树（左侧；节点点击跳到对应步骤/报表页）——
interface NavNode { label: string; step: number; reportTab?: string }
const navTree: { title: string; icon: string; nodes: NavNode[] }[] = [
  { title: '账务处理', icon: '📒', nodes: [
    { label: '期初·激活', step: 1 },
    { label: '填制凭证·记账', step: 2 },
  ] },
  { title: '账簿', icon: '📔', nodes: [
    { label: '科目余额表', step: 3, reportTab: 'tb' },
    { label: '明细账', step: 3, reportTab: 'ledger' },
  ] },
  { title: '报表', icon: '📊', nodes: [
    { label: '资产负债表', step: 3, reportTab: 'bs' },
    { label: '利润表', step: 3, reportTab: 'is' },
    { label: '现金流量表', step: 3, reportTab: 'cf' },
  ] },
  { title: '期末', icon: '✅', nodes: [
    { label: '提交判分', step: 4 },
  ] },
]
function navTo(n: NavNode) {
  go(n.step)
  if (n.reportTab && steps[cur.value].key === 'report') tab.value = n.reportTab
}
function navActive(n: NavNode): boolean {
  if (n.step !== cur.value) return false
  return n.reportTab ? (steps[cur.value].key === 'report' && tab.value === n.reportTab) : true
}

// —— 提交判分 ——
const grading = ref<GradingResultView | null>(null)
const gradingLoading = ref(false)
// 考核交卷后账套被后端锁定（防作弊红线 S9b）：禁止再记账。前端仅呈现，拦截在后端 EXAM_TASK_LOCKED。
const examLocked = computed(() => mode.value === 'EXAM' && !!grading.value)
const lineTagType: Record<string, 'success' | 'danger' | 'info' | 'warning'> = { CORRECT: 'success', WRONG_AMOUNT: 'danger', WRONG_DIRECTION: 'danger', MISSING: 'info' }
const lineStatusLabel: Record<string, string> = { CORRECT: '正确', WRONG_AMOUNT: '金额错', WRONG_DIRECTION: '方向反', MISSING: '未填' }
const dirLabel = (d?: string) => (d === 'DEBIT' ? '借' : d === 'CREDIT' ? '贷' : '')
const scoreTag = computed(() => { const s = grading.value?.score ?? 0; return s >= 90 ? 'success' : s >= 60 ? 'warning' : 'danger' })

async function submit(auto = false) {
  if (!session.taskId) { ElMessage.warning('当前不是实训任务账套，无法提交判分'); return }
  if (!auto) {
    try { await ElMessageBox.confirm('确认提交判分？' + (mode.value === 'EXAM' ? '考核模式提交后锁定。' : '练习模式可订正重交。'), '提交判分') } catch { return }
  }
  gradingLoading.value = true
  cur.value = 4
  try {
    grading.value = (await trainingApi.submitTask(session.taskId)) ?? null
    taskStatus.value = 'GRADED'   // 交卷后助教解锁错题精讲（标准答案工具）
    ElMessage.success(`判分完成：${grading.value?.score} 分`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { gradingLoading.value = false }
}

// —— 计时 / 考核倒计时 ——
// S9d：考核时长读教师所设（session.examDurationMinutes），未设回退默认 45 分钟。
const examMinutes = session.examDurationMinutes && session.examDurationMinutes > 0 ? session.examDurationMinutes : 45
const EXAM_SECONDS = examMinutes * 60
const elapsed = ref(0)
let timer: number | undefined
const remain = computed(() => Math.max(0, EXAM_SECONDS - elapsed.value))
const clock = computed(() => {
  const t = mode.value === 'EXAM' ? remain.value : elapsed.value
  const h = String(Math.floor(t / 3600)).padStart(2, '0')
  const m = String(Math.floor((t % 3600) / 60)).padStart(2, '0')
  const s = String(t % 60).padStart(2, '0')
  return `${h}:${m}:${s}`
})

const money = (n?: number) => (n ?? 0).toFixed(2)
const activityLabel: Record<string, string> = { OPERATING: '经营活动', INVESTING: '投资活动', FINANCING: '筹资活动' }

onMounted(async () => {
  // 自助进入（无账套、非任务驱动）→ 建一个练习账套，落在期初步，使「会计核算实训」可从实训工作区直接开练
  if (!setId.value && !session.taskId && session.userId) {
    try {
      const r = await accountingApi.createAccountSet({ studentId: session.userId, caseId: 1, industry: 'MANUFACTURING', period: period.value })
      setId.value = r!.id ?? null
      mode.value = 'PRACTICE'
      taskTitle.value = '会计核算实训（自主练习）'
      session.setContext({ accountSetId: setId.value, period: period.value, taskId: null, trainingMode: 'PRACTICE' })
    } catch (e) { ElMessage.error(errMsg(e)) }
  }
  // 取当前任务标题/模式
  if (session.taskId) {
    try {
      const mine = (await trainingApi.listStudentTasks()).find(t => t.taskId === session.taskId)
      if (mine) {
        taskTitle.value = mine.title ?? taskTitle.value
        mode.value = (mine.mode as 'PRACTICE' | 'EXAM') ?? mode.value
        studentTaskId.value = mine.studentTaskId ?? null
        taskStatus.value = mine.status ?? taskStatus.value
      }
    } catch { /* ignore */ }
  }
  await loadAccounts()
  timer = window.setInterval(() => {
    elapsed.value++
    if (mode.value === 'EXAM' && remain.value <= 0) { clearInterval(timer); submit(true) }
  }, 1000)
})
onUnmounted(() => clearInterval(timer))
</script>

<template>
  <div class="ws">
    <!-- 顶部任务条 -->
    <div class="taskbar">
      <span class="ttl">📘 {{ taskTitle }}</span>
      <span class="pill">期间 {{ period }}</span>
      <span class="pill">账套 #{{ setId ?? '—' }}</span>
      <span class="pill">岗位 {{ session.post ?? '制单' }}</span>
      <span class="pill" :class="mode === 'EXAM' ? 'exam' : 'practice'">{{ mode === 'EXAM' ? '考核模式' : '练习模式' }}</span>
      <span class="sp" />
      <span class="pill clock" :class="{ warn: mode === 'EXAM' && remain < 300 }">⏱ {{ clock }}</span>
      <span class="pill">进度 {{ progress }}%</span>
      <el-button size="small" type="warning" plain :disabled="!activated" @click="submit(false)">提交判分</el-button>
      <el-button size="small" type="success" plain @click="assistantOpen = true">🤖 BizClaw 助手</el-button>
    </div>

    <!-- 步骤导航 -->
    <div class="steps">
      <template v-for="(s, i) in steps" :key="s.key">
        <div class="step" :class="stepState(i)" @click="go(i)">
          <span class="dot">{{ stepState(i) === 'done' ? '✓' : i + 1 }}</span>{{ s.label }}
        </div>
        <span v-if="i < steps.length - 1" class="arr">›</span>
      </template>
    </div>

    <!-- 双区 -->
    <div class="body">
      <aside v-if="matOpen" class="pane-l">
        <div class="mat-h">📂 实训资料 <span class="fold" @click="matOpen = false">«</span></div>

        <!-- 仿用友/金蝶 业务导航树（点击跳步骤/报表页） -->
        <div class="navtree">
          <div class="nt-h">业务导航</div>
          <div v-for="g in navTree" :key="g.title" class="nt-g">
            <div class="nt-gt">{{ g.icon }} {{ g.title }}</div>
            <div v-for="n in g.nodes" :key="n.label" class="nt-n" :class="{ on: navActive(n) }" @click="navTo(n)">
              <span class="nt-tw">├</span>{{ n.label }}
            </div>
          </div>
        </div>

        <div v-if="mode === 'PRACTICE'" class="note">💡 练习模式：底部实时借贷校验，不平不让保存；可订正后重新提交。</div>
        <div v-else class="note exam">📕 考核模式：限时 {{ examMinutes }} 分钟，到点自动提交；无实时答案提示。</div>
        <h5>常用科目速查</h5>
        <div v-for="a in accounts.slice(0, 12)" :key="a.code" class="quick"><b>{{ a.code }}</b> {{ a.name }}</div>
        <div v-if="accounts.length > 12" class="legend">…共 {{ accounts.length }} 个科目，录凭证时按 F7 参照</div>
      </aside>
      <div v-else class="pane-l-collapsed" @click="matOpen = true">»</div>

      <main class="pane-r">
        <!-- 期初·激活 -->
        <section v-show="steps[cur].key === 'build' || steps[cur].key === 'opening'">
          <div class="op-h">期初余额 · 试算平衡</div>
          <table class="ot">
            <thead><tr><th>科目编码</th><th style="width:90px">方向</th><th style="width:160px">期初余额</th><th style="width:40px" /></tr></thead>
            <tbody>
              <tr v-for="(o, i) in openings" :key="i">
                <td><input v-model="o.code" class="cell" placeholder="如 1002" /></td>
                <td><select v-model="o.direction" class="cell"><option value="DEBIT">借</option><option value="CREDIT">贷</option></select></td>
                <td><input v-model.number="o.amount" class="cell num" type="number" placeholder="0.00" /></td>
                <td class="c"><span class="del" @click="openings.splice(i, 1)">✕</span></td>
              </tr>
              <tr class="addrow" @click="addOpen"><td colspan="4">＋ 增加期初科目</td></tr>
            </tbody>
          </table>
          <div class="op-foot">
            <span>借方 <b>{{ money(openDebit) }}</b></span><span>贷方 <b>{{ money(openCredit) }}</b></span>
            <span :class="openBalanced && openDebit > 0 ? 'bal-ok' : 'bal-no'">
              {{ openDebit === 0 ? '（可空期初直接激活）' : openBalanced ? '● 期初平衡 ✓' : '● 期初不平 ✗' }}
            </span>
            <span class="sp" />
            <el-button size="small" @click="activate(true)">示例期初并激活</el-button>
            <el-button size="small" type="primary" :disabled="openDebit > 0 && !openBalanced" @click="activate(false)">录入并激活</el-button>
          </div>
          <el-tag v-if="activated" type="success" style="margin-top:10px">账套已激活，可填制凭证 →</el-tag>
        </section>

        <!-- 填制凭证·记账 -->
        <section v-show="steps[cur].key === 'voucher'">
          <el-alert v-if="examLocked" type="error" :closable="false" show-icon style="margin-bottom:8px"
                    title="考核已提交，账套已锁定" description="考核模式交卷后账套冻结，禁止再记账或修改凭证（后端强制）。如需继续练习请使用练习模式任务。" />
          <VoucherEntry v-if="setId && activated && !examLocked" :set-id="setId" :accounts="accounts" :period="period" @posted="onPosted" />
          <el-empty v-else description="请先完成期初并激活账套" />
        </section>

        <!-- 账簿报表 -->
        <section v-show="steps[cur].key === 'report'">
          <div style="margin-bottom:8px;display:flex;gap:8px;align-items:center">
            <el-button size="small" @click="loadReports">刷新取数</el-button>
            <el-button size="small" type="success" :loading="exporting" @click="doExportWorkbook">导出全套账表(xlsx)</el-button>
          </div>
          <el-tabs v-model="tab" class="fin-tabs">
            <el-tab-pane label="科目余额表" name="tb">
              <el-button size="small" style="margin-bottom:6px" :loading="exporting" @click="doExport('trial-balance')">导出本表(xlsx)</el-button>
              <table v-if="tb" class="vt">
                <thead><tr><th>科目</th><th>名称</th><th>期初</th><th>借方发生</th><th>贷方发生</th><th>期末</th></tr></thead>
                <tbody>
                  <tr v-for="r in tb.rows" :key="r.accountCode">
                    <td>{{ r.accountCode }}</td><td>{{ r.accountName }}</td>
                    <td class="num">{{ money(r.opening) }}</td><td class="num">{{ money(r.debitIncurred) }}</td>
                    <td class="num">{{ money(r.creditIncurred) }}</td><td class="num">{{ money(r.closing) }}</td>
                  </tr>
                </tbody>
              </table>
              <el-tag v-if="tb" :type="tb.balanced ? 'success' : 'danger'" style="margin-top:8px">
                借 {{ money(tb.totalDebitClosing) }} / 贷 {{ money(tb.totalCreditClosing) }} · {{ tb.balanced ? '试算平衡 ✓' : '不平' }}
              </el-tag>
            </el-tab-pane>
            <el-tab-pane label="资产负债表" name="bs">
              <el-button size="small" style="margin-bottom:6px" :loading="exporting" @click="doExport('balance-sheet')">导出本表(xlsx)</el-button>
              <el-descriptions v-if="bs" :column="1" border>
                <el-descriptions-item label="资产合计">{{ money(bs.totalAssets) }}</el-descriptions-item>
                <el-descriptions-item label="负债合计">{{ money(bs.totalLiabilities) }}</el-descriptions-item>
                <el-descriptions-item label="所有者权益合计">{{ money(bs.totalEquity) }}</el-descriptions-item>
                <el-descriptions-item label="会计等式"><el-tag :type="bs.equationHolds ? 'success' : 'danger'">{{ bs.equationHolds ? '资产=负债+权益 ✓' : '不平' }}</el-tag></el-descriptions-item>
              </el-descriptions>
            </el-tab-pane>
            <el-tab-pane label="利润表" name="is">
              <el-button size="small" style="margin-bottom:6px" :loading="exporting" @click="doExport('income-statement')">导出本表(xlsx)</el-button>
              <el-descriptions v-if="is" :column="1" border>
                <el-descriptions-item label="收入">{{ money(is.revenue) }}</el-descriptions-item>
                <el-descriptions-item label="费用">{{ money(is.expense) }}</el-descriptions-item>
                <el-descriptions-item label="净利润">{{ money(is.netProfit) }}</el-descriptions-item>
              </el-descriptions>
            </el-tab-pane>
            <el-tab-pane label="现金流量表" name="cf">
              <el-button size="small" style="margin-bottom:6px" :loading="exporting" @click="doExport('cash-flow')">导出本表(xlsx)</el-button>
              <div v-if="cf">
                <div v-for="sec in cf.sections" :key="sec.activity" style="margin-bottom:8px">
                  <b>{{ activityLabel[sec.activity] ?? sec.activity }}</b>（净额 {{ money(sec.netAmount) }}）
                  <table class="vt"><thead><tr><th>项目</th><th>流入</th><th>流出</th></tr></thead>
                    <tbody><tr v-for="l in sec.lines" :key="l.itemCode"><td>{{ l.itemName }}</td><td class="num">{{ money(l.inflow) }}</td><td class="num">{{ money(l.outflow) }}</td></tr></tbody>
                  </table>
                </div>
                <el-tag :type="cf.reconciled ? 'success' : 'danger'">净增加 {{ money(cf.netIncrease) }} / 货币资金变动 {{ money(cf.cashNetChangeByBalance) }} · {{ cf.reconciled ? '勾稽 ✓' : '不符' }}</el-tag>
              </div>
            </el-tab-pane>
            <el-tab-pane label="明细账" name="ledger">
              <div style="margin-bottom:8px"><input v-model="ledgerCode" class="cell" style="width:120px;border:1px solid #bcd3ee" placeholder="科目 如1002" /> <el-button size="small" @click="loadLedger">查询</el-button> <el-button size="small" :loading="exporting" :disabled="!ledgerCode" @click="doExport('subsidiary-ledger', ledgerCode)">导出本账(xlsx)</el-button></div>
              <table v-if="ledger" class="vt"><thead><tr><th>日期</th><th>凭证号</th><th>摘要</th><th>借方</th><th>贷方</th><th>余额</th></tr></thead>
                <tbody><tr v-for="(r, i) in ledger.rows" :key="i"><td>{{ r.voucherDate }}</td><td>{{ r.voucherNo }}</td><td>{{ r.summary }}</td><td class="num">{{ money(r.debit) }}</td><td class="num">{{ money(r.credit) }}</td><td class="num">{{ money(r.balance) }}</td></tr></tbody>
              </table>
            </el-tab-pane>
          </el-tabs>
        </section>

        <!-- 提交判分 -->
        <section v-show="steps[cur].key === 'submit'" v-loading="gradingLoading">
          <div v-if="!grading" style="text-align:center;padding:20px">
            <el-button type="warning" :disabled="!activated" @click="submit(false)">提交并自动判分</el-button>
          </div>
          <div v-else>
            <div class="score-row">
              <span>本次得分</span>
              <el-tag :type="scoreTag" size="large" effect="dark" class="score">{{ grading.score }} 分</el-tag>
              <span class="muted">得分权重 {{ grading.earnedWeight }} / {{ grading.totalWeight }}</span>
              <el-button v-if="mode === 'PRACTICE'" size="small" link type="primary" @click="grading = null; cur = 2">订正重做</el-button>
            </div>
            <table class="vt">
              <thead><tr><th>科目</th><th>名称</th><th>应在方向</th><th>标准期末</th><th>你的期末</th><th>结论</th><th>得分</th><th>说明</th></tr></thead>
              <tbody>
                <tr v-for="l in grading.lines" :key="l.accountCode">
                  <td>{{ l.accountCode }}</td><td>{{ l.accountName }}</td><td class="c">{{ dirLabel(l.expectedDirection) }}</td>
                  <td class="num">{{ money(l.expectedClosing) }}</td><td class="num">{{ l.actualClosing == null ? '—' : money(l.actualClosing) }}</td>
                  <td class="c"><el-tag :type="lineTagType[l.status ?? '']" size="small">{{ lineStatusLabel[l.status ?? ''] ?? l.status }}</el-tag></td>
                  <td class="c">{{ l.earnedPoints }}/{{ l.weight }}</td><td>{{ l.message }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
      </main>
    </div>

    <!-- BizClaw 智能助教抽屉 -->
    <el-drawer v-model="assistantOpen" title="🤖 BizClaw 智能助教" direction="rtl" size="430px">
      <ChatPanel :student-task-id="studentTaskId" :mode="mode" :task-status="taskStatus" style="height: 100%" />
    </el-drawer>
  </div>
</template>

<style scoped>
.ws { display: flex; flex-direction: column; gap: 0; }
.taskbar { display: flex; align-items: center; gap: 10px; background: linear-gradient(90deg, #1f5fc4, #2f76d8); color: #fff; padding: 9px 16px; border-radius: 10px 10px 0 0; font-size: 13px; }
.taskbar .ttl { font-weight: 700; font-size: 14px; }
.taskbar .sp { flex: 1; }
.pill { background: rgba(255, 255, 255, .2); border: 1px solid rgba(255, 255, 255, .35); border-radius: 14px; padding: 2px 10px; font-size: 11.5px; }
.pill.practice { background: #ffd66b; color: #5a3d00; border: none; }
.pill.exam { background: #dc2626; color: #fff; border: none; }
.pill.clock.warn { background: #dc2626; color: #fff; border: none; }
.steps { display: flex; align-items: center; flex-wrap: wrap; background: #f0f5fc; padding: 9px 16px; border-bottom: 1px solid #e3e8f0; }
.step { display: flex; align-items: center; gap: 6px; color: #90a0b8; font-size: 12.5px; cursor: pointer; }
.step .dot { width: 18px; height: 18px; border-radius: 50%; background: #cdd8e8; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; }
.step.done { color: #0e9f6e; } .step.done .dot { background: #0e9f6e; }
.step.cur { color: #1f5fc4; font-weight: 700; } .step.cur .dot { background: #1f5fc4; }
.step.lock { color: #c2cee0; cursor: not-allowed; }
.arr { margin: 0 10px; color: #c2cee0; }
.body { display: flex; min-height: 420px; background: #fff; border: 1px solid #e3e8f0; border-top: none; border-radius: 0 0 10px 10px; }
.pane-l { width: 240px; border-right: 1px solid #e3e8f0; background: #f8fafd; padding: 12px; font-size: 12.5px; }
.pane-l-collapsed { width: 22px; border-right: 1px solid #e3e8f0; background: #f0f5fc; color: #7a8aa0; text-align: center; padding-top: 12px; cursor: pointer; }
.mat-h { font-weight: 600; color: #5a6678; margin-bottom: 8px; display: flex; justify-content: space-between; }
/* 仿用友/金蝶 业务导航树 */
.navtree { border: 1px solid #cfe0f2; border-radius: 8px; background: #fff; margin-bottom: 12px; overflow: hidden; }
.nt-h { background: linear-gradient(#0a4a8f, #0c5aa8); color: #fff; font-size: 12px; font-weight: 600; padding: 5px 10px; }
.nt-g { padding: 2px 0; }
.nt-gt { color: #1a3a60; font-weight: 600; font-size: 12px; padding: 4px 10px 2px; }
.nt-n { color: #45607f; font-size: 12px; padding: 3px 10px 3px 18px; cursor: pointer; display: flex; align-items: center; gap: 4px; }
.nt-n:hover { background: #eef5fe; }
.nt-n.on { background: #dcebfb; color: #0a4a8f; font-weight: 600; }
.nt-tw { color: #b6c6da; }
.fold { cursor: pointer; color: #90a0b8; }
.note { background: #fff8ec; border: 1px solid #f5d9a8; border-radius: 8px; padding: 8px 10px; font-size: 12px; margin-bottom: 10px; }
.note.exam { background: #fef2f2; border-color: #f6caca; }
.pane-l h5 { margin: 10px 0 6px; font-size: 12px; color: #5a6678; }
.quick { color: #465; padding: 2px 0; } .quick b { color: #1a3a60; }
.legend { color: #90a0b8; font-size: 11px; margin-top: 4px; }
.pane-r { flex: 1; padding: 14px; min-width: 0; }
.op-h { font-weight: 600; color: #0a4a8f; margin-bottom: 8px; }
table.ot, table.vt { width: 100%; border-collapse: collapse; font-size: 12.5px; }
table.ot th, table.vt th { background: #dcebfb; color: #1a3a60; border: 1px solid #bcd3ee; padding: 6px 9px; text-align: center; }
table.ot td, table.vt td { border: 1px solid #dde8f4; padding: 3px 8px; }
.vt td.num, .ot td.num { text-align: right; font-variant-numeric: tabular-nums; }
.vt td.c, .ot td.c { text-align: center; }
.cell { width: 100%; border: 1px solid transparent; border-radius: 4px; padding: 4px 6px; font-size: 12.5px; outline: none; background: transparent; }
.cell:focus { border-color: #0a4a8f; }
.cell.num { text-align: right; }
.addrow { cursor: pointer; color: #7aa3d0; }
.addrow td { text-align: center; }
.addrow:hover td { background: #f3f8ff; }
.del { color: #c0c8d4; cursor: pointer; } .del:hover { color: #dc2626; }
.op-foot { display: flex; align-items: center; gap: 16px; margin-top: 10px; font-size: 12.5px; }
.op-foot .sp { flex: 1; }
.bal-ok { color: #0a7a4a; font-weight: 700; } .bal-no { color: #dc2626; font-weight: 700; }
.score-row { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.score-row .score { font-size: 20px; padding: 6px 14px; }
.score-row .muted { color: #5a6678; }
</style>
