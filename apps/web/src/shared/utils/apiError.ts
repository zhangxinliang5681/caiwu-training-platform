// 统一 API 错误信息提取 + 友好化。
// 背景：SDK(openapi-fetch) 调用失败时 `throw error`，error 是后端响应体对象 { code, message }；
// 各页面历史写法 `ElMessage.error(String(e))` 会把对象渲染成 "[object Object]"，裸 fetch 抛的 Error
// 则带 "Error: " 前缀。本函数统一从 Error / 后端错误体 / 字符串中提取可读信息，并对高频错误码
// 覆盖更口语化的引导文案（未命中的码回退后端 message——后端 message 已是中文）。

/** 高频/关键错误码 → 更友好的中文引导（覆盖后端原始 message）。未列出的码用后端 message。 */
const CODE_ZH: Record<string, string> = {
  // —— 凭证 / 记账 / 期末（核算引擎红线）——
  VOUCHER_UNBALANCED: '借贷不平衡：借方合计需等于贷方合计，请检查分录金额。',
  VOUCHER_CASHFLOW_UNTAGGED: '涉及现金/银行科目的分录需选择「现金流量项目」后才能记账。',
  OPENING_UNBALANCED: '期初余额借贷不平衡，请先调平后再激活账套。',
  PERIOD_CLOSED: '当前会计期间已结账，不能再记账；如需修改请先反结账。',
  ACCOUNT_SET_NOT_ACTIVE: '账套尚未激活，请先录入期初并激活账套。',
  NOTHING_TO_CARRY: '没有可结转的损益，请确认已记账相关凭证。',
  // —— 考核 / 任务防作弊 ——
  EXAM_TASK_LOCKED: '考核已交卷，账套已锁定，不能再修改或重复提交。',
  TASK_NOT_OPEN: '任务尚未开放，请在开放时间之后再开始。',
  TASK_CLOSED: '任务已截止，无法开始作答。',
  TASK_NOT_STARTED: '请先开始任务（建账）后再进行该操作。',
  STANDARD_NOT_SET: '该任务尚未设置标准答案，请联系教师。',
  // —— 不相容职务分离 ——
  INCOMPATIBLE_DUTIES: '岗位分配违反不相容职务分离规则，请调整岗位组合。',
  // —— 教学 / 课程 ——
  COURSE_CODE_DUPLICATE: '课程编号已存在，请换一个编号。',
  COURSE_CODE_REQUIRED: '请填写课程编号。',
  COURSE_NAME_REQUIRED: '请填写课程名称。',
  USERNAME_TAKEN: '该用户名已被占用，请换一个。',
  AUTH_BAD_CREDENTIALS: '用户名或密码不正确。',
  // —— 智能助教 ——
  ASSISTANT_DISABLED_BY_ADMIN: '智能助教已被管理员关闭。',
  ASSISTANT_QUOTA_EXCEEDED: '今日智能助教提问次数已达上限，请明日再试或联系管理员。',
  ASSISTANT_UNAVAILABLE: '智能助教暂时不可用，请稍后再试（不影响其他功能）。',
  // —— 综合案例 ——
  CAPSTONE_STANDARD_UNBALANCED: '综合案例标准答案借贷不平衡，请检查后再保存。',
  // —— 作业指派 ——
  ASSIGNMENT_NOT_FOUND: '作业不存在或已被删除。',
  ASSIGNMENT_PARAMS_MISSING: '作业参数缺失，请补全后再发布。',
}

/** HTTP 401 在拦截器里已统一处理，这里仅兜底文案。 */
function pickCode(o: Record<string, unknown>): string | undefined {
  return typeof o.code === 'string' ? o.code : undefined
}

/**
 * 从任意 catch 到的错误中提取一条用户可读的中文信息。
 * 支持：Error 实例、openapi-fetch 错误体 {code,message}、字符串、其它。
 */
export function errMsg(e: unknown, fallback = '操作失败，请稍后重试'): string {
  if (e == null) return fallback
  if (typeof e === 'string') return CODE_ZH[e] ?? e
  if (typeof e === 'object') {
    const o = e as Record<string, unknown>
    const code = pickCode(o)
    if (code && CODE_ZH[code]) return CODE_ZH[code]
    const msg = typeof o.message === 'string' ? o.message : undefined
    if (msg) return CODE_ZH[msg] ?? msg // 裸 fetch 抛的 Error.message 可能本身就是错误码
    if (code) return code
  }
  return fallback
}
