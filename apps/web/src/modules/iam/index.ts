// iam 域唯一对外出口（barrel）。只从这里导出该域可复用单元，禁止跨域深 import。
export * as authApi from './api/auth'
export type { UserView, LoginResponse } from './api/auth'
