// S8a 财务分析实训 api。
// 用裸 fetch（同 modules/accounting/cost、modules/tax、modules/assistant 范式）：analysis 端点未纳入生成的 openapi SDK，避免并发期重生成 SDK 的 churn。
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
  if (!res.ok) throw new Error(data?.message || data?.code || `财务分析请求失败(${res.status})`)
  return data
}

export interface FinancialAnalysisTaskDto {
  period: string; title: string; mode: string
  currentAssets: number; inventory: number; accountsReceivable: number; totalAssets: number
  currentLiabilities: number; totalLiabilities: number; ownerEquity: number
  revenue: number; operatingCost: number; netProfit: number
  // 发展能力（S8a-2）对比项：上期营业收入/上期净利润/期初资产总额/期初所有者权益（省略则不算增长率）
  priorRevenue?: number; priorNetProfit?: number; priorTotalAssets?: number; priorOwnerEquity?: number
}
export interface RatioView { key: string; value: number; unit: string }
export interface AnalysisResultView { ratios: RatioView[]; expectedAnswers: Record<string, number> }
export interface AnalysisLineView {
  key: string; expected: number; answer: number | null; weight: number; earned: number; status: string
}
export interface AnalysisSubmitView { score: number; earnedWeight: number; totalWeight: number; lines: AnalysisLineView[] }
/** S8a-2 账上取数归集出的报表项（发展能力对比项需多期，不在账上取数范围）。 */
export interface PrefillView {
  currentAssets: number; inventory: number; accountsReceivable: number; totalAssets: number
  currentLiabilities: number; totalLiabilities: number; ownerEquity: number
  revenue: number; operatingCost: number; netProfit: number
}

/** 比率元数据：分类 + 中文名 + 口径公式 + 单位。与后端 FinancialRatio 键对齐。 */
export interface RatioMeta { key: string; family: string; label: string; formula: string; unit: string }
export const RATIO_META: RatioMeta[] = [
  { key: 'CURRENT_RATIO', family: 'SOLVENCY', label: '流动比率', formula: '流动资产 ÷ 流动负债', unit: 'MULTIPLE' },
  { key: 'QUICK_RATIO', family: 'SOLVENCY', label: '速动比率', formula: '(流动资产 − 存货) ÷ 流动负债', unit: 'MULTIPLE' },
  { key: 'ASSET_LIABILITY_RATIO', family: 'SOLVENCY', label: '资产负债率', formula: '负债总额 ÷ 资产总额 × 100', unit: 'PERCENT' },
  { key: 'EQUITY_RATIO', family: 'SOLVENCY', label: '产权比率', formula: '负债总额 ÷ 所有者权益', unit: 'MULTIPLE' },
  { key: 'GROSS_PROFIT_MARGIN', family: 'PROFITABILITY', label: '销售毛利率', formula: '(营业收入 − 营业成本) ÷ 营业收入 × 100', unit: 'PERCENT' },
  { key: 'NET_PROFIT_MARGIN', family: 'PROFITABILITY', label: '销售净利率', formula: '净利润 ÷ 营业收入 × 100', unit: 'PERCENT' },
  { key: 'RETURN_ON_EQUITY', family: 'PROFITABILITY', label: '净资产收益率(ROE)', formula: '净利润 ÷ 所有者权益 × 100', unit: 'PERCENT' },
  { key: 'RETURN_ON_ASSETS', family: 'PROFITABILITY', label: '总资产报酬率', formula: '净利润 ÷ 资产总额 × 100', unit: 'PERCENT' },
  { key: 'RECEIVABLE_TURNOVER', family: 'OPERATING', label: '应收账款周转率', formula: '营业收入 ÷ 应收账款', unit: 'TIMES' },
  { key: 'INVENTORY_TURNOVER', family: 'OPERATING', label: '存货周转率', formula: '营业成本 ÷ 存货', unit: 'TIMES' },
  { key: 'TOTAL_ASSET_TURNOVER', family: 'OPERATING', label: '总资产周转率', formula: '营业收入 ÷ 资产总额', unit: 'TIMES' },
  { key: 'REVENUE_GROWTH_RATE', family: 'GROWTH', label: '营业收入增长率', formula: '(本期营业收入 − 上期营业收入) ÷ 上期营业收入 × 100', unit: 'PERCENT' },
  { key: 'NET_PROFIT_GROWTH_RATE', family: 'GROWTH', label: '净利润增长率', formula: '(本期净利润 − 上期净利润) ÷ 上期净利润 × 100', unit: 'PERCENT' },
  { key: 'TOTAL_ASSET_GROWTH_RATE', family: 'GROWTH', label: '总资产增长率', formula: '(期末资产 − 期初资产) ÷ 期初资产 × 100', unit: 'PERCENT' },
  { key: 'CAPITAL_ACCUMULATION_RATE', family: 'GROWTH', label: '资本积累率', formula: '(期末权益 − 期初权益) ÷ 期初权益 × 100', unit: 'PERCENT' },
]
export const FAMILY_LABEL: Record<string, string> = {
  SOLVENCY: '偿债能力', PROFITABILITY: '盈利能力', OPERATING: '营运能力', GROWTH: '发展能力',
}
export const UNIT_SUFFIX: Record<string, string> = { MULTIPLE: '', PERCENT: '%', TIMES: ' 次' }
export function ratioLabel(key: string): string {
  return RATIO_META.find(m => m.key === key)?.label ?? key
}

const root = (setId: number) => `/api/account-sets/${setId}/analysis-tasks`

/** 建一道财务分析题，返回 { id }。 */
export const createAnalysisTask = (setId: number, dto: FinancialAnalysisTaskDto): Promise<{ id: number }> =>
  req(root(setId), 'POST', dto)

/** 引擎标准答案（逐比率，含单位）——交卷后精讲 / 教师复核。 */
export const analysisStandardAnswer = (setId: number, taskId: number): Promise<AnalysisResultView> =>
  req(`${root(setId)}/${taskId}/standard-answer`)

/** S8a-2 账上取数：从本账套报表归集报表项预填（只读，不改账）。 */
export const analysisPrefill = (setId: number, period: string): Promise<PrefillView> =>
  req(`${root(setId)}/prefill?period=${encodeURIComponent(period)}`)

/** 提交比率作答（键→数值）做确定性逐环节判分。 */
export const submitAnalysisAnswer = (setId: number, taskId: number, answer: Record<string, number>, idempotencyKey?: string): Promise<AnalysisSubmitView> =>
  req(`${root(setId)}/${taskId}/submissions`, 'POST', answer, idempotencyKey)
