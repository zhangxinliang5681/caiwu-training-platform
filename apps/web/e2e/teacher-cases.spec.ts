import { test, expect, type Page } from '@playwright/test'

// S4 教师端 E2E：建案例（含标准答案）→ 发布为任务 → 进度看板可见。
const CASE_TITLE = `E2E案例-${Date.now()}`
const SHOTS = 'e2e/screenshots'

async function teacherLogin(page: Page) {
  await page.goto('/login')
  await page.getByRole('button', { name: /教师/ }).click()
  await expect(page).toHaveURL(/teacher/)
}

test('教师 UI：建案例→发布为任务→进度看板可见', async ({ page }) => {
  await teacherLogin(page)
  await page.goto('/teacher/cases')

  // 新建案例
  await page.getByRole('button', { name: '新建案例' }).click()
  await page.getByPlaceholder('如：工业企业会计综合实训(3月)').fill(CASE_TITLE)
  // 标准答案首行：1001 库存现金 借 400 权重(默认10)
  await page.getByPlaceholder('1001').fill('1001')
  await page.getByPlaceholder('库存现金').fill('库存现金')
  await page.getByPlaceholder('0.00').fill('400')
  await page.getByRole('button', { name: '保存案例' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '案例已保存' })).toBeVisible()

  // 发布为任务
  const caseRow = page.getByRole('row', { name: new RegExp(CASE_TITLE) })
  await expect(caseRow).toBeVisible()
  await caseRow.getByRole('button', { name: '发布为任务' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '已发布为实训任务' })).toBeVisible()
  await page.screenshot({ path: `${SHOTS}/teacher-cases.png`, fullPage: true })

  // 进度看板可见该任务
  await page.goto('/teacher/stats')
  await expect(page.getByRole('row', { name: new RegExp(CASE_TITLE) })).toBeVisible()
  await page.screenshot({ path: `${SHOTS}/teacher-stats.png`, fullPage: true })
})
