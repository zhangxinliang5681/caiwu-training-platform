import { defineConfig } from '@playwright/test'

/**
 * S2 判分闭环 E2E。前提：后端 8888 + 前端 5173 + 本机 MySQL 已在运行（见 docs/PRD/S2-grading-engine/workpad.md）。
 * 用本机 Edge（channel: msedge），免下载 Chromium。
 */
export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: [['list']],
  outputDir: 'e2e/.output',
  use: {
    baseURL: 'http://localhost:5173',
    channel: 'msedge',
    headless: true,
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
    viewport: { width: 1366, height: 900 },
  },
})
