import { test, expect, type Page } from '@playwright/test'

/**
 * S5a 出纳实训闭环 E2E（真后端 8888）：学生 UI 走 出纳工作区——
 *  示例建账激活(银行期初10万) → 收付录入(银行收款5000) → 出纳日记账三栏(期末105000) → 银行对账编调节表调平。
 * 补 S5a 此前缺的 UI 端到端验证（后端 IT 早绿，前端 CashierWorkspace 未走 E2E）。
 */

async function studentLogin(page: Page) {
  await page.goto('/login')
  await page.getByRole('button', { name: /学生/ }).click()
  await expect(page).toHaveURL(/\/student/)
}

test('学生 UI：出纳工作区 建账→收付录入→日记账→银行对账调平', async ({ page }) => {
  await studentLogin(page)
  await page.goto('/student/cashier')

  // 示例建账激活（银行存款期初 100,000）
  await page.getByRole('button', { name: '示例建账并激活' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '建账并激活' })).toBeVisible()

  // 步骤1 收付录入：银行收款 5000（默认 类别=银行/方向=收款/日期已填）
  await page.getByRole('spinbutton', { name: '金额' }).fill('5000')
  await page.getByPlaceholder('如 收销货款').fill('收销货款')
  await page.getByRole('button', { name: '登记' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '收付单已登记' })).toBeVisible()

  // 步骤2 出纳日记账：银行三栏期末 = 100000 + 5000 = 105000.00；账账核对行可见
  await page.locator('.step').filter({ hasText: '出纳日记账' }).click()
  await expect(page.getByText('105000.00').first()).toBeVisible()
  await expect(page.getByText(/账账核对：/)).toBeVisible()

  // 步骤3 银行对账：对账单期末 = 100000（银行尚未体现那笔 5000 收款 → 该笔为"企业已收银行未收"未达项，
  // 调节表把它加回银行方 100000+5000=105000，与出纳侧 105000 一致 → 调平）
  await page.locator('.step').filter({ hasText: '银行对账' }).click()
  await page.getByRole('spinbutton', { name: '期末余额' }).fill('100000')
  await page.getByRole('button', { name: '保存对账单' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '银行对账单已保存' })).toBeVisible()
  await page.getByRole('button', { name: '银行对账 · 编余额调节表' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '已调平' })).toBeVisible()
  await expect(page.getByText(/两侧调节后均.*已调平/)).toBeVisible()
})
