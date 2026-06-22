<script setup lang="ts">
// S11 学生「我的作业」：教师指派的出纳/成本/纳税域作业统一列表 + 开始/继续（建账套+建域任务后进对应工作区）+ 实时得分。
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { assignmentApi } from '@/modules/assignment'
import { errMsg } from '@/shared/utils/apiError'

const router = useRouter()
const session = useSessionStore()
const rows = ref<assignmentApi.StudentAssignmentView[]>([])
const loading = ref(false)
const domainLabel = assignmentApi.DOMAIN_LABEL
const statusLabel = assignmentApi.ASSIGN_STATUS_LABEL

// 域 → 学生工作区路由（S11 三域全接通）。
const DOMAIN_ROUTE: Record<string, string> = { TAX: '/student/tax', COST: '/student/cost', CASHIER: '/student/cashier' }

async function load() {
  loading.value = true
  try { rows.value = await assignmentApi.myAssignments() }
  catch (e) { ElMessage.error(errMsg(e)) } finally { loading.value = false }
}

async function enter(row: assignmentApi.StudentAssignmentView) {
  const route = DOMAIN_ROUTE[row.domain]
  if (!route) { ElMessage.info(`${domainLabel[row.domain] ?? row.domain}域作业暂未接通（S11-2/3）`); return }
  loading.value = true
  try {
    const s = await assignmentApi.startAssignment(row.assignmentId)
    session.setContext({
      accountSetId: s.accountSetId, period: row.period,
      trainingMode: row.mode === 'EXAM' ? 'EXAM' : 'PRACTICE',
    })
    ElMessage.success(`进入${domainLabel[row.domain]}作业（账套 #${s.accountSetId}）`)
    router.push(`${route}?assignTask=${s.domainTaskId}&setId=${s.accountSetId}`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { loading.value = false }
}

onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>我的作业 · 教师指派</b>
      <el-button size="small" style="float:right" @click="load">刷新</el-button>
    </template>
    <el-table :data="rows" stripe>
      <el-table-column prop="title" label="作业" min-width="220" />
      <el-table-column label="域" width="80">
        <template #default="{ row }"><el-tag size="small">{{ domainLabel[row.domain] ?? row.domain }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="period" label="期间" width="100" />
      <el-table-column label="模式" width="80">
        <template #default="{ row }">
          <el-tag size="small" :type="row.mode === 'EXAM' ? 'danger' : 'warning'">{{ row.mode === 'EXAM' ? '考核' : '练习' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">{{ statusLabel[row.status] ?? row.status }}</template>
      </el-table-column>
      <el-table-column label="得分" width="80">
        <template #default="{ row }">
          <el-tag v-if="row.score != null" :type="row.score >= 60 ? 'success' : 'danger'">{{ row.score }}</el-tag>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110">
        <template #default="{ row }">
          <el-button size="small" type="primary" @click="enter(row as assignmentApi.StudentAssignmentView)">
            {{ row.status === 'NOT_STARTED' ? '开始' : '继续' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && rows.length === 0" description="暂无指派作业（教师发布后出现）" />
  </el-card>
</template>
