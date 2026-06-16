import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

export type CaseView = components['schemas']['CaseView']
export type CreateCaseRequest = components['schemas']['CreateCaseRequest']
export type TaskStatsView = components['schemas']['TaskStatsView']
export type ProgressRow = components['schemas']['ProgressRow']

/** 案例库列表。 */
export async function listCases() {
  const { data, error } = await api.GET('/api/teaching/cases')
  if (error) throw error
  return data ?? []
}

/** 新建案例。 */
export async function createCase(body: CreateCaseRequest) {
  const { data, error } = await api.POST('/api/teaching/cases', { body })
  if (error) throw error
  return data
}

/** 把案例发布为实训任务，返回新任务 id。 */
export async function publishCase(caseId: number) {
  const { data, error } = await api.POST('/api/teaching/cases/{caseId}/publish', {
    params: { path: { caseId } },
  })
  if (error) throw error
  return data
}

/** 进度看板。 */
export async function progress() {
  const { data, error } = await api.GET('/api/teaching/progress')
  if (error) throw error
  return data ?? []
}

/** 单任务成绩统计。 */
export async function taskStats(taskId: number) {
  const { data, error } = await api.GET('/api/teaching/tasks/{taskId}/stats', {
    params: { path: { taskId } },
  })
  if (error) throw error
  return data
}
