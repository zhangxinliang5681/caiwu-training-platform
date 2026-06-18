// S7a 纳税申报实训（增值税）api。
// 用裸 fetch（同 modules/accounting/cost 与 modules/assistant 范式）：tax 端点未纳入生成的 openapi SDK，避免并发期重生成 SDK 的 churn。
// Bearer 取法与 @/api/client 一致（localStorage 同 key）。

const SESSION_KEY = 'finlab_session'
const BASE = import.meta.env.VITE_API_BASE ?? ''

function token(): string | null {
  try { return JSON.parse(localStorage.getItem(SESSION_KEY) || '{}').token ?? null } catch { return null }
}

async function req(path: string, method = 'GET', body?: unknown, idempotencyKey?: string): Promise<any> {
  const headers: Record<string, string> = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const t = token()
  if (t) headers['Authorization'] = `Bearer ${t}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  const res = await fetch(`${BASE}${path}`, {
    method, headers, body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (res.status === 401) {
    localStorage.removeItem(SESSION_KEY)
    if (!location.pathname.startsWith('/login')) location.assign('/login')
    throw new Error('登录已过期')
  }
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || data?.code || `纳税申报请求失败(${res.status})`)
  return data
}

export interface VatSalesLineDto { name: string; exclAmount: number; rate: number }
export interface VatInputLineDto { name: string; deductibleVat: number }
export interface VatTaskDto {
  period: string; title: string; taxpayerType: string; mode: string
  sales: VatSalesLineDto[]; inputs: VatInputLineDto[] | null; priorCredit: number | null
}
export interface VatResultView {
  taxpayerType: string; outputVat: number; inputVat: number; priorCredit: number
  taxPayable: number; endingCredit: number; salesTotal: number; expectedAnswers: Record<string, number>
}
export interface VatLineView {
  key: string; expected: number; answer: number | null; weight: number; earned: number; status: string
}
export interface VatSubmitView { score: number; earnedWeight: number; totalWeight: number; lines: VatLineView[] }
export interface VatPaymentView {
  voucherId: number | null; amount: number; filingStatus: string; alreadyPaid: boolean; noTaxDue: boolean
}

/** 纳税人类型 → 中文。 */
export const TAXPAYER_LABEL: Record<string, string> = {
  GENERAL: '一般纳税人', SMALL_SCALE: '小规模纳税人',
}
/** 申报状态 → 中文。 */
export const FILING_STATUS_LABEL: Record<string, string> = {
  PENDING: '待申报', DECLARED: '已申报', PAID: '已缴款',
}
/** 判分键 → 中文标签。 */
export function vatLineLabel(key: string): string {
  const m: Record<string, string> = {
    OUTPUT_VAT: '销项税额', INPUT_VAT: '进项税额', TAX_PAYABLE: '本期应纳税额',
    ENDING_CREDIT: '期末留抵税额', SALES_TOTAL: '不含税销售额合计',
  }
  return m[key] ?? key
}

const root = (setId: number) => `/api/account-sets/${setId}/vat-tasks`

/** 建一道增值税申报题，返回 { id }。 */
export const createVatTask = (setId: number, dto: VatTaskDto): Promise<{ id: number }> =>
  req(root(setId), 'POST', dto)

/** 引擎标准答案（逐环节）——交卷后精讲 / 教师复核。 */
export const vatStandardAnswer = (setId: number, taskId: number): Promise<VatResultView> =>
  req(`${root(setId)}/${taskId}/standard-answer`)

/** 提交申报作答（键→数值）做确定性逐环节判分。 */
export const submitVatAnswer = (setId: number, taskId: number, answer: Record<string, number>, idempotencyKey?: string): Promise<VatSubmitView> =>
  req(`${root(setId)}/${taskId}/submissions`, 'POST', answer, idempotencyKey)

/** 缴款过账（借 2221 / 贷 1002，挂 C06）。应纳税额=0 不缴款。 */
export const payVatTax = (setId: number, taskId: number, idempotencyKey?: string): Promise<VatPaymentView> =>
  req(`${root(setId)}/${taskId}/payment`, 'POST', undefined, idempotencyKey)

/** S11 教学组织：增值税任务底稿（业务资料，不含答案），供被指派学生在工作区作答。 */
export interface VatTaskView {
  period: string; title: string; taxpayerType: string; mode: string
  sales: VatSalesLineDto[]; inputs: VatInputLineDto[]; priorCredit: number
}
export const getVatTask = (setId: number, taskId: number): Promise<VatTaskView> =>
  req(`${root(setId)}/${taskId}`)

// ===== S7c 企业所得税（CIT） =====

export interface CitTaskDto {
  period: string; title: string; mode: string
  profitTotal: number; adjustIncrease: number; adjustDecrease: number; taxRate: number | null
  dataSource?: string   // MANUAL（默认）/ LEDGER（账上取数，利润总额取自利润表）
}
export interface CitResultView {
  profitTotal: number; adjustIncrease: number; adjustDecrease: number
  taxableIncome: number; taxRate: number; taxPayable: number; expectedAnswers: Record<string, number>
}
export interface CitLineView {
  key: string; expected: number; answer: number | null; weight: number; earned: number; status: string
}
export interface CitSubmitView { score: number; earnedWeight: number; totalWeight: number; lines: CitLineView[] }
export interface CitPaymentView {
  voucherId: number | null; amount: number; filingStatus: string; alreadyPaid: boolean; noTaxDue: boolean
}

/** CIT 判分键 → 中文。 */
export function citLineLabel(key: string): string {
  const m: Record<string, string> = { TAXABLE_INCOME: '应纳税所得额', TAX_PAYABLE: '应纳所得税额' }
  return m[key] ?? key
}

const citRoot = (setId: number) => `/api/account-sets/${setId}/cit-tasks`

/** 建一道企业所得税申报题，返回 { id }。 */
export const createCitTask = (setId: number, dto: CitTaskDto): Promise<{ id: number }> =>
  req(citRoot(setId), 'POST', dto)

/** CIT 引擎标准答案（逐环节）。 */
export const citStandardAnswer = (setId: number, taskId: number): Promise<CitResultView> =>
  req(`${citRoot(setId)}/${taskId}/standard-answer`)

/** 提交 CIT 申报作答做确定性逐环节判分。 */
export const submitCitAnswer = (setId: number, taskId: number, answer: Record<string, number>, idempotencyKey?: string): Promise<CitSubmitView> =>
  req(`${citRoot(setId)}/${taskId}/submissions`, 'POST', answer, idempotencyKey)

/** CIT 缴款过账（借 2221 / 贷 1002，挂 C06）。应纳税额=0 不缴款。 */
export const payCitTax = (setId: number, taskId: number, idempotencyKey?: string): Promise<CitPaymentView> =>
  req(`${citRoot(setId)}/${taskId}/payment`, 'POST', undefined, idempotencyKey)

// ===== S7d 个人所得税（IIT·工资薪金） =====

export interface IitTaskDto {
  period: string; title: string; mode: string
  grossSalary: number; threshold: number | null; specialDeduction: number
  specialAdditionalDeduction: number; otherDeduction: number
}
export interface IitResultView {
  grossSalary: number; totalDeduction: number; taxableIncome: number
  taxRate: number; quickDeduction: number; taxPayable: number; expectedAnswers: Record<string, number>
}
export interface IitLineView {
  key: string; expected: number; answer: number | null; weight: number; earned: number; status: string
}
export interface IitSubmitView { score: number; earnedWeight: number; totalWeight: number; lines: IitLineView[] }
export interface IitPaymentView {
  voucherId: number | null; amount: number; filingStatus: string; alreadyPaid: boolean; noTaxDue: boolean
}

/** IIT 判分键 → 中文。 */
export function iitLineLabel(key: string): string {
  const m: Record<string, string> = { TAXABLE_INCOME: '应纳税所得额', TAX_PAYABLE: '应纳税额' }
  return m[key] ?? key
}

const iitRoot = (setId: number) => `/api/account-sets/${setId}/iit-tasks`

/** 建一道个人所得税申报题，返回 { id }。 */
export const createIitTask = (setId: number, dto: IitTaskDto): Promise<{ id: number }> =>
  req(iitRoot(setId), 'POST', dto)

/** IIT 引擎标准答案（逐环节）。 */
export const iitStandardAnswer = (setId: number, taskId: number): Promise<IitResultView> =>
  req(`${iitRoot(setId)}/${taskId}/standard-answer`)

/** 提交 IIT 申报作答做确定性逐环节判分。 */
export const submitIitAnswer = (setId: number, taskId: number, answer: Record<string, number>, idempotencyKey?: string): Promise<IitSubmitView> =>
  req(`${iitRoot(setId)}/${taskId}/submissions`, 'POST', answer, idempotencyKey)

/** IIT 缴款过账（借 2221 / 贷 1002，挂 C06）。应纳税额=0 不缴款。 */
export const payIitTax = (setId: number, taskId: number, idempotencyKey?: string): Promise<IitPaymentView> =>
  req(`${iitRoot(setId)}/${taskId}/payment`, 'POST', undefined, idempotencyKey)

// ===== S7e 附加税费（城建税 + 教育费附加 + 地方教育附加） =====

export interface SurtaxTaskDto {
  period: string; title: string; mode: string
  vatPaid: number; urbanRate: number | null; educationRate: number | null; localEducationRate: number | null
}
export interface SurtaxResultView {
  vatPaid: number; urbanRate: number; educationRate: number; localEducationRate: number
  urbanMaintenanceTax: number; educationSurcharge: number; localEducationSurcharge: number
  totalSurtax: number; expectedAnswers: Record<string, number>
}
export interface SurtaxLineView {
  key: string; expected: number; answer: number | null; weight: number; earned: number; status: string
}
export interface SurtaxSubmitView { score: number; earnedWeight: number; totalWeight: number; lines: SurtaxLineView[] }
export interface SurtaxPostingView {
  voucherId: number | null; amount: number; filingStatus: string; already: boolean; nothingToPost: boolean
}

/** 附加税费判分键 → 中文。 */
export function surtaxLineLabel(key: string): string {
  const m: Record<string, string> = {
    URBAN_MAINTENANCE_TAX: '城市维护建设税', EDUCATION_SURCHARGE: '教育费附加',
    LOCAL_EDUCATION_SURCHARGE: '地方教育附加', TOTAL_SURTAX: '附加税费合计',
  }
  return m[key] ?? key
}

const surtaxRoot = (setId: number) => `/api/account-sets/${setId}/surtax-tasks`

/** 建一道附加税费申报题，返回 { id }。 */
export const createSurtaxTask = (setId: number, dto: SurtaxTaskDto): Promise<{ id: number }> =>
  req(surtaxRoot(setId), 'POST', dto)

/** 附加税费引擎标准答案（逐环节）。 */
export const surtaxStandardAnswer = (setId: number, taskId: number): Promise<SurtaxResultView> =>
  req(`${surtaxRoot(setId)}/${taskId}/standard-answer`)

/** 提交附加税费申报作答做确定性逐环节判分。 */
export const submitSurtaxAnswer = (setId: number, taskId: number, answer: Record<string, number>, idempotencyKey?: string): Promise<SurtaxSubmitView> =>
  req(`${surtaxRoot(setId)}/${taskId}/submissions`, 'POST', answer, idempotencyKey)

/** 计提过账（借 6403 税金及附加 / 贷 2221 应交税费）。 */
export const accrueSurtax = (setId: number, taskId: number, idempotencyKey?: string): Promise<SurtaxPostingView> =>
  req(`${surtaxRoot(setId)}/${taskId}/accrual`, 'POST', undefined, idempotencyKey)

/** 缴款过账（借 2221 / 贷 1002 挂 C06）。 */
export const paySurtaxTax = (setId: number, taskId: number, idempotencyKey?: string): Promise<SurtaxPostingView> =>
  req(`${surtaxRoot(setId)}/${taskId}/payment`, 'POST', undefined, idempotencyKey)
