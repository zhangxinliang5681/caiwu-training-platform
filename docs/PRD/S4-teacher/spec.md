# S4 · 教师端 — spec（grill-me 立项稿 · 2026-06-16）

切片：S4-teacher ｜ 阶段三 ｜ 立项：2026-06-16（功能先建后补立项，决策已拍板）

## grill-me 审讯纪要（挑剔 PM 六问 + 拍板）
> S4 为"先建后立项"：功能已实现并测试全绿，本节把关键假设逐条审清、锁为决策，消除空白假设。

| # | 审讯问题 | 拍板决策 |
|---|----------|----------|
| Q1 | **题库/统计归属**：题库案例与进度看板/成绩统计是按教师隔离还是全员共享？越权风险？ | **全教师共享**（教研组共建共享库）——任一教师可见/可发布全部案例，看板统计覆盖全部任务。**有意决定，非缺口**；后续如需隔离再加 owner 过滤（见不做）。 |
| Q2 | **标准答案维护**：案例改了标准答案，已发布任务跟着变吗？ | **不变**。发布=快照复制（案例 `case_standard_line` → 任务 `grading_standard_line`），二者独立；一案例可多次发布，互不影响。 |
| Q3 | **统计口径**：成绩统计用自动分还是生效分？ | **生效分**（含教师复核改分，回写的 `student_task.score`）。 |
| Q4 | **及格线/分数段**：及格线可配吗？分数段怎么分？ | 及格线**固定 60**（S4 不做可配）；分数段 `<60/60-69/70-79/80-89/90-100`，仅统计已评分学生。 |
| Q5 | **整班并发**：整班同时提交，看板/统计实时性？ | 看板/统计为**读时实时聚合**（`listTaskSubmissions` 现算），无缓存；整班规模下可接受（性能优化留后）。 |
| Q6 | **越权/边界**：teaching 会直接读 training/grading 的表吗？ | **否**。只用其公开接口聚合（ADR-006）；新增 ArchUnit `training_infra_not_leaked`/`grading_infra_not_leaked` 把边界升级为测试强制。`/api/teaching/**` 仅 ROLE_TEACHER。 |

**平台通用红线核对**：账套隔离（teaching 不碰学生账套数据，只读任务/作答聚合）✓；岗位权限（教师专属路径）✓；操作留痕（案例/任务带审计字段+version）✓；幂等（发布每次新建任务，非幂等属预期——重复发布=多个任务实例）；软删（case 表含 deleted_at）✓。

## 已有（S2 已做，不重复）
- 任务发布（TeacherTasks + training.publishTask）✅
- 标准答案维护 + 全班看板 + 人工复核改分（TeacherGrading + grading.review）✅

## 本切片做（S4 新增）
1. **题库 / 案例库**（finlab-teaching，新建）：可复用案例 = 标题/行业/难度/期间/默认模式/业务描述 + **标准答案模板**。教师建案例、列案例、**一键发布为实训任务**（复制案例字段→新任务 + 复制标准答案→该任务 grading 标准）。
2. **进度看板**：所有已发布任务的概览（总人数/已评分/平均分）。
3. **成绩统计**：选任务 → 状态分布（未开始/进行中/已提交/已评分）+ 平均/最高/最低分 + **分数段分布**（<60/60-69/70-79/80-89/90-100）。

## 设计
- teaching 域**只复用 TrainingService / GradingService 公开接口**（publishTask / listTasks / listTaskSubmissions / setStandard），不碰 training/grading 内部表（守 ArchUnit 边界）。
- 自有表：`training_case` + `case_standard_line`（V10）。
- 案例标准答案复用 `grading.dto.StandardLineDto`。
- /api/teaching/** 仅 ROLE_TEACHER。

## 不做（后续）
- **按教师隔离题库/统计**（owner 过滤）——本切片定为全员共享（Q1），如需隔离另开增量。
- 案例的原始单据附件/图片上传（无对象存储）。
- 班级/学生分组管理（无 class 表）→ later。
- 跨任务的学生纵向成长分析 / 及格线可配 → later。

## 验收（✅ 已达成，2026-06-16 立项通过）
- 五项子功能齐：任务发布(S2)/复核改分(S2) + 题库案例库 + 进度看板 + 成绩统计。
- 后端 IT（建案例→发布→任务带标准→学生提交→统计反映）真 MySQL 绿；**ArchUnit 6/6**（含 infra 不外溢）不破边界。
- 前端 TeacherCases / TeacherStats 替换占位；typecheck+build 绿；verify.sh exit 0；**Playwright E2E 4/4**。
- 术语 §7、ADR-006、§7 十问复核、module-map 全部同步。
- **结论：S4 立项通过，决策已锁（Q1-Q6）；从 WIP 转为完成。**
