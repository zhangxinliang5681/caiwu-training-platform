// S11 教学组织闭环·域作业 api（裸 fetch，同其它域范式）。
// 教师端 /api/teaching/assignments（ROLE_TEACHER 门控）；学生端 /api/assignments（requireUserId 堵越权）。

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
  if (!res.ok) throw new Error(data?.message || data?.code || `域作业请求失败(${res.status})`)
  return data
}

export const DOMAIN_LABEL: Record<string, string> = { CASHIER: '出纳', COST: '成本', TAX: '纳税' }
export const ASSIGN_STATUS_LABEL: Record<string, string> = {
  NOT_STARTED: '未开始', IN_PROGRESS: '进行中', GRADED: '已评分',
}

export interface AssignmentView {
  id: number; domain: string; title: string; industry: string; period: string; mode: string; submissionCount: number
}
export interface StudentAssignmentView {
  assignmentId: number; domain: string; title: string; period: string; mode: string
  status: string; accountSetId: number | null; domainTaskId: number | null; score: number | null
}
export interface StartView { assignmentId: number; accountSetId: number; domainTaskId: number }
export interface GradeRow { studentId: number; accountSetId: number | null; status: string; score: number | null }

// TAX 域案例参数（与后端 TaxAssignmentParams 对齐）。
export interface TaxSalesParam { name: string; exclAmount: number; rate: number }
export interface TaxInputParam { name: string; deductibleVat: number }
export interface TaxAssignmentParams {
  taxpayerType: string; openingBank: number
  sales: TaxSalesParam[]; inputs: TaxInputParam[]; priorCredit: number
}
// COST 域案例参数（与后端 CostAssignmentParams 对齐；金额/数量用 number）。
export interface CostProductParam {
  name: string; completedQuantity: number; wipQuantity: number
  materialCompletionRate: number; processingCompletionRate: number
  directMaterial: number; directLabor: number; laborHours: number
  machineHours: number; fixedWipCost: number; priorWipCost: number
}
export interface CostAssignmentParams {
  method: string; allocationBasis: string; wipMethod: string; totalOverhead: number; products: CostProductParam[]
}

// CASHIER 域案例参数（与后端 CashierAssignmentParams 对齐）。
export interface CashierRpParam { kind: string; direction: string; date: string; summary: string; amount: number }
export interface BankLineParam { date: string; summary: string; direction: string; amount: number }
export interface OutstandingParam { type: string; amount: number; weight: number }
export interface CashierAssignmentParams {
  openingBank: number
  receiptPayments: CashierRpParam[]
  bankStatement: { endingBalance: number; lines: BankLineParam[] }
  standard: { expectBalanced: boolean; expectedAdjusted: number; balanceWeight: number; outstanding: OutstandingParam[] }
}
/** 未达账项四类。 */
export const OUTSTANDING_TYPES = [
  { value: 'COMPANY_RECEIVED_BANK_NOT', label: '企业已收银行未收' },
  { value: 'COMPANY_PAID_BANK_NOT', label: '企业已付银行未付' },
  { value: 'BANK_RECEIVED_COMPANY_NOT', label: '银行已收企业未收' },
  { value: 'BANK_PAID_COMPANY_NOT', label: '银行已付企业未付' },
]

export interface PublishAssignmentBody {
  domain: string; title: string; industry: string; period: string; mode: string; params: unknown
}

// ---- 教师 ----
export const listAssignments = (): Promise<AssignmentView[]> => req('/api/teaching/assignments')
export const publishAssignment = (body: PublishAssignmentBody): Promise<{ id: number }> =>
  req('/api/teaching/assignments', 'POST', body)
export const deleteAssignment = (id: number): Promise<{ deleted: boolean }> =>
  req(`/api/teaching/assignments/${id}`, 'DELETE')
export const assignmentSubmissions = (id: number): Promise<GradeRow[]> =>
  req(`/api/teaching/assignments/${id}/submissions`)

// ---- 学生 ----
export const myAssignments = (): Promise<StudentAssignmentView[]> => req('/api/assignments')
export const startAssignment = (id: number): Promise<StartView> =>
  req(`/api/assignments/${id}/start`, 'POST')
