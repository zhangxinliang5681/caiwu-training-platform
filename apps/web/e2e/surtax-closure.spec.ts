import { test, expect, type Page } from '@playwright/test'

/**
 * S7e 附加税费申报闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 附加税费工作区 → 示例建题 → 申报表填列 → 提交判分满分100 → 计提过账(借6403/贷2221) → 缴款过账完税(借2221/贷1002 挂 C06)。
 *  锚定算例：增值税 8000 → 城建 7%=560、教育 3%=240、地方教育 2%=160、合计 960。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  const btn = page.getByRole('button', { name: new RegExp(role) })
  await btn.waitFor({ state: 'visible' })
  await btn.click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'), { timeout: 20_000 })
}

test('学生 UI：附加税费工作区 建题→填申报表→判分100→计提过账→缴款完税', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/surtax')

  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.taskbar')).toContainText(/任务 #\d+/, { timeout: 20_000 })

  // 申报表填列
  await page.getByTestId('in-URBAN_MAINTENANCE_TAX').fill('560')
  await page.getByTestId('in-EDUCATION_SURCHARGE').fill('240')
  await page.getByTestId('in-LOCAL_EDUCATION_SURCHARGE').fill('160')
  await page.getByTestId('in-TOTAL_SURTAX').fill('960')
  await page.getByRole('button', { name: '提交判分' }).click()
  await expect(page.locator('.score')).toContainText('100.00')
  await page.screenshot({ path: `${SHOTS}/surtax-graded-100.png`, fullPage: true })

  // 计提过账（借 6403 / 贷 2221）
  await page.locator('.step', { hasText: '计提过账' }).click()
  await page.getByRole('button', { name: '计提过账' }).click()
  await expect(page.getByText('税金及附加 6403')).toBeVisible()

  // 缴款过账完税（借 2221 / 贷 1002 挂 C06）
  await page.locator('.step', { hasText: '缴款·完税' }).click()
  await page.getByRole('button', { name: '缴款过账完税' }).click()
  await expect(page.getByText('应交税费 2221').last()).toBeVisible()   // 计提表与缴款表各一处，取缴款表
  await expect(page.getByText('C06 支付的各项税费').last()).toBeVisible()
  await expect(page.locator('.score').last()).toContainText('已缴款')
  await page.screenshot({ path: `${SHOTS}/surtax-paid.png`, fullPage: true })
})
