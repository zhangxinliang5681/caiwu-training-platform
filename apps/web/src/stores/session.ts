import { defineStore } from 'pinia'

// 全局会话态：当前用户、当前账套/期间/岗位、训练模式（练习|考核）。
export const useSessionStore = defineStore('session', {
  state: () => ({
    userId: null as number | null,
    role: null as 'STUDENT' | 'TEACHER' | 'ADMIN' | null,
    accountSetId: null as number | null,
    period: null as string | null,           // yyyy-MM
    post: null as string | null,             // 当前扮演岗位
    trainingMode: 'PRACTICE' as 'PRACTICE' | 'EXAM',
  }),
})
