<script setup lang="ts">
import { ref, computed, watch, onMounted } from 'vue'
import { catalogApi } from '@/modules/accounting'
import { errMsg } from '@/shared/utils/apiError'

type Row = Awaited<ReturnType<typeof catalogApi.listAccountSets>>[number]
const rows = ref<Row[]>([])
const loading = ref(false)
const err = ref('')

const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }
const statusType: Record<string, 'info' | 'success' | 'warning'> = { BUILDING: 'info', ACTIVE: 'success', CLOSED: 'warning' }

// —— 前端关键字搜索 + 内存分页 ——
const kw = ref('')
const page = ref(1)
const pageSize = 10
const filtered = computed<Row[]>(() => {
  const q = kw.value.trim().toLowerCase()
  if (!q) return rows.value
  return rows.value.filter(r => {
    const hay = [
      r.studentId,
      r.period,
      industryLabel[r.industry ?? ''] ?? r.industry,
      r.status,
    ].map(v => String(v ?? '').toLowerCase()).join(' ')
    return hay.includes(q)
  })
})
const paged = computed<Row[]>(() => filtered.value.slice((page.value - 1) * pageSize, page.value * pageSize))
watch(kw, () => { page.value = 1 })

async function load() {
  loading.value = true; err.value = ''
  try { rows.value = await catalogApi.listAccountSets() } catch (e) { err.value = errMsg(e) } finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>账套管理</b>
      <el-button size="small" style="float:right" @click="load">刷新</el-button>
    </template>
    <div style="margin-bottom:12px">
      <el-input v-model="kw" clearable placeholder="搜索 学生/期间/行业/状态" style="width:220px" />
    </div>
    <el-table :data="paged" stripe>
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
    <el-pagination v-model:current-page="page" :page-size="pageSize" :total="filtered.length"
      layout="prev, pager, next, total" style="margin-top:12px;justify-content:flex-end" />
    <el-empty v-if="!loading && rows.length === 0" description="暂无账套（学生建账后出现）" />
    <p v-if="err" style="color:#dc2626">{{ err }}</p>
  </el-card>
</template>
