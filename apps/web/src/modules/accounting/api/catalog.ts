import { api } from '@/api/client'

/** 账套列表（管理端）。 */
export async function listAccountSets() {
  const { data, error } = await api.GET('/api/account-sets')
  if (error) throw error
  return data ?? []
}

/** 科目模板（行业可选）。 */
export async function coaTemplates(industry?: string) {
  const { data, error } = await api.GET('/api/coa-templates', {
    params: { query: industry ? { industry } : {} },
  })
  if (error) throw error
  return data ?? []
}

/** 现金流量项目字典。 */
export async function cashFlowItems() {
  const { data, error } = await api.GET('/api/cash-flow-items')
  if (error) throw error
  return data ?? []
}
