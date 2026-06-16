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
      <span class="brand">📘 财务综合实训平台</span>
      <span class="portal-title">{{ portal.title }}</span>
      <span class="sp" />
      <span v-if="isStudent && session.accountSetId" class="ctx-mini">
        账套 #{{ session.accountSetId }} · {{ session.period }}
      </span>
      <el-tag size="small" type="info">{{ session.userName }}（{{ session.roleLabel }}）</el-tag>
      <el-button size="small" text @click="logout">退出</el-button>
    </el-header>

    <el-container>
      <el-aside width="200px" class="aside">
        <el-menu :default-active="route.path" router>
          <el-menu-item v-for="m in portal.menu" :key="m.path" :index="m.path">
            <span style="margin-right:6px">{{ m.icon }}</span>{{ m.title }}
          </el-menu-item>
        </el-menu>
      </el-aside>

      <el-main class="main">
        <div v-if="isStudent" class="context-bar">
          <el-tag size="small">账套：{{ session.accountSetId ?? '未选' }}</el-tag>
          <el-tag size="small">期间：{{ session.period }}</el-tag>
          <el-tag size="small">岗位：{{ session.post ?? '—' }}</el-tag>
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
.topbar { display: flex; align-items: center; gap: 12px;
  background: linear-gradient(90deg, var(--brand, #1f5fc4), var(--brand-2, #0e9f6e)); color: #fff; }
.brand { font-weight: 700; }
.portal-title { opacity: .9; font-size: 14px; }
.sp { flex: 1; }
.ctx-mini { font-size: 12px; opacity: .9; }
.topbar :deep(.el-button) { color: #fff; }
.aside { background: #f7f9fc; border-right: 1px solid var(--line, #e3e8f0); }
.aside :deep(.el-menu) { border-right: 0; background: transparent; }
.main { background: var(--bg, #f5f7fb); }
.context-bar { display: flex; gap: 8px; margin-bottom: 12px; }
</style>
