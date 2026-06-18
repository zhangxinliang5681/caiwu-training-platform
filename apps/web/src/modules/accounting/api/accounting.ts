import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

// 领域类型别名（取自 OpenAPI 契约的 schemas）。
type CreateAccountSetRequest = components['schemas']['CreateAccountSetRequest']
type VoucherRequest = components['schemas']['VoucherRequest']
type OpeningBalanceRequest = components['schemas']['OpeningBalanceRequest']

/** 建账。 */
export async function createAccountSet(body: CreateAccountSetRequest) {
  const { data, error } = await api.POST('/api/account-sets', { body })
  if (error) throw error
  return data
}

/** 录入期初余额。 */
export async function setOpeningBalance(id: number, body: OpeningBalanceRequest) {
  const { error } = await api.POST('/api/account-sets/{id}/opening-balances', {
    params: { path: { id } },
    body,
  })
  if (error) throw error
}

/** 激活账套。 */
export async function activate(id: number) {
  const { error } = await api.POST('/api/account-sets/{id}/activate', { params: { path: { id } } })
  if (error) throw error
}

/** 记账。 */
export async function postVoucher(setId: number, body: VoucherRequest) {
  const { data, error } = await api.POST('/api/account-sets/{setId}/vouchers', {
    params: { path: { setId } },
    body,
  })
  if (error) throw error
  return data
}

/** 科目余额表（试算平衡）。 */
export async function trialBalance(setId: number, period: string) {
  const { data, error } = await api.GET('/api/account-sets/{setId}/reports/trial-balance', {
    params: { path: { setId }, query: { period } },
  })
  if (error) throw error
  return data
}

/** 资产负债表。 */
export async function balanceSheet(setId: number, period: string) {
  const { data, error } = await api.GET('/api/account-sets/{setId}/reports/balance-sheet', {
    params: { path: { setId }, query: { period } },
  })
  if (error) throw error
  return data
}

/** 利润表。 */
export async function incomeStatement(setId: number, period: string) {
  const { data, error } = await api.GET('/api/account-sets/{setId}/reports/income-statement', {
    params: { path: { setId }, query: { period } },
  })
  if (error) throw error
  return data
}

/** 现金流量表。 */
export async function cashFlowStatement(setId: number, period: string) {
  const { data, error } = await api.GET('/api/account-sets/{setId}/reports/cash-flow-statement', {
    params: { path: { setId }, query: { period } },
  })
  if (error) throw error
  return data
}

/** 明细账。 */
export async function subsidiaryLedger(setId: number, period: string, accountCode: string) {
  const { data, error } = await api.GET('/api/account-sets/{setId}/reports/subsidiary-ledger', {
    params: { path: { setId }, query: { period, accountCode } },
  })
  if (error) throw error
  return data
}

/** 账套科目列表（F7 科目参照）。 */
export async function listAccounts(setId: number) {
  const { data, error } = await api.GET('/api/account-sets/{id}/accounts', {
    params: { path: { id: setId } },
  })
  if (error) throw error
  return data ?? []
}

// ---- S9a 报表导出（裸 fetch blob 下载；导出端点未纳入生成 SDK，避免重生成 churn；范式同 tax/cost）----

const SESSION_KEY = 'finlab_session'
const EXPORT_BASE = import.meta.env.VITE_API_BASE ?? ''

function exportToken(): string | null {
  try { return JSON.parse(localStorage.getItem(SESSION_KEY) || '{}').token ?? null } catch { return null }
}

function filenameFromDisposition(cd: string | null): string | null {
  if (!cd) return null
  const star = /filename\*=UTF-8''([^;]+)/i.exec(cd)
  if (star) { try { return decodeURIComponent(star[1]) } catch { /* fall through */ } }
  const plain = /filename="?([^";]+)"?/i.exec(cd)
  return plain ? plain[1] : null
}

/** GET 二进制 → blob → a[download] 触发浏览器下载；文件名取 Content-Disposition filename*。 */
async function downloadXlsx(path: string, fallbackName: string) {
  const t = exportToken()
  const res = await fetch(`${EXPORT_BASE}${path}`, { headers: t ? { Authorization: `Bearer ${t}` } : {} })
  if (res.status === 401) {
    localStorage.removeItem(SESSION_KEY)
    if (!location.pathname.startsWith('/login')) location.assign('/login')
    throw new Error('登录已过期')
  }
  if (!res.ok) {
    const data = await res.json().catch(() => null)
    throw new Error(data?.message || data?.code || `报表导出失败(${res.status})`)
  }
  const blob = await res.blob()
  const name = filenameFromDisposition(res.headers.get('Content-Disposition')) || fallbackName
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = name
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(url)
}

/** 导出单张报表 xlsx。report ∈ trial-balance|balance-sheet|income-statement|cash-flow|subsidiary-ledger|auxiliary。 */
export async function exportReport(setId: number, period: string, report: string, accountCode?: string) {
  const q = new URLSearchParams({ period, report })
  if (accountCode) q.set('accountCode', accountCode)
  await downloadXlsx(`/api/account-sets/${setId}/reports/export?${q.toString()}`, `${report}_${period}.xlsx`)
}

/** 导出全套账表 xlsx（多 sheet：科目余额表/资负表/利润表/现金流量表/明细账/辅助账）。 */
export async function exportWorkbook(setId: number, period: string) {
  const q = new URLSearchParams({ period })
  await downloadXlsx(`/api/account-sets/${setId}/reports/export/workbook?${q.toString()}`, `全套账表_${period}.xlsx`)
}
