// teaching 域唯一对外出口（barrel）。只从这里导出该域可复用单元，禁止跨域深 import。
export * as teachingApi from './api/teaching'
export type { CaseView, CreateCaseRequest, TaskStatsView, ProgressRow } from './api/teaching'
export * as courseApi from './api/courses'
export type { CourseView, CourseRequest } from './api/courses'
