# S5 · 出纳实训 — workpad（中断续跑凭据）

切片：S5-cashier ｜ 阶段三 ｜ 开始：2026-06-16
范围（CLAUDE.md §12）：现金/银行日记账 + 银行对账 + 余额调节表。主白盒点：核算引擎。

## 12 步进度
- [x] 1. grill-me 审讯 → spec.md **定稿 v20260616**（六问拍板，§8 关键开放问题已闭：Q1 独立账簿+账账核对 / Q3 S5a仅确定性判分、AI拆S5b / Q5 拆S5a先做；Q2凭证联动、Q4模块归属留契约阶段）
  - 拍板汇总：**拆 S5a/S5b 先做 S5a(不含AI)**；对账单 手工+Excel/CSV 双轨；勾对=手工逐笔+四类未达(自动对账仅练习辅助)；出纳独立录收付单→**独立出纳日记账+月末账账核对**；判分=确定性(红线:涉钱/平衡/分类必确定性可审，AI不决定分数)。
- [x] 2. 单页 HTML demo（S5a）→ `docs/customer-demos/S5-cashier-v20260616.html` ✅
  - 已覆盖六屏：出纳收付录入 / 出纳日记账三栏日清月结(+账账核对) / 银行对账单双轨 / 勾对屏(手工+四类未达, 练习自动对账·考核禁用) / 余额调节表(两侧调平) / 确定性判分(+AI诊断S5b占位)。混合风格(brand教学壳+fin仿真深蓝)、黄条、DEMO_ 假数据、末尾 details(已演示+开放问题)。单文件纯内联可直接打开。
- [x] 3. 客户确认签字 ✅ **用户 2026-06-16 直接拍板**（不等线下），见 `customer-signoff.md`；锁定项 7 条已确认。
- [x] 7(领域核心先行). **白盒纯 Java 域核心 ✅ 绿**（2026-06-16）：`accounting-core/domain` 新增 `ReceiptPayment` / `OutstandingType`(四类未达+side/sign+classify) / `ReconciliationEntry` / `OutstandingItem` / `ReconciliationResult` / `BankReconciliation`(逐笔勾对:方向+金额一致为已达,余者四分类) / `BankReconciliationStatement`(两侧调节至相等,difference/balanced)。`BankReconciliationTest` **5 例全绿**(四分类/已达勾对/调平/漏标即不平+差额定位/金额非正拒绝)。金额全 Money(BigDecimal),不碰父POM/Flyway/bootstrap,与 S10a 零冲突。
  - 验证命令：`mvn -f apps/api/pom.xml -pl finlab-accounting-core -am test -Dtest=BankReconciliationTest -Dsurefire.failIfNoSpecifiedTests=false`
  - 模块归属暂定**并入 accounting-core**（Q4，避免与 S10a 抢共享文件；step5 契约定稿补 ADR）。
- [x] 6. 数据库建模 ✅ `V11__cashier.sql`（5 表：cashier_receipt_payment / bank_statement(+line) / bank_reconciliation(+outstanding)，均带 tenant+account_set+审计+version；账套×期间唯一键支撑幂等）。**S10a 助教用 V12（2026-06-16 协调，已错开）**。
- [x] 7(持久化). ✅ **绿**（2026-06-16，真 MySQL IT）：
  - 契约 `CashierService`（recordReceiptPayment / cashierJournal 三栏日清月结 / bankBookCheck 账账核对）+ `ReconciliationService`（recordBankStatement 幂等 / reconcile 勾对+四分类+调节表 幂等）+ DTO（ReceiptPaymentDto / BankStatementDto）。
  - 实现 `CashierServiceImpl` + `ReconciliationServiceImpl`（accounting-core，复用已测领域核心 BankReconciliation/Statement；CurrentContext 租户；幂等删旧重建）；5 PO + 5 Mapper。
  - 出纳日记账期初取总账 1002/1001 期初；账账核对 = 出纳银行日记账期末 vs 总账 1002 期末。
  - **`CashierReconciliationIT` 2 例全绿**：账账相符(154000) / 银行对账未达四分类+余额调节表两侧调平(165400)+幂等重对账。
  - 验证：`mvn -f apps/api/pom.xml -pl finlab-bootstrap -am verify -Dsurefire.skip=true -Dit.test=CashierReconciliationIT -Dspring-boot.repackage.skip=true`
  - 当前测试矩阵 S5a：领域单测 5（BankReconciliationTest）+ IT 2（CashierReconciliationIT）。
- [x] 7(web)+5(契约)+8(SDK). ✅ **绿**（2026-06-16）：
  - `CashierController`（/api/account-sets/{setId}/cashier：receipt-payments[POST] / journal[GET] / bank-book-check[GET]）+ `ReconciliationController`（/reconciliation：bank-statement[POST] / reconcile[POST]）。未改 SecurityConfig（/api/** 默认须认证已覆盖；出纳岗门控走前端 v-permission，避让 S10a 改 bootstrap）。
  - `OpenApiExportIT` 1/1 绿，重写 `docs/openapi.yaml`（含 cashier/reconciliation 5 端点 + ReceiptPaymentDto/BankStatementDto schema）。
  - `pnpm --filter @finlab/api-client generate` 重生成 `packages/api-client/src/schema.ts`，5 新路径就位。
  - 模块归属 **Q4 定稿：并入 accounting-core**（同核算引擎白盒 + 避让 S10a；**ADR-007 待补**，因 decisions-log 被 S10/S4 会话并行编辑，暂记此处，择机回写避免撞改）。
- [x] 4. Vue 出纳页 ✅ **构建绿**（2026-06-16，vue-tsc 类型检查 + vite build 通过）：
  - `modules/accounting/api/cashier.ts`（5 端点类型化调用）+ barrel 出口 `cashierApi`。
  - `portals/student/workspace/CashierWorkspace.vue`（复用 S3 仿真壳样式，brand 蓝绿配色）三步：①出纳收付录入（现金/银行·收/付·结算/票号）②出纳日记账三栏日清月结+账账核对(出纳 vs 总账1002)③银行对账单录入+对账+余额调节表(两侧调平+未达四分类逐项)；含「示例建账并激活」便于独立体验。
  - 路由 `/student/cashier` + StudentHome「出纳实训」入口。
  - 接刚重生成的 SDK；`CashierWorkspace` chunk 13.6kB。
- [x] 7(判分). **确定性判分 ✅ 绿**（2026-06-16）：纯 Java `ReconciliationGrading`（结果比对+权重，BigDecimal HALF_UP）——①调平+调节后余额 ②未达账项逐项(类别+金额多重集比对)；多识别提示不倒扣。`ReconciliationGradingTest` **3 例全绿**（全对满分100 / 漏标且未平40 / 多识别100）。守红线：涉钱/平衡/分类判分确定性可逐行审，AI 不参与计分（S5b 仅诊断）。**后端快速门全绿**：ArchUnit 7/7 + accounting-core 单测 12 + 全模块 0 失败，无回归。
- [ ] 9/10. 联调 + Playwright E2E（出纳全流程：建账激活→录收付→日记账账账相符→录对账单→对账调节表调平）← 剩余（需起 8888/5173/MySQL）
- [x] 11. §7 十问复核（S5a，见下）

## §7 十问复核（S5a，2026-06-16）
【系统设计】
1. module-map 更新？ — 否，对账能力并入 accounting-core（核算引擎白盒），未新增模块/跨边界，map 仍准。
2. ubiquitous-language 遗漏术语？ — **是，待补**（见 spec §5）：cashReceiptPayment/cashierJournal(dailyClearMonthlySettle)/bankStatement/bankReconciliation/outstandingItem(四类)/bankReconciliationStatement/adjustedBalance/bookToBookReconciled。**收尾 TODO：写入 docs/ubiquitous-language.md**。
3. 浅层模块？ — 否，CashierService/ReconciliationService 契约清晰，领域核心纯 Java 可单测。
4. 跨模块内部 import？ — 否，ArchUnit 7/7 绿；accounting-core 仅用自身 domain/infra + common + accounting-api。
5. project-memory 追加约束？ — 待补：V11 cashier 表、S5a 完成状态、出纳日记账独立账簿+账账核对、判分确定性红线。
6. decisions-log 补 ADR？ — **是，ADR-007**（对账并入 accounting-core；出纳日记账独立账簿+月末账账核对；银行对账确定性判分=结果比对，AI 拆 S5b 不计分）。decisions-log 被并发会话编辑，择机回写。
【客户对齐】
7. Vue 与 demo 一致？ — 是，CashierWorkspace 三步对齐 `S5-cashier-v20260616.html`（收付录入/日记账三栏+账账核对/对账+余额调节表）。
8. customer-signoff 锁定项？ — 全部遵守（拆 S5a 不含AI / 独立账簿+账账核对 / 双轨对账单 / 手工勾对考点+自动对账仅练习 / 调节表调平 / 判分确定性红线）。
9. 开放问题全实现？ — S5a 核心(收付/日记账/账账核对/对账/调节表/确定性判分)全实现；自动对账"练习可用考核禁用"在前端体现，后端 reconcile 为确定性算法。
10. 出现未确认新视觉/交互？ — CashierWorkspace 沿用 S3 壳 + demo 焦点，brand 蓝绿区分出纳场景；需课堂向任课教师确认。
- [x] 12. Act 合并 ✅（2026-06-16）：**ADR-009**（对账并入 accounting-core/独立账簿账账核对/确定性判分）入 decisions-log；**ubiquitous-language §3.4**（出纳/对账 9 术语）已写；**project-memory** 当前阶段+Flyway V12 已更新；**task-history TASK-020** 已记。§7 待补项(术语/ADR/记忆)均落实。
  - 注：decisions-log/task-history 被并发 S10 会话频繁编辑，本次读最新→编号避让(ADR-009、TASK-020)→追加，未覆盖其内容。
  - **S5a 完成度**：领域 8 单测 + IT 2(真库) + 前端 build 绿 + ArchUnit 7/7 + 契约/SDK + Vue 页 + §7 复核 + 记忆回写。**仅剩 step9/10 E2E**（需起服务）。
- 备注：确定性判分(S5b 之前)复用 S2 结果比对，标准答案 = `BankReconciliation.reconcile`；S5b AI 增强待 S10 基建。
- [ ] 4. Vue 反推原型
- [ ] 5. OpenAPI 契约
- [ ] 6. 数据库建模（Flyway，下一序号 V11）
- [ ] 7. 后端 TDD（白盒：未达账项分类 + 余额调节表平衡）
- [ ] 8. 类型同步
- [ ] 9. 联调
- [ ] 10. E2E 回归
- [ ] 11. 系统设计 + 客户对齐复核（10 问）
- [ ] 12. Act 合并

## Plan 阶段功课（2026-06-16，开 S5 前先摸地基）
**已有可复用，不重造：**
- 现金/银行日记账「读侧」已存在：`ReportingService.subsidiaryLedger(accountSetId, period, accountCode)` 逐笔出余额；传 `1001`=现金日记账、`1002`=银行存款日记账（S1 已覆盖，见 S1 workpad 注）。
- `CASHIER` 出纳岗已在岗位枚举；不相容职务分离（出纳↔记账/审核/主管、制单↔审核、记账↔审核）已在 S0 `IncompatibleDuties` 落地。
- 工作区双区+步骤+练习/考核双模式（S3）可复用为 S5 出纳操作壳。
- 现金流量表/科目余额表读侧（S1）可复用。

**S5 真正净新增：**
1. 出纳视角日记账呈现（可能需三栏式/收付方向/日清月结，区别于通用 subsidiaryLedger）。
2. **银行对账**（NEW）：银行对账单数据 + 企业银行日记账 vs 对账单勾对 + 识别未达账项（四类：企业已收银行未收 / 企业已付银行未付 / 银行已收企业未收 / 银行已付企业未付）。
3. **银行存款余额调节表**（NEW，核算引擎白盒）：
   `企业日记账余额 + 银行已收企业未收 − 银行已付企业未付 = 银行对账单余额 + 企业已收银行未收 − 企业已付银行未付`，调节后双方相等。

**待 grill 锁定的关键边界**（见首轮提问）：对账单数据来源、勾对方式（自动/手工）、出纳是否独立录日记账、是否纳入自动判分、术语英文标准词。

## 术语补充候选（待 spec 确认后写入 ubiquitous-language.md §3.2/新节）
银行对账单 bankStatement / 余额调节表 bankReconciliationStatement / 未达账项 outstandingItem(inTransitItem) /
勾对 reconcile(match) / 调节后余额 adjustedBalance / 日清月结 dailyClearMonthlySettle（出纳日记账约束）。

## 不做的事（待 spec 落地，先记候选）
多银行账户对多对账单？外币？真实银行流水 API 接口？自动 OCR 导入？—— 倾向本切片不做，留后续。
