import { test, expect, type Page } from '@playwright/test'

/**
 * 标准答案回显 E2E（真后端 8888）：教师在「标准答案维护」选已设答案的任务，
 * 编辑器自动回填已存的科目行（此前缺口：选任务只加载作答、不回显标准答案）。
 */

const API = 'http://localhost:8888'
const TITLE = `E2E回显-${Date.now()}`
let taskId: number

test.beforeAll(async ({ request }) => {
  const login = await request.post(`${API}/api/auth/login`, { data: { username: 'teacher', password: 'finlab123' } })
  const auth = { Authorization: `Bearer ${(await login.json()).token}` }
  const pub = await request.post(`${API}/api/training/tasks`, {
    headers: auth,
    data: { title: TITLE, industry: 'MANUFACTURING', difficulty: '★', period: '2026-03', mode: 'PRACTICE' },
  })
  taskId = (await pub.json()).id
  const std = await request.put(`${API}/api/grading/tasks/${taskId}/standard`, {
    headers: auth,
    data: [
      { accountCode: '1001', accountName: '库存现金', direction: 'DEBIT', expectedClosing: 400, weight: 50 },
      { accountCode: '6001', accountName: '主营业务收入', direction: 'CREDIT', expectedClosing: 400, weight: 50 },
    ],
  })
  expect(std.ok()).toBeTruthy()
})

async function teacherLogin(page: Page) {
  await page.goto('/login')
  await page.getByRole('button', { name: /教师/ }).click()
  await expect(page).toHaveURL(/\/teacher/)
}

test('教师 UI：选任务回显已存标准答案', async ({ page }) => {
  await teacherLogin(page)
  await page.goto('/teacher/grading')

  // 选刚预置的任务
  await page.locator('.el-select').first().click()
  await page.getByRole('option', { name: new RegExp(TITLE) }).click()

  // 标准答案维护表回填两行：科目编码 1001 / 6001、名称 库存现金（输入框 value 被回显）
  const stdCard = page.locator('.el-card').filter({ hasText: '标准答案维护' })
  await expect(stdCard.getByPlaceholder('如 1001').nth(0)).toHaveValue('1001')
  await expect(stdCard.getByPlaceholder('如 1001').nth(1)).toHaveValue('6001')
  await expect(stdCard.getByPlaceholder('如 库存现金').nth(0)).toHaveValue('库存现金')
})
