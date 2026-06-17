import { defineConfig } from '@playwright/test'

// 临时隔离 E2E 配置（S10d 验证用）：跑隔离前端 5175（代理→8889），只匹配 assistant-model 用例。
// 不动共享 playwright.config.ts；验证完可删除本文件。
export default defineConfig({
  testDir: './e2e',
  testMatch: '**/assistant-model.spec.ts',
  fullyParallel: false,
  workers: 1,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: [['list']],
  outputDir: 'e2e/.output',
  use: {
    baseURL: 'http://localhost:5175',
    channel: 'msedge',
    headless: true,
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
    viewport: { width: 1366, height: 900 },
  },
})
