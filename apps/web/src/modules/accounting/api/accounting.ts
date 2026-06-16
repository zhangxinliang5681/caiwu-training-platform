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
