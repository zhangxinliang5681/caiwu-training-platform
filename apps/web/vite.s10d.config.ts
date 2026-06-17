import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// 临时隔离配置（S10 验证用）：端口 5174、/api 代理到隔离后端 8889（独立 DB finlab_s10d）。
// 不动共享的 vite.config.ts / 5173 / 8888，验证完可删除本文件。
export default defineConfig({
  plugins: [vue()],
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  server: {
    port: 5174,
    proxy: { '/api': 'http://localhost:8889' },
  },
})
