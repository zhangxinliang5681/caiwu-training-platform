<script setup lang="ts">
import { ref, onMounted, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { trainingApi } from '@/modules/training'

type Row = Awaited<ReturnType<typeof trainingApi.listTasks>>[number]
const rows = ref<Row[]>([])
const loading = ref(false)
const dialog = ref(false)
const form = reactive({
  title: '', industry: 'MANUFACTURING', difficulty: '★★', period: '2026-03', mode: 'PRACTICE',
  openAt: '' as string, closeAt: '' as string, durationMinutes: null as number | null,
  description: '' as string,
})

const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }

async function load() {
  loading.value = true
  try { rows.value = await trainingApi.listTasks() } finally { loading.value = false }
}
async function submit() {
  if (!form.title.trim()) { ElMessage.warning('请填写任务标题'); return }
  await trainingApi.publishTask({
    title: form.title, industry: form.industry, difficulty: form.difficulty,
    period: form.period, mode: form.mode,
    openAt: form.openAt || null, closeAt: form.closeAt || null,
    durationMinutes: form.mode === 'EXAM' ? form.durationMinutes : null,
    description: form.description.trim() || null,
  })
  ElMessage.success('已发布')
  dialog.value = false
  form.title = ''; form.openAt = ''; form.closeAt = ''; form.durationMinutes = null; form.description = ''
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
        <el-form-item label="题目说明">
          <el-input v-model="form.description" type="textarea" :rows="3"
                    placeholder="学生进入实训后常驻可见，例：根据资料完成3月份建账、填制凭证、记账并编制报表。不填用系统按类型的标准说明。" />
        </el-form-item>
        <el-form-item label="期间"><el-input v-model="form.period" placeholder="2026-03" /></el-form-item>
        <el-form-item label="模式">
          <el-radio-group v-model="form.mode">
            <el-radio-button label="PRACTICE">练习</el-radio-button>
            <el-radio-button label="EXAM">考核</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="开放时间">
          <el-date-picker v-model="form.openAt" type="datetime" placeholder="不填=立即开放"
                          value-format="YYYY-MM-DDTHH:mm:ss" style="width:100%" />
        </el-form-item>
        <el-form-item label="截止时间">
          <el-date-picker v-model="form.closeAt" type="datetime" placeholder="不填=不截止"
                          value-format="YYYY-MM-DDTHH:mm:ss" style="width:100%" />
        </el-form-item>
        <el-form-item v-if="form.mode === 'EXAM'" label="考试时长">
          <el-input-number v-model="form.durationMinutes" :min="1" :max="600" placeholder="分钟" />
          <span style="margin-left:8px;color:#999">分钟（不填用默认 45 分钟）</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="submit">发布</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>
