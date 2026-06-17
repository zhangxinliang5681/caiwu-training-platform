import { test, expect, type Page } from '@playwright/test'

/**
 * S6c 辅助生产费用分配闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 辅助生产分配工作区 → 直接分配法 示例建题 → 填分配额 → 提交判分满分100。
 *  直接法标准：供电→基本3500/管理500；供水→基本972/管理108。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  await page.getByRole('button', { name: new RegExp(role) }).click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'))
}

test('学生 UI：辅助生产费用分配（直接分配法）判分100', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/aux')

  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '题目已就绪' })).toBeVisible()

  await page.getByTestId('a-供电-基本车间').fill('3500')
  await page.getByTestId('a-供电-管理').fill('500')
  await page.getByTestId('a-供水-基本车间').fill('972')
  await page.getByTestId('a-供水-管理').fill('108')

  await page.getByRole('button', { name: '提交判分' }).click()
  await expect(page.locator('.score')).toContainText('100.00')
  await expect(page.locator('.explain')).toContainText('标准答案精讲')
  await page.screenshot({ path: `${SHOTS}/aux-graded-100.png`, fullPage: true })
})
