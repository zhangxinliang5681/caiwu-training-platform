<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { adminUserApi, type AdminUserView, type CreateUserRequest } from '@/modules/iam'

const rows = ref<AdminUserView[]>([])
const loading = ref(false)

const roleLabel: Record<string, string> = { STUDENT: '学生', TEACHER: '教师', ADMIN: '管理员' }
const POSTS = [
  { v: 'PREPARER', l: '制单' }, { v: 'AUDITOR', l: '审核' }, { v: 'BOOKKEEPER', l: '记账' },
  { v: 'CASHIER', l: '出纳' }, { v: 'CHIEF', l: '会计主管' },
]
const postLabel = (p: string) => POSTS.find(x => x.v === p)?.l ?? p

async function load() {
  loading.value = true
  try { rows.value = await adminUserApi.listUsers() } finally { loading.value = false }
}

// 新建用户
const newDlg = ref(false)
const saving = ref(false)
const form = reactive<CreateUserRequest>({ username: '', displayName: '', role: 'STUDENT', password: 'finlab123', posts: [] })
function openNew() { Object.assign(form, { username: '', displayName: '', role: 'STUDENT', password: 'finlab123', posts: [] }); newDlg.value = true }
async function create() {
  if (!form.username?.trim()) { ElMessage.warning('请填账号'); return }
  saving.value = true
  try { await adminUserApi.createUser({ ...form }); ElMessage.success('用户已创建'); newDlg.value = false; load() }
  catch (e) { ElMessage.error(extractMsg(e)) } finally { saving.value = false }
}

// 分配岗位
const postDlg = ref(false)
const editing = ref<AdminUserView | null>(null)
const editPosts = ref<string[]>([])
function openPosts(row: AdminUserView) { editing.value = row; editPosts.value = [...(row.posts ?? [])]; postDlg.value = true }
async function savePosts() {
  if (!editing.value?.id) return
  try {
    await adminUserApi.assignPosts(editing.value.id, editPosts.value)
    ElMessage.success('岗位已更新')
    postDlg.value = false
    load()
  } catch (e) { ElMessage.error(extractMsg(e)) }  // 不相容职务分离冲突在此提示
}

// 后端 BusinessException → {code,message}
function extractMsg(e: unknown): string {
  const m = (e as { message?: string })?.message
  return m || (typeof e === 'string' ? e : '操作失败')
}
onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>用户管理</b>
      <span style="color:#909399;font-size:12px;margin-left:10px">岗位分配遵循「不相容职务分离」（出纳↔记账/审核/主管、制单↔审核、记账↔审核）</span>
      <el-button type="primary" size="small" style="float:right" @click="openNew">+ 新建用户</el-button>
    </template>
    <el-table :data="rows" stripe>
      <el-table-column prop="id" label="#" width="120" />
      <el-table-column prop="username" label="账号" width="140" />
      <el-table-column prop="displayName" label="姓名" min-width="140" />
      <el-table-column label="角色" width="90"><template #default="{ row }">{{ roleLabel[row.role] ?? row.role }}</template></el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }"><el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">{{ row.status === 'ACTIVE' ? '启用' : row.status }}</el-tag></template>
      </el-table-column>
      <el-table-column label="岗位" min-width="200">
        <template #default="{ row }">
          <el-tag v-for="p in (row.posts ?? [])" :key="p" size="small" style="margin-right:4px">{{ postLabel(p) }}</el-tag>
          <span v-if="!(row.posts ?? []).length" style="color:#bbb">—</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110"><template #default="{ row }"><el-button size="small" @click="openPosts(row)">分配岗位</el-button></template></el-table-column>
    </el-table>

    <!-- 新建用户 -->
    <el-dialog v-model="newDlg" title="新建用户" width="440px">
      <el-form label-width="72px">
        <el-form-item label="账号"><el-input v-model="form.username" placeholder="登录账号" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.displayName" placeholder="显示名" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.role"><el-option label="学生" value="STUDENT" /><el-option label="教师" value="TEACHER" /><el-option label="管理员" value="ADMIN" /></el-select>
        </el-form-item>
        <el-form-item label="初始口令"><el-input v-model="form.password" placeholder="默认 finlab123" /></el-form-item>
        <el-form-item label="岗位">
          <el-checkbox-group v-model="form.posts"><el-checkbox v-for="p in POSTS" :key="p.v" :label="p.v">{{ p.l }}</el-checkbox></el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="newDlg = false">取消</el-button><el-button type="primary" :loading="saving" @click="create">创建</el-button></template>
    </el-dialog>

    <!-- 分配岗位 -->
    <el-dialog v-model="postDlg" :title="`分配岗位 · ${editing?.displayName ?? ''}`" width="420px">
      <el-checkbox-group v-model="editPosts"><el-checkbox v-for="p in POSTS" :key="p.v" :label="p.v" border style="margin:4px">{{ p.l }}</el-checkbox></el-checkbox-group>
      <el-alert type="info" :closable="false" style="margin-top:10px" title="冲突岗位组合保存时会被后端拒绝（不相容职务分离）。" />
      <template #footer><el-button @click="postDlg = false">取消</el-button><el-button type="primary" @click="savePosts">保存</el-button></template>
    </el-dialog>
  </el-card>
</template>
