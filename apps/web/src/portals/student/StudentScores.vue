<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { trainingApi } from '@/modules/training'
import { gradingApi, type GradingResultView } from '@/modules/grading'
import { errMsg } from '@/shared/utils/apiError'

type Row = Awaited<ReturnType<typeof trainingApi.listStudentTasks>>[number]
const rows = ref<Row[]>([])
const loading = ref(false)

const statusLabel: Record<string, string> = {
  NOT_STARTED: '未开始', IN_PROGRESS: '进行中', SUBMITTED: '已提交', GRADED: '已评分',
}
const lineTagType: Record<string, 'success' | 'danger' | 'info' | 'warning'> = { CORRECT: 'success', WRONG_AMOUNT: 'danger', WRONG_DIRECTION: 'danger', MISSING: 'info' }
const lineStatusLabel: Record<string, string> = { CORRECT: '正确', WRONG_AMOUNT: '金额错', WRONG_DIRECTION: '方向反', MISSING: '未填' }
const dirLabel = (d?: string) => (d === 'DEBIT' ? '借' : d === 'CREDIT' ? '贷' : '')
const money = (n?: number) => (n ?? 0).toFixed(2)

const drawer = ref(false)
const detail = ref<GradingResultView | null>(null)
const detailTitle = ref('')

async function load() {
  loading.value = true
  try { rows.value = await trainingApi.listStudentTasks() } finally { loading.value = false }
}
async function viewResult(row: Row) {
  if (!row.studentTaskId) return
  try {
    detail.value = await gradingApi.getResult(row.studentTaskId)
    if (!detail.value) { ElMessage.info('该任务尚未判分'); return }
    detailTitle.value = row.title ?? ''
    drawer.value = true
  } catch (e) { ElMessage.error(errMsg(e)) }
}
onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>我的成绩</b>
      <el-button size="small" style="float:right" @click="load">刷新</el-button>
    </template>
    <el-table :data="rows" stripe>
      <el-table-column prop="title" label="实训任务" min-width="220" />
      <el-table-column prop="period" label="期间" width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">{{ statusLabel[row.status] ?? row.status }}</template>
      </el-table-column>
      <el-table-column label="得分" width="90">
        <template #default="{ row }">
          <el-tag v-if="row.score != null" :type="row.score >= 60 ? 'success' : 'danger'">{{ row.score }} 分</el-tag>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button size="small" :disabled="row.status !== 'GRADED'" @click="viewResult(row as Row)">查看判分</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && rows.length === 0" description="暂无成绩（完成实训并提交判分后出现）" />

    <el-drawer v-model="drawer" :title="`判分详情 · ${detailTitle}`" size="60%">
      <div v-if="detail">
        <div style="display:flex;align-items:center;gap:12px;margin-bottom:12px">
          <el-tag :type="(detail.score ?? 0) >= 60 ? 'success' : 'danger'" size="large" effect="dark"
                  style="font-size:20px;padding:6px 14px">{{ detail.score }} 分</el-tag>
          <span style="color:#5a6678">得分权重 {{ detail.earnedWeight }} / {{ detail.totalWeight }}</span>
        </div>
        <el-table :data="detail.lines" size="small" border>
          <el-table-column prop="accountCode" label="科目" width="80" />
          <el-table-column prop="accountName" label="名称" min-width="120" />
          <el-table-column label="应在方向" width="80" align="center">
            <template #default="{ row }">{{ dirLabel(row.expectedDirection) }}</template>
          </el-table-column>
          <el-table-column label="标准期末" align="right" width="110">
            <template #default="{ row }">{{ money(row.expectedClosing) }}</template>
          </el-table-column>
          <el-table-column label="你的期末" align="right" width="110">
            <template #default="{ row }">{{ row.actualClosing == null ? '—' : money(row.actualClosing) }}</template>
          </el-table-column>
          <el-table-column label="结论" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="lineTagType[row.status]" size="small">{{ lineStatusLabel[row.status] ?? row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="message" label="说明（错误定位）" min-width="200" />
        </el-table>
      </div>
    </el-drawer>
  </el-card>
</template>
