<script setup lang="ts">
import { ref, onMounted, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { trainingApi } from '@/modules/training'

type Row = Awaited<ReturnType<typeof trainingApi.listTasks>>[number]
const rows = ref<Row[]>([])
const loading = ref(false)
const dialog = ref(false)
const form = reactive({ title: '', industry: 'MANUFACTURING', difficulty: '★★', period: '2026-03', mode: 'PRACTICE' })

const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }

async function load() {
  loading.value = true
  try { rows.value = await trainingApi.listTasks() } finally { loading.value = false }
}
async function submit() {
  if (!form.title.trim()) { ElMessage.warning('请填写任务标题'); return }
  await trainingApi.publishTask({ ...form })
  ElMessage.success('已发布')
  dialog.value = false
  form.title = ''
  load()
}
onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>实训任务发布</b>
      <el-button type="primary" size="small" style="float:right" @click="dialog = true">+ 发布任务</el-button>
    </template>
    <el-table :data="rows" stripe>
      <el-table-column prop="id" label="#" width="70" />
      <el-table-column prop="title" label="任务标题" min-width="220" />
      <el-table-column label="行业" width="90">
        <template #default="{ row }">{{ industryLabel[row.industry] ?? row.industry }}</template>
      </el-table-column>
      <el-table-column prop="difficulty" label="难度" width="90" />
      <el-table-column prop="period" label="期间" width="100" />
      <el-table-column label="模式" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.mode === 'EXAM' ? 'danger' : 'warning'">
            {{ row.mode === 'EXAM' ? '考核' : '练习' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100" />
    </el-table>
    <el-empty v-if="!loading && rows.length === 0" description="还没有任务，点右上发布" />

    <el-dialog v-model="dialog" title="发布实训任务" width="460px">
      <el-form label-width="72px">
        <el-form-item label="标题"><el-input v-model="form.title" placeholder="如：工业企业会计综合实训(3月)" /></el-form-item>
        <el-form-item label="行业">
          <el-select v-model="form.industry">
            <el-option label="工业" value="MANUFACTURING" />
            <el-option label="商业" value="COMMERCE" />
            <el-option label="服务业" value="SERVICE" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度"><el-input v-model="form.difficulty" /></el-form-item>
        <el-form-item label="期间"><el-input v-model="form.period" placeholder="2026-03" /></el-form-item>
        <el-form-item label="模式">
          <el-radio-group v-model="form.mode">
            <el-radio-button label="PRACTICE">练习</el-radio-button>
            <el-radio-button label="EXAM">考核</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="submit">发布</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>
