// HTTP 客户端：基地址 + JWT + 幂等键 + 统一错误处理。各域 api 在此之上封装。
// 类型与请求函数由 packages/api-client（openapi 生成）提供。

export const API_BASE = import.meta.env.VITE_API_BASE ?? '/api'
export const USE_MSW = import.meta.env.VITE_USE_MSW === 'true'

// TODO S0: 引入 fetch 封装 + 拦截器（Authorization、Idempotency-Key、错误码映射）
export {}
