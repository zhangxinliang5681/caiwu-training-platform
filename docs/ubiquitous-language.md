# 通用语言术语表（Ubiquitous Language）

> 财务综合实训平台 · 前后端命名 / OpenAPI 字段 / 判分口径的唯一权威。
> CLAUDE.md 第 2 节每次会话必读；第 8 节红线：OpenAPI 字段名严格用本表英文标准词。

## 0. 维护规则与命名约定

- **新术语先进本表，再写代码**（对应切片复核 10 问第 2 条）。一词一义，禁止同义词混用。
- 英文标准词用于：OpenAPI schema 字段、Java 类/方法、TS 类型、URL 资源名。
- 命名映射：
  - Java 类 `PascalCase`（`Voucher`、`AccountBalance`）；方法/字段 `camelCase`。
  - JSON / TS 字段 `camelCase`（`debitAmount`）。
  - 数据库表/列 `snake_case`（`voucher_entry`、`debit_amount`）。
  - 枚举值大写下划线（`DEBIT`、`PRACTICE`）。
- 金额一律英文 `amount` 系（类型 BigDecimal / Money），禁出现 `money`/`fee` 等随意词。

---

## 1. 平台通用（common）

| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 租户 / 机构 | tenant | 语义=学校/院校。所有数据表含 `tenantId`。 |
| 账套 | accountSet | 一个学生针对一道实训题的**独立核算数据集**（含科目/期初/凭证/账簿）。学生业务数据按 `accountSetId` 二次隔离。 |
| 会计期间 | period | 形如 `2026-03`（yyyy-MM）。 |
| 幂等键 | idempotencyKey | 记账/结账/提交判分等写操作必带。 |
| 乐观锁版本 | version | 业务表并发控制字段。 |
| 软删除 | deletedAt | 不物理删除。 |
| 审计字段 | createdBy/createdAt/updatedBy/updatedAt | 所有业务表必含。 |
| 操作留痕 | opLog | 谁/何时/对什么/做了什么；用于过程评价与防作弊。 |

---

## 2. 认证授权与角色岗位（iam）

| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 用户 | user | — |
| 角色 | role | 枚举：`STUDENT` 学生 / `TEACHER` 教师 / `ADMIN` 管理员。决定**进哪个 portal**。 |
| 岗位 | post | 财务岗位枚举：`PREPARER` 制单员 / `AUDITOR` 审核员 / `BOOKKEEPER` 记账员 / `CASHIER` 出纳 / `CHIEF` 主管。决定**能做哪步操作**。 |
| 不相容职务分离 | segregationOfDuties (SoD) | 如制单人不得审核自己的凭证。前端 `v-permission` + 后端校验。 |
| 权限 | permission | 角色 + 岗位组合授权。 |

> 角色（role）≠ 岗位（post）：role 管"哪个端"，post 管"哪个操作"。一个学生综合实训时可扮演多个 post。

---

## 3. 会计核算（accounting）★核心

### 3.1 科目与凭证
| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 会计科目 | account | 编码 `accountCode`、名称 `accountName`、方向 `direction`。 |
| 科目表 | chartOfAccounts (COA) | 一个账套一份。 |
| 末级科目 | leafAccount | 凭证分录只能选末级科目。 |
| 借 / 贷 | debit / credit | — |
| 余额方向 | direction | 枚举 `DEBIT` / `CREDIT`。 |
| 辅助核算 | auxiliary | 客户 `customer` / 部门 `department` / 项目 `project`，按科目配置。 |
| 记账凭证 | voucher | 凭证字 `voucherWord`（记/收/付/转）、凭证号 `voucherNo`、日期 `voucherDate`、附单据数 `attachmentCount`。 |
| 分录 | entry (voucherEntry) | 摘要 `summary`、科目 `account`、借方金额 `debitAmount`、贷方金额 `creditAmount`。同一分录借贷二选一。 |
| 借贷平衡 | balanced | Σ`debitAmount` = Σ`creditAmount`，否则禁止保存/过账。 |
| 大写金额 | amountInWords | 由合计自动生成。 |

### 3.2 记账与账簿
| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 建账 | setupBooks | 设科目 + 录期初 + 期初试算平衡。 |
| 期初余额 | openingBalance | — |
| 期末余额 | closingBalance | — |
| 发生额 | debitAmount / creditAmount（本期） | 借方/贷方发生额。 |
| 记账 / 过账 | post (posting) | 凭证登入账簿。**记账后凭证锁定**。 |
| 反记账 | unpost | 取消过账。 |
| 红字冲销 | redReversal | 生成反向凭证更正已记账凭证（不直接改）。 |
| 账簿 | ledger | — |
| 总账 | generalLedger | — |
| 明细账 | subsidiaryLedger | — |
| 现金/银行日记账 | cashJournal / bankJournal | — |
| 科目余额表 | accountBalanceSheet | 期初/发生/期末按科目汇总。 |
| 试算平衡 | trialBalance | 全表借方合计=贷方合计。 |

### 3.3 期末与报表
| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 计提折旧 | depreciation | — |
| 摊销 | amortization | — |
| 结转损益 | carryForwardProfitAndLoss | — |
| 期末结转 | periodEndCarryForward | — |
| 结账 | closePeriod | 期末锁定。 |
| 财务报表 | financialStatement | 由账簿/凭证实时取数。 |
| 资产负债表 | balanceSheet | — |
| 利润表 | incomeStatement | — |
| 现金流量表 | cashFlowStatement | — |
| 会计要素 | 资产 asset / 负债 liability / 所有者权益 ownerEquity / 收入 revenue / 费用 expense / 利润 profit | — |
| 会计等式 | accountingEquation | `asset = liability + ownerEquity`，任意时点必成立。 |
| 勾稽关系 | crossCheck | 报表项间校验。 |

### 3.4 出纳与银行对账（cashier / reconciliation，S5a）
| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 出纳收付单 | receiptPayment | kind=CASH/BANK，direction=RECEIPT/PAYMENT（对货币资金增/减）。只生成出纳日记账，默认不联动凭证。 |
| 出纳日记账 | cashierJournal | 三栏式、日清月结；独立账簿（出纳记日记账、会计记总账）。 |
| 账账核对 | bookToBookReconciled | 出纳银行日记账期末 = 总账银行存款(1002)期末 即相符。 |
| 银行对账单 | bankStatement | 账套×期间一张（手工录入 + Excel/CSV 导入双轨），含期末余额 `endingBalance` 与明细行。 |
| 银行对账 | bankReconciliation | 企业银行日记账 vs 对账单逐笔勾对（方向+金额一致为已达）。 |
| 未达账项 | outstandingItem | 四类：`COMPANY_RECEIVED_BANK_NOT` 企业已收银行未收 / `COMPANY_PAID_BANK_NOT` 企业已付银行未付 / `BANK_RECEIVED_COMPANY_NOT` 银行已收企业未收 / `BANK_PAID_COMPANY_NOT` 银行已付企业未付。 |
| 银行存款余额调节表 | bankReconciliationStatement | 两侧据未达账项调节至相等；差额≠0 禁通过。 |
| 调节后余额 | adjustedBalance | 调节表两侧调平后的可动用银行存款。 |

### 3.5 成本核算（cost accounting，S6a 品种法）
| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 成本项目 | costItem | DIRECT_MATERIAL 直接材料 / DIRECT_LABOR 直接人工 / MANUFACTURING_OVERHEAD 制造费用。 |
| 制造费用分配率 | overheadAllocationRate | = 制造费用总额 ÷ Σ分配标准；S6a 分配标准 `allocationBasis` = 生产工时 laborHours。 |
| 分配标准 | allocationBasis | 制造费用分摊依据；S6a 固定生产工时，S6b 加机器工时/产量/直接人工/直接材料。 |
| 约当产量 | equivalentUnits | = 完工产量 + 在产品数量 × 完工程度 `completionRate`；材料用材料完工度、人工/制造费用用加工完工度。 |
| 在产品 | workInProgress | 月末未完工；完工程度=0 或在产品=0 时退化为"不计在产品"。 |
| 完工产品 | finishedGoods | 本月完工，成本结转库存商品。 |
| 产品成本计算单 | productCostSheet | 成本项目×产品的完工/在产品成本 + 完工总成本 + 单位成本 `unitCost`。 |
| 成本结转 | costCarryForward | 完工产品成本结转：借 库存商品(1405) 贷 生产成本(5001)，走凭证引擎；幂等、已结转走红冲。 |
| 成本计算方法 | costAccountingMethod | VARIETY 品种法（S6a）/ BATCH 分批法 / STEP 分步法。 |

---

## 4. 纳税申报（tax）

| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 增值税 | vat | 销项税额 `outputVat` / 进项税额 `inputVat`。 |
| 企业所得税 | corporateIncomeTax (CIT) | 应纳税所得额×税率（S7c）。 |
| 个人所得税 | individualIncomeTax (IIT) | 工资薪金按月：应纳税额=应纳税所得额×税率−速算扣除数（S7d）。 |
| 减除费用(起征点) | threshold | 工资薪金 5000 元/月（S7d）。 |
| 专项扣除 | specialDeduction | 三险一金（S7d）。 |
| 专项附加扣除 | specialAdditionalDeduction | 子女教育/住房贷款利息等（S7d）。 |
| 速算扣除数 | quickDeduction | 七级超额累进税率表配套（S7d，见 IitTaxBracket）。 |
| 利润总额 | profitTotal | CIT 计税起点（S7c 手工录入，可为负=亏损）。 |
| 纳税调整增加额 | adjustIncrease | CIT 调增项（如超标业务招待费/罚款），≥0。 |
| 纳税调整减少额 | adjustDecrease | CIT 调减项（如免税收入），≥0。 |
| 应纳税所得额 | taxableIncome | CIT = max(0, 利润总额 + 调增 − 调减)；亏损按 0、不做亏损结转（S7c MVP）。 |
| 纳税人类型 | taxpayerType | `GENERAL` 一般纳税人 / `SMALL_SCALE` 小规模纳税人（S7a）。 |
| 销项税额 | outputVat | 一般纳税人 = Σ(不含税销售额 × 税率)，逐行 2 位 HALF_UP。 |
| 进项税额 | inputVat | 一般纳税人可抵扣进项税额合计。 |
| 上期留抵税额 | priorCredit | 一般纳税人本期可抵减的上期留抵（S7a 单期入参，不做跨期滚动）。 |
| 期末留抵税额 | endingCredit | = max(0, 进项+上期留抵−销项)，本期不缴、结转下期。 |
| 征收率 | levyRate | 小规模简易征收率（如 3%/1%），不抵扣进项。 |
| 计税 | taxCalculation | — |
| 计税依据 | taxBasis | — |
| 税率 | taxRate | — |
| 应纳税额 | taxPayable | 一般 = max(0, 销项−进项−上期留抵)；小规模 = 不含税销售额 × 征收率。 |
| 纳税申报 | taxFiling | 状态 `filingStatus`：`PENDING` 待申报 / `DECLARED` 已申报 / `PAID` 已缴款。 |
| 申报表 | taxReturn | — |
| 缴款 | taxPayment | 走凭证引擎过账：借 应交税费(2221) / 贷 银行存款(1002)，挂现金流量项目 C06「支付的各项税费」（S7a）。 |
| 完税凭证 | taxPaymentCertificate | S7a 以缴款凭证 id 作完税凭证载体。 |
| 附加税费 | surtax | 城建税+教育费附加+地方教育附加合计 `totalSurtax`（S7e），以增值税额为计税依据。 |
| 城市维护建设税 | urbanMaintenanceTax | = 增值税额 × 城建税率（市区 7%/县镇 5%/其他 1%）（S7e）。 |
| 教育费附加 | educationSurcharge | = 增值税额 × 3%（S7e）。 |
| 地方教育附加 | localEducationSurcharge | = 增值税额 × 2%（S7e）。 |
| 计提（附加税费） | accrue | 借 税金及附加(6403) / 贷 应交税费(2221)，走凭证引擎；幂等（S7e）。 |
| 计税数据源 | dataSource | `MANUAL` 手工录入 / `LEDGER` 账上取数（S7f）。CIT 账上取数：利润总额取自利润表 `netProfit`。 |

---

## 5. 实训（training）

| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 实训案例 | trainingCase | 含原始单据 + 标准答案 + 行业/难度。 |
| 题库 / 案例库 | caseLibrary | — |
| 实训任务 | trainingTask | 案例发布给班级/学生的实例。来源 `source`：`TEACHER`/`SYSTEM`。 |
| 原始单据 | sourceDocument | 发票/回单等做题依据。 |
| 业务描述 | businessScenario | — |
| 标准答案 | answerKey | 判分依据，仅教师/系统可见。 |
| 学生作答 | submission | 学生在账套中的操作结果。 |
| 提交 | submit | — |
| 练习模式 | PRACTICE | 实时提示、可看参考、可订正重交。 |
| 考核模式 | EXAM | 无提示、计时、提交即锁。`mode` 枚举。 |
| 行业 | industry | `MANUFACTURING` 工业 / `COMMERCE` 商业 / `SERVICE` 服务业。 |
| 难度 | difficulty | — |
| 闭环步骤 | workflowStep | 建账→填凭证→审核→记账→结转→报表→申报。 |

---

## 6. 自动判分（grading）

| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 自动判分 | autoGrading | — |
| 判分维度 | gradingDimension | 凭证/账簿/报表/规范。 |
| 评分规则 | scoringRule | — |
| 权重 | weight | 各维度占比。 |
| 容错 / 模糊匹配 | tolerance / fuzzyMatch | 摘要可模糊；金额精确。 |
| 得分 | score | 总分 `totalScore` + 各维度明细。 |
| 错误定位 | finding | 定位到第几张凭证/哪一项错误。 |
| 待批改 | gradingQueue | 待教师复核的提交。 |
| 复核改分 | reviewScore | 教师人工调整。 |

### 6.1 S2 实现口径补充（结果比对法，见 decisions-log ADR-004）

> S2 落地采用**期末科目余额结果比对**（非凭证逐笔比对）：标准答案按科目期末余额+权重维护，比对学生账套科目余额表。下列为代码中实际使用的标准词。

| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 标准答案行 | standardLine | 一科目期望期末余额：`accountCode` + 应在方向 `direction` + `expectedClosing` + 考点 `weight`。 |
| 判分结果 | gradingResult | 一次作答的总分 + 逐科目明细；`studentTaskId` 唯一（重判覆盖）。 |
| 自动分 | autoScore | 引擎结果比对分 = Σ得分权重 ÷ Σ总权重 × 100（BigDecimal HALF_UP）。 |
| 复核分 | reviewedScore | 教师人工分（可空）。 |
| 生效分 | score (effective) | `reviewedScore ?? autoScore`，回写 `student_task.score`，保留 autoScore 可追溯。 |
| 判分结论 | lineStatus | `CORRECT` 正确 / `WRONG_AMOUNT` 金额错 / `WRONG_DIRECTION` 方向反(余额做反方向) / `MISSING` 未填(漏做/零余额)。 |
| 错题本 | mistakeBook | 汇总各已评分作答中非 `CORRECT` 的科目行。 |
| 作答状态 | studentTaskStatus | `NOT_STARTED` / `IN_PROGRESS` / `SUBMITTED` / `GRADED`。 |

---

## 7. 教学组织（teaching，S4）

> 教师端题库/案例库 + 发布 + 进度看板 + 成绩统计。代码中实际标准词。teaching 域只复用 training/grading 公开接口聚合，不直接读其表。

| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 案例 / 题库案例 | case (`training_case`) | 可复用实训模板：行业/难度/期间/默认模式/业务描述 + 标准答案模板。 |
| 案例标准答案行 | caseStandardLine | 案例自带的标准答案模板（与 `standardLine` 同形）。 |
| 发布为任务 | publishCase | 案例→`trainingTask`（复制字段）+ 标准答案复制到该任务 grading 标准。一案例可多次发布。 |
| 进度看板 | progress | 各任务的参与人数 `total` / 已评分 `graded` / 平均分 `avgScore`。 |
| 成绩统计 | taskStats | 单任务：状态分布(未开始/进行中/已提交/已评分) + 平均/最高/最低分 + 分数段分布。 |
| 分数段分布 | distribution | 桶：`<60` / `60-69` / `70-79` / `80-89` / `90-100`（仅统计已评分）。 |
| 及格率 | passRate | 已评分中 ≥60 占比（前端按 distribution 计算）。 |

---

## 8. 财务分析（analysis，S8a）

> 财务报表比率分析实训。外围域 `finlab-analysis`（S8a 仅依赖 finlab-common，手工录入轨）。同一引擎 `FinancialRatio` 双用算标答+判分；确定性逐比率加权 + 隔离连环错，AI 不计分。比率商保留 2 位 HALF_UP，分母为 0 的比率跳过（不计入标答、不判分）。判分键 = 比率键。

| 中文 | 英文标准词 | 说明 / 约束 |
|---|---|---|
| 财务分析 | financialAnalysis | 据报表数据算财务比率并判分。S8a 手工录入轨（账上取数预填留 S8a-2）。 |
| 报表数据 | financialData | 建题给定：流动资产/存货/应收账款/资产总额/流动负债/负债总额/所有者权益 + 营业收入/营业成本/净利润。 |
| 比率单位 | unit | `MULTIPLE` 倍 / `PERCENT` 百分比(值已×100) / `TIMES` 周转次数。 |
| **偿债能力** | solvency | 比率族。 |
| 流动比率 | currentRatio | 流动资产 ÷ 流动负债（倍）。 |
| 速动比率 | quickRatio | (流动资产 − 存货) ÷ 流动负债（倍）。 |
| 资产负债率 | assetLiabilityRatio | 负债总额 ÷ 资产总额 × 100（%）。 |
| 产权比率 | equityRatio | 负债总额 ÷ 所有者权益（倍）。 |
| **盈利能力** | profitability | 比率族。 |
| 销售毛利率 | grossProfitMargin | (营业收入 − 营业成本) ÷ 营业收入 × 100（%）。 |
| 销售净利率 | netProfitMargin | 净利润 ÷ 营业收入 × 100（%）。 |
| 净资产收益率 | returnOnEquity (ROE) | 净利润 ÷ 所有者权益 × 100（%）。 |
| 总资产报酬率 | returnOnAssets (ROA) | 净利润 ÷ 资产总额 × 100（%，S8a 用净利润简化；规范应为息税前利润/平均总资产）。 |
| **营运能力** | operating | 比率族。 |
| 应收账款周转率 | receivableTurnover | 营业收入 ÷ 应收账款（次；S8a 用期末余额，非平均余额）。 |
| 存货周转率 | inventoryTurnover | 营业成本 ÷ 存货（次）。 |
| 总资产周转率 | totalAssetTurnover | 营业收入 ÷ 资产总额（次）。 |
| **发展能力** | growth | 比率族（S8a-2）。需上期/期初对比项（教师建题给定 `priorRevenue/priorNetProfit/priorTotalAssets/priorOwnerEquity`）；缺基期则对应增长率分母为 0 被跳过。 |
| 营业收入增长率 | revenueGrowthRate | (本期营业收入 − 上期营业收入) ÷ 上期营业收入 × 100（%）。 |
| 净利润增长率 | netProfitGrowthRate | (本期净利润 − 上期净利润) ÷ 上期净利润 × 100（%）。 |
| 总资产增长率 | totalAssetGrowthRate | (期末资产总额 − 期初资产总额) ÷ 期初资产总额 × 100（%）。 |
| 资本积累率 | capitalAccumulationRate | (期末所有者权益 − 期初所有者权益) ÷ 期初所有者权益 × 100（%）。 |
