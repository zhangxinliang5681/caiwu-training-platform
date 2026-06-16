<script setup lang="ts">
import { ref, computed } from 'vue'

// 操作日志（审计留痕）。当前为读侧设计稿：示例数据展示版式与字段，
// 集中审计后端接入后替换为真实留痕（业务表已记 created/updated by/at）。
interface LogRow { time: string; user: string; role: string; action: string; target: string; result: 'OK' | 'DENY'; ip: string }

const DEMO_LOGS: LogRow[] = [
  { time: '2026-03-01 09:12:04', user: '张老师', role: '教师', action: '发布实训任务', target: '工业企业会计综合实训(3月)', result: 'OK', ip: '10.0.0.12' },
  { time: '2026-03-01 09:18:33', user: '张老师', role: '教师', action: '维护标准答案', target: '任务 #1（6 个考点）', result: 'OK', ip: '10.0.0.12' },
  { time: '2026-03-01 10:05:21', user: '2023310101', role: '学生', action: '记账过账', target: '凭证 记-0003', result: 'OK', ip: '10.0.2.31' },
  { time: '2026-03-01 10:06:09', user: '2023310101', role: '学生', action: '提交判分', target: '任务 #1（得分 100）', result: 'OK', ip: '10.0.2.31' },
  { time: '2026-03-01 11:20:47', user: '张老师', role: '教师', action: '复核改分 → 85', target: '学生作答 #5', result: 'OK', ip: '10.0.0.12' },
  { time: '2026-03-01 14:30:15', user: 'admin', role: '管理员', action: '分配岗位（出纳+记账）', target: '用户 cashier01', result: 'DENY', ip: '10.0.0.2' },
  { time: '2026-03-01 14:31:02', user: 'admin', role: '管理员', action: '分配岗位（制单+记账）', target: '用户 cashier01', result: 'OK', ip: '10.0.0.2' },
]

const kw = ref('')
const roleFilter = ref('')
const resultFilter = ref('')
const dateRange = ref<[string, string] | null>(null)

const rows = computed(() => DEMO_LOGS.filter(r =>
  (!kw.value || (r.user + r.action + r.target).includes(kw.value))
  && (!roleFilter.value || r.role === roleFilter.value)
  && (!resultFilter.value || r.result === resultFilter.value)))

function reset() { kw.value = ''; roleFilter.value = ''; resultFilter.value = ''; dateRange.value = null }
</script>

<template>
  <el-card>
    <template #header>
      <b>操作日志</b>
      <span style="color:#909399;font-size:12px;margin-left:10px">审计留痕 · 谁在何时对什么做了什么</span>
    </template>

    <el-alert type="info" :closable="false" show-icon style="margin-bottom:14px"
      title="读侧设计稿（示例数据）"
      description="下表为版式与字段示例。业务表已记录 created/updated by·at 留痕字段；集中操作审计日志将在后端审计模块接入后替换为真实数据。" />

    <div class="filters">
      <el-input v-model="kw" placeholder="搜索 操作人/操作/对象" clearable style="width:240px" />
      <el-select v-model="roleFilter" placeholder="角色" clearable style="width:120px">
        <el-option label="学生" value="学生" /><el-option label="教师" value="教师" /><el-option label="管理员" value="管理员" />
      </el-select>
      <el-select v-model="resultFilter" placeholder="结果" clearable style="width:120px">
        <el-option label="成功" value="OK" /><el-option label="拒绝" value="DENY" />
      </el-select>
      <el-date-picker v-model="dateRange" type="daterange" start-placeholder="起" end-placeholder="止" style="width:230px" />
      <el-button @click="reset">重置</el-button>
    </div>

    <el-table :data="rows" stripe>
      <el-table-column prop="time" label="时间" width="170" />
      <el-table-column prop="user" label="操作人" width="130" />
      <el-table-column label="角色" width="90">
        <template #default="{ row }"><el-tag size="small" effect="plain">{{ row.role }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="action" label="操作" min-width="180" />
      <el-table-column prop="target" label="对象" min-width="200" />
      <el-table-column label="结果" width="150">
        <template #default="{ row }">
          <el-tag size="small" :type="row.result === 'OK' ? 'success' : 'danger'">
            {{ row.result === 'OK' ? '成功' : '拒绝·不相容职务分离' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="ip" label="IP" width="120" />
    </el-table>
    <p class="foot">共 {{ rows.length }} 条示例 · 真实留痕将支持按操作人 / 时间 / 类型 / 结果 检索与导出</p>
  </el-card>
</template>

<style scoped>
.filters { display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 12px; }
.foot { margin-top: 10px; font-size: 12px; color: var(--muted); }
</style>
