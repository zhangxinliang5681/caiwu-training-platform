import { test, expect, type Page } from '@playwright/test'

/**
 * S6g 账上取数轨 E2E（真后端 8888 + 真 MySQL）：
 *  示例建题(建账)→ 经认证 HTTP 记两张归集凭证(借5101制造费用5000/借5001生产成本60000)→
 *  点「账上取数」→ 工作区读账簿本期借方发生额，断言 制造费用5000 / 生产成本60000。
 *  证明"数据源双轨"之账上取数轨：归集额来自已记账凭证、非手工写死。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  await page.getByRole('button', { name: new RegExp(role) }).click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'))
}

test('学生 UI：账上取数轨 从已记账账簿读 5101/5001 归集额', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/cost')

  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '题目已就绪' })).toBeVisible()

  // 取出建好的账套号 + 当前期间（凭证须落在同期间，账上取数才读得到）
  const setText = await page.getByText(/账套 #\d+/).first().innerText()
  const setId = Number(setText.match(/#(\d+)/)![1])
  const periodText = await page.getByText(/期间 \d{4}-\d{2}/).first().innerText()
  const period = periodText.match(/(\d{4}-\d{2})/)![1]
  const vdate = `${period}-15`

  // 用浏览器内 fetch（与 app 同源同代理同令牌）记两张本期归集凭证（非现金科目，不触发现金流量强标）。
  // 返回各凭证 id，确认确实落到后端（而非被 SPA 回退吞掉）。
  const ids = await page.evaluate(async ({ sid, vdate }) => {
    const token = JSON.parse(localStorage.getItem('finlab_session') || '{}').token
    const post = async (key: string, body: unknown) => {
      const res = await fetch(`/api/account-sets/${sid}/vouchers`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', 'Idempotency-Key': key },
        body: JSON.stringify(body),
      })
      const data = await res.json().catch(() => null)
      return { status: res.status, id: data?.id ?? null, msg: data?.message ?? data?.code ?? null }
    }
    const oh = await post(`s6g-oh-${sid}`, {
      voucherWord: '记', voucherNo: 9101, voucherDate: vdate, attachmentCount: 0,
      entries: [
        { summary: '制造费用归集', accountCode: '5101', debitAmount: 5000 },
        { summary: '计提车间人员工资', accountCode: '2211', creditAmount: 5000 },
      ],
    })
    const prod = await post(`s6g-prod-${sid}`, {
      voucherWord: '记', voucherNo: 9102, voucherDate: vdate, attachmentCount: 0,
      entries: [
        { summary: '生产领用材料', accountCode: '5001', debitAmount: 60000 },
        { summary: '原材料减少', accountCode: '1403', creditAmount: 60000 },
      ],
    })
    return { oh, prod }
  }, { sid: setId, vdate })
  expect(ids.oh.status, `制造费用归集凭证应过账，实际 ${JSON.stringify(ids.oh)}`).toBe(200)
  expect(ids.oh.id).toBeTruthy()
  expect(ids.prod.status, `生产成本归集凭证应过账，实际 ${JSON.stringify(ids.prod)}`).toBe(200)
  expect(ids.prod.id).toBeTruthy()

  expect(ids.oh.id).not.toBe(ids.prod.id)

  // 账上取数：读账簿本期借方发生额
  await page.getByTestId('ledger-collect').click()
  await expect(page.getByTestId('ledger-readout')).toBeVisible()
  await expect(page.getByTestId('ledger-oh')).toHaveText('5000.00')
  await expect(page.getByTestId('ledger-prod')).toHaveText('60000.00')
  await page.screenshot({ path: `${SHOTS}/ledger-collect.png`, fullPage: true })
})
