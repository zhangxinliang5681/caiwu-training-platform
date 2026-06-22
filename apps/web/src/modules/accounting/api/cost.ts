// S6a 成本核算实训 api。
// 用裸 fetch（同 modules/assistant 范式）：成本核算端点未纳入生成的 openapi SDK，避免重生成 SDK 的并发churn。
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
  if (!res.ok) throw new Error(data?.message || data?.code || `成本核算请求失败(${res.status})`)
  return data
}

export interface CostProductDto {
  name: string
  completedQuantity: number; wipQuantity: number
  materialCompletionRate: number; processingCompletionRate: number
  directMaterial: number; directLabor: number; laborHours: number; machineHours: number; fixedWipCost: number; priorWipCost: number
  // S6h 定额比例法（仅 wipMethod=QUOTA_PROPORTION 用，缺省 0）
  completedQuotaMaterial?: number; wipQuotaMaterial?: number
  completedQuotaHours?: number; wipQuotaHours?: number
}
export interface CostTaskDto {
  period: string; title: string; method: string; mode: string; allocationBasis: string; wipMethod: string
  totalOverhead: number; products: CostProductDto[]
}

/** 完工/在产品划分方法（S6d/S6h）→中文。 */
export const WIP_METHOD_LABEL: Record<string, string> = {
  NOT_COUNT: '不计在产品', EQUIVALENT_UNITS: '约当产量法',
  MATERIAL_ONLY: '在产品按所耗原材料', FIXED_WIP: '在产品按固定成本',
  QUOTA_PROPORTION: '定额比例法',
}

/** 制造费用分配标准（S6b）→中文 + 取每产品该标准下的基数。 */
export const BASIS_LABEL: Record<string, string> = {
  LABOR_HOURS: '生产工时', MACHINE_HOURS: '机器工时', OUTPUT: '产量',
  DIRECT_LABOR_COST: '直接人工成本', DIRECT_MATERIAL_COST: '直接材料成本',
}
export function basisValue(basis: string, p: CostProductDto): number {
  switch (basis) {
    case 'MACHINE_HOURS': return p.machineHours
    case 'OUTPUT': return p.completedQuantity + p.wipQuantity
    case 'DIRECT_LABOR_COST': return p.directLabor
    case 'DIRECT_MATERIAL_COST': return p.directMaterial
    default: return p.laborHours
  }
}
export interface CostProductView {
  name: string; allocatedOverhead: number; finishedTotal: number; wipTotal: number; unitCost: number
}
export interface CostResultView {
  overheadRate: number; products: CostProductView[]
  carryForwardAmount: number; expectedAnswers: Record<string, number>
}
export interface CostLineView {
  key: string; expected: number; answer: number | null; weight: number; earned: number; status: string
}
export interface CostSubmitView {
  score: number; earnedWeight: number; totalWeight: number; lines: CostLineView[]
}
export interface CostCarryView { voucherId: number; amount: number; alreadyCarried: boolean }

const root = (setId: number) => `/api/account-sets/${setId}/cost-tasks`

/** 建一道成本核算题，返回 { id }。 */
export const createCostTask = (setId: number, dto: CostTaskDto): Promise<{ id: number }> =>
  req(root(setId), 'POST', dto)

/** 引擎标准答案（逐环节）——交卷后精讲 / 教师复核。 */
export const costStandardAnswer = (setId: number, taskId: number): Promise<CostResultView> =>
  req(`${root(setId)}/${taskId}/standard-answer`)

/** S11 教学组织：读成本任务底稿（业务资料，不含答案），供被指派学生作答。 */
export const getCostTask = (setId: number, taskId: number): Promise<CostTaskDto> =>
  req(`${root(setId)}/${taskId}`)

/** 提交作答（键→数值）做确定性逐环节判分。 */
export const submitCostAnswer = (setId: number, taskId: number, answer: Record<string, number>, idempotencyKey?: string): Promise<CostSubmitView> =>
  req(`${root(setId)}/${taskId}/submissions`, 'POST', answer, idempotencyKey)

/** 完工产品成本结转过账（借 1405 / 贷 5001）。 */
export const carryForwardCost = (setId: number, taskId: number, idempotencyKey?: string): Promise<CostCarryView> =>
  req(`${root(setId)}/${taskId}/carry-forward`, 'POST', undefined, idempotencyKey)

// —— S6g 账上取数轨（数据源双轨之"从账簿自动归集"） ——

export interface LedgerCollectView {
  period: string; overheadAccount: string; overheadCollected: number
  productionAccount: string; productionCollected: number
}
/** 从已记账账簿读取制造费用(默认5101)/生产成本(默认5001)本期借方发生额（归集额）。 */
export const ledgerCollect = (setId: number, period: string, overheadAccount?: string, productionAccount?: string): Promise<LedgerCollectView> => {
  const q = new URLSearchParams({ period })
  if (overheadAccount) q.set('overheadAccount', overheadAccount)
  if (productionAccount) q.set('productionAccount', productionAccount)
  return req(`${root(setId)}/ledger-collect?${q.toString()}`)
}

// —— S6c 辅助生产费用分配 ——

export interface AuxDeptDto { name: string; directCost: number; totalSupply: number; plannedUnitPrice: number | null }
export interface AuxTaskDto {
  period: string; title: string; method: string; mode: string
  depts: AuxDeptDto[]; basicConsumers: string[]
  consumption: Record<string, Record<string, number>>
}
export interface AuxAllocationView { auxName: string; toBasic: Record<string, number>; variance: number }
export interface AuxResultView {
  method: string; allocations: AuxAllocationView[]; totalToBasic: number; expectedAnswers: Record<string, number>
}

export const AUX_METHOD_LABEL: Record<string, string> = {
  DIRECT: '直接分配法', RECIPROCAL: '交互分配法', ALGEBRAIC: '代数分配法', PLANNED: '计划成本分配法',
}

const auxRoot = (setId: number) => `/api/account-sets/${setId}/aux-tasks`

export const createAuxTask = (setId: number, dto: AuxTaskDto): Promise<{ id: number }> =>
  req(auxRoot(setId), 'POST', dto)
export const auxStandardAnswer = (setId: number, taskId: number): Promise<AuxResultView> =>
  req(`${auxRoot(setId)}/${taskId}/standard-answer`)
export const submitAuxAnswer = (setId: number, taskId: number, answer: Record<string, number>, idempotencyKey?: string): Promise<CostSubmitView> =>
  req(`${auxRoot(setId)}/${taskId}/submissions`, 'POST', answer, idempotencyKey)

// —— S6f 分步法（逐步结转法） ——

export interface StepDto {
  name: string
  directMaterial: number; directLabor: number; manufacturingOverhead: number
  completedQuantity: number; wipQuantity: number; wipCompletionRate: number
  // S6h 平行结转法（仅 method=PARALLEL 用，缺省 0）：广义在产品材料层/加工层约当产量
  broadWipMaterialEquiv?: number; broadWipProcessingEquiv?: number
}
// method: SEQUENTIAL（逐步结转，缺省）/ PARALLEL（平行结转，S6h）；finishedGoodsQuantity 仅平行结转法用。
export interface StepTaskDto {
  period: string; title: string; mode: string; steps: StepDto[]
  method?: string; finishedGoodsQuantity?: number
}
export interface StepStepView {
  name: string; transferIn: number; stepCost: number; totalPool: number
  finishedCost: number; wipCost: number; unitTransfer: number
}
export interface StepResultView {
  steps: StepStepView[]; finishedGoodsCost: number; finishedUnitCost: number
  expectedAnswers: Record<string, number>
}
// S6h 平行结转法标准答案视图
export interface ParallelStepView {
  name: string; toFinishedMaterial: number; toFinishedProcessing: number
  toFinishedShare: number; broadWipCost: number
}
export interface ParallelResultView {
  steps: ParallelStepView[]; finishedGoodsCost: number; finishedUnitCost: number
  expectedAnswers: Record<string, number>
}

const stepRoot = (setId: number) => `/api/account-sets/${setId}/step-tasks`

export const createStepTask = (setId: number, dto: StepTaskDto): Promise<{ id: number }> =>
  req(stepRoot(setId), 'POST', dto)
export const stepStandardAnswer = (setId: number, taskId: number): Promise<StepResultView> =>
  req(`${stepRoot(setId)}/${taskId}/standard-answer`)
/** S6h 平行结转法标准答案。 */
export const parallelStandardAnswer = (setId: number, taskId: number): Promise<ParallelResultView> =>
  req(`${stepRoot(setId)}/${taskId}/parallel-standard-answer`)
export const submitStepAnswer = (setId: number, taskId: number, answer: Record<string, number>, idempotencyKey?: string): Promise<CostSubmitView> =>
  req(`${stepRoot(setId)}/${taskId}/submissions`, 'POST', answer, idempotencyKey)

// —— 教师出题：标准答案引擎预览（不建账不落库，/api/teaching/** 教师专属） ——

const authoringRoot = '/api/teaching/cost-authoring'
/** 教师出题预览（品种/分批法）：按题目参数实时算标准答案。 */
export const previewCostStandard = (dto: CostTaskDto): Promise<CostResultView> =>
  req(`${authoringRoot}/preview-variety`, 'POST', dto)
/** 教师出题预览（分步法）：按步骤参数实时算逐步结转标准答案。 */
export const previewStepStandard = (dto: StepTaskDto): Promise<StepResultView> =>
  req(`${authoringRoot}/preview-step`, 'POST', dto)

/** 分步法判分键→中文（TRANSFER/FINISHED/WIP/UNIT:步名 + FINISHED_GOODS/FINISHED_UNIT）。 */
export function stepLineLabel(key: string): string {
  if (key === 'FINISHED_GOODS') return '产成品总成本'
  if (key === 'FINISHED_UNIT') return '产成品单位成本'
  const [k, name] = key.split(':')
  const m: Record<string, string> = { TRANSFER: '上步转入', FINISHED: '本步完工(转出)', WIP: '月末在产品', UNIT: '单位结转成本' }
  return `${name} · ${m[k] ?? k}`
}

/** S6h 平行结转法判分键→中文（STEP_FINISHED/STEP_WIP:步名 + FINISHED_GOODS/FINISHED_UNIT）。 */
export function parallelLineLabel(key: string): string {
  if (key === 'FINISHED_GOODS') return '产成品总成本'
  if (key === 'FINISHED_UNIT') return '产成品单位成本'
  const [k, name] = key.split(':')
  const m: Record<string, string> = { STEP_FINISHED: '本步计入产成品份额', STEP_WIP: '本步留存广义在产品' }
  return `${name} · ${m[k] ?? k}`
}

/** 判分键→中文标签（用产品名拼接 OVERHEAD:甲 等）。 */
export function costLineLabel(key: string): string {
  if (key === 'OVERHEAD_RATE') return '制造费用分配率'
  if (key === 'CARRY') return '完工成本结转合计'
  const [k, name] = key.split(':')
  const m: Record<string, string> = { OVERHEAD: '分得制造费用', FINISHED: '完工产品成本', WIP: '月末在产品成本', UNIT: '完工单位成本' }
  return `${name} · ${m[k] ?? k}`
}
