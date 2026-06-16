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

## 切片完成复核（§7 十问，2026-06-16）
【系统设计】
1. module-map 更新？ — 否，已准确（finlab-teaching 行=发布/题库/进度/复核改分/统计；依赖 teaching→training,grading；S4 映射在）。
2. ubiquitous-language 遗漏术语？ — **已补 §7 教学组织**（case/caseStandardLine/publishCase/progress/taskStats/distribution/passRate）。
3. 浅层模块？ — 否，TeachingService 5 方法契约清晰，复用上游接口无浅暴露。
4. 跨模块内部 import？ — 否。teaching 只用 TrainingService/GradingService 公开接口；**新增 ArchUnit 规则 training_infra_not_leaked/grading_infra_not_leaked 把"不碰他域 infra"升级为测试强制（ArchUnit 6/6 绿）**。
5. project-memory 追加约束？ — 已更（teaching 模块行 + Flyway V10 + ArchUnit 6）。
6. decisions-log 补 ADR？ — **ADR-006**（teaching 复用上游公开接口聚合 + infra 不外溢规则）。
【客户对齐】
7. Vue 与 HTML demo 一致？ — N/A，S4 无专门 HTML demo（教师工具页，遵教师端通用风格 el-card/table/dialog）。
8. customer-signoff 锁定项？ — 无（未走签字）。
9. 开放问题全实现？ — 题库/案例库✅ 进度看板✅ 成绩统计✅；任务发布✅(S2) 复核改分✅(S2)。S4 五项子功能全到位。
10. 出现未确认的新视觉/交互？ — 新增 TeacherCases/TeacherStats（题库列表+新建案例 dialog；进度看板+分数段条形图），走教师端通用风格；**需课堂演示向任课教师确认**。

## 整改/遗留
- ① 正式 grill-me 立项评审（step 1）未补——用户标注 WIP；功能与测试已完整（同 S0-S3 直接建模式）。
- ② 案例原始单据附件 / 班级分组 / 纵向成长分析 见 spec 不做清单，留后续。

## ✅ S4 节点判定
五项子功能齐 + 后端 IT + ArchUnit 6/6 + E2E 4/4 + 术语/ADR/module-map/记忆同步完成 → **S4 功能节点完成**（差正式 grill-me 立项一步，按用户口径仍标 WIP/未立项验收）。
