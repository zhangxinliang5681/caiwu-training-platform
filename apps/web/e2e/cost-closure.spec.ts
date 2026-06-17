import { test, expect, type Page } from '@playwright/test'

/**
 * S6a 成本核算实训闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 成本核算工作区 → 示例建题 → 制造费用分配 → 约当产量完工/在产品划分 → 成本计算单 → 提交判分满分100
 *  → 完工成本结转过账（借1405/贷5001）。截图落 e2e/screenshots/。
 *  锚定算例：制造费用 40000/工时6000+4000→率4；甲完工73600/在产28400/单位92；乙不计在产58000/单位100；结转131600。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  await page.getByRole('button', { name: new RegExp(role) }).click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'))
}

test('学生 UI：成本核算工作区 建题→分配→约当产量划分→判分100→结转', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/cost')

  // 示例建题（建账激活 + 建成本核算题）
  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '题目已就绪' })).toBeVisible()

  // 步骤1 制造费用分配
  await page.getByTestId('in-OVERHEAD_RATE').fill('4')
  await page.getByTestId('in-OVERHEAD-甲').fill('24000')
  await page.getByTestId('in-OVERHEAD-乙').fill('16000')

  // 步骤2 完工/在产品划分（约当产量法）
  await page.locator('.step', { hasText: '完工·在产品划分' }).click()
  await page.getByTestId('in-FINISHED-甲').fill('73600')
  await page.getByTestId('in-WIP-甲').fill('28400')
  await page.getByTestId('in-FINISHED-乙').fill('58000')
  await page.getByTestId('in-WIP-乙').fill('0')

  // 步骤3 成本计算单 + 提交判分
  await page.locator('.step', { hasText: '成本计算单·判分' }).click()
  await page.getByTestId('in-UNIT-甲').fill('92')
  await page.getByTestId('in-UNIT-乙').fill('100')
  await page.getByTestId('in-CARRY').fill('131600')
  await page.getByRole('button', { name: '提交判分' }).click()

  await expect(page.locator('.score')).toContainText('100.00')
  await expect(page.locator('.explain')).toContainText('标准答案精讲')   // 练习模式精讲
  await page.screenshot({ path: `${SHOTS}/cost-graded-100.png`, fullPage: true })

  // 步骤4 完工成本结转过账
  await page.locator('.step', { hasText: '完工成本结转' }).click()
  await page.getByRole('button', { name: '完工成本结转过账' }).click()
  await expect(page.getByText('库存商品 1405')).toBeVisible()
  await expect(page.getByText(/金额 131600/)).toBeVisible()
  await page.screenshot({ path: `${SHOTS}/cost-carry-forward.png`, fullPage: true })
})
