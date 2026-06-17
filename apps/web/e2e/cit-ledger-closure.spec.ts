import { test, expect, type Page } from '@playwright/test'

/**
 * S7f 企业所得税「账上取数」闭环 E2E（双轨第二轨，真后端 8888 + 真 MySQL）：
 *  学生 UI → 企业所得税工作区 → 数据源选「账上取数」→ 示例建题（自动做账：确认收入100000+结转成本40000）
 *  → 利润总额取自利润表=60000 → 申报判分（调增50000−调减30000→应纳税所得额80000、税20000）满分100 → 缴款过账完税。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  const btn = page.getByRole('button', { name: new RegExp(role) })
  await btn.waitFor({ state: 'visible' })
  await btn.click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'), { timeout: 20_000 })
}

test('学生 UI：企业所得税账上取数 做账→利润表取数→申报判分100→缴款完税', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/cit')

  // 选数据源=账上取数
  await page.getByTestId('datasource-select').selectOption('LEDGER')
  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.taskbar')).toContainText(/任务 #\d+/, { timeout: 20_000 })

  // 资料区显示账上取数提示 + 利润总额 60000
  await expect(page.getByText('账上取数：利润总额取自')).toBeVisible()
  await expect(page.getByText('利润总额(账上取数)')).toBeVisible()

  // 申报表填列：利润 60000 + 调增 50000 − 调减 30000 = 80000；×25% = 20000
  await page.getByTestId('in-TAXABLE_INCOME').fill('80000')
  await page.getByTestId('in-TAX_PAYABLE').fill('20000')
  await page.getByRole('button', { name: '提交判分' }).click()
  await expect(page.locator('.score')).toContainText('100.00')
  await page.screenshot({ path: `${SHOTS}/cit-ledger-graded-100.png`, fullPage: true })

  // 缴款过账完税
  await page.locator('.step', { hasText: '缴款·完税' }).click()
  await page.getByRole('button', { name: '缴款过账完税' }).click()
  await expect(page.getByText('应交税费 2221')).toBeVisible()
  await expect(page.getByText('C06 支付的各项税费').last()).toBeVisible()
  await expect(page.locator('.score').last()).toContainText('已缴款')
  await page.screenshot({ path: `${SHOTS}/cit-ledger-paid.png`, fullPage: true })
})
