<script setup lang="ts">
import { ref, computed, watch, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { auditApi, type AuditLogView } from '@/modules/iam'

// 操作日志（审计留痕）。读真实 audit_log：拦截器在每次写操作（POST/PUT/DELETE /api/**）后落库。
// 角色/结果/关键词走服务端过滤；日期区间前端过滤。

const ROLE_LABEL: Record<string, string> = { STUDENT: '学生', TEACHER: '教师', ADMIN: '管理员' }
const RESULT_META: Record<string, { label: string; type: 'success' | 'danger' | 'warning' }> = {
  OK: { label: '成功', type: 'success' },
  DENY: { label: '拒绝', type: 'danger' },
  FAIL: { label: '失败', type: 'warning' },
}

const kw = ref('')
const roleFilter = ref('')
const resultFilter = ref('')
const dateRange = ref<[string, string] | null>(null)
const loading = ref(false)
const logs = ref<AuditLogView[]>([])

async function load() {
  loading.value = true
  try {
    logs.value = await auditApi.listAuditLogs({
      role: roleFilter.value || undefined,
      result: resultFilter.value || undefined,
      kw: kw.value || undefined,
    })
  } catch (e: any) {
    ElMessage.error('加载操作日志失败：' + (e?.message ?? e))
  } finally {
    loading.value = false
  }
}

// 角色/结果/关键词改变 → 重新向服务端查询（关键词做轻量防抖）
let kwTimer: ReturnType<typeof setTimeout> | undefined
watch([roleFilter, resultFilter], load)
watch(kw, () => { clearTimeout(kwTimer); kwTimer = setTimeout(load, 300) })

// 日期区间在前端按 createdAt 过滤
const filtered = computed<AuditLogView[]>(() => {
  if (!dateRange.value) return logs.value
  const [start, end] = dateRange.value
  return logs.value.filter(r => {
    const d = (r.createdAt ?? '').slice(0, 10)
    return d >= start.slice(0, 10) && d <= end.slice(0, 10)
  })
})

// 前端内存分页
const page = ref(1)
const pageSize = 20
const paged = computed<AuditLogView[]>(() => filtered.value.slice((page.value - 1) * pageSize, page.value * pageSize))
// 任一过滤条件变化 → 回到第一页
watch([kw, roleFilter, resultFilter, dateRange], () => { page.value = 1 })

function fmtTime(s?: string) { return s ? s.replace('T', ' ').slice(0, 19) : '' }
function roleLabel(r?: string) { return r ? (ROLE_LABEL[r] ?? r) : '—' }
function resultMeta(r?: string) { return RESULT_META[r ?? ''] ?? { label: r ?? '—', type: 'info' as const } }

function reset() {
  kw.value = ''; roleFilter.value = ''; resultFilter.value = ''; dateRange.value = null
  load()
}

onMounted(load)
</script>

<template>
  <el-card>
    <template #header>
      <b>操作日志</b>
      <span style="color:#909399;font-size:12px;margin-left:10px">真实审计留痕 · 谁在何时对什么做了什么</span>
    </template>

    <el-alert type="info" :closable="false" show-icon style="margin-bottom:14px"
      title="真实审计留痕"
      description="系统对每次写操作（建账/记账/发布任务/维护标准答案/复核改分/分配岗位等）自动留痕：操作人、动作、对象、结果（成功/拒绝/失败）与来源 IP。仅管理员可查。" />

    <div class="filters">
      <el-input v-model="kw" placeholder="搜索 操作人/操作/对象" clearable style="width:240px" />
      <el-select v-model="roleFilter" placeholder="角色" clearable style="width:120px">
        <el-option label="学生" value="STUDENT" /><el-option label="教师" value="TEACHER" /><el-option label="管理员" value="ADMIN" />
      </el-select>
      <el-select v-model="resultFilter" placeholder="结果" clearable style="width:120px">
        <el-option label="成功" value="OK" /><el-option label="拒绝" value="DENY" /><el-option label="失败" value="FAIL" />
      </el-select>
      <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
        start-placeholder="起" end-placeholder="止" style="width:230px" />
      <el-button @click="reset">重置</el-button>
      <el-button type="primary" :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-table :data="paged" stripe v-loading="loading">
      <el-table-column label="时间" width="170"><template #default="{ row }">{{ fmtTime(row.createdAt) }}</template></el-table-column>
      <el-table-column prop="username" label="操作人" width="130" />
      <el-table-column label="角色" width="90">
        <template #default="{ row }"><el-tag size="small" effect="plain">{{ roleLabel(row.role) }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="action" label="操作" min-width="160" />
      <el-table-column prop="target" label="对象" min-width="220" show-overflow-tooltip />
      <el-table-column label="结果" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="resultMeta(row.result).type">{{ resultMeta(row.result).label }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="ip" label="IP" width="130" />
      <template #empty>暂无操作日志</template>
    </el-table>
    <el-pagination v-model:current-page="page" :page-size="pageSize" :total="filtered.length"
      layout="prev, pager, next, total" style="margin-top:12px;justify-content:flex-end" />
    <p class="foot">共 {{ filtered.length }} 条 · 按操作人 / 角色 / 结果 / 日期检索（最近 200 条）</p>
  </el-card>
</template>

<style scoped>
.filters { display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 12px; }
.foot { margin-top: 10px; font-size: 12px; color: var(--muted); }
</style>
