import { test, expect, type Page } from '@playwright/test'

/**
 * S7a 纳税申报实训（增值税）闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 纳税申报工作区 → 示例建题（一般纳税人）→ 申报表填列 → 提交判分满分100
 *  → 缴款过账完税（借2221/贷1002 挂 C06 现金流量项目）。截图落 e2e/screenshots/。
 *  锚定算例：销项 100000×13%+50000×9%=17500；进项 8000+2000=10000；上期留抵 1500 → 应纳税额 6000、期末留抵 0。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  const btn = page.getByRole('button', { name: new RegExp(role) })
  await btn.waitFor({ state: 'visible' })
  await btn.click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'), { timeout: 20_000 })
}

test('学生 UI：增值税申报工作区 建题→填申报表→判分100→缴款过账完税', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/tax')

  // 示例建题（建账激活 + 建增值税申报题，默认一般纳税人）
  await page.getByRole('button', { name: '示例建题' }).click()
  // 等任务徽标出现（稳定，不依赖会自动消失的 toast）
  await expect(page.locator('.taskbar')).toContainText(/任务 #\d+/, { timeout: 20_000 })

  // 申报表填列（销项/进项/应纳税额/期末留抵）
  await page.getByTestId('in-OUTPUT_VAT').fill('17500')
  await page.getByTestId('in-INPUT_VAT').fill('10000')
  await page.getByTestId('in-TAX_PAYABLE').fill('6000')
  await page.getByTestId('in-ENDING_CREDIT').fill('0')
  await page.getByRole('button', { name: '提交判分' }).click()

  await expect(page.locator('.score')).toContainText('100.00')
  await expect(page.locator('.explain')).toContainText('标准答案精讲')   // 练习模式精讲
  await page.screenshot({ path: `${SHOTS}/tax-graded-100.png`, fullPage: true })

  // 缴款过账完税
  await page.locator('.step', { hasText: '缴款·完税' }).click()
  await page.getByRole('button', { name: '缴款过账完税' }).click()
  await expect(page.getByText('应交税费 2221')).toBeVisible()
  await expect(page.getByText('C06 支付的各项税费').last()).toBeVisible()   // legend 与凭证表各一处，取表格那处
  await expect(page.locator('.score').last()).toContainText('已缴款')   // 缴款步的 score（申报步 score 仍在 DOM，取末个）
  await page.screenshot({ path: `${SHOTS}/tax-paid.png`, fullPage: true })
})
