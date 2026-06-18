import type { Role } from '@/stores/session'

export interface MenuItem { path: string; title: string; icon: string }

/** 各端壳层标题 + 侧边菜单（与后端域对应）。 */
export const PORTALS: Record<Role, { title: string; menu: MenuItem[] }> = {
  STUDENT: {
    title: '学生端',
    menu: [
      { path: '/student', title: '工作台', icon: '🏠' },
      { path: '/student/workspace', title: '实训工作区', icon: '🧾' },
      { path: '/student/assignments', title: '我的作业', icon: '📌' },
      { path: '/student/scores', title: '我的成绩', icon: '📊' },
      { path: '/student/mistakes', title: '错题本', icon: '❗' },
    ],
  },
  TEACHER: {
    title: '教师端',
    menu: [
      { path: '/teacher', title: '工作台', icon: '🏠' },
      { path: '/teacher/tasks', title: '实训任务发布', icon: '📋' },
      { path: '/teacher/cases', title: '题库案例库', icon: '📚' },
      { path: '/teacher/cost-cases', title: '成本核算出题', icon: '🏭' },
      { path: '/teacher/capstone-cases', title: '综合案例出题', icon: '🎓' },
      { path: '/teacher/assignments', title: '域作业发布', icon: '📌' },
      { path: '/teacher/grading', title: '批改复核', icon: '✅' },
      { path: '/teacher/stats', title: '成绩统计', icon: '📈' },
    ],
  },
  ADMIN: {
    title: '管理端',
    menu: [
      { path: '/admin', title: '工作台', icon: '🏠' },
      { path: '/admin/users', title: '用户管理', icon: '👥' },
      { path: '/admin/account-sets', title: '账套管理', icon: '🗂️' },
      { path: '/admin/courses', title: '课程管理', icon: '🎓' },
      { path: '/admin/templates', title: '科目模板/字典', icon: '⚙️' },
      { path: '/admin/logs', title: '操作日志', icon: '📜' },
      { path: '/admin/assistant', title: '智能助教', icon: '🤖' },
    ],
  },
}

export const portalKeyToRole: Record<string, Role> = {
  student: 'STUDENT', teacher: 'TEACHER', admin: 'ADMIN',
}
