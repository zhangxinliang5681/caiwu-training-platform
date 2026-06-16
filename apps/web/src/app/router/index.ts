import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useSessionStore } from '@/stores/session'
import { portalKeyToRole } from '@/app/menus'

const ph = (title: string) => ({ component: () => import('@/portals/common/PlaceholderView.vue'), meta: { title } })

const routes: RouteRecordRaw[] = [
  { path: '/login', component: () => import('@/portals/Login.vue') },

  {
    path: '/student',
    component: () => import('@/app/layouts/PortalLayout.vue'),
    children: [
      { path: '', component: () => import('@/portals/student/StudentHome.vue') },
      { path: 'workspace', component: () => import('@/portals/student/workspace/Workspace.vue') },
      { path: 'cashier', component: () => import('@/portals/student/workspace/CashierWorkspace.vue') },
      { path: 'scores', component: () => import('@/portals/student/StudentScores.vue') },
      { path: 'mistakes', component: () => import('@/portals/student/StudentMistakes.vue') },
    ],
  },
  {
    path: '/teacher',
    component: () => import('@/app/layouts/PortalLayout.vue'),
    children: [
      { path: '', component: () => import('@/portals/teacher/TeacherHome.vue') },
      { path: 'tasks', component: () => import('@/portals/teacher/TeacherTasks.vue') },
      { path: 'cases', component: () => import('@/portals/teacher/TeacherCases.vue') },
      { path: 'grading', component: () => import('@/portals/teacher/TeacherGrading.vue') },
      { path: 'stats', component: () => import('@/portals/teacher/TeacherStats.vue') },
    ],
  },
  {
    path: '/admin',
    component: () => import('@/app/layouts/PortalLayout.vue'),
    children: [
      { path: '', component: () => import('@/portals/admin/AdminHome.vue') },
      { path: 'users', component: () => import('@/portals/admin/AdminUsers.vue') },
      { path: 'account-sets', component: () => import('@/portals/admin/AdminAccountSets.vue') },
      { path: 'courses', ...ph('课程管理') },
      { path: 'templates', component: () => import('@/portals/admin/AdminTemplates.vue') },
      { path: 'logs', component: () => import('@/portals/admin/AdminLogs.vue') },
    ],
  },

  { path: '/', redirect: '/login' },
  { path: '/:pathMatch(.*)*', redirect: '/login' },
]

export const router = createRouter({ history: createWebHistory(), routes })

// 守卫：未登录回登录页；进错端跳回自己的端。
router.beforeEach((to) => {
  const s = useSessionStore()
  if (to.path === '/login') return s.isLoggedIn ? s.homePath : true
  if (!s.isLoggedIn) return '/login'
  const portalKey = to.path.split('/')[1]
  const need = portalKeyToRole[portalKey]
  if (need && s.role !== need) return s.homePath
  return true
})
