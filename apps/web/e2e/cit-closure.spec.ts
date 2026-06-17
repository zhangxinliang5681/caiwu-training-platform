import { test, expect, type Page } from '@playwright/test'

/**
 * S7c 企业所得税申报闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 企业所得税工作区 → 示例建题 → 申报表填列 → 提交判分满分100 → 缴款过账完税（借2221/贷1002 挂 C06）。
 *  锚定算例：利润 800000 + 调增 50000 − 调减 30000 = 820000 应纳税所得额；×25% = 205000 应纳所得税额。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  const btn = page.getByRole('button', { name: new RegExp(role) })
  await btn.waitFor({ state: 'visible' })
  await btn.click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'), { timeout: 20_000 })
}

test('学生 UI：企业所得税工作区 建题→填申报表→判分100→缴款过账完税', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/cit')

  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.taskbar')).toContainText(/任务 #\d+/, { timeout: 20_000 })

  // 申报表填列（应纳税所得额 / 应纳所得税额）
  await page.getByTestId('in-TAXABLE_INCOME').fill('820000')
  await page.getByTestId('in-TAX_PAYABLE').fill('205000')
  await page.getByRole('button', { name: '提交判分' }).click()

  await expect(page.locator('.score')).toContainText('100.00')
  await expect(page.locator('.explain')).toContainText('标准答案精讲')
  await page.screenshot({ path: `${SHOTS}/cit-graded-100.png`, fullPage: true })

  // 缴款过账完税
  await page.locator('.step', { hasText: '缴款·完税' }).click()
  await page.getByRole('button', { name: '缴款过账完税' }).click()
  await expect(page.getByText('应交税费 2221')).toBeVisible()
  await expect(page.getByText('C06 支付的各项税费').last()).toBeVisible()
  await expect(page.locator('.score').last()).toContainText('已缴款')
  await page.screenshot({ path: `${SHOTS}/cit-paid.png`, fullPage: true })
})
