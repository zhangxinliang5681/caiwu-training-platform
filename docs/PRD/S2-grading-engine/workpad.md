# S2 · 实训闭环 MVP（自动判分引擎）— workpad（中断续跑凭据）

切片：S2-grading-engine ｜ 阶段二 ｜ 开始：2026-06-16

## 范围
一道工业题端到端：建账 → 填凭证 → 记账 → 出报表 → **自动判分**。本次完成判分后端 + 实训提交闭环。

## 判分口径（已定）
**结果比对法**：逐条标准答案（按科目期末余额：科目 + 方向 + 金额 + 考点权重）与学生账套科目余额表（读侧 ReportingService.trialBalance）比对，按权重百分制计分，定位错误。
- CORRECT 方向+金额都对 → 得满权重
- WRONG_AMOUNT 方向对金额错 → 0
- WRONG_DIRECTION 金额相等符号相反（余额做反方向）→ 0
- MISSING 科目无余额/漏做 → 0
- score = round(Σ得分权重 ÷ Σ总权重 × 100)，BigDecimal HALF_UP（红线：判分不用 float）

## 已完成（后端）
- [x] 领域纯 Java：`finlab-grading/domain` GradingEngine + StandardLine/ActualBalance/LineOutcome/GradingResult/LineStatus。**单测 GradingEngineTest 4 例全绿**（满分/部分分定位/方向反/缺标准答案 STANDARD_NOT_SET）。
- [x] Flyway `V7__grading.sql`：grading_standard_line（任务标准答案）+ grading_result（表头，student_task_id 唯一→重判覆盖）+ grading_result_line（逐科目明细，错误定位）。
- [x] 持久化：3×(PO+Mapper) MyBatis-Plus。
- [x] 服务 `GradingService`（grading 域对外契约，只读账不改账）：
  - setStandard(tenant, taskId, lines) 覆盖式维护标准答案
  - grade(GradeRequest) 拉余额→引擎比对→幂等落库（清旧表头+明细再插）→返回视图
  - getResult(studentTaskId) 读侧
- [x] REST `GradingController`：PUT /api/grading/tasks/{taskId}/standard、GET /api/grading/student-tasks/{studentTaskId}/result。
- [x] **实训提交闭环**：TrainingService.submitTask(taskId, studentId)——置 SUBMITTED→调 grading.grade→回写 student_task.score 置 GRADED；POST /api/training/tasks/{taskId}/submit?studentId=。
- [x] IT `GradingServiceIT` 2 例**真 MySQL 全绿**：①全对满分100+回写GRADED+getResult一致+重判幂等 ②漏做与金额错部分得分40+逐科目定位(CORRECT/MISSING/WRONG_AMOUNT)。

## 验证状态
- `mvn test`（单测+ArchUnit）全绿：grading 域单测 4、ArchUnit 4/4（边界守住：grading 只依赖 accounting-api，training→grading 无环）。
- `mvn verify`（failsafe，真 MySQL）grading IT 2 例全绿。当前总计：单测 12（accounting 8 + grading 4）+ IT 17（原 15 + grading 2）。
- 注：跑 verify 时若本机 `java -jar finlab.jar`(8888) 在跑会锁 finlab.jar 致 repackage 失败，加 `-Dspring-boot.repackage.skip=true` 即可（IT 不需 fat jar）。

## 已完成（前端，typecheck + vite build + verify.sh 全绿）
- [x] SDK 重生成：StudentTaskView 加 studentTaskId（判分结果按它查询）；openapi.yaml + packages/api-client/schema.ts 重生成，含 grading/submit 路径。
- [x] api：modules/grading/api（setStandard/getResult）+ index barrel；modules/training/api 加 submitTask。
- [x] 会话：session 加 taskId；StudentHome 进入实训时一并写入（提交判分需要）。
- [x] 学生工作区 AccountingDemo：底部「提交并自动判分」卡——调 submit→显示分数(色阶 tag)+逐科目结果表(标准/实际期末、结论 tag、得分、错误定位说明)。
- [x] 学生「我的成绩」页 /student/scores：列任务成绩 + 抽屉查看判分详情（getResult by studentTaskId）。
- [x] 教师「批改复核·标准答案维护」页 /teacher/grading：选任务→编辑标准答案行(科目/方向/期末余额/权重)→保存(PUT 覆盖式)。路由替换原占位。

## 已完成（教师复核改分 + 错题本，真 MySQL IT + verify.sh 全绿）
- [x] 后端复核改分（白盒，TDD）：V8 迁移 grading_result 加 reviewed_score/reviewer_id/review_comment/reviewed_at。**生效分=reviewedScore 有则取之，否则=自动分**（保留自动分可追溯）。GradingResultView 加 autoScore/reviewedScore/reviewComment。GradingService.review(studentTaskId,score,reviewerId,comment)（须已判分否则 RESULT_NOT_FOUND，幂等可反复改）。TrainingService.listTaskSubmissions(taskId)（全班看板）+ reviewScore（编排：调 grading.review→回写 student_task 生效分）。SubmissionView/ReviewScoreRequest。REST：GET /api/training/tasks/{id}/submissions、POST /api/training/student-tasks/{id}/review。
- [x] IT GradingServiceIT 加第 3 例「教师复核改分_生效分覆盖自动分并保留自动分」：自动满分100→改85(生效85/自动100保留/意见)→getResult+看板+我的成绩均生效分→再改90幂等。**GradingServiceIT 3 例真 MySQL 全绿**。
- [x] 教师页 /teacher/grading 扩为两段：标准答案维护 + **全班作答看板**（选任务→列学生 状态/账套/得分→「查看/改分」抽屉：自动分vs生效分、改分输入+意见、逐科目明细）。
- [x] 学生错题本 /student/mistakes：汇总各 GRADED 任务 getResult 的非 CORRECT 行（任务/科目/标准vs实际/结论/定位说明）。路由替换占位。

## 当前测试矩阵
单测 12（accounting 8 + grading 4）+ IT **18**（原 15 + grading 3）。verify.sh exit 0（后端编译+ArchUnit 4/4 + 前端 typecheck）。前端 vite build 绿。

## 已完成（E2E 回归，Playwright 3/3 全绿）
- [x] Playwright 接入：用本机 **Edge（channel: msedge）免下载 Chromium**（npmmirror 无对应 CfT 构建，故弃下载）。playwright.config.ts（baseURL 5173，headless，workers 1，screenshot only-on-failure）；`pnpm e2e` 脚本。前提：后端 8888（已重打 fat jar + V1–V8 迁移）+ 前端 5173 + 本机 MySQL 在跑。
- [x] e2e/grading-closure.spec.ts（serial，真后端真库）：
  - 学生 UI 全闭环：Demo 登录→工作台「开始」(建账)→录入示例期初并激活→多分录记账(借1001 400/贷6001 400)→借贷平衡→记账过账→提交并自动判分→**本次得分 100/100**。
  - 学生「我的成绩」页显示该任务 100 分。
  - 教师 UI：/teacher/grading 选任务→全班看板见学号 2023310101 自动 100→「查看/改分」抽屉改 85→保存→**看板生效分 85**。
  - 标准答案经 API 预置（beforeAll）；截图落 e2e/screenshots/（student-graded-100 / student-scores / teacher-board / teacher-reviewed-85，作 PR 附件，.gitignore 忽略 .output 瞬时产物）。
- 已核对截图：科目余额表 1001/6001 各 400 试算平衡；判分卡 100 分逐科目正确；教师看板改分后 85 分。

## 切片完成复核（§7 十问，2026-06-16）
【系统设计】
1. module-map.md 更新？ — 否，已覆盖 grading/training 职责与依赖方向（grading→accounting-api、training→grading）。
2. ubiquitous-language 遗漏术语？ — **是，已补**：§6.1 加 standardLine/gradingResult/autoScore/reviewedScore/生效分 score/lineStatus(4 态)/mistakeBook/studentTaskStatus，并注明 S2 采"结果比对法"。
3. 浅层模块？ — 否，grading 契约清晰（setStandard/grade/getResult/review）。
4. 跨模块内部 import？ — 否，ArchUnit 4/4 绿；grading 只依赖 accounting-api，training 经 grading 公开接口。
5. project-memory 追加约束？ — 已建 `.github/agent/memory/project-memory.md`（红线 + 坑表）。
6. decisions-log 补 ADR？ — **是**，ADR-004（判分结果比对法 + 幂等 + 生效分）。
【客户对齐】
7. Vue 与 HTML demo 一致？ — N/A，S2 沿用 S1"直接建引擎"决策跳过 HTML demo，以《界面设计文档》为参照。
8. customer-signoff 锁定项？ — 无（S2 未走签字）。
9. 开放问题全实现？ — 自动判分/提交闭环/复核改分/错题本全实现；遗留：教师标准答案页未回显、真 RBAC（S0）。
10. 出现未确认的新视觉/交互？ — 新增学生判分卡/成绩/错题本、教师看板/改分抽屉，均据《界面设计文档》；**需课堂演示时向任课教师确认**。

## Act 合并（2026-06-16）
- [x] ai-coding-ok 三层记忆落地：`AGENTS.md` + `.github/agent/memory/{project-memory,decisions-log,task-history}.md` 填实（保留项目专属 CLAUDE.md 不覆盖）；`.github/project-metadata.yml`、CI workflows 改为本项目真实 gate。skill verify.sh exit 0（16 文件齐）。
- [x] task-history TASK-003/004/005/006 记录 S2 全过程。
- 注：merge 到 main 走人工/land（红线禁直接 gh pr merge）。

## S2 收尾剩余（非阻塞）
- [ ] 教师标准答案维护页回显已存答案（需加 GET standard 端点）——小增强。
- [ ] `.github/agent/` 下框架文 system-prompt/coding-standards/workflows/copilot-instructions 仍是 ai-coding-ok 通用模板（含占位），与 CLAUDE.md 重叠，按需再特化。

## 决策（待汇入 decisions-log.md）
- ADR-004（S2）：判分采用「期末科目余额结果比对」而非「凭证逐笔比对」——与学生解题路径解耦，只判最终账面结果，稳健且贴合会计实训判分惯例。标准答案按科目余额维护，考点即权重。
- 幂等：grade 以 student_task_id 唯一约束 + 删旧重插实现重判覆盖（红线：提交判分必须幂等）。
