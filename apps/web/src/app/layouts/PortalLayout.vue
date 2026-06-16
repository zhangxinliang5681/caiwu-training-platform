<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useSessionStore } from '@/stores/session'
import { PORTALS, portalKeyToRole } from '@/app/menus'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()

const portalRole = computed(() => portalKeyToRole[route.path.split('/')[1]] ?? 'STUDENT')
const portal = computed(() => PORTALS[portalRole.value])
const isStudent = computed(() => portalRole.value === 'STUDENT')

function logout() {
  session.logout()
  router.push('/login')
}
</script>

<template>
  <el-container class="portal">
    <el-header class="topbar">
      <span class="logo">链</span>
      <span class="brand">
        <b>链友融</b>
        <i>财务综合实训平台</i>
      </span>
      <span class="portal-chip">{{ portal.title }}</span>
      <span class="sp" />
      <span v-if="isStudent && session.accountSetId" class="ctx-mini">
        账套 #{{ session.accountSetId }} · {{ session.period }}
      </span>
      <span class="user">
        <span class="avatar">{{ (session.userName || '用')[0] }}</span>
        {{ session.userName }}<em>{{ session.roleLabel }}</em>
      </span>
      <el-button size="small" text class="logout" @click="logout">退出</el-button>
    </el-header>

    <el-container>
      <el-aside width="208px" class="aside">
        <el-menu :default-active="route.path" router>
          <el-menu-item v-for="m in portal.menu" :key="m.path" :index="m.path">
            <span class="m-ico">{{ m.icon }}</span>{{ m.title }}
          </el-menu-item>
        </el-menu>
        <div class="aside-foot">© 2026 链友融</div>
      </el-aside>

      <el-main class="main">
        <div v-if="isStudent" class="context-bar">
          <span class="cb-label">实训上下文</span>
          <el-tag size="small" effect="plain">账套：{{ session.accountSetId ?? '未选' }}</el-tag>
          <el-tag size="small" effect="plain">期间：{{ session.period }}</el-tag>
          <el-tag size="small" effect="plain">岗位：{{ session.post ?? '—' }}</el-tag>
          <el-tag size="small" :type="session.trainingMode === 'EXAM' ? 'danger' : 'warning'">
            {{ session.trainingMode === 'EXAM' ? '考核模式' : '练习模式' }}
          </el-tag>
        </div>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.portal { height: 100vh; }
.topbar { display: flex; align-items: center; gap: 12px; padding: 0 18px;
  background: var(--brand-grad); color: #fff; box-shadow: var(--shadow-sm); }
.logo { width: 30px; height: 30px; border-radius: 8px; background: rgba(255,255,255,.18); border: 1px solid rgba(255,255,255,.35);
  display: flex; align-items: center; justify-content: center; font-weight: 800; font-size: 16px; }
.brand { display: flex; flex-direction: column; line-height: 1.15; }
.brand b { font-size: 16px; letter-spacing: 1px; }
.brand i { font-style: normal; font-size: 11px; opacity: .85; }
.portal-chip { background: rgba(255,255,255,.18); border: 1px solid rgba(255,255,255,.3); border-radius: 12px;
  padding: 2px 12px; font-size: 12.5px; margin-left: 6px; }
.sp { flex: 1; }
.ctx-mini { font-size: 12px; opacity: .9; }
.user { display: flex; align-items: center; gap: 7px; font-size: 13px; }
.user .avatar { width: 26px; height: 26px; border-radius: 50%; background: rgba(255,255,255,.22); border: 1px solid rgba(255,255,255,.35);
  display: flex; align-items: center; justify-content: center; font-size: 13px; }
.user em { font-style: normal; opacity: .8; font-size: 11.5px; margin-left: 3px; }
.topbar :deep(.logout.el-button) { color: #fff; opacity: .9; }
.topbar :deep(.logout.el-button:hover) { opacity: 1; }

.aside { background: #fbfcfe; border-right: 1px solid var(--line); display: flex; flex-direction: column; }
.aside :deep(.el-menu) { border-right: 0; background: transparent; padding: 10px 8px; flex: 1; }
.aside :deep(.el-menu-item) { border-radius: 10px; margin: 2px 0; height: 44px; color: var(--sub); }
.aside :deep(.el-menu-item.is-active) { background: var(--brand-soft); color: var(--brand); font-weight: 600; }
.aside :deep(.el-menu-item:hover) { background: #f0f4fb; }
.m-ico { margin-right: 8px; font-size: 15px; }
.aside-foot { padding: 12px 16px; font-size: 11px; color: var(--muted); border-top: 1px solid var(--line); }

.main { background: var(--bg); padding: 18px; }
.context-bar { display: flex; align-items: center; gap: 8px; margin-bottom: 14px; padding: 8px 12px;
  background: #fff; border: 1px solid var(--line); border-radius: 10px; box-shadow: var(--shadow-sm); }
.cb-label { font-size: 12px; color: var(--muted); margin-right: 2px; }
</style>
