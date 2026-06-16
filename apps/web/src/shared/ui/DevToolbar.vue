<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useSessionStore, type Role } from '@/stores/session'

const isDev = import.meta.env.DEV
const open = ref(false)
const session = useSessionStore()
const router = useRouter()
const apiBase = import.meta.env.VITE_API_BASE ?? '/api(proxy)'
const swagger = 'http://localhost:8888/swagger-ui/index.html'

// 真 JWT 登录（种子账号，口令 finlab123）
const DEMO: Record<Role, string> = { STUDENT: 'student', TEACHER: 'teacher', ADMIN: 'admin' }
async function switchRole(role: Role) {
  await session.login(DEMO[role], 'finlab123')
  router.push(session.homePath)
}
function reset() {
  localStorage.clear()
  location.href = '/login'
}
</script>

<template>
  <div v-if="isDev" class="devbar">
    <button class="toggle" @click="open = !open">🛠 DEV{{ open ? ' ▾' : ' ▸' }}</button>
    <div v-if="open" class="panel">
      <span class="chip">role: <b>{{ session.role ?? '未登录' }}</b></span>
      <span class="chip">账套: {{ session.accountSetId ?? '—' }}</span>
      <span class="chip">期间: {{ session.period }}</span>
      <span class="chip">岗位: {{ session.post ?? '—' }}</span>
      <span class="chip">模式: {{ session.trainingMode }}</span>
      <span class="chip">api: {{ apiBase }}</span>
      <span class="sep">切角色</span>
      <button @click="switchRole('STUDENT')">学生</button>
      <button @click="switchRole('TEACHER')">教师</button>
      <button @click="switchRole('ADMIN')">管理员</button>
      <a :href="swagger" target="_blank">Swagger</a>
      <button class="warn" @click="reset">清空状态</button>
    </div>
  </div>
</template>

<style scoped>
.devbar { position: fixed; right: 12px; bottom: 12px; z-index: 9999; font-size: 12px; }
.toggle { background: #1f2937; color: #9fe; border: 0; border-radius: 16px; padding: 4px 12px; cursor: pointer; }
.panel { margin-top: 6px; background: #111827; color: #cbd5e1; border-radius: 10px; padding: 8px 10px;
  display: flex; flex-wrap: wrap; gap: 6px; align-items: center; max-width: 520px; box-shadow: 0 8px 24px rgba(0,0,0,.3); }
.chip { background: #1f2937; border-radius: 6px; padding: 2px 8px; }
.chip b { color: #7fd7ff; }
.sep { color: #6b7280; margin-left: 6px; }
.panel button, .panel a { background: #2563eb; color: #fff; border: 0; border-radius: 6px;
  padding: 3px 10px; cursor: pointer; text-decoration: none; font-size: 12px; }
.panel button.warn { background: #b91c1c; }
</style>
