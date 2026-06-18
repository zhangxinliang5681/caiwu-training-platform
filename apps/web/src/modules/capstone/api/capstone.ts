// S8b 分行业综合案例 api（裸 fetch，同其它域范式）。capstone 端点未纳入生成 SDK，避免并发期 SDK churn。

const SESSION_KEY = 'finlab_session'
const BASE = import.meta.env.VITE_API_BASE ?? ''

function token(): string | null {
  try { return JSON.parse(localStorage.getItem(SESSION_KEY) || '{}').token ?? null } catch { return null }
}

async function req(path: string, method = 'GET', body?: unknown): Promise<any> {
  const headers: Record<string, string> = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const t = token()
  if (t) headers['Authorization'] = `Bearer ${t}`
  const res = await fetch(`${BASE}${path}`, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  if (res.status === 401) {
    localStorage.removeItem(SESSION_KEY)
    if (!location.pathname.startsWith('/login')) location.assign('/login')
    throw new Error('登录已过期')
  }
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || data?.code || `综合案例请求失败(${res.status})`)
  return data
}

export interface CapstoneCaseView {
  id: number; teachingCaseId: number; title: string; industry: string; period: string; mode: string
  businessDesc: string; accountingWeight: number; taxWeight: number; analysisWeight: number; eventCount: number
}
export interface BusinessEventView {
  seq: number; eventDate: string; docType: string; summary: string; amount: number | null; note: string | null
}
export interface CapstoneCaseDetailView { caseInfo: CapstoneCaseView; events: BusinessEventView[] }
export interface PublishView { caseId: number; accountingTaskId: number }
export interface CompositeScoreView {
  accountingScore: number | null; taxScore: number | null; analysisScore: number | null
  compositeScore: number | null; accountingWeight: number; taxWeight: number; analysisWeight: number
}

export const INDUSTRY_LABEL: Record<string, string> = {
  MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业',
}

/** 综合案例列表。 */
export const listCapstoneCases = (): Promise<CapstoneCaseView[]> => req('/api/capstone/cases')

/** 综合案例详情 + 业务事件清单。 */
export const capstoneCaseDetail = (caseId: number): Promise<CapstoneCaseDetailView> =>
  req(`/api/capstone/cases/${caseId}`)

/** 发布综合案例会计环节为实训任务，返回 { caseId, accountingTaskId }。 */
export const publishCapstone = (caseId: number): Promise<PublishView> =>
  req(`/api/capstone/cases/${caseId}/publish`, 'POST')

/** 综合成绩（S8b-2 三域联动）：传 accountSetId 则税/分析环节按本账套+案例期间服务端读取最新分，按已完成环节权重归一。 */
export const capstoneScore = (caseId: number, studentTaskId: number, accountSetId?: number | null): Promise<CompositeScoreView> =>
  req(`/api/capstone/cases/${caseId}/submissions/${studentTaskId}/score${accountSetId != null ? `?accountSetId=${accountSetId}` : ''}`)

// ---- S8b-3 教师出题（/api/teaching/** → ROLE_TEACHER 门控）----

/** 会计标准答案一行（某科目期末应有余额 + 方向 + 考点权重）。 */
export interface CapstoneStandardLine {
  accountCode: string; accountName: string; direction: 'DEBIT' | 'CREDIT'; expectedClosing: number; weight: number
}
/** 业务事件一行（原始单据）。 */
export interface CapstoneEventInput {
  seq: number; eventDate: string; docType: string; summary: string; amount: number | null; note: string | null
}
/** 新建综合案例入参（业务事件 + 会计标准答案 + 三环节权重）。 */
export interface CreateCapstoneCaseBody {
  title: string; industry: string; difficulty: string; period: string; mode: string; businessDesc: string
  accountingWeight: number; taxWeight: number; analysisWeight: number
  accountingStandard: CapstoneStandardLine[]; events: CapstoneEventInput[]; seedKey: string | null
}

/** 教师可见综合案例列表（排除已软删）。 */
export const listAuthoringCases = (): Promise<CapstoneCaseView[]> => req('/api/teaching/capstone-authoring/cases')

/** 教师新建综合案例（标答试算不平衡 → CAPSTONE_STANDARD_UNBALANCED）。 */
export const createCapstoneCase = (body: CreateCapstoneCaseBody): Promise<{ id: number }> =>
  req('/api/teaching/capstone-authoring/cases', 'POST', body)

/** 教师软删综合案例。 */
export const deleteCapstoneCase = (caseId: number): Promise<{ deleted: boolean }> =>
  req(`/api/teaching/capstone-authoring/cases/${caseId}`, 'DELETE')
