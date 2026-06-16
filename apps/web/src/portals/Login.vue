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
  } catch {
    ElMessage.error('登录失败：账号或密码错误')
  } finally { loading.value = false }
}

// Demo 快捷登录：调用真实 /api/auth/login（种子账号，统一口令 finlab123）。
const DEMO: Record<Role, string> = { STUDENT: 'student', TEACHER: 'teacher', ADMIN: 'admin' }
function demoLogin(role: Role) { doLogin(DEMO[role], 'finlab123') }

const year = 2026
</script>

<template>
  <div class="login-page">
    <div class="card">
      <!-- 品牌面板 -->
      <section class="brand-pane">
        <div class="brand-top">
          <div class="logo">链</div>
          <div class="brand-name">
            <div class="company">链友融</div>
            <div class="system">财务综合实训平台</div>
          </div>
        </div>
        <p class="slogan">业财一体 · 全科目会计实训云平台</p>
        <p class="bench">对标 网中网 · 用友 · 金蝶</p>
        <ul class="features">
          <li><span class="dot" />全流程会计核算实训（建账 → 记账 → 报表）</li>
          <li><span class="dot" />辅助核算 · 期末结转 · 三大报表</li>
          <li><span class="dot" />自动判分 · 教师题库与成绩看板</li>
          <li><span class="dot" />岗位 RBAC · 不相容职务分离内控</li>
        </ul>
        <div class="brand-foot">© {{ year }} 链友融 · 职业院校财会专业综合实训解决方案</div>
      </section>

      <!-- 登录面板 -->
      <section class="form-pane">
        <h2>欢迎登录</h2>
        <p class="sub">请输入账号密码，或使用下方演示入口快速体验</p>

        <div class="field">
          <span class="ico">👤</span>
          <input v-model="username" placeholder="账号" @keyup.enter="doLogin(username, password)" />
        </div>
        <div class="field">
          <span class="ico">🔒</span>
          <input v-model="password" type="password" placeholder="密码" @keyup.enter="doLogin(username, password)" />
        </div>
        <el-button type="primary" :loading="loading" class="login-btn" @click="doLogin(username, password)">登 录</el-button>

        <el-divider><span class="div-txt">演示快捷入口</span></el-divider>
        <div class="demo">
          <button class="demo-btn student" :disabled="loading" @click="demoLogin('STUDENT')"><span>👨‍🎓</span>学生端</button>
          <button class="demo-btn teacher" :disabled="loading" @click="demoLogin('TEACHER')"><span>👩‍🏫</span>教师端</button>
          <button class="demo-btn admin" :disabled="loading" @click="demoLogin('ADMIN')"><span>⚙️</span>管理端</button>
        </div>
        <p class="hint">种子账号 admin / teacher / student，口令 finlab123（真 JWT 登录）</p>
      </section>
    </div>
  </div>
</template>

<style scoped>
.login-page { min-height: 100vh; display: flex; align-items: center; justify-content: center;
  background: radial-gradient(1200px 600px at 20% -10%, #2a6fd6 0%, transparent 60%), linear-gradient(120deg, #163e8c, #0e7a5a); padding: 24px; }
.card { display: flex; width: 880px; max-width: 100%; min-height: 520px; background: #fff; border-radius: 18px;
  overflow: hidden; box-shadow: var(--shadow-lg); }

/* 品牌面板 */
.brand-pane { width: 46%; padding: 40px 36px; color: #fff; position: relative;
  background: var(--brand-grad);
  background-image: radial-gradient(circle at 80% 15%, rgba(255,255,255,.14) 0, transparent 38%), var(--brand-grad); }
.brand-top { display: flex; align-items: center; gap: 14px; }
.logo { width: 46px; height: 46px; border-radius: 12px; background: rgba(255,255,255,.16); border: 1px solid rgba(255,255,255,.35);
  display: flex; align-items: center; justify-content: center; font-size: 24px; font-weight: 800; }
.company { font-size: 22px; font-weight: 800; letter-spacing: 2px; }
.system { font-size: 13px; opacity: .92; margin-top: 2px; }
.slogan { margin: 28px 0 4px; font-size: 16px; font-weight: 600; }
.bench { margin: 0 0 22px; font-size: 12.5px; opacity: .85; }
.features { list-style: none; padding: 0; margin: 0; font-size: 13.5px; line-height: 2.1; }
.features li { display: flex; align-items: center; gap: 9px; opacity: .96; }
.features .dot { width: 7px; height: 7px; border-radius: 50%; background: #ffd66b; flex: none; }
.brand-foot { position: absolute; left: 36px; right: 36px; bottom: 26px; font-size: 11.5px; opacity: .8; line-height: 1.6; }

/* 表单面板 */
.form-pane { flex: 1; padding: 48px 44px; }
.form-pane h2 { margin: 0 0 6px; font-size: 22px; color: var(--ink); }
.form-pane .sub { margin: 0 0 26px; font-size: 13px; color: var(--sub); }
.field { display: flex; align-items: center; gap: 8px; border: 1px solid var(--line); border-radius: 10px;
  padding: 0 12px; margin-bottom: 14px; transition: border-color .15s, box-shadow .15s; background: #fcfdff; }
.field:focus-within { border-color: var(--brand); box-shadow: 0 0 0 3px rgba(31,95,196,.12); }
.field .ico { font-size: 15px; opacity: .7; }
.field input { flex: 1; border: 0; outline: none; background: transparent; padding: 12px 4px; font-size: 14px; color: var(--ink); }
.login-btn { width: 100%; height: 42px; font-size: 15px; letter-spacing: 4px; border-radius: 10px; margin-top: 4px; }
.div-txt { color: var(--muted); font-size: 12px; }
.demo { display: flex; gap: 10px; }
.demo-btn { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 5px; padding: 12px 0;
  border: 1px solid var(--line); border-radius: 12px; background: #fff; cursor: pointer; font-size: 12.5px; color: var(--sub);
  transition: all .15s; }
.demo-btn span { font-size: 22px; }
.demo-btn:hover:not(:disabled) { border-color: var(--brand); color: var(--brand); transform: translateY(-2px); box-shadow: var(--shadow-sm); }
.demo-btn:disabled { opacity: .6; cursor: default; }
.hint { margin-top: 16px; font-size: 11.5px; color: var(--muted); text-align: center; }

@media (max-width: 720px) { .brand-pane { display: none; } .card { width: 420px; min-height: auto; } }
</style>
