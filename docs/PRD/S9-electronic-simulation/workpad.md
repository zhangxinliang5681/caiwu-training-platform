# S9 workpad（中断续跑）

> 记录当前卡在第几步，下次会话读此续跑。

## 当前状态：S9a 报表导出 — ✅ 后端+前端绿，E2E 待隔离实跑

- [x] 步1 grill-me 立项（Q1 切分 导出→防作弊→压测→界面→部署；Q2 后端 POI xlsx 无 PDF；Q3 全套 6 报表；Q4 单报表+全套打包两端）→ spec.md
- [x] 步7 后端 TDD：bootstrap 加 poi-ooxml 5.3.0 → com.finlab.report（ReportExportService+Controller）→ ReportExportServiceTest **5/5** → 全反应堆 **mvn test BUILD SUCCESS / ArchUnit 9/9 零 churn**
- [x] 步4 前端：accounting.ts +exportReport/exportWorkbook（裸 fetch blob 下载）+ Workspace.vue 报表区「导出全套账表」+各 tab「导出本表」→ **pnpm build ✓**
- [ ] 步10 E2E：导出触发下载（按需隔离实跑——共享 8888 实例无新 Controller，守"重启需协调"；后端已由 ReportExportServiceTest 灰盒覆盖）
- [x] 步12 Act：task-history TASK-043 + ADR-019 + project-memory（com.finlab.report 模块行）+ ubiquitous-language §9

## S9b 防作弊加固 — ✅ 后端+前端绿，E2E 待隔离实跑

- [x] grill-me 勘察现有防作弊 + 锁定真缺口（考核提交后后端无状态锁定）；Q1 拍板 锁定先做、时间窗口拆 S9b-2 → spec §2
- [x] accounting-api `AccountSetService.lock`；accounting-core lock 置 LOCKED + postVoucher 拒 LOCKED(EXAM_TASK_LOCKED)；training submitTask 考核重交拒绝+判分后锁账套（练习不锁）
- [x] 修 FakeAccountSet 补 lock 实现（接口新增方法连带）；扩 TrainingServiceIT **3/3 真库**（考核锁定禁重记账/禁重交 + 练习可重交）；全反应堆 BUILD SUCCESS / ArchUnit 9/9
- [x] 前端 Workspace examLocked 提示 + 锁后隐藏 VoucherEntry；pnpm build ✓
- [x] Act：TASK-045 + ADR-020 + project-memory 红线6注 + ubiquitous-language §10
- [ ] E2E 隔离实跑（按需，共享 8888 实例无 lock 逻辑）

## S9b-2 任务时间窗口 — ✅ 后端+前端绿，E2E 待隔离实跑

- [x] V30__task_time_window.sql：training_task +open_at/close_at/duration_minutes（V29=capstone 并发占，顺延 V30；均可空向后兼容）
- [x] PublishTaskRequest +3 字段 + 5 参向后兼容构造；TrainingTaskPO +3 列；StudentTaskView +durationMinutes
- [x] publishTask 落窗口；startTask **首次开始**强制窗口（TASK_NOT_OPEN/TASK_CLOSED，续做豁免）；listStudentTasks 透 duration
- [x] TrainingServiceIT **4/4 真库**（原+锁定×2+窗口：开放前/截止后拒绝/窗内可开始且 duration=60 透出，Flyway 至 V30）；mvn test BUILD SUCCESS / ArchUnit 9/9
- [x] 前端 training.ts publishTask 转裸 fetch（避 SDK churn）+ TeacherTasks 发布弹窗加 开放/截止 datetime + 考核时长 input；pnpm build ✓
- [x] Act：TASK-046 + ADR-021 + project-memory（Flyway V30/training 行/阶段 S9 段）+ ubiquitous-language §10 补窗口词
- [ ] E2E 隔离实跑（按需，共享 8888 无 V30/窗口逻辑）
- **有意未做**：①后端超时硬截止（过点强制交/锁）→ S9b-3（需定时 sweep 或写路径注入 deadline）；②学生端倒计时读真 duration（StudentTaskView 已带，listStudentTasks 仍走 SDK，待 SDK 重生成或转裸 fetch）

## S9b-3 考核超时硬截止 — ✅ 后端绿（补 S9b-2 留口），E2E 待隔离实跑

- [x] TrainingService +ExpiredExam record + findExpiredExamAnswers()（扫 IN_PROGRESS EXAM 超 startedAt+duration）
- [x] bootstrap `com.finlab.schedule.ExamTimeoutScheduler`（@ConditionalOnProperty 门控）+ @Scheduled 代理调 submitTask（独立事务）+ 按租户设 CurrentContext + 旁路 try/catch；FinlabApplication +@EnableScheduling
- [x] application.yml exam-sweep **默认 false**（@SpringBootTest 不启定时器，避并发 IT 干扰）；application-dev.yml 置 true（本机 dev 实例开）；生产 env 开
- [x] TrainingServiceIT **5/5 真库**（+超时：回拨 startedAt 31min→findExpired 命中→submitTask 自动判分 GRADED→已锁不再命中+重交被拒）；mvn test BUILD SUCCESS / ArchUnit 10/10
- [x] Act：TASK-048 + ADR-023 + project-memory（training 行/阶段段）+ workpad
- [ ] E2E 隔离实跑（按需）

## 防作弊三层闭环（S9b/b-2/b-3）：交卷锁定 + 时间窗口 + 超时硬截止 ✅

## S9c 整班并发压测 — ✅ 并发正确性 IT 绿 + k6 脚本产物（ADR-024）

- [x] grill-me Q1：并发正确性 IT + k6 脚本两手都有
- [x] ClassConcurrencyIT（com.finlab.concurrency）：20 生 CountDownLatch 同开闸跑闭环→全员满分+独立账套（隔离/无丢失更新）；同生 8 路并发重交→结果单一稳定（幂等）
- [x] ClassConcurrencyIT **2/2 真 MySQL**（59s）；**无生产代码改动**（验证性，未发现并发缺陷→现有闭环并发安全无需加锁）
- [x] k6 产物 deploy/loadtest/class-closure.k6.js + README（运维打活实例出吞吐/延迟，写路径扩展指引）
- [x] Act：TASK-050 + ADR-024 + project-memory + workpad
- [ ] k6 实跑（运维按需，需活实例；不入 CI）

## S9d 仿用友/金蝶界面 — ✅ 凭证屏增强，pnpm build 绿（无 ADR，纯前端）

- [x] 用户指示：正常推进、不强求一比一
- [x] VoucherEntry 加 常用功能工具栏（增行/删行/保存 + 审核/打印教学占位）+ 制单/审核/出纳/记账签字行（制单=session.userName，呼应 SoD）
- [x] pnpm build ✓（13s）；Act：TASK-052 + spec §4 + project-memory + workpad
- [ ] 视觉走查隔离实例实跑（按需）；更重 skinning（左科目树/顶部菜单）后续增量

## S9e 部署上线 — ✅ 配置做实，docker compose config 退出 0（ADR-025）

- [x] 补 application-prod.yml（datasource→容器 mysql 走 env / Flyway 迁 V1..V30 / port 8080 / exam-sweep 默认开）——堵住「compose 设 prod 但无 prod 配置」死穴
- [x] 重写 docker-compose.yml：mysql healthcheck + api depends_on service_healthy + env 注入全密钥 + **仅 web 暴露主机 8088、mysql/redis/api 走内网**（避本机 8080 保留/3306 占用）+ restart
- [x] Dockerfile.web 加 npmmirror registry + 根 .dockerignore；deploy/.env.example + deploy/README.md
- [x] `docker compose config` 退出 0（编排/插值/healthcheck/端口全部正确）
- [x] Act：TASK-053 + ADR-025 + project-memory + spec/workpad
- [ ] 完整 docker build/up 浏览器验收（运维按 README 一键执行；多分钟联网构建，fat jar 本身已验）

## ✅ S9 主体全部完成：S9a 报表导出 / S9b 防作弊三层 / S9c 整班并发压测 / S9d 仿用友金蝶界面 / S9e 部署上线
## S9a-2 成绩统计导出 — ✅ 后端+前端绿（TASK-054，承 ADR-019）
- [x] GradeExportService（com.finlab.report）只经 TrainingService 取数→班级成绩单 xlsx（学号/状态/得分+均/高/低/及格率）
- [x] GradeExportController 挂 /api/teaching/tasks/{taskId}/grades/export（复用 ROLE_TEACHER，零 SecurityConfig 改）
- [x] GradeExportServiceTest 1/1 + ArchUnit 10/10 + BUILD SUCCESS；前端 training.ts exportTaskGrades + TeacherGrading 导出按钮，pnpm build ✓
- [ ] E2E/浏览器验收待隔离实例

## 学生端倒计时读真 duration — ✅ 闭合（TASK-055）
- [x] listStudentTasks 转裸 fetch（StudentTaskRow 含 durationMinutes）+ session.examDurationMinutes + StudentHome 传入 + Workspace EXAM_SECONDS 读真值/文案动态；pnpm build ✓
- 链路：教师设时长→学生倒计时按真值（回退 45min），与 S9b-3 后端兜底互补

## S9d 业务导航树 — ✅（TASK-056）
- [x] 工作区左侧仿用友/金蝶业务导航树（账务处理/账簿/报表/期末分组，navTo 复用 go(step)+报表 tab，navActive 高亮），pnpm build ✓

## 可选增量（剩，纯打磨）：顶部模块菜单/全局壳更重 skinning；完整 docker bringup 浏览器验收；E2E 隔离实跑

## 关键约束备忘
- POI 依赖只进 bootstrap；accounting-core 零改、ArchUnit 零 churn。
- 金额数值单元格 doubleValue() 仅展示序列化（非计算，不违红线）+ #,##0.00 格式。
- 共享后端 8888（finlab.jar，运行中，schema 至 V27）；重启需协调，避免单方重启（守 ADR-017/018 教训）。导出纯读侧无迁移，后端逻辑由单测覆盖即可，E2E 走隔离实例。
- 并发：其他会话可能并行；回写记忆前重读，编号/Flyway 版本顺延。

## 子切片 backlog
S9b 防作弊加固 / S9c 整班并发压测 / S9d 仿用友金蝶界面 / S9e 部署上线。
S9a-2：成绩统计 + 判分结果导出。
</content>
