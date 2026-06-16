<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { catalogApi } from '@/modules/accounting'

type Row = Awaited<ReturnType<typeof catalogApi.listAccountSets>>[number]
const rows = ref<Row[]>([])
const loading = ref(false)
const err = ref('')

const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }
const statusType: Record<string, 'info' | 'success' | 'warning'> = { BUILDING: 'info', ACTIVE: 'success', CLOSED: 'warning' }

async function load() {
  loading.value = true; err.value = ''
  try { rows.value = await catalogApi.listAccountSets() } catch (e) { err.value = String(e) } finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>账套管理</b>
      <el-button size="small" style="float:right" @click="load">刷新</el-button>
    </template>
    <el-table :data="rows" stripe>
      <el-table-column prop="id" label="账套号" width="90" />
      <el-table-column prop="studentId" label="学生" width="120" />
      <el-table-column label="行业" width="100">
        <template #default="{ row }">{{ industryLabel[row.industry] ?? row.industry }}</template>
      </el-table-column>
      <el-table-column prop="period" label="期间" width="110" />
      <el-table-column label="状态" width="120">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType[row.status] ?? 'info'">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && rows.length === 0" description="暂无账套（学生建账后出现）" />
    <p v-if="err" style="color:#dc2626">{{ err }}</p>
  </el-card>
</template>
