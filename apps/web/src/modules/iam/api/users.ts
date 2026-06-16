import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

export type AdminUserView = components['schemas']['AdminUserView']
export type CreateUserRequest = components['schemas']['CreateUserRequest']

/** 用户列表（含角色 + 岗位）。 */
export async function listUsers() {
  const { data, error } = await api.GET('/api/iam/users')
  if (error) throw error
  return data ?? []
}

/** 建用户。 */
export async function createUser(body: CreateUserRequest) {
  const { data, error } = await api.POST('/api/iam/users', { body })
  if (error) throw error
  return data
}

/** 分配岗位（覆盖式，后端校验不相容职务分离）。 */
export async function assignPosts(userId: number, posts: string[]) {
  const { error } = await api.PUT('/api/iam/users/{userId}/posts', {
    params: { path: { userId } },
    body: { posts },
  })
  if (error) throw error
}
