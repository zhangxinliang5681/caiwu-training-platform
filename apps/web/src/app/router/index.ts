import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

// 按 portal（端）聚合路由。各端整页放 portals/<端>，此处只装配 + 守卫。
const routes: RouteRecordRaw[] = [
  { path: '/', redirect: '/student' },
  {
    path: '/student',
    component: () => import('@/portals/student/StudentHome.vue'),
    meta: { role: 'STUDENT' },
  },
  {
    path: '/student/workspace/:taskId',
    component: () => import('@/portals/student/workspace/Workspace.vue'),
    meta: { role: 'STUDENT' },
  },
  {
    path: '/teacher',
    component: () => import('@/portals/teacher/TeacherHome.vue'),
    meta: { role: 'TEACHER' },
  },
  {
    path: '/admin',
    component: () => import('@/portals/admin/AdminHome.vue'),
    meta: { role: 'ADMIN' },
  },
]

export const router = createRouter({
  history: createWebHistory(),
  routes,
})

// TODO S0: 登录态 / 角色(role) / 账套上下文 守卫
router.beforeEach((_to) => true)
