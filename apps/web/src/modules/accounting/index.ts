// accounting 域唯一对外出口（barrel）。只从这里导出该域可复用单元，禁止跨域深 import。
export * as accountingApi from './api/accounting'
export * as catalogApi from './api/catalog'
export * as cashierApi from './api/cashier'
export * as costApi from './api/cost'
