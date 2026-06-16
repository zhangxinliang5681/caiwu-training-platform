import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

export type UserView = components['schemas']['UserView']
export type LoginResponse = components['schemas']['LoginResponse']

/** 登录，返回 JWT + 用户信息。 */
export async function login(username: string, password: string) {
  const { data, error } = await api.POST('/api/auth/login', { body: { username, password } })
  if (error) throw error
  return data as LoginResponse
}

/** 当前登录用户（刷新会话/校验 token）。 */
export async function me() {
  const { data, error } = await api.GET('/api/auth/me')
  if (error) throw error
  return data as UserView
}
