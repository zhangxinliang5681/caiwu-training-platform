import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

export type StandardLineDto = components['schemas']['StandardLineDto']
export type GradingResultView = components['schemas']['GradingResultView']
export type LineResultView = components['schemas']['LineResultView']

/** 教师维护某任务标准答案（覆盖式）。 */
export async function setStandard(taskId: number, lines: StandardLineDto[]) {
  const { error } = await api.PUT('/api/grading/tasks/{taskId}/standard', {
    params: { path: { taskId } },
    body: lines,
  })
  if (error) throw error
}

/** 读取某任务已存的标准答案（教师维护页回显）。无则返回空数组。 */
export async function getStandard(taskId: number) {
  const { data, error } = await api.GET('/api/grading/tasks/{taskId}/standard', {
    params: { path: { taskId } },
  })
  if (error) throw error
  return data ?? []
}

/** 查看某次作答判分结果（学生看分/错误，教师复核）。未判分返回 null。 */
export async function getResult(studentTaskId: number) {
  const { data, error } = await api.GET('/api/grading/student-tasks/{studentTaskId}/result', {
    params: { path: { studentTaskId } },
  })
  if (error) throw error
  return data ?? null
}
