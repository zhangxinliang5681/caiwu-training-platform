<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { courseApi, type CourseView } from '@/modules/teaching'
import { errMsg } from '@/shared/utils/apiError'

// 课程管理（教学组织）：管理员维护课程/班级。真实 CRUD（/api/admin/courses）。
const rows = ref<CourseView[]>([])
const loading = ref(false)
const dialog = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({ code: '', name: '', term: '', teacherName: '', studentClass: '', description: '', status: 'ACTIVE' })

const statusMeta: Record<string, { label: string; type: 'success' | 'info' }> = {
  ACTIVE: { label: '进行中', type: 'success' },
  ARCHIVED: { label: '已归档', type: 'info' },
}

async function load() {
  loading.value = true
  try { rows.value = await courseApi.listCourses() } catch (e) { ElMessage.error(errMsg(e)) } finally { loading.value = false }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { code: '', name: '', term: '', teacherName: '', studentClass: '', description: '', status: 'ACTIVE' })
  dialog.value = true
}
function openEdit(row: CourseView) {
  editingId.value = row.id ?? null
  Object.assign(form, {
    code: row.code ?? '', name: row.name ?? '', term: row.term ?? '', teacherName: row.teacherName ?? '',
    studentClass: row.studentClass ?? '', description: row.description ?? '', status: row.status ?? 'ACTIVE',
  })
  dialog.value = true
}

async function submit() {
  if (!form.code.trim() || !form.name.trim()) { ElMessage.warning('课程编号与名称必填'); return }
  try {
    if (editingId.value == null) { await courseApi.createCourse({ ...form }); ElMessage.success('课程已创建') }
    else { await courseApi.updateCourse(editingId.value, { ...form }); ElMessage.success('课程已更新') }
    dialog.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e?.code === 'COURSE_CODE_DUPLICATE' ? '课程编号已存在' : (e?.message ?? errMsg(e)))
  }
}

async function remove(row: CourseView) {
  try {
    await ElMessageBox.confirm(`确认删除课程「${row.name}」？`, '删除课程', { type: 'warning' })
  } catch { return }
  try { await courseApi.deleteCourse(row.id!); ElMessage.success('已删除'); load() }
  catch (e) { ElMessage.error(errMsg(e)) }
}

onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>课程管理</b>
      <span style="color:#909399;font-size:12px;margin-left:10px">教学组织 · 课程 / 班级</span>
      <el-button type="primary" size="small" style="float:right" @click="openCreate">+ 新建课程</el-button>
    </template>

    <el-table :data="rows" stripe>
      <el-table-column prop="code" label="课程编号" width="120" />
      <el-table-column prop="name" label="课程名称" min-width="180" />
      <el-table-column prop="term" label="学期" width="110" />
      <el-table-column prop="teacherName" label="任课教师" width="120" />
      <el-table-column prop="studentClass" label="班级" width="130" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="(statusMeta[row.status] ?? statusMeta.ACTIVE).type">
            {{ (statusMeta[row.status] ?? statusMeta.ACTIVE).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="简介" min-width="160" show-overflow-tooltip />
      <el-table-column label="操作" width="130">
        <template #default="{ row }">
          <el-button size="small" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button size="small" link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && rows.length === 0" description="暂无课程，点右上新建" />

    <el-dialog v-model="dialog" :title="editingId == null ? '新建课程' : '编辑课程'" width="480px">
      <el-form label-width="84px">
        <el-form-item label="课程编号" required><el-input v-model="form.code" placeholder="如 FIN101" /></el-form-item>
        <el-form-item label="课程名称" required><el-input v-model="form.name" placeholder="如 基础会计" /></el-form-item>
        <el-form-item label="学期"><el-input v-model="form.term" placeholder="如 2026-春" /></el-form-item>
        <el-form-item label="任课教师"><el-input v-model="form.teacherName" /></el-form-item>
        <el-form-item label="班级"><el-input v-model="form.studentClass" placeholder="如 会计2401" /></el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio-button label="ACTIVE">进行中</el-radio-button>
            <el-radio-button label="ARCHIVED">已归档</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="简介"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="submit">{{ editingId == null ? '创建' : '保存' }}</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>
