import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

export type CourseView = components['schemas']['CourseView']
export type CourseRequest = components['schemas']['CourseRequest']

/** 课程列表（管理员）。 */
export async function listCourses() {
  const { data, error } = await api.GET('/api/admin/courses')
  if (error) throw error
  return data ?? []
}

/** 新建课程。 */
export async function createCourse(body: CourseRequest) {
  const { data, error } = await api.POST('/api/admin/courses', { body })
  if (error) throw error
  return data
}

/** 修改课程。 */
export async function updateCourse(id: number, body: CourseRequest) {
  const { error } = await api.PUT('/api/admin/courses/{id}', { params: { path: { id } }, body })
  if (error) throw error
}

/** 删除课程（软删）。 */
export async function deleteCourse(id: number) {
  const { error } = await api.DELETE('/api/admin/courses/{id}', { params: { path: { id } } })
  if (error) throw error
}
