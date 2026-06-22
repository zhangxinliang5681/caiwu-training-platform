import { defineStore } from 'pinia'
import { authApi } from '@/modules/iam'

export type Role = 'STUDENT' | 'TEACHER' | 'ADMIN'

const KEY = 'finlab_session'

interface Persisted {
  token: string | null
  userId: number | null
  userName: string
  role: Role | null
  posts: string[]
  accountSetId: number | null
  taskId: number | null
  period: string
  post: string | null
  trainingMode: 'PRACTICE' | 'EXAM'
  examDurationMinutes: number | null   // S9b-2/S9d：考核时长（教师设；null=默认 45 分钟）
  taskDescription: string | null       // 教师题目说明（学生工作区常驻显示；null=用系统按类型标准说明）
}

function load(): Partial<Persisted> {
  try { return JSON.parse(localStorage.getItem(KEY) || '{}') } catch { return {} }
}

// 全局会话态：JWT + 当前用户/角色/岗位 + 当前账套/期间/训练模式（学生端实训上下文）。
export const useSessionStore = defineStore('session', {
  state: (): Persisted => ({
    token: null,
    userId: null,
    userName: '',
    role: null,
    posts: [],
    accountSetId: null,
    taskId: null,
    period: '2026-03',
    post: null,
    trainingMode: 'PRACTICE',
    examDurationMinutes: null,
    taskDescription: null,
    ...load(),
  }),
  getters: {
    isLoggedIn: (s) => s.token != null && s.role != null,
    homePath: (s) =>
      s.role === 'STUDENT' ? '/student'
        : s.role === 'TEACHER' ? '/teacher'
          : s.role === 'ADMIN' ? '/admin' : '/login',
    roleLabel: (s) =>
      s.role === 'STUDENT' ? '学生' : s.role === 'TEACHER' ? '教师' : s.role === 'ADMIN' ? '管理员' : '',
    hasPost: (s) => (p: string) => s.posts.includes(p),
  },
  actions: {
    /** 真实登录：换取 JWT 并写入会话。 */
    async login(username: string, password: string) {
      const res = await authApi.login(username, password)
      const u = res.user!
      this.token = res.token ?? null
      this.userId = u.id ?? null
      this.userName = u.displayName ?? u.username ?? ''
      this.role = (u.role as Role) ?? null
      this.posts = u.posts ?? []
      this.post = this.posts[0] ?? null
      this.persist()
      return this.role
    },
    setContext(patch: Partial<Persisted>) {
      Object.assign(this, patch)
      this.persist()
    },
    logout() {
      this.token = null
      this.role = null
      this.userId = null
      this.userName = ''
      this.posts = []
      this.accountSetId = null
      this.taskId = null
      this.post = null
      this.persist()
    },
    persist() {
      const data: Persisted = {
        token: this.token, userId: this.userId, userName: this.userName, role: this.role, posts: this.posts,
        accountSetId: this.accountSetId, taskId: this.taskId, period: this.period,
        post: this.post, trainingMode: this.trainingMode, examDurationMinutes: this.examDurationMinutes,
        taskDescription: this.taskDescription,
      }
      localStorage.setItem(KEY, JSON.stringify(data))
    },
  },
})
