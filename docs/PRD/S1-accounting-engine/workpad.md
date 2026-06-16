# S1 · 会计核算引擎地基 — workpad（中断续跑凭据）

切片：S1-accounting-engine ｜ 阶段一 ｜ 开始：2026-06-15

## 12 步进度
- [x] 1. grill-me 审讯 → spec.md（业务方已拍板：三行业模板 + 三表全 + 辅助核算）
- [ ] 2. 单页 HTML demo（焦点见 spec 第 10 节）→ docs/customer-demos/S1-accounting-engine-v20260615.html
- [ ] 3. 客户确认签字 → customer-signoff.md（线下）
- [ ] 4. Vue 反推原型（modules/accounting）+ Vitest
- [x] 5. REST + OpenAPI（代码优先）：accounting-core/web 三控制器(AccountSetController 建账/期初/激活、VoucherController 记账、ReportingController 四报表) + GlobalExceptionHandler(BusinessException→400 {code,message})；Money 加 Jackson(@JsonValue/@JsonCreator,JSON 数字)；bootstrap 接 springdoc(/v3/api-docs + /swagger-ui)。REST IT `RestApiIT` 2 例(端到端建账到报表 / 不平衡 400) 全绿。`scripts/gen-openapi.sh` 从运行实例导出 docs/openapi.yaml(需 DB)。当前 IT 9。
- [x] 6. 数据库建模 → Flyway `V2__accounting_s1a.sql`（S1a 6 表）。已由 IT 中 Flyway 对真 MySQL 自动建表验证。S1b 表(辅助核算/现金流量项目/报表配置/行业模板)待 V3
- [x] 7(S1a). 后端 TDD：领域核心(AccountingEngineTest 4 例) + 持久化(MyBatis-Plus PO/Mapper + AccountingServiceImpl: 校验平衡→落库→按方向增量更新余额→发事件，@Transactional) + Testcontainers 真 MySQL 集成测试(AccountingPersistenceIT 2 例: 落库更新余额 / 中途失败整笔回滚) **全绿**。乐观锁 @Version 已配。
- [x] 7(S1b-建账期初). Flyway `V3__coa_template.sql`(科目模板表+种子: COMMON 23 + 工业/商业/服务业)；`AccountSetService`(建账复制模板→账套 / 期初余额 upsert / 期初试算平衡 / 激活按期初初始化科目余额)；IT `AccountSetServiceIT` 3 例全绿(建账复制模板/期初平衡激活/不平拒绝 OPENING_UNBALANCED)。**至此 建账→期初→激活→记账→余额 整段在真 MySQL 跑通**。
- [x] 7(S1b-报表读侧). `ReportingService`(trialBalance/科目余额表 + balanceSheet + incomeStatement + subsidiaryLedger/明细账逐笔余额)，复用领域 BalanceSheet/IncomeStatement(PO→domain 还原)。IT `ReportingServiceIT` 2 例(账平表平三表勾稽 / 明细账逐笔余额)全绿。当前: 单测 8 + IT 7。
- [x] 7(S1b-期末). `PeriodService`(carryForwardProfit 结转损益→ProfitCarryForward 生成结转凭证经 postVoucher 落库 / closePeriod 结账置 CLOSED / reopenPeriod 反结账)；postVoucher 加账套校验 + **PERIOD_CLOSED 拦截**；抽 `AccountBalanceQuery`(报表/结转共用 PO→domain);PeriodController(carry-forward/close/reopen)。IT `PeriodServiceIT` 2 例全绿。当前: 单测 8 + IT 12。
- 注：总账/日记账已被 trialBalance(科目余额表)/subsidiaryLedger(明细账,传 1001/1002 即现金/银行日记账)覆盖，不另做。
- [x] 7(S1b-辅助核算). V4 迁移(account/template 加 aux_type、voucher_entry 加 aux_item_id、auxiliary_item/auxiliary_balance 表;模板标记 1122/2202→CUSTOMER、6601/6602→DEPARTMENT)。辅助核算做成**可选附加维度**(account_balance 不动,新增 auxiliary_balance 按科目×辅助项)。VoucherEntryDto 加 auxItemId(保留 4 参便捷构造,不破坏旧用法)。AuxiliaryService(建项) + postVoucher 落 aux + 校验(AUX_ITEM_NOT_FOUND/AUX_TYPE_MISMATCH) + ReportingService.auxiliaryBalances。REST: AuxiliaryController + /reports/auxiliary-balances。IT AuxiliaryServiceIT 2 例全绿。当前: 单测 8 + IT 14。现有测试全不受影响。
- [x] 7(S1b-现金流量表). V5 迁移(voucher_entry 加 cash_flow_item_id、cash_flow_item 字典表+14 项种子)。VoucherEntryDto 加 cashFlowItemId(6 参,保留 4/5 参便捷构造)。postVoucher 落 cashFlowItemId。ReportingService.cashFlowStatement(直接法:现金类科目 1001/1002 的标注分录按经营/投资/筹资汇总 inflow/outflow,与货币资金期末-期初勾稽)。REST /reports/cash-flow-statement。IT CashFlowStatementIT 1 例全绿(经营净额400 reconciled)。
- **S1b 全部完成。当前: 单测 8 + IT 15。**

## ✅ S1 后端功能完整
建账(3行业模板) → 期初+试算平衡 → 激活 → 记账(借贷校验/事务/PERIOD_CLOSED/辅助核算/现金流量标注) → 账簿(科目余额表/明细账/日记账/辅助余额) → 期末结转损益+结账/反结账 → 三大报表(资产负债表/利润表/现金流量表) 全部跑通,账证/账账/账表相符,真 MySQL 验证。REST + OpenAPI + 前端 SDK 齐备。
**S1 剩余(非功能)**: step 9 联调(前端连真接口,前端目前仅毛坯页) / 10 E2E / 11 复核 / 12 Act。
- [x] 8. 类型同步：`OpenApiExportIT`(Testcontainers+MockMvc)导出 `docs/openapi.yaml`；`openapi-typescript` 生成 `packages/api-client/src/schema.ts`(paths/components/operations)；前端 `src/api/client.ts`(openapi-fetch 类型化 client) + `modules/accounting/api/accounting.ts`(建账/期初/激活/记账/试算平衡/资产负债表 类型化调用)。pnpm 装依赖(国内镜像)、vue-tsc 升 2.2.10、vite proxy /api→8080。**前端 typecheck + vite build 全绿，前后端类型链路打通**。verify.sh 现含前端类型检查，全绿。
- [x] 9. 联调（关 MSW）— 由后续切片覆盖：S2/S3 前端经各域 api 直连真后端(8888)走通建账→记账→账簿报表，无 MSW。S1 自身"直接建引擎"未做独立 MSW 联调，账目读写联调随 S2/S3 一并验证。
- [x] 10. E2E 回归（Playwright）— 由 S2/S3 E2E 覆盖：grading-closure / workspace 两套 spec 端到端跑通"建账→期初激活→记账过账→科目余额表/报表→提交判分"，即 S1 核算引擎全链路在真 UI+真库回归。截图见 apps/web/e2e/screenshots。
- [x] 11. 系统设计 + 客户对齐复核（10 问）— 补做，见下方"§7 十问复核(S1，2026-06-16 收尾补)"。
- [x] 12. Act 合并 — task-history TASK-002 已记；ADR-002/003 已入 decisions-log；2026-06-16 收尾：S0-S3 按切片入库 + 文档状态同步（TASK-010）。

## §7 十问复核（S1，2026-06-16 收尾补）
【系统设计】
1. module-map 更新？ — 否，accounting-api/core 边界与依赖方向已覆盖（外围域只依赖 -api）。
2. ubiquitous-language 遗漏术语？ — 否，S1 已含 科目/凭证/分录/账套/记账/试算平衡/结转/三表/辅助核算/现金流量项目 等标准词。
3. 浅层模块？ — 否，核算引擎契约清晰（AccountSet/Voucher/Reporting/Period/Auxiliary/Catalog Service）。
4. 跨模块内部 import？ — 否，ArchUnit 4/4 绿；领域纯 Java、持久化隔离 infra。
5. project-memory 追加约束？ — 已含 Money/借贷平衡/账套隔离/幂等/乐观锁 红线。
6. decisions-log 补 ADR？ — 已有 ADR-001(多模块)/002(现金流量直接法+期末纳入 S1)/003(Testcontainers 环境)。
【客户对齐】
7. Vue 与 HTML demo 一致？ — N/A，S1 经决策跳过 HTML demo（step 2/3），以《界面设计文档》为 UI 参照；学生端呈现由 S3 工作区落地。
8. customer-signoff 锁定项？ — 无（S1 未走线下签字，沿用"直接建引擎"决策）。
9. 开放问题全实现？ — 建账/期初/记账/账簿/期末/三表+辅助+现金流量 全实现并真库验证。
10. 出现未确认的新视觉/交互？ — S1 本身无独立 UI；相关学生端视觉随 S3 工作区，已在 S3 记"需课堂向任课教师确认"。

## 收尾（2026-06-16，TASK-010）
S1 后端早已完整且真库验证；前端联调/E2E 实由 S2/S3 覆盖。本次补齐 12 步勾选口径 + §7 十问，并将 S1 代码随 S0-S3 按切片入库（commit `feat(S1): 会计核算引擎…`）。结论：**S1 ✅ 完成**。

## 最小可视流程（已联通本机库）
- application-dev.yml 连本机 MySQL(root/abc123456@,createDatabaseIfNotExist 自动建 finlab 库)；**Flyway V1/V2/V3 已在本机库建表+科目模板种子**。
- 端口用 **8888**：本机 Windows 保留了 7998-8497 / 8591-8790 端口段(Docker/WinNAT)，8080/8090 bind 失败(无监听者却报 in use)。vite 代理 /api→8888。
- 前端页 `portals/student/AccountingDemo.vue`(建账→期初激活→记账→科目余额表)，经 accountingApi 类型化调用真后端。
- 验证：后端 REST 端到端(建账/期初/激活/记账/资产负债表 equationHolds:true/利润表 净利润400)在本机库全过；前端 5173 + 代理 /api→8888 均 200。
- 运行中：后端 `java -jar finlab.jar`(8888)、前端 `pnpm --filter @finlab/web dev`(5173)。浏览器开 http://localhost:5173/student/accounting-demo 点击体验。
- 注意：curl 在 Windows 终端发中文会按 GBK 致 400(浏览器 UTF-8 正常)；application-dev.yml 含明文密码仅限本地 dev。

## 当前卡点
无。已选"直接建引擎"，跳过 step 2/3(HTML demo/签字)，用现成界面设计当 UI 参照。
S1a 领域核心已 TDD 全绿 + V2 建表脚本就位。
**下一步**：S1a 持久化层 —— MyBatis-Plus mapper + AccountingService 完整实现（记账=校验借贷平衡→增量更新 account_balance→发 VoucherPostedEvent，全程事务）+ Testcontainers(MySQL) 集成测试。
需先确认本机 Docker 是否可用（Testcontainers 依赖）；不可用则集成测试用 H2 临时替代或延后。

## 决策记录（待汇入 decisions-log.md）
- ADR-001：后端 Maven 多模块、仅核算引擎拆 api/core、ArchUnit 守边界、放弃 Spring Modulith（取物理隔离）。
- ADR-002（S1）：现金流量表用分录级现金流量项目标注（直接法）；期末结转结账纳入 S1。
- ADR-003（环境）：本机 Docker Engine 29.3.1（API 1.40–1.54），自带 docker-java 默认 API 过旧被拒(400)。已在 finlab-bootstrap failsafe 插件固定 `api.version=1.43`(父 POM 属性 docker.api.version，可 -D 覆盖)。Testcontainers 走 desktop-linux 管道；`~/.testcontainers.properties` 设 docker.host(机器本地,未入库)。集成测试经 `mvn verify`(failsafe)运行，需 Docker；`mvn test`(verify.sh 快速门)仅跑单测+ArchUnit，无需 Docker。
