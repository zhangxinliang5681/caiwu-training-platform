import { test, expect, type Page } from '@playwright/test'

/**
 * S2 自动判分闭环 E2E（真后端 8888 + 真 MySQL）：
 *  教师发布任务+标准答案(API 预置) → 学生 UI 走 建账(开始)→期初激活→记账→提交判分→看满分
 *  → 教师 UI 看板看到该生成绩 → 人工改分 → 校验生效分。
 * 截图落 e2e/screenshots/ 作为 PR 对比附件。
 */

const API = 'http://localhost:8888'
const STUDENT_ID = 2023310101
const PERIOD = '2026-03'
const TITLE = `E2E判分-${Date.now()}`
const SHOTS = 'e2e/screenshots'

let taskId: number

test.describe.configure({ mode: 'serial' })

test.beforeAll(async ({ request }) => {
  // 取教师 JWT（发布任务 / 设标准答案 受 ROLE_TEACHER 保护）
  const loginResp = await request.post(`${API}/api/auth/login`, {
    data: { username: 'teacher', password: 'finlab123' },
  })
  expect(loginResp.ok()).toBeTruthy()
  const teacherToken = (await loginResp.json()).token
  const authHeaders = { Authorization: `Bearer ${teacherToken}` }

  // 教师预置：发布任务 + 标准答案（1001 借 400 / 6001 贷 400，各 50 分）
  const pub = await request.post(`${API}/api/training/tasks`, {
    headers: authHeaders,
    data: { title: TITLE, industry: 'MANUFACTURING', difficulty: '★', period: PERIOD, mode: 'PRACTICE' },
  })
  expect(pub.ok()).toBeTruthy()
  taskId = (await pub.json()).id

  const std = await request.put(`${API}/api/grading/tasks/${taskId}/standard`, {
    headers: authHeaders,
    data: [
      { accountCode: '1001', accountName: '库存现金', direction: 'DEBIT', expectedClosing: 400, weight: 50 },
      { accountCode: '6001', accountName: '主营业务收入', direction: 'CREDIT', expectedClosing: 400, weight: 50 },
    ],
  })
  expect(std.ok()).toBeTruthy()
})

async function demoLogin(page: Page, role: '学生' | '教师') {
  await page.goto('/login')
  await page.getByRole('button', { name: new RegExp(role) }).click()
  await expect(page).toHaveURL(new RegExp(role === '学生' ? '/student' : '/teacher'))
}

test('学生 UI：工作区 期初激活→仿真记账→提交判分→满分100', async ({ page }) => {
  await demoLogin(page, '学生')

  // 工作台找到本任务 → 开始（按任务建账并进入实训工作区）
  const row = page.getByRole('row', { name: new RegExp(TITLE) })
  await expect(row).toBeVisible()
  await row.getByRole('button', { name: /开始|继续/ }).click()
  await expect(page).toHaveURL(/workspace/)

  // 步骤①期初·激活（示例期初不影响 1001/6001 考点）
  await page.getByRole('button', { name: '示例期初并激活' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '激活' })).toBeVisible()

  // 步骤②仿真凭证录入（scope 到 .fin，避免与期初输入框混淆）：借 1001 400 / 贷 6001 400
  const ve = page.locator('.fin')
  await expect(ve).toBeVisible()
  await ve.getByPlaceholder('编码').nth(0).fill('1001')
  await ve.getByPlaceholder('0.00').nth(0).fill('400')   // row0 借方
  await ve.getByPlaceholder('编码').nth(1).fill('6001')
  await ve.getByPlaceholder('0.00').nth(3).fill('400')   // row1 贷方
  // 现金类科目(1001)须挂现金流量项目（强制标注），选第一个真实项目
  await ve.locator('.cf-sel').first().selectOption({ index: 1 })
  await expect(ve.getByText('借贷平衡 ✓')).toBeVisible()
  await ve.getByRole('button', { name: '保存凭证' }).click()
  await expect(page.locator('.el-message').filter({ hasText: '已保存并过账' })).toBeVisible()

  // 步骤③提交判分（任务条按钮 → 确认弹窗）
  await page.locator('.taskbar').getByRole('button', { name: '提交判分' }).click()
  await page.getByRole('button', { name: '确定' }).click()
  await expect(page.getByText('本次得分')).toBeVisible()
  await expect(page.locator('.score-row').getByText('100 分')).toBeVisible()
  await page.screenshot({ path: `${SHOTS}/student-workspace-100.png`, fullPage: true })
})

test('学生 UI：我的成绩页显示已评分 100', async ({ page }) => {
  await demoLogin(page, '学生')
  await page.goto('/student/scores')
  const row = page.getByRole('row', { name: new RegExp(TITLE) })
  await expect(row).toBeVisible()
  await expect(row.getByText('100 分')).toBeVisible()
  await page.screenshot({ path: `${SHOTS}/student-scores.png`, fullPage: true })
})

test('教师 UI：全班看板看到该生 → 人工改分 85 → 生效', async ({ page }) => {
  await demoLogin(page, '教师')
  await page.goto('/teacher/grading')

  // 选任务（顶部"实训任务"选择器）
  await page.locator('.el-select').first().click()
  await page.getByRole('option', { name: new RegExp(TITLE) }).click()

  // 看板出现该学生（学号）且自动满分
  const subRow = page.getByRole('row', { name: new RegExp(String(STUDENT_ID)) })
  await expect(subRow).toBeVisible()
  await expect(subRow.getByText('100 分')).toBeVisible()
  await page.screenshot({ path: `${SHOTS}/teacher-board.png`, fullPage: true })

  // 改分抽屉
  await subRow.getByRole('button', { name: '查看/改分' }).click()
  await expect(page.getByText('自动分')).toBeVisible()
  const scoreInput = page.locator('.el-input-number input')
  await scoreInput.fill('85')
  await page.getByPlaceholder('复核意见（可空）').fill('E2E：凭证摘要不规范扣15分')
  await page.getByRole('button', { name: '保存改分' }).click()

  // 看板生效分 85
  await expect(subRow.getByText('85 分')).toBeVisible()
  await page.screenshot({ path: `${SHOTS}/teacher-reviewed-85.png`, fullPage: true })
})
