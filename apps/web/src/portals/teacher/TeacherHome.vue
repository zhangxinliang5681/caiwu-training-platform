<script setup lang="ts">
// 教师工作台（仪表盘）：教学概览统计 + 快捷功能入口 + 最近发布任务 / 最近域作业。
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { trainingApi } from '@/modules/training'
import { assignmentApi } from '@/modules/assignment'
import { errMsg } from '@/shared/utils/apiError'

const router = useRouter()
const session = useSessionStore()
type Task = Awaited<ReturnType<typeof trainingApi.listTasks>>[number]
const tasks = ref<Task[]>([])
const assignments = ref<assignmentApi.AssignmentView[]>([])
const loading = ref(false)

const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }
const domainLabel = assignmentApi.DOMAIN_LABEL

const stats = computed(() => {
  const total = tasks.value.length
  const exam = tasks.value.filter(t => t.mode === 'EXAM').length
  const assignCount = assignments.value.length
  const submitted = assignments.value.reduce((s, a) => s + (a.submissionCount ?? 0), 0)
  return { total, exam, assignCount, submitted }
})
const recentTasks = computed(() => tasks.value.slice(0, 8))
const recentAssigns = computed(() => assignments.value.slice(0, 6))

// 快捷功能入口
const actions = [
  { label: '发布实训任务', desc: '会计核算任务 + 考核时长/题目说明', icon: '📋', color: '#1a4d8f', path: '/teacher/tasks' },
  { label: '题库 / 案例库', desc: '维护实训案例与标准答案', icon: '📚', color: '#0e9f6e', path: '/teacher/cases' },
  { label: '成本核算出题', desc: '品种/分批/分步法出题与预览', icon: '🏭', color: '#c2740c', path: '/teacher/cost-cases' },
  { label: '综合案例出题', desc: '分行业整月业务包', icon: '🎓', color: '#7c3aed', path: '/teacher/capstone-cases' },
  { label: '域作业发布', desc: '纳税 / 成本 / 出纳 指派作业', icon: '📌', color: '#0891b2', path: '/teacher/assignments' },
  { label: '批改复核', desc: '人工复核改分 + 成绩导出', icon: '✅', color: '#dc2626', path: '/teacher/grading' },
  { label: '成绩统计', desc: '班级成绩看板与统计', icon: '📈', color: '#4f46e5', path: '/teacher/stats' },
]

async function load() {
  loading.value = true
  try {
    const [t, a] = await Promise.all([
      trainingApi.listTasks(),
      assignmentApi.listAssignments().catch(() => []),
    ])
    tasks.value = t as Task[]
    assignments.value = a
  } catch (e) { ElMessage.error(errMsg(e)) } finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <div class="home" v-loading="loading">
    <div class="hero">
      <div>
        <div class="hi">👩‍🏫 你好，{{ session.userName || '老师' }}</div>
        <div class="sub">教师工作台 · 发布实训、出题组卷、批改复核与成绩管理</div>
      </div>
      <div class="hero-act">
        <el-button size="small" @click="load">刷新</el-button>
        <el-button size="small" type="primary" @click="router.push('/teacher/tasks')">+ 发布任务</el-button>
      </div>
    </div>

    <div class="stats">
      <div class="stat" @click="router.push('/teacher/tasks')"><div class="ic">📋</div><div><div class="n">{{ stats.total }}</div><div class="t">已发布任务</div></div></div>
      <div class="stat" @click="router.push('/teacher/tasks')"><div class="ic">🛑</div><div><div class="n">{{ stats.exam }}</div><div class="t">考核任务</div></div></div>
      <div class="stat" @click="router.push('/teacher/assignments')"><div class="ic">📌</div><div><div class="n">{{ stats.assignCount }}</div><div class="t">域作业</div></div></div>
      <div class="stat" @click="router.push('/teacher/grading')"><div class="ic">📝</div><div><div class="n">{{ stats.submitted }}</div><div class="t">作业累计提交</div></div></div>
    </div>

    <el-card class="blk" shadow="never">
      <template #header><b>⚡ 快捷功能</b><span class="hint">常用教学操作，点卡片直达</span></template>
      <div class="acts">
        <div v-for="a in actions" :key="a.path" class="act" @click="router.push(a.path)">
          <span class="act-ic" :style="{ background: a.color }">{{ a.icon }}</span>
          <div class="act-main">
            <div class="act-l">{{ a.label }}</div>
            <div class="act-d">{{ a.desc }}</div>
          </div>
        </div>
      </div>
    </el-card>

    <div class="cols">
      <el-card class="blk" shadow="never">
        <template #header>
          <b>📋 最近发布的任务</b>
          <el-button size="small" style="float:right" @click="router.push('/teacher/tasks')">全部</el-button>
        </template>
        <el-table v-if="recentTasks.length" :data="recentTasks" size="small" stripe>
          <el-table-column prop="title" label="任务标题" min-width="180" show-overflow-tooltip />
          <el-table-column label="行业" width="76"><template #default="{ row }">{{ industryLabel[row.industry] ?? row.industry }}</template></el-table-column>
          <el-table-column label="模式" width="72">
            <template #default="{ row }"><el-tag size="small" :type="row.mode === 'EXAM' ? 'danger' : 'warning'">{{ row.mode === 'EXAM' ? '考核' : '练习' }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="period" label="期间" width="92" />
          <el-table-column label="操作" width="120">
            <template #default>
              <el-button size="small" link type="primary" @click="router.push('/teacher/grading')">批改</el-button>
              <el-button size="small" link @click="router.push('/teacher/stats')">统计</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else description="还没有发布任务" :image-size="56" />
      </el-card>

      <el-card class="blk" shadow="never">
        <template #header>
          <b>📌 最近域作业</b>
          <el-button size="small" style="float:right" @click="router.push('/teacher/assignments')">全部</el-button>
        </template>
        <el-table v-if="recentAssigns.length" :data="recentAssigns" size="small" stripe>
          <el-table-column prop="title" label="作业" min-width="160" show-overflow-tooltip />
          <el-table-column label="域" width="70"><template #default="{ row }"><el-tag size="small">{{ domainLabel[row.domain] ?? row.domain }}</el-tag></template></el-table-column>
          <el-table-column label="已交" width="64"><template #default="{ row }">{{ row.submissionCount }}</template></el-table-column>
          <el-table-column prop="period" label="期间" width="92" />
        </el-table>
        <el-empty v-else description="还没有域作业" :image-size="56" />
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.home { display: flex; flex-direction: column; gap: 14px; }
.hero { display: flex; justify-content: space-between; align-items: center; background: linear-gradient(90deg, #0f766e, #0891b2); color: #fff; border-radius: 12px; padding: 16px 20px; }
.hero .hi { font-size: 18px; font-weight: 700; }
.hero .sub { font-size: 12.5px; opacity: .92; margin-top: 4px; }
.hero-act :deep(.el-button) { --el-button-bg-color: rgba(255,255,255,.16); --el-button-border-color: rgba(255,255,255,.4); --el-button-text-color: #fff; }
.stats { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; }
.stat { display: flex; align-items: center; gap: 12px; background: #fff; border: 1px solid #e6ecf5; border-radius: 10px; padding: 14px 16px; cursor: pointer; transition: box-shadow .15s, transform .15s; }
.stat:hover { box-shadow: 0 3px 12px rgba(8,145,178,.14); transform: translateY(-1px); }
.stat .ic { font-size: 22px; }
.stat .n { font-size: 24px; font-weight: 800; color: #0f766e; line-height: 1.1; }
.stat .t { font-size: 12px; color: #7a8aa0; margin-top: 2px; }
.blk { border: 1px solid #e6ecf5; border-radius: 12px; }
.blk :deep(.el-card__header) { padding: 12px 16px; }
.hint { color: #94a3b8; font-size: 12px; margin-left: 10px; }
.acts { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 10px; }
.act { display: flex; align-items: center; gap: 11px; background: #f8fafd; border: 1px solid #e6ecf5; border-radius: 10px; padding: 12px 13px; cursor: pointer; transition: box-shadow .15s, transform .15s; }
.act:hover { box-shadow: 0 3px 12px rgba(37,99,201,.12); transform: translateY(-1px); }
.act-ic { width: 36px; height: 36px; border-radius: 9px; display: flex; align-items: center; justify-content: center; font-size: 18px; color: #fff; flex-shrink: 0; }
.act-l { font-weight: 600; color: #1f2d44; font-size: 13.5px; }
.act-d { font-size: 11.5px; color: #8a97ac; margin-top: 2px; }
.cols { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
@media (max-width: 1100px) { .cols { grid-template-columns: 1fr; } .stats { grid-template-columns: repeat(2, 1fr); } }
</style>
