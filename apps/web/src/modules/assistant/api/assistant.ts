// BizClaw 智能助教 api。
// 用裸 fetch 而非生成的 openapi-fetch 客户端：① 助教端点 SDK 尚未重生成（并发会话高频改 SDK，避冲突）
// ② 后续 SSE 流式也需裸 fetch。Bearer 取法与 @/api/client 一致（localStorage 同 key）。

const SESSION_KEY = 'finlab_session'
const BASE = import.meta.env.VITE_API_BASE ?? ''

function token(): string | null {
  try { return JSON.parse(localStorage.getItem(SESSION_KEY) || '{}').token ?? null } catch { return null }
}

export interface AskMessageRequest {
  conversationId?: number | null
  studentTaskId?: number | null
  question: string
}

export interface AssistantReplyView {
  conversationId: number
  messageId: number
  allowed: boolean
  denyReason: string | null
  content: string
  groundingRefs: string[]
  promptTokens: number
  completionTokens: number
  status: 'OK' | 'DENIED' | 'FAILED' | string
}

/** 提问（非流式）。idempotencyKey 防双击重复调 LLM。 */
export async function ask(req: AskMessageRequest, idempotencyKey?: string): Promise<AssistantReplyView> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  const t = token()
  if (t) headers['Authorization'] = `Bearer ${t}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey

  const res = await fetch(`${BASE}/api/assistant/messages`, {
    method: 'POST', headers, body: JSON.stringify(req),
  })
  if (res.status === 401) {
    localStorage.removeItem(SESSION_KEY)
    if (!location.pathname.startsWith('/login')) location.assign('/login')
    throw new Error('登录已过期')
  }
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || data?.code || `助教请求失败(${res.status})`)
  return data as AssistantReplyView
}

export interface AssistantStreamHandlers {
  onDelta: (text: string) => void
  onDone: (view: AssistantReplyView) => void
  onError: (err: { code?: string; message?: string }) => void
}

/**
 * 流式提问（SSE 打字机）。用 fetch+ReadableStream（非 EventSource）以便带 Bearer 头 + POST body。
 * 事件：delta（文本增量）/ done（整轮视图）/ error（旁路失败）。
 */
export async function askStream(req: AskMessageRequest, idempotencyKey: string | undefined,
                                h: AssistantStreamHandlers): Promise<void> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json', 'Accept': 'text/event-stream' }
  const t = token()
  if (t) headers['Authorization'] = `Bearer ${t}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey

  const res = await fetch(`${BASE}/api/assistant/messages/stream`, {
    method: 'POST', headers, body: JSON.stringify(req),
  })
  if (res.status === 401) {
    localStorage.removeItem(SESSION_KEY)
    if (!location.pathname.startsWith('/login')) location.assign('/login')
    throw new Error('登录已过期')
  }
  if (!res.ok || !res.body) {
    const data = await res.json().catch(() => null)
    throw new Error(data?.message || data?.code || `助教请求失败(${res.status})`)
  }

  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  let buf = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buf += decoder.decode(value, { stream: true })
    let idx: number
    while ((idx = buf.indexOf('\n\n')) >= 0) {
      handleSseFrame(buf.slice(0, idx), h)
      buf = buf.slice(idx + 2)
    }
  }
  if (buf.trim()) handleSseFrame(buf, h)
}

function handleSseFrame(frame: string, h: AssistantStreamHandlers): void {
  let event = 'message'
  const dataLines: string[] = []
  for (const line of frame.split('\n')) {
    if (line.startsWith('event:')) event = line.slice(6).trim()
    else if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
  }
  const data = dataLines.join('\n')
  if (event === 'delta') h.onDelta(data)
  else if (event === 'done') { try { h.onDone(JSON.parse(data)) } catch { /* 末帧不完整忽略 */ } }
  else if (event === 'error') { let p: any = {}; try { p = JSON.parse(data) } catch { /* ignore */ } h.onError(p) }
}

// —— 教师助手（S10b，全部只读，AI 产出不写判分库）——

async function teacherGet(path: string): Promise<any> {
  const headers: Record<string, string> = {}
  const t = token()
  if (t) headers['Authorization'] = `Bearer ${t}`
  const res = await fetch(`${BASE}${path}`, { headers })
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || data?.code || `请求失败(${res.status})`)
  return data
}

export interface StandardLineDraft {
  accountCode: string; accountName: string; direction: string
  expectedClosing: number | null; weight: number; reason: string | null
}
export interface StandardAnswerDraft { lines: StandardLineDraft[]; note: string | null }

/** AI 生成标准答案草稿（建议值+理由，教师校对后另存才生效）。 */
export async function draftStandardAnswer(businessDescription: string, industry: string): Promise<StandardAnswerDraft> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  const t = token()
  if (t) headers['Authorization'] = `Bearer ${t}`
  const res = await fetch(`${BASE}/api/assistant/teacher/standard-draft`, {
    method: 'POST', headers, body: JSON.stringify({ businessDescription, industry }),
  })
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || data?.code || `请求失败(${res.status})`)
  return data as StandardAnswerDraft
}

/** AI 学情分析（基于任务成绩统计，纯参考）。 */
export async function analyzeClass(taskId: number): Promise<string> {
  return (await teacherGet(`/api/assistant/teacher/tasks/${taskId}/analysis`)).text ?? ''
}

/** AI 评语建议（基于某学生判分结果，纯参考）。 */
export async function suggestComment(studentTaskId: number): Promise<string> {
  return (await teacherGet(`/api/assistant/teacher/student-tasks/${studentTaskId}/comment`)).text ?? ''
}

// —— 管理端加固（S10c，全部 ROLE_ADMIN，挂 /api/admin/assistant/**）——

async function adminReq(path: string, method = 'GET', body?: unknown): Promise<any> {
  const headers: Record<string, string> = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const t = token()
  if (t) headers['Authorization'] = `Bearer ${t}`
  const res = await fetch(`${BASE}${path}`, {
    method, headers, body: body === undefined ? undefined : JSON.stringify(body),
  })
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || data?.code || `请求失败(${res.status})`)
  return data
}

export interface AssistantConfigView { tenantId: number; enabled: boolean; dailyMessageQuota: number }
export interface AssistantUsageView {
  messageCount: number; promptTokens: number; completionTokens: number
  failedCount: number; deniedCount: number
}
export interface ConversationSummaryView {
  conversationId: number; userId: number; role: string; title: string | null
  studentTaskId: number | null; modeAtAsk: string | null
  messageCount: number; promptTokens: number; completionTokens: number; createdAt: string
}
export interface AssistantMessageView {
  id: number; sender: string; content: string; model: string | null
  promptTokens: number; completionTokens: number; groundingRefs: string | null
  status: string; errorCode: string | null; createdAt: string
}

export const adminGetConfig = (): Promise<AssistantConfigView> => adminReq('/api/admin/assistant/config')
export const adminUpdateConfig = (req: { enabled?: boolean; dailyMessageQuota?: number }): Promise<AssistantConfigView> =>
  adminReq('/api/admin/assistant/config', 'PUT', req)
export const adminUsage = (): Promise<AssistantUsageView> => adminReq('/api/admin/assistant/usage')
export const adminConversations = (userId?: number, limit = 100): Promise<ConversationSummaryView[]> =>
  adminReq(`/api/admin/assistant/conversations?limit=${limit}${userId ? `&userId=${userId}` : ''}`)
export const adminMessages = (conversationId: number): Promise<AssistantMessageView[]> =>
  adminReq(`/api/admin/assistant/conversations/${conversationId}/messages`)

// —— 模型自助配置（S10d，密钥加密入库、永不回显明文）——

export interface AssistantModelView {
  id: number; label: string | null; provider: string; modelId: string; baseUrl: string | null
  active: boolean; keyConfigured: boolean; keyMasked: string; createdAt: string | null
}
export interface AssistantModelRequest {
  label?: string | null; provider: string; modelId: string; baseUrl?: string | null
  apiKey?: string | null; active?: boolean
}

export const adminModels = (): Promise<AssistantModelView[]> => adminReq('/api/admin/assistant/models')
export const adminCreateModel = (req: AssistantModelRequest): Promise<AssistantModelView> =>
  adminReq('/api/admin/assistant/models', 'POST', req)
export const adminUpdateModel = (id: number, req: AssistantModelRequest): Promise<AssistantModelView> =>
  adminReq(`/api/admin/assistant/models/${id}`, 'PUT', req)
export const adminActivateModel = (id: number): Promise<AssistantModelView> =>
  adminReq(`/api/admin/assistant/models/${id}/activate`, 'POST', {})
export const adminDeleteModel = (id: number): Promise<void> =>
  adminReq(`/api/admin/assistant/models/${id}`, 'DELETE')

/** 工具名→中文（取数留痕展示）。 */
export const TOOL_LABEL: Record<string, string> = {
  TRIAL_BALANCE: '科目余额表',
  SUBSIDIARY_LEDGER: '明细账',
  CHART_OF_ACCOUNTS: '科目表',
  GRADING_FINDINGS: '判分结论',
  STANDARD_ANSWER: '标准答案',
}
