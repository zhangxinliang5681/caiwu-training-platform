<script setup lang="ts">
// 学生工作台（概览仪表盘）：实训汇总 + 完成进度 + 待办任务 + 学习概览 + 按岗位快捷实训入口。
// 自主实训按岗位选择在「实训工作区」页（StudentTraining.vue）。
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { trainingApi } from '@/modules/training'
import { assignmentApi } from '@/modules/assignment'
import { errMsg } from '@/shared/utils/apiError'

const router = useRouter()
const session = useSessionStore()
type Row = Awaited<ReturnType<typeof trainingApi.listStudentTasks>>[number]
const rows = ref<Row[]>([])
const assigns = ref<assignmentApi.StudentAssignmentView[]>([])
const loading = ref(false)

const statusLabel: Record<string, string> = { NOT_STARTED: '未开始', IN_PROGRESS: '进行中', SUBMITTED: '已提交', GRADED: '已评分' }
const POST_LABEL: Record<string, string> = { PREPARER: '制单', AUDITOR: '审核', BOOKKEEPER: '记账', CASHIER: '出纳', CHIEF: '会计主管' }
const myPosts = computed(() => session.posts ?? [])

const summary = computed(() => {
  const total = rows.value.length
  const inProgress = rows.value.filter(r => r.status === 'IN_PROGRESS').length
  const notStarted = rows.value.filter(r => r.status === 'NOT_STARTED').length
  const graded = rows.value.filter(r => r.status === 'GRADED' && r.score != null)
  const avg = graded.length ? Math.round(graded.reduce((s, r) => s + (r.score ?? 0), 0) / graded.length) : null
  const best = graded.length ? Math.max(...graded.map(r => r.score ?? 0)) : null
  const rate = total ? Math.round((graded.length / total) * 100) : 0
  const examTodo = rows.value.filter(r => r.mode === 'EXAM' && r.status !== 'GRADED').length
  const assignTodo = assigns.value.filter(a => a.status !== 'GRADED').length
  return { total, inProgress, notStarted, done: graded.length, avg, best, rate, examTodo, assignTodo }
})
const todos = computed(() =>
  [...rows.value]
    .filter(r => r.status === 'NOT_STARTED' || r.status === 'IN_PROGRESS')
    .sort((a, b) => (a.status === b.status ? 0 : a.status === 'NOT_STARTED' ? -1 : 1)))

// 按岗位快捷实训入口（点直接进入工作区/实训工作区）
const quickTrains = [
  { name: '会计核算', path: '/student/training', color: '#1a4d8f' },
  { name: '成本核算', path: '/student/cost', color: '#1a4d8f' },
  { name: '出纳', path: '/student/cashier', color: '#0e9f6e' },
  { name: '增值税', path: '/student/tax', color: '#c2740c' },
  { name: '财务分析', path: '/student/analysis', color: '#7c3aed' },
  { name: '综合实训', path: '/student/capstone', color: '#4f46e5' },
]

async function load() {
  loading.value = true
  try {
    const [t, a] = await Promise.all([
      trainingApi.listStudentTasks(),
      assignmentApi.myAssignments().catch(() => []),
    ])
    rows.value = t
    assigns.value = a
  } catch (e) { ElMessage.error(errMsg(e)) } finally { loading.value = false }
}

async function enter(row: Row) {
  try {
    const r = await trainingApi.startTask(row.taskId!)
    session.setContext({
      accountSetId: r!.id ?? null, taskId: row.taskId ?? null, period: row.period ?? session.period,
      trainingMode: row.mode === 'EXAM' ? 'EXAM' : 'PRACTICE',
      examDurationMinutes: row.durationMinutes ?? null, taskDescription: row.description ?? null,
    })
    ElMessage.success(`进入实训（账套 #${r!.id}）`)
    router.push('/student/workspace')
  } catch (e) { ElMessage.error(errMsg(e)) }
}

onMounted(load)
</script>

<template>
  <div class="home" v-loading="loading">
    <!-- 顶部欢迎 + 岗位 -->
    <div class="hero">
      <div>
        <div class="hi">👋 你好，{{ session.userName || '同学' }}</div>
        <div class="sub">
          <span>当前期间 {{ session.period }}</span>
          <template v-if="myPosts.length">
            · 我的岗位
            <el-tag v-for="p in myPosts" :key="p" size="small" effect="plain" style="margin-left:4px">{{ POST_LABEL[p] ?? p }}</el-tag>
          </template>
          <template v-else>· <span style="color:#bcd2f0">未分配岗位</span></template>
        </div>
      </div>
      <div class="hero-act">
        <el-button size="small" @click="load">刷新</el-button>
        <el-button size="small" type="primary" @click="router.push('/student/training')">进入实训工作区</el-button>
      </div>
    </div>

    <!-- 实训汇总卡片（带图标） -->
    <div class="stats">
      <div class="stat"><span class="ic" style="background:#eef3fb">📚</span><div><div class="n">{{ summary.total }}</div><div class="t">实训任务</div></div></div>
      <div class="stat" @click="router.push('/student/training')"><span class="ic" style="background:#fff3da">🕒</span><div><div class="n warn">{{ summary.notStarted }}</div><div class="t">待开始</div></div></div>
      <div class="stat"><span class="ic" style="background:#e6f0ff">✍️</span><div><div class="n info">{{ summary.inProgress }}</div><div class="t">进行中</div></div></div>
      <div class="stat" @click="router.push('/student/scores')"><span class="ic" style="background:#e6f6ee">✅</span><div><div class="n ok">{{ summary.done }}</div><div class="t">已评分</div></div></div>
      <div class="stat"><span class="ic" style="background:#f3eefe">📊</span><div><div class="n">{{ summary.avg ?? '—' }}</div><div class="t">平均分</div></div></div>
      <div class="stat"><span class="ic" style="background:#fdecec">🏆</span><div><div class="n">{{ summary.best ?? '—' }}</div><div class="t">最高分</div></div></div>
    </div>

    <!-- 完成进度 -->
    <el-card class="blk" shadow="never">
      <div class="prog">
        <span class="prog-l">实训完成进度</span>
        <el-progress :percentage="summary.rate" :stroke-width="14" :color="summary.rate >= 60 ? '#0e9f6e' : '#2563c9'" style="flex:1" />
        <span class="prog-n">{{ summary.done }} / {{ summary.total }} 已评分</span>
        <el-tag v-if="summary.examTodo" type="danger" size="small">待考核 {{ summary.examTodo }}</el-tag>
        <el-tag v-if="summary.assignTodo" type="warning" size="small">待交作业 {{ summary.assignTodo }}</el-tag>
      </div>
    </el-card>

    <div class="cols">
      <!-- 待办任务 -->
      <el-card class="blk" shadow="never">
        <template #header>
          <b>📋 待办任务</b>
          <span class="hint">教师发布/指派给你的实训</span>
          <el-button size="small" style="float:right" @click="router.push('/student/assignments')">我的作业</el-button>
        </template>
        <el-table v-if="todos.length" :data="todos" stripe size="small">
          <el-table-column prop="title" label="实训任务" min-width="180" show-overflow-tooltip />
          <el-table-column label="模式" width="72">
            <template #default="{ row }"><el-tag size="small" :type="row.mode === 'EXAM' ? 'danger' : 'warning'">{{ row.mode === 'EXAM' ? '考核' : '练习' }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="period" label="期间" width="92" />
          <el-table-column label="状态" width="78"><template #default="{ row }">{{ statusLabel[row.status] ?? row.status }}</template></el-table-column>
          <el-table-column label="操作" width="86">
            <template #default="{ row }">
              <el-button size="small" type="primary" @click="enter(row as Row)">{{ row.status === 'NOT_STARTED' ? '开始' : '继续' }}</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else :image-size="56">
          <template #description>暂无待办任务。可去 <el-link type="primary" @click="router.push('/student/training')">实训工作区</el-link> 自主练习。</template>
        </el-empty>
      </el-card>

      <!-- 右侧：学习概览 + 快捷实训 -->
      <div class="side">
        <el-card class="blk" shadow="never">
          <template #header><b>🎯 学习概览</b></template>
          <div class="ov"><span>平均分</span><b :class="{ ok: (summary.avg ?? 0) >= 60 }">{{ summary.avg ?? '—' }}</b></div>
          <div class="ov"><span>最高分</span><b>{{ summary.best ?? '—' }}</b></div>
          <div class="ov"><span>已评分 / 总数</span><b>{{ summary.done }} / {{ summary.total }}</b></div>
          <div class="ov"><span>待交作业</span><b :class="{ warn: summary.assignTodo > 0 }">{{ summary.assignTodo }}</b></div>
          <el-divider style="margin:10px 0" />
          <div class="ov-links">
            <el-button size="small" plain @click="router.push('/student/scores')">我的成绩</el-button>
            <el-button size="small" plain @click="router.push('/student/mistakes')">错题本</el-button>
          </div>
        </el-card>

        <el-card class="blk" shadow="never">
          <template #header><b>🚀 快捷实训</b><span class="hint">直达常用实训</span></template>
          <div class="quick">
            <div v-for="q in quickTrains" :key="q.name" class="qchip" :style="{ borderColor: q.color, color: q.color }" @click="router.push(q.path)">{{ q.name }}</div>
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<style scoped>
.home { display: flex; flex-direction: column; gap: 14px; }
.hero { display: flex; justify-content: space-between; align-items: center; background: linear-gradient(90deg, #1a4d8f, #2563c9); color: #fff; border-radius: 12px; padding: 16px 20px; }
.hero .hi { font-size: 18px; font-weight: 700; }
.hero .sub { font-size: 12.5px; opacity: .92; margin-top: 4px; }
.hero-act :deep(.el-button) { --el-button-bg-color: rgba(255,255,255,.16); --el-button-border-color: rgba(255,255,255,.4); --el-button-text-color: #fff; }
.stats { display: grid; grid-template-columns: repeat(6, 1fr); gap: 10px; }
.stat { display: flex; align-items: center; gap: 10px; background: #fff; border: 1px solid #e6ecf5; border-radius: 10px; padding: 12px 14px; cursor: default; transition: box-shadow .15s, transform .15s; }
.stat:hover { box-shadow: 0 2px 10px rgba(37,99,201,.1); transform: translateY(-1px); }
.stat .ic { width: 34px; height: 34px; border-radius: 9px; display: flex; align-items: center; justify-content: center; font-size: 17px; flex-shrink: 0; }
.stat .n { font-size: 22px; font-weight: 800; color: #1a4d8f; line-height: 1.1; }
.stat .n.warn { color: #c2740c; } .stat .n.info { color: #2563c9; } .stat .n.ok { color: #0e9f6e; }
.stat .t { font-size: 11.5px; color: #7a8aa0; margin-top: 2px; }
.blk { border: 1px solid #e6ecf5; border-radius: 12px; }
.blk :deep(.el-card__header) { padding: 12px 16px; }
.hint { color: #94a3b8; font-size: 12px; margin-left: 10px; }
.prog { display: flex; align-items: center; gap: 14px; }
.prog-l { font-size: 13px; color: #45506a; font-weight: 600; white-space: nowrap; }
.prog-n { font-size: 12px; color: #7a8aa0; white-space: nowrap; }
.cols { display: grid; grid-template-columns: 1.7fr 1fr; gap: 14px; align-items: start; }
.side { display: flex; flex-direction: column; gap: 14px; }
.ov { display: flex; justify-content: space-between; align-items: center; font-size: 13px; color: #5a6678; padding: 5px 0; }
.ov b { font-size: 16px; color: #1f2d44; }
.ov b.ok { color: #0e9f6e; } .ov b.warn { color: #c2740c; }
.ov-links { display: flex; gap: 8px; }
.quick { display: flex; flex-wrap: wrap; gap: 8px; }
.qchip { border: 1px solid; border-radius: 16px; padding: 5px 14px; font-size: 12.5px; cursor: pointer; background: #fff; transition: background .15s; }
.qchip:hover { background: #f5f8fd; }
@media (max-width: 1100px) { .cols { grid-template-columns: 1fr; } .stats { grid-template-columns: repeat(3, 1fr); } }
</style>
