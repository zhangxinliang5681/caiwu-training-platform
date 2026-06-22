import { api } from '@/api/client'

/**
 * 发布请求（S9b-2 加任务时间窗口）。openAt/closeAt 为 ISO LocalDateTime 字符串（YYYY-MM-DDTHH:mm:ss），
 * durationMinutes 考核时长；三者均可选（不填=无窗口约束/前端默认时长）。
 */
export interface PublishTaskBody {
  title: string; industry: string; difficulty: string; period: string; mode: string
  openAt?: string | null; closeAt?: string | null; durationMinutes?: number | null
  description?: string | null   // 题目说明（学生操作时常驻可见）
}

const SESSION_KEY = 'finlab_session'
const BASE = import.meta.env.VITE_API_BASE ?? ''
function token(): string | null {
  try { return JSON.parse(localStorage.getItem(SESSION_KEY) || '{}').token ?? null } catch { return null }
}

/**
 * 教师发布实训任务。裸 fetch（含 S9b-2 时间窗口字段；训练 DTO 加字段未走 SDK 重生成，避免并发期 churn，
 * 范式同 tax/cost/assistant 模块）。
 */
export async function publishTask(body: PublishTaskBody) {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  const t = token()
  if (t) headers['Authorization'] = `Bearer ${t}`
  const res = await fetch(`${BASE}/api/training/tasks`, { method: 'POST', headers, body: JSON.stringify(body) })
  if (res.status === 401) {
    localStorage.removeItem(SESSION_KEY)
    if (!location.pathname.startsWith('/login')) location.assign('/login')
    throw new Error('登录已过期')
  }
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || data?.code || `发布失败(${res.status})`)
  return data
}

/** 任务列表（教师端）。 */
export async function listTasks() {
  const { data, error } = await api.GET('/api/training/tasks')
  if (error) throw error
  return data ?? []
}

/** 教师导出某任务班级成绩单 xlsx（S9a-2，裸 fetch blob 下载；挂 /api/teaching/** 复用 ROLE_TEACHER）。 */
export async function exportTaskGrades(taskId: number) {
  const t = token()
  const res = await fetch(`${BASE}/api/teaching/tasks/${taskId}/grades/export`,
    { headers: t ? { Authorization: `Bearer ${t}` } : {} })
  if (res.status === 401) {
    localStorage.removeItem(SESSION_KEY)
    if (!location.pathname.startsWith('/login')) location.assign('/login')
    throw new Error('登录已过期')
  }
  if (!res.ok) {
    const d = await res.json().catch(() => null)
    throw new Error(d?.message || d?.code || `导出失败(${res.status})`)
  }
  const blob = await res.blob()
  let name = `班级成绩单_任务${taskId}.xlsx`
  const m = /filename\*=UTF-8''([^;]+)/i.exec(res.headers.get('Content-Disposition') || '')
  if (m) { try { name = decodeURIComponent(m[1]) } catch { /* keep default */ } }
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url; a.download = name
  document.body.appendChild(a); a.click(); a.remove()
  URL.revokeObjectURL(url)
}

/** 学生任务视图（含本人进度 + S9b-2 考核时长 durationMinutes，供倒计时读真值）。 */
export interface StudentTaskRow {
  taskId: number; studentTaskId: number | null; title: string; industry: string; mode: string
  period: string; status: string; accountSetId: number | null; score: number | null
  durationMinutes: number | null; description: string | null
}

/**
 * 学生可见任务 + 进度（当前登录学生，由后端从 token 取）。
 * 裸 fetch（StudentTaskView 加 durationMinutes 未走 SDK 重生成，避免并发期 churn，范式同 publishTask）。
 */
export async function listStudentTasks(): Promise<StudentTaskRow[]> {
  const t = token()
  const res = await fetch(`${BASE}/api/training/student-tasks`, { headers: t ? { Authorization: `Bearer ${t}` } : {} })
  if (res.status === 401) {
    localStorage.removeItem(SESSION_KEY)
    if (!location.pathname.startsWith('/login')) location.assign('/login')
    throw new Error('登录已过期')
  }
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || data?.code || `加载任务失败(${res.status})`)
  return (data ?? []) as StudentTaskRow[]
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
