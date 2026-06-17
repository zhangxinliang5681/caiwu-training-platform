import { test, expect, type Page } from '@playwright/test'

/**
 * S6f 分步法成本核算闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 分步法工作区 → 示例建题 → 逐步结转填值（末步含在产品约当分层）→ 判分100。
 *  标准：车间一全部完工转出 32000(单位320)；车间二转入 32000 + 本步 8000，
 *        转入+材料层按完工100、加工层按约当90 → 完工 32711.11、在产 7288.89、产成品单位 408.89。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  await page.getByRole('button', { name: new RegExp(role) }).click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'))
}

test('学生 UI：分步法逐步结转 约当分层 判分100', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/step')

  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '题目已就绪' })).toBeVisible()

  // 车间一：全部完工转出
  await page.getByTestId('s-tin-车间一').fill('0')
  await page.getByTestId('s-fin-车间一').fill('32000')
  await page.getByTestId('s-wip-车间一').fill('0')
  await page.getByTestId('s-unit-车间一').fill('320')
  // 车间二：转入 32000，末步含在产品约当分层
  await page.getByTestId('s-tin-车间二').fill('32000')
  await page.getByTestId('s-fin-车间二').fill('32711.11')
  await page.getByTestId('s-wip-车间二').fill('7288.89')
  await page.getByTestId('s-unit-车间二').fill('408.89')
  // 产成品汇总
  await page.getByTestId('s-fg').fill('32711.11')
  await page.getByTestId('s-fu').fill('408.89')

  await page.getByRole('button', { name: '提交判分' }).click()
  await expect(page.getByTestId('s-score')).toContainText('100.00')
  await page.screenshot({ path: `${SHOTS}/step-graded-100.png`, fullPage: true })
})
