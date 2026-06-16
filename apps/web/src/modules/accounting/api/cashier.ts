import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

type ReceiptPaymentDto = components['schemas']['ReceiptPaymentDto']
type BankStatementDto = components['schemas']['BankStatementDto']

/** 记一笔出纳收付单（现金/银行，收/付）。 */
export async function recordReceiptPayment(setId: number, period: string, body: ReceiptPaymentDto) {
  const { data, error } = await api.POST('/api/account-sets/{setId}/cashier/receipt-payments', {
    params: { path: { setId }, query: { period } },
    body,
  })
  if (error) throw error
  return data
}

/** 出纳日记账（三栏日清月结）。kind：CASH/BANK。 */
export async function cashierJournal(setId: number, period: string, kind: string) {
  const { data, error } = await api.GET('/api/account-sets/{setId}/cashier/journal', {
    params: { path: { setId }, query: { period, kind } },
  })
  if (error) throw error
  return data
}

/** 账账核对：出纳银行日记账期末 vs 总账 1002 期末。 */
export async function bankBookCheck(setId: number, period: string) {
  const { data, error } = await api.GET('/api/account-sets/{setId}/cashier/bank-book-check', {
    params: { path: { setId }, query: { period } },
  })
  if (error) throw error
  return data
}

/** 录入/导入银行对账单（账套×期间，幂等覆盖）。 */
export async function recordBankStatement(setId: number, body: BankStatementDto) {
  const { data, error } = await api.POST('/api/account-sets/{setId}/reconciliation/bank-statement', {
    params: { path: { setId } },
    body,
  })
  if (error) throw error
  return data
}

/** 银行对账 + 编余额调节表（幂等）。 */
export async function reconcile(setId: number, period: string) {
  const { data, error } = await api.POST('/api/account-sets/{setId}/reconciliation/reconcile', {
    params: { path: { setId }, query: { period } },
  })
  if (error) throw error
  return data
}
