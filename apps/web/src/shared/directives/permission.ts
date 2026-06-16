import type { Directive } from 'vue'
import { useSessionStore } from '@/stores/session'

/**
 * v-permission：按岗位（Post）控制元素可见性。岗位 RBAC + 不相容职务分离在前端的呈现。
 * 用法：v-permission="'AUDITOR'" 或 v-permission="['AUDITOR','CHIEF']"（命中任一即显示）。
 * 不满足则从 DOM 移除该元素。ADMIN 角色视为拥有全部岗位权限。
 */
export const permission: Directive<HTMLElement, string | string[]> = {
  mounted(el, binding) {
    const session = useSessionStore()
    const need = Array.isArray(binding.value) ? binding.value : [binding.value]
    const ok = session.role === 'ADMIN' || need.some((p) => session.posts.includes(p))
    if (!ok) el.parentNode?.removeChild(el)
  },
}
