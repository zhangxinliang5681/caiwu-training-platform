import { test, expect, type Page } from '@playwright/test'

/**
 * S8a 财务分析闭环 E2E（真后端 8888 + 真 MySQL）：
 *  学生 UI → 财务分析工作区 → 示例建题 → 逐比率填列（偿债/盈利/营运三大类）→ 提交判分满分100 → 练习态标答精讲。
 *  锚定算例（资产 1000000 = 负债 400000 + 权益 600000）：偿债/盈利/营运 11 比率 + 发展能力 4 比率 = 15。
 *   流动比率 2.00 / 速动比率 1.33 / 资产负债率 40.00 / 产权比率 0.67 /
 *   毛利率 37.50 / 净利率 15.00 / ROE 20.00 / ROA 12.00 / 应收周转 5.33 / 存货周转 2.50 / 总资产周转 0.80 /
 *   营收增长率 25.00 / 净利润增长率 20.00 / 总资产增长率 25.00 / 资本积累率 20.00。
 */
const SHOTS = 'e2e/screenshots'

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  const btn = page.getByRole('button', { name: new RegExp(role) })
  await btn.waitFor({ state: 'visible' })
  await btn.click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'), { timeout: 20_000 })
}

const STD: Record<string, string> = {
  CURRENT_RATIO: '2.00', QUICK_RATIO: '1.33', ASSET_LIABILITY_RATIO: '40.00', EQUITY_RATIO: '0.67',
  GROSS_PROFIT_MARGIN: '37.50', NET_PROFIT_MARGIN: '15.00', RETURN_ON_EQUITY: '20.00', RETURN_ON_ASSETS: '12.00',
  RECEIVABLE_TURNOVER: '5.33', INVENTORY_TURNOVER: '2.50', TOTAL_ASSET_TURNOVER: '0.80',
  REVENUE_GROWTH_RATE: '25.00', NET_PROFIT_GROWTH_RATE: '20.00', TOTAL_ASSET_GROWTH_RATE: '25.00', CAPITAL_ACCUMULATION_RATE: '20.00',
}

test('学生 UI：财务分析工作区 建题→填15比率(含发展能力)→判分100→标答精讲', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/analysis')

  await page.getByRole('button', { name: '示例建题' }).click()
  await expect(page.locator('.taskbar')).toContainText(/任务 #\d+/, { timeout: 20_000 })

  // 逐比率填列（三大类 11 项）
  for (const [key, val] of Object.entries(STD)) {
    await page.getByTestId(`in-${key}`).fill(val)
  }
  await page.getByRole('button', { name: '提交判分' }).click()

  await expect(page.locator('.score')).toContainText('100.00')
  await expect(page.locator('.explain')).toContainText('标准答案精讲')
  await page.screenshot({ path: `${SHOTS}/analysis-graded-100.png`, fullPage: true })
})
