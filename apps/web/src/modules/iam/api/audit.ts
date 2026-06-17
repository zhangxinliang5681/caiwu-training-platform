import { api } from '@/api/client'
import type { components } from '@finlab/api-client'

export type AuditLogView = components['schemas']['AuditLogView']

/** 操作审计日志查询（管理员）。可按角色/结果/关键词过滤，返回最近 N 条（默认 200，倒序）。 */
export async function listAuditLogs(params?: { role?: string; result?: string; kw?: string; limit?: number }) {
  const { data, error } = await api.GET('/api/admin/audit-logs', {
    params: { query: params ?? {} },
  })
  if (error) throw error
  return data ?? []
}
