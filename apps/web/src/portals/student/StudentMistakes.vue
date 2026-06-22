<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { trainingApi } from '@/modules/training'
import { gradingApi, type LineResultView } from '@/modules/grading'
import { errMsg } from '@/shared/utils/apiError'

const loading = ref(false)
interface MistakeRow extends LineResultView { taskTitle: string }
const rows = ref<MistakeRow[]>([])

const lineTagType: Record<string, 'success' | 'danger' | 'info' | 'warning'> = { WRONG_AMOUNT: 'danger', WRONG_DIRECTION: 'danger', MISSING: 'info' }
const lineStatusLabel: Record<string, string> = { WRONG_AMOUNT: '金额错', WRONG_DIRECTION: '方向反', MISSING: '未填' }
const dirLabel = (d?: string) => (d === 'DEBIT' ? '借' : d === 'CREDIT' ? '贷' : '')
const money = (n?: number) => (n ?? 0).toFixed(2)

async function load() {
  loading.value = true
  try {
    const tasks = await trainingApi.listStudentTasks()
    const graded = tasks.filter(t => t.status === 'GRADED' && t.studentTaskId)
    const results = await Promise.all(graded.map(t => gradingApi.getResult(t.studentTaskId!)))
    rows.value = graded.flatMap((t, i) =>
      (results[i]?.lines ?? [])
        .filter(l => l.status !== 'CORRECT')
        .map(l => ({ ...l, taskTitle: t.title ?? '' })))
  } catch (e) { ElMessage.error(errMsg(e)) } finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>错题本</b>
      <span style="color:#909399;font-size:12px;margin-left:10px">汇总各实训中未得分的科目，对照标准答案订正</span>
      <el-button size="small" style="float:right" @click="load">刷新</el-button>
    </template>
    <el-table :data="rows" stripe>
      <el-table-column prop="taskTitle" label="实训任务" min-width="180" />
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
    <el-empty v-if="!loading && rows.length === 0" description="暂无错题（完成实训判分后，未得分科目会汇总到这里）" />
  </el-card>
</template>
