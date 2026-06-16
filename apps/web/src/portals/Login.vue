<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore, type Role } from '@/stores/session'

const router = useRouter()
const session = useSessionStore()
const username = ref('')
const password = ref('')
const loading = ref(false)

async function doLogin(u: string, p: string) {
  if (!u || !p) { ElMessage.warning('请输入账号和密码'); return }
  loading.value = true
  try {
    await session.login(u, p)
    router.push(session.homePath)
  } catch (e) {
    ElMessage.error('登录失败：账号或密码错误')
  } finally { loading.value = false }
}

// Demo 快捷登录：调用真实 /api/auth/login（种子账号，统一口令 finlab123）。
const DEMO: Record<Role, string> = { STUDENT: 'student', TEACHER: 'teacher', ADMIN: 'admin' }
function demoLogin(role: Role) { doLogin(DEMO[role], 'finlab123') }

const apiBase = import.meta.env.VITE_API_BASE ?? '(代理 /api → 后端)'
</script>

<template>
  <div class="login-page">
    <div class="card">
      <section class="intro">
        <h1>📘 财务综合实训平台</h1>
        <p>对标 网中网 · 用友 · 金蝶</p>
        <ul>
          <li>全科目会计核算实训（建账→记账→报表）</li>
          <li>辅助核算 · 期末结转 · 三大报表</li>
          <li>自动判分 · 业财数据闭环</li>
        </ul>
        <div class="env">环境 dev ｜ 接口：{{ apiBase }}</div>
      </section>

      <section class="form">
        <h2>登录</h2>
        <el-input v-model="username" placeholder="账号" style="margin-bottom:10px" @keyup.enter="doLogin(username, password)" />
        <el-input v-model="password" type="password" placeholder="密码" show-password style="margin-bottom:10px"
                  @keyup.enter="doLogin(username, password)" />
        <el-button type="primary" :loading="loading" style="width:100%" @click="doLogin(username, password)">登录</el-button>

        <el-divider>或 Demo 快捷进入</el-divider>
        <div class="demo">
          <el-button :loading="loading" @click="demoLogin('STUDENT')">👨‍🎓 学生</el-button>
          <el-button :loading="loading" @click="demoLogin('TEACHER')">👩‍🏫 教师</el-button>
          <el-button :loading="loading" @click="demoLogin('ADMIN')">⚙️ 管理员</el-button>
        </div>
        <p class="hint">种子账号 admin / teacher / student，口令 finlab123（真 JWT 登录）</p>
      </section>
    </div>
  </div>
</template>

<style scoped>
.login-page { min-height: 100vh; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, var(--brand, #1f5fc4), var(--brand-2, #0e9f6e)); }
.card { display: flex; width: 760px; background: #fff; border-radius: 16px; overflow: hidden;
  box-shadow: 0 20px 60px rgba(0,0,0,.25); }
.intro { flex: 1; padding: 36px; background: #f7faff; }
.intro h1 { margin: 0 0 6px; font-size: 22px; color: var(--ink, #1a2233); }
.intro p { color: #5a6678; margin: 0 0 16px; }
.intro ul { color: #46546b; font-size: 14px; padding-left: 18px; line-height: 1.9; }
.env { margin-top: 18px; font-size: 12px; color: #8a99b0; }
.form { width: 320px; padding: 36px 28px; }
.form h2 { margin: 0 0 18px; }
.demo { display: flex; gap: 8px; }
.demo .el-button { flex: 1; margin: 0; }
.hint { margin-top: 12px; font-size: 12px; color: #8a99b0; text-align: center; }
</style>
