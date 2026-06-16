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

/** 工具名→中文（取数留痕展示）。 */
export const TOOL_LABEL: Record<string, string> = {
  TRIAL_BALANCE: '科目余额表',
  SUBSIDIARY_LEDGER: '明细账',
  CHART_OF_ACCOUNTS: '科目表',
  GRADING_FINDINGS: '判分结论',
  STANDARD_ANSWER: '标准答案',
}
