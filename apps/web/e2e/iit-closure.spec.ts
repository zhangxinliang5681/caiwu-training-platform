import { test, expect, type Page } from '@playwright/test'

/**
 * S7d 个人所得税申报闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 个税工作区 → 示例建题 → 申报表填列 → 提交判分满分100 → 代扣代缴过账完税（借2221/贷1002 挂 C06）。
 *  锚定算例：税前 30000 − (5000+4500+2000)=11500 = 18500 应纳税所得额；七级超额累进 LEVEL_3 ×20%−1410 = 2290。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  const btn = page.getByRole('button', { name: new RegExp(role) })
  await btn.waitFor({ state: 'visible' })
  await btn.click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'), { timeout: 20_000 })
}

test('学生 UI：个人所得税工作区 建题→填申报表→判分100→代扣代缴过账完税', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/iit')

  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.taskbar')).toContainText(/任务 #\d+/, { timeout: 20_000 })

  // 申报表填列（应纳税所得额 / 应纳税额）
  await page.getByTestId('in-TAXABLE_INCOME').fill('18500')
  await page.getByTestId('in-TAX_PAYABLE').fill('2290')
  await page.getByRole('button', { name: '提交判分' }).click()

  await expect(page.locator('.score')).toContainText('100.00')
  await expect(page.locator('.explain')).toContainText('标准答案精讲')
  await page.screenshot({ path: `${SHOTS}/iit-graded-100.png`, fullPage: true })

  // 代扣代缴过账完税
  await page.locator('.step', { hasText: '代扣代缴·完税' }).click()
  await page.getByRole('button', { name: '代扣代缴过账完税' }).click()
  await expect(page.getByText('应交税费 2221')).toBeVisible()
  await expect(page.getByText('C06 支付的各项税费').last()).toBeVisible()
  await expect(page.locator('.score').last()).toContainText('已缴款')
  await page.screenshot({ path: `${SHOTS}/iit-paid.png`, fullPage: true })
})
