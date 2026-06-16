# S4 · 教师端 — workpad

切片：S4-teacher ｜ 阶段三 ｜ 2026-06-16
注：未走 grill-me 正式立项验收（同 S0-S3 直接建）；功能 + 测试已绿。

## 进度（✅ 完成）
- [x] spec.md
- [x] teaching pom（+mybatis-plus +spring-webmvc）+ V10（training_case + case_standard_line）
- [x] infra（Case/CaseStandardLine PO+Mapper）+ dto（CaseView/CreateCaseRequest/TaskStatsView(含 Bucket)/ProgressRow）
- [x] TeachingService + impl：listCases / createCase / **publishCase**（复用 TrainingService.publishTask + GradingService.setStandard）/ taskStats / progress。**只用 training/grading 公开接口**，不碰内部表（守 ArchUnit）。
- [x] TeachingController（/api/teaching/cases GET+POST、/cases/{id}/publish、/progress、/tasks/{id}/stats）+ SecurityConfig /api/teaching/** ROLE_TEACHER
- [x] TeachingServiceIT（建案例→发布→学生作答→成绩统计/进度反映）真 MySQL 绿；openapi 重导 + SDK 重生成
- [x] 前端 modules/teaching/api + TeacherCases（题库列表 + 新建案例含标准答案 + 一键发布）+ TeacherStats（进度看板 + 成绩统计：状态计数 + 平均/最高/最低 + 及格率 + 分数段条形图）；路由替换占位
- [x] E2E teacher-cases.spec（建案例→发布→进度看板可见）；总 E2E 4/4 全绿；verify.sh exit 0

## 设计要点
- teaching 域**复用上游公开接口**（不依赖 training/grading 内部表）→ ArchUnit 不破，模块边界清晰。
- 案例标准答案复用 grading.dto.StandardLineDto；发布 = publishTask + setStandard 复制。
- 成绩统计/进度全部由 TrainingService.listTaskSubmissions 聚合，teaching 不直接读 student_task。

## 不做（spec 已列）
案例原始单据附件上传 / 班级学生分组 / 跨任务纵向成长分析。

## 待办（正式验收）
若要正式立项：补 grill-me spec 评审 + 第 7 节 10 问复核 + 客户对齐。当前为功能完成态。
