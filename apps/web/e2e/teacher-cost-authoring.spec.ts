import { test, expect, type Page } from '@playwright/test'

/**
 * 教师成本核算出题 E2E（真后端 8888 + 真 MySQL）：
 *  教师登录 → 成本核算出题页 → 默认品种法参数 → 「算标准答案」→ 引擎实时算出
 *  分配率 4 / 结转合计 131600；再切分步法算出 产成品总成本 32711.11。证明教师出题即时引擎复核。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  await page.getByRole('button', { name: new RegExp(role) }).click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'))
}

test('教师 UI：成本核算出题 引擎算标准答案（品种法 + 分步法）', async ({ page }) => {
  await demoLogin(page, '教师')
  await page.goto('/teacher/cost-cases')

  // 品种法：默认锚定算例 → 引擎标答 分配率4 / 结转131600
  await page.getByTestId('compute-standard').click()
  await expect(page.getByTestId('std-variety')).toBeVisible()
  await expect(page.getByTestId('std-rate')).toHaveText('4')
  await expect(page.getByTestId('std-carry')).toHaveText('131600.00')
  await page.screenshot({ path: `${SHOTS}/teacher-cost-variety.png`, fullPage: true })

  // 切分步法 → 引擎标答 产成品总成本 32711.11 / 单位 408.89
  await page.getByTestId('method-group').getByText('分步法').click()
  await page.getByTestId('compute-standard').click()
  await expect(page.getByTestId('std-step')).toBeVisible()
  await expect(page.getByTestId('std-fg')).toHaveText('32711.11')
  await expect(page.getByTestId('std-fu')).toHaveText('408.89')
  await page.screenshot({ path: `${SHOTS}/teacher-cost-step.png`, fullPage: true })
})
