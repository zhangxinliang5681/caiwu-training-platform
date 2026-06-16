import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

type PublishTaskRequest = components['schemas']['PublishTaskRequest']

/** 教师发布实训任务。 */
export async function publishTask(body: PublishTaskRequest) {
  const { data, error } = await api.POST('/api/training/tasks', { body })
  if (error) throw error
  return data
}

/** 任务列表（教师端）。 */
export async function listTasks() {
  const { data, error } = await api.GET('/api/training/tasks')
  if (error) throw error
  return data ?? []
}

/** 学生可见任务 + 进度（当前登录学生，由后端从 token 取）。 */
export async function listStudentTasks() {
  const { data, error } = await api.GET('/api/training/student-tasks')
  if (error) throw error
  return data ?? []
}

/** 学生开始/继续作答（当前登录学生），返回账套 id。 */
export async function startTask(taskId: number) {
  const { data, error } = await api.POST('/api/training/tasks/{taskId}/start', {
    params: { path: { taskId } },
  })
  if (error) throw error
  return data
}

/** 学生提交作答（当前登录学生），触发自动判分，返回成绩与逐科目结果。 */
export async function submitTask(taskId: number) {
  const { data, error } = await api.POST('/api/training/tasks/{taskId}/submit', {
    params: { path: { taskId } },
  })
  if (error) throw error
  return data
}

/** 教师：某任务全班作答列表（批改看板）。 */
export async function listTaskSubmissions(taskId: number) {
  const { data, error } = await api.GET('/api/training/tasks/{taskId}/submissions', {
    params: { path: { taskId } },
  })
  if (error) throw error
  return data ?? []
}

/** 教师人工复核改分（复核人由后端取），返回生效结果。 */
export async function reviewScore(studentTaskId: number, reviewedScore: number, comment: string) {
  const { data, error } = await api.POST('/api/training/student-tasks/{studentTaskId}/review', {
    params: { path: { studentTaskId } },
    body: { reviewedScore, comment },
  })
  if (error) throw error
  return data
}
