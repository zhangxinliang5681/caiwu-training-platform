<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { trainingApi } from '@/modules/training'

const router = useRouter()
const session = useSessionStore()
type Row = Awaited<ReturnType<typeof trainingApi.listStudentTasks>>[number]
const rows = ref<Row[]>([])
const loading = ref(false)

const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }
const statusLabel: Record<string, string> = {
  NOT_STARTED: '未开始', IN_PROGRESS: '进行中', SUBMITTED: '已提交', GRADED: '已评分',
}

async function load() {
  loading.value = true
  try { rows.value = await trainingApi.listStudentTasks() } finally { loading.value = false }
}

async function enter(row: Row) {
  try {
    const r = await trainingApi.startTask(row.taskId!)
    session.setContext({
      accountSetId: r!.id ?? null, taskId: row.taskId ?? null, period: row.period ?? session.period,
      trainingMode: row.mode === 'EXAM' ? 'EXAM' : 'PRACTICE',
    })
    ElMessage.success(`进入实训（账套 #${r!.id}）`)
    router.push('/student/workspace')
  } catch (e) { ElMessage.error(String(e)) }
}
onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>学生工作台 · 待做实训</b>
      <el-button size="small" style="float:right" @click="load">刷新</el-button>
      <el-button size="small" type="success" plain style="float:right;margin-right:8px" @click="router.push('/student/cashier')">出纳实训</el-button>
    </template>
    <el-table :data="rows" stripe>
      <el-table-column prop="title" label="实训任务" min-width="220" />
      <el-table-column label="行业" width="90">
        <template #default="{ row }">{{ industryLabel[row.industry] ?? row.industry }}</template>
      </el-table-column>
      <el-table-column label="模式" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.mode === 'EXAM' ? 'danger' : 'warning'">
            {{ row.mode === 'EXAM' ? '考核' : '练习' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="period" label="期间" width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">{{ statusLabel[row.status] ?? row.status }}</template>
      </el-table-column>
      <el-table-column prop="score" label="得分" width="80" />
      <el-table-column label="操作" width="110">
        <template #default="{ row }">
          <el-button size="small" type="primary" @click="enter(row)">
            {{ row.status === 'NOT_STARTED' ? '开始' : '继续' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && rows.length === 0" description="暂无实训任务（教师发布后出现）" />
  </el-card>
</template>
