import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useSessionStore } from '@/stores/session'
import { portalKeyToRole } from '@/app/menus'

const routes: RouteRecordRaw[] = [
  { path: '/login', component: () => import('@/portals/Login.vue') },

  {
    path: '/student',
    component: () => import('@/app/layouts/PortalLayout.vue'),
    children: [
      { path: '', component: () => import('@/portals/student/StudentHome.vue') },
      { path: 'training', component: () => import('@/portals/student/StudentTraining.vue') },
      { path: 'workspace', component: () => import('@/portals/student/workspace/Workspace.vue') },
      { path: 'cashier', component: () => import('@/portals/student/workspace/CashierWorkspace.vue') },
      { path: 'cost', component: () => import('@/portals/student/workspace/CostWorkspace.vue') },
      { path: 'aux', component: () => import('@/portals/student/workspace/AuxWorkspace.vue') },
      { path: 'batch', component: () => import('@/portals/student/workspace/BatchWorkspace.vue') },
      { path: 'step', component: () => import('@/portals/student/workspace/StepWorkspace.vue') },
      { path: 'tax', component: () => import('@/portals/student/workspace/TaxWorkspace.vue') },
      { path: 'cit', component: () => import('@/portals/student/workspace/CitWorkspace.vue') },
      { path: 'iit', component: () => import('@/portals/student/workspace/IitWorkspace.vue') },
      { path: 'surtax', component: () => import('@/portals/student/workspace/SurtaxWorkspace.vue') },
      { path: 'analysis', component: () => import('@/portals/student/workspace/AnalysisWorkspace.vue') },
      { path: 'capstone', component: () => import('@/portals/student/workspace/CapstoneWorkspace.vue') },
      { path: 'assignments', component: () => import('@/portals/student/StudentAssignments.vue') },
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
      { path: 'cost-cases', component: () => import('@/portals/teacher/TeacherCostCases.vue') },
      { path: 'capstone-cases', component: () => import('@/portals/teacher/TeacherCapstoneCases.vue') },
      { path: 'assignments', component: () => import('@/portals/teacher/TeacherAssignments.vue') },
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
      { path: 'courses', component: () => import('@/portals/admin/AdminCourses.vue') },
      { path: 'templates', component: () => import('@/portals/admin/AdminTemplates.vue') },
      { path: 'logs', component: () => import('@/portals/admin/AdminLogs.vue') },
      { path: 'assistant', component: () => import('@/portals/admin/AdminAssistant.vue') },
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
