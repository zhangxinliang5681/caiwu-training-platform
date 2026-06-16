import createClient, { type Middleware } from 'openapi-fetch'
import type { paths } from '@finlab/api-client'

const SESSION_KEY = 'finlab_session'

/** 从持久化会话读取 JWT（不 import session store，避免与拦截器循环依赖）。 */
function readToken(): string | null {
  try { return JSON.parse(localStorage.getItem(SESSION_KEY) || '{}').token ?? null } catch { return null }
}

// 认证拦截器：请求带 Bearer JWT；响应 401 清会话并跳登录。
const authMiddleware: Middleware = {
  async onRequest({ request }) {
    const t = readToken()
    if (t) request.headers.set('Authorization', `Bearer ${t}`)
    return request
  },
  async onResponse({ response }) {
    if (response.status === 401) {
      localStorage.removeItem(SESSION_KEY)
      if (!location.pathname.startsWith('/login')) location.assign('/login')
    }
    return response
  },
}

// 类型化 HTTP 客户端：路径/参数/请求体/响应类型均来自 OpenAPI 契约。
// schema 中的路径已含 /api 前缀，故 baseUrl 指向服务根（开发期由 vite 代理到后端）。
export const api = createClient<paths>({
  baseUrl: import.meta.env.VITE_API_BASE ?? '',
})
api.use(authMiddleware)

export const USE_MSW = import.meta.env.VITE_USE_MSW === 'true'
