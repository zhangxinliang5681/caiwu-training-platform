import { test, expect, type Page } from '@playwright/test'

/**
 * S6e 分批法成本核算闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 分批法工作区 → 示例建题 → 填批次成本（完工批含期初累计/未完工批留存）→ 判分100。
 *  标准：批#001 分得制造费用6000、完工51000(46000本期+5000期初)、单位510；批#002 在产17000(14000+3000)。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  await page.getByRole('button', { name: new RegExp(role) }).click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'))
}

test('学生 UI：分批法成本核算 跨期累计 判分100', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/batch')

  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '题目已就绪' })).toBeVisible()

  await page.getByTestId('b-rate').fill('1')
  await page.getByTestId('b-oh-批#001').fill('6000')
  await page.getByTestId('b-fin-批#001').fill('51000')
  await page.getByTestId('b-wip-批#001').fill('0')
  await page.getByTestId('b-unit-批#001').fill('510')
  await page.getByTestId('b-oh-批#002').fill('4000')
  await page.getByTestId('b-fin-批#002').fill('0')
  await page.getByTestId('b-wip-批#002').fill('17000')
  await page.getByTestId('b-unit-批#002').fill('0')
  await page.getByTestId('b-carry').fill('51000')

  await page.getByRole('button', { name: '提交判分' }).click()
  await expect(page.locator('.score')).toContainText('100.00')
  await page.screenshot({ path: `${SHOTS}/batch-graded-100.png`, fullPage: true })
})
