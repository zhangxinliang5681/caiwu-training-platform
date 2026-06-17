import { test, expect, type Page } from '@playwright/test'

/**
 * 课程管理 E2E（真后端 8888，ADR-014）：管理员 UI 建课程→列表可见→编辑→删除（软删后消失）。
 * 验证 /admin/courses 从占位页转为真实 CRUD。
 */

const CODE = `E2E${Date.now() % 100000}`

async function adminLogin(page: Page) {
  await page.goto('/login')
  await page.getByRole('button', { name: /管理端/ }).click()
  await expect(page).toHaveURL(/\/admin/)
}

test('管理员 UI：课程管理 建→查→改→删', async ({ page }) => {
  await adminLogin(page)
  await page.goto('/admin/courses')

  // 新建
  await page.getByRole('button', { name: '+ 新建课程' }).click()
  await page.getByPlaceholder('如 FIN101').fill(CODE)
  await page.getByPlaceholder('如 基础会计').fill('E2E 测试课程')
  await page.getByPlaceholder('如 2026-春').fill('2026-春')
  await page.getByRole('button', { name: '创建' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '课程已创建' })).toBeVisible()

  // 列表可见
  const row = page.getByRole('row').filter({ hasText: CODE })
  await expect(row).toBeVisible()
  await expect(row).toContainText('E2E 测试课程')

  // 编辑改名
  await row.getByRole('button', { name: '编辑' }).click()
  await page.getByPlaceholder('如 基础会计').fill('E2E 课程(改)')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '课程已更新' })).toBeVisible()
  await expect(page.getByRole('row').filter({ hasText: CODE })).toContainText('E2E 课程(改)')

  // 删除（软删后从列表消失）
  await page.getByRole('row').filter({ hasText: CODE }).getByRole('button', { name: '删除' }).click()
  await page.getByRole('button', { name: '确定' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '已删除' })).toBeVisible()
  await expect(page.getByRole('row').filter({ hasText: CODE })).toHaveCount(0)
})
