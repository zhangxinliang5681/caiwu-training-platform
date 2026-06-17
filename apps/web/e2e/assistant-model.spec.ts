import { test, expect, type Page } from '@playwright/test'

/**
 * S10d 模型自助配置 E2E（隔离栈 5175→8889，ADR-016）：管理员 UI 加模型→列表掩码可见→启用→删除。
 * 验证「模型配置的界面」：密钥只显示掩码（永不回显明文）、运行时启用切换。
 */

const MODEL_ID = `deepseek-e2e-${Date.now() % 100000}`

async function adminLogin(page: Page) {
  await page.goto('/login')
  await page.getByRole('button', { name: /管理端/ }).click()
  await expect(page).toHaveURL(/\/admin/)
}

test('管理员 UI：模型配置 加→掩码可见→启用→删除', async ({ page }) => {
  await adminLogin(page)
  await page.goto('/admin/assistant')

  // 模型配置卡存在
  await expect(page.getByText('模型配置', { exact: true })).toBeVisible()

  // 添加一个 openai 兼容模型（默认厂商即 openai）
  await page.getByRole('button', { name: '+ 添加模型' }).click()
  const dialog = page.getByRole('dialog')
  await dialog.getByPlaceholder(/claude-sonnet-4-6/).fill(MODEL_ID)
  await dialog.getByPlaceholder(/留空用默认/).fill('https://api.deepseek.com')
  await dialog.getByPlaceholder(/密钥（加密入库/).fill('sk-PLAINTEXT-MUST-NOT-SHOW-1234')
  await dialog.getByRole('button', { name: '保存' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '已保存' })).toBeVisible()

  // 列表可见：模型 id + 密钥掩码（不得出现明文）
  const row = page.getByRole('row').filter({ hasText: MODEL_ID })
  await expect(row).toBeVisible()
  await expect(row).toContainText('••••')
  await expect(row).not.toContainText('PLAINTEXT')

  // 启用 → 出现「使用中」
  await row.getByRole('button', { name: '启用' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '已启用' })).toBeVisible()
  await expect(page.getByRole('row').filter({ hasText: MODEL_ID })).toContainText('使用中')

  // 截图存档
  await page.screenshot({ path: 'e2e/screenshots/s10d-model-config.png', fullPage: true })

  // 删除 → 确认 → 从列表消失
  await page.getByRole('row').filter({ hasText: MODEL_ID }).getByRole('button', { name: '删除' }).click()
  await page.getByRole('button', { name: '确定' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '已删除' })).toBeVisible()
  await expect(page.getByRole('row').filter({ hasText: MODEL_ID })).toHaveCount(0)
})
