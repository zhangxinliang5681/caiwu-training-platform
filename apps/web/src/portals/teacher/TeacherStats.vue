<script setup lang="ts">
import { ref, computed, watch, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { teachingApi, type TaskStatsView } from '@/modules/teaching'
import { assistantApi } from '@/modules/assistant'
import { errMsg } from '@/shared/utils/apiError'

type Row = Awaited<ReturnType<typeof teachingApi.progress>>[number]
const rows = ref<Row[]>([])
const loading = ref(false)
const stats = ref<TaskStatsView | null>(null)
const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }

// —— 前端关键字搜索 + 内存分页 ——
const kw = ref('')
const page = ref(1)
const pageSize = 10
const filtered = computed<Row[]>(() => {
  const q = kw.value.trim().toLowerCase()
  if (!q) return rows.value
  return rows.value.filter(r => {
    const hay = [
      r.title,
      industryLabel[r.industry ?? ''] ?? r.industry,
      r.mode === 'EXAM' ? '考核' : '练习',
    ].map(v => String(v ?? '').toLowerCase()).join(' ')
    return hay.includes(q)
  })
})
const paged = computed<Row[]>(() => filtered.value.slice((page.value - 1) * pageSize, page.value * pageSize))
watch(kw, () => { page.value = 1 })

// —— AI 学情分析（BizClaw，纯参考）——
const analysis = ref('')
const analyzing = ref(false)
async function analyze() {
  if (!stats.value?.taskId) return
  analyzing.value = true
  analysis.value = ''
  try { analysis.value = await assistantApi.analyzeClass(stats.value.taskId) }
  catch (e) { ElMessage.error(String(e instanceof Error ? e.message : e)) }
  finally { analyzing.value = false }
}

async function load() {
  loading.value = true
  try { rows.value = await teachingApi.progress() } finally { loading.value = false }
}
async function view(row: Row) {
  analysis.value = ''
  try { stats.value = await teachingApi.taskStats(row.taskId!) } catch (e) { ElMessage.error(errMsg(e)) }
}
const maxBucket = () => Math.max(1, ...(stats.value?.distribution ?? []).map(b => b.count ?? 0))
onMounted(load)
</script>

<template>
  <div>
    <el-card v-loading="loading">
      <template #header>
        <b>进度看板</b>
        <el-button size="small" style="float:right" @click="load">刷新</el-button>
      </template>
      <div style="margin-bottom:12px">
        <el-input v-model="kw" clearable placeholder="搜索 实训任务/行业/模式" style="width:220px" />
      </div>
      <el-table :data="paged" stripe @row-click="view">
        <el-table-column prop="title" label="实训任务" min-width="200" />
        <el-table-column label="行业" width="80"><template #default="{ row }">{{ industryLabel[row.industry] ?? row.industry }}</template></el-table-column>
        <el-table-column label="模式" width="80"><template #default="{ row }"><el-tag size="small" :type="row.mode === 'EXAM' ? 'danger' : 'warning'">{{ row.mode === 'EXAM' ? '考核' : '练习' }}</el-tag></template></el-table-column>
        <el-table-column prop="total" label="参与人数" width="100" />
        <el-table-column prop="graded" label="已评分" width="90" />
        <el-table-column label="平均分" width="90"><template #default="{ row }">{{ row.avgScore ?? '—' }}</template></el-table-column>
        <el-table-column label="操作" width="110"><template #default="{ row }"><el-button size="small" @click.stop="view(row)">查看统计</el-button></template></el-table-column>
      </el-table>
      <el-pagination v-model:current-page="page" :page-size="pageSize" :total="filtered.length"
        layout="prev, pager, next, total" style="margin-top:12px;justify-content:flex-end" />
      <el-empty v-if="!loading && rows.length === 0" description="暂无任务（发布后出现）" />
    </el-card>

    <el-card v-if="stats" style="margin-top:12px">
      <template #header>
        <b>成绩统计 · {{ stats.title }}</b>
        <el-button size="small" type="success" plain style="float:right" :loading="analyzing" @click="analyze">
          🤖 AI 学情分析
        </el-button>
      </template>
      <el-descriptions :column="4" border style="margin-bottom:14px">
        <el-descriptions-item label="参与人数">{{ stats.total }}</el-descriptions-item>
        <el-descriptions-item label="未开始">{{ stats.notStarted }}</el-descriptions-item>
        <el-descriptions-item label="进行中">{{ stats.inProgress }}</el-descriptions-item>
        <el-descriptions-item label="已评分">{{ stats.graded }}</el-descriptions-item>
        <el-descriptions-item label="平均分">{{ stats.avgScore ?? '—' }}</el-descriptions-item>
        <el-descriptions-item label="最高分">{{ stats.maxScore ?? '—' }}</el-descriptions-item>
        <el-descriptions-item label="最低分">{{ stats.minScore ?? '—' }}</el-descriptions-item>
        <el-descriptions-item label="及格率">
          {{ stats.graded ? Math.round((stats.distribution ?? []).filter(b => b.label !== '<60').reduce((s, b) => s + (b.count ?? 0), 0) / stats.graded * 100) + '%' : '—' }}
        </el-descriptions-item>
      </el-descriptions>
      <div class="dist">
        <div v-for="b in (stats.distribution ?? [])" :key="b.label" class="bar-row">
          <span class="bar-label">{{ b.label }}</span>
          <div class="bar-track"><div class="bar-fill" :style="{ width: ((b.count ?? 0) / maxBucket() * 100) + '%' }" /></div>
          <span class="bar-count">{{ b.count }} 人</span>
        </div>
      </div>
      <div v-if="analysis" class="ai-box">
        <div class="ai-h">🤖 BizClaw 学情分析<span class="ai-tag">AI 参考 · 不计入成绩</span></div>
        <div class="ai-text">{{ analysis }}</div>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.dist { display: flex; flex-direction: column; gap: 8px; }
.bar-row { display: flex; align-items: center; gap: 10px; font-size: 13px; }
.bar-label { width: 70px; color: #5a6678; text-align: right; }
.bar-track { flex: 1; height: 18px; background: #f0f3f8; border-radius: 4px; overflow: hidden; }
.bar-fill { height: 100%; background: linear-gradient(90deg, #1f5fc4, #0e9f6e); border-radius: 4px; min-width: 2px; }
.bar-count { width: 56px; color: #1a2233; }
.ai-box { margin-top: 14px; background: #f3f7fc; border: 1px solid #cfe0fb; border-radius: 8px; padding: 12px 14px; }
.ai-h { font-weight: 600; color: #1f5fc4; margin-bottom: 6px; display: flex; align-items: center; gap: 8px; }
.ai-tag { font-size: 11px; font-weight: 400; color: #8a5a00; background: #fff3d6; border-radius: 10px; padding: 1px 8px; }
.ai-text { font-size: 13px; line-height: 1.7; color: #2a3442; white-space: pre-wrap; }
</style>
