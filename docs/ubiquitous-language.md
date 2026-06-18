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

## 9. 报表导出（report export，S9a）

| 中文 | 英文标准词 | 说明 |
|------|-----------|------|
| 报表导出 | report export | 已算好的账簿/报表序列化为可下载文件（S9a 仅 xlsx） |
| 工作簿 | workbook | 一个 xlsx 文件；全套导出=多 sheet 工作簿 |
| 工作表 | sheet | 工作簿内一张表（如「科目余额表」「明细账」） |
| 全套账表 | full account books / workbook export | 科目余额表+资产负债表+利润表+现金流量表+明细账+辅助账 打包为一个多 sheet xlsx |
| 单报表导出 | single report export | 按需导出某一张报表为独立 xlsx；`report` ∈ trial-balance / balance-sheet / income-statement / cash-flow / subsidiary-ledger / auxiliary |

- 端点：`GET /api/account-sets/{setId}/reports/export?period=&report=[&accountCode=]`（单报表）；`GET /api/account-sets/{setId}/reports/export/workbook?period=`（全套）。
- 归属 `finlab-bootstrap` 的 `com.finlab.report`（基础设施，承 ADR-010/019），只经 `accounting-api` ReportingService 取数 + Apache POI 序列化；accounting-core 零改。

## 10. 防作弊 / 账套锁定（anti-cheat / account-set lock，S9b）

| 中文 | 英文标准词 | 说明 |
|------|-----------|------|
| 账套锁定 | account set lock (status=LOCKED) | 考核任务提交判分后冻结账套，禁止再记账；复用 account_set.status 终态 LOCKED |
| 考核已锁定 | EXAM_TASK_LOCKED | 错误码：对已锁定账套记账 / 考核重复提交 / 锁后改凭证，一律拒绝 |
| 考核模式 / 练习模式 | EXAM / PRACTICE | 考核交卷后锁定不可重交；练习可订正重做（不锁） |
| 任务开放时间 | task open time (openAt) | S9b-2：任务开放前不可开始作答（null=立即开放） |
| 任务截止时间 | task close time (closeAt) | S9b-2：任务截止后不可开始作答（null=不截止） |
| 考试时长 | exam duration (durationMinutes) | S9b-2：考核倒计时分钟数（仅 EXAM，null=前端默认 45） |
| 任务未开放 / 已截止 | TASK_NOT_OPEN / TASK_CLOSED | 错误码：在开放窗口外首次开始作答被拒（续做已建账者豁免） |

- 红线（ADR-020）：考核提交后账套锁定由**后端强制**——`AccountSetService.lock(setId)`（accounting-core 实现，training 经 accounting-api 在交卷判分后调用）；`postVoucher` 对 LOCKED 账套拒绝（守卫先于借贷平衡校验，反记账/红冲一并拦截）；`submitTask` 考核重复提交拒绝。前端仅呈现 examLocked，拦截在后端。
- 时间窗口（ADR-021，S9b-2）：`training_task` 加 open_at/close_at/duration_minutes（V30，均可空）；`startTask` **首次开始**强制窗口（续做豁免）；窗口外 → TASK_NOT_OPEN / TASK_CLOSED。**后端超时硬截止（过点强制交/锁）拆 S9b-3 未做**——当前靠前端倒计时自动交 + 交卷后锁定覆盖正常路径。

## 11. 分行业综合案例（capstone，S8b）

| 中文 | 英文标准词 | 说明 |
|------|-----------|------|
| 综合案例 | capstone case | 一个行业整月业务包：学生在一个账套走 建账→记账→报表（→S8b-2 纳税→财务分析）全链路；`capstone_case` 表 |
| 业务事件 | business event | 案例中的一笔原始单据（日期/单据类型/摘要/金额），学生据此逐笔做账；`capstone_business_event` 表 |
| 综合成绩 | composite score | 各环节加权合成总分：会计×accountingWeight + 纳税×taxWeight + 分析×analysisWeight（权重和=100）。S8b-1 仅会计环节生效（权重归一） |
| 会计环节 / 纳税环节 / 财务分析环节 | accounting / tax / analysis stage | 综合案例的三个判分环节；各域确定性引擎算子分，AI 不计分 |
| 行业 | industry | MANUFACTURING / COMMERCE / SERVICE / …；**行业无关**——industry 为字段，受 COA 模板可用性约束 |
| 种子幂等键 | seed key | 系统预置案例的幂等标识（`capstone_case.seed_key`，教师新建为 NULL） |
| 标答试算不平衡 | CAPSTONE_STANDARD_UNBALANCED | 错误码（S8b-3）：教师建综合案例时会计标准答案 Σ借方期末余额≠Σ贷方，拒绝建题（守借贷平衡红线） |
| 综合案例不存在 | CAPSTONE_CASE_NOT_FOUND | 错误码：案例不存在或已软删 |

- 归属 `finlab-bootstrap` 的 `com.finlab.capstone`（编排器，承 ADR-010/019/022），**只调各域公开接口**编排（teaching.createCase/publishCase + grading.getResult + S8b-2 起 tax/analysis），不碰任何域 infra/domain/core。会计标准答案复用 teaching 的 `training_case`/`case_standard_line`（`teaching_case_id` 引用），不重复存。
- 学生端点（仅认证）：`GET /api/capstone/cases`（列表）、`GET /api/capstone/cases/{caseId}`（详情+业务事件清单）、`POST /api/capstone/cases/{caseId}/publish`（发布会计环节→任务）、`GET /api/capstone/cases/{caseId}/submissions/{studentTaskId}/score?accountSetId=`（综合成绩，S8b-2 三域联动）。
- 教师出题端点（S8b-3，`/api/teaching/**`→ROLE_TEACHER 门控）：`GET/POST /api/teaching/capstone-authoring/cases`（列表/新建）、`GET .../cases/{caseId}`（详情回显）、`DELETE .../cases/{caseId}`（软删）。建题前校验标答试算平衡。
- 联动判分得分读取（S8b-2）：`TaxService.latestVatScore(accountSetId,period)` / `FinancialAnalysisService.latestAnalysisScore(accountSetId,period)` 服务端按账套+期间读各环节最新分，综合成绩 = Σ(子分×环节权重) ÷ Σ已完成环节权重（**未做环节不计入分母**）。
- ArchUnit 规则10 `capstone_is_outermost`：除 capstone 自身/bootstrap 外无人可依赖 capstone；规则8/9（tax/analysis outermost）S8b-2 起加 `com.finlab.capstone..` 例外（经公开接口读分合法）。

## 12. 教学组织闭环·域作业（assignment，S11）

| 中文 | 英文标准词 | 说明 |
|------|-----------|------|
| 域作业 | assignment | 教师发布给学生的出纳/成本/纳税单域作业；`assignment` 表（domain=CASHIER/COST/TAX，params_json 域案例参数） |
| 作业作答 | assignment submission | 学生对某域作业的作答记录（成绩册行）：账套 + 域任务 + 状态；`assignment_submission` 表，uk(assignment,student) 幂等 |
| 域 | domain | `CASHIER` 出纳 / `COST` 成本 / `TAX` 纳税（S11-1 仅 TAX，COST/CASHIER 留 S11-2/3） |
| 指派 | assign / publish assignment | 教师发布域作业到本租户学生可见 |
| 开始作答 | start assignment | 学生首次开始：建账套 + 建域任务（createVatTask 等），返回 { accountSetId, domainTaskId }；幂等 |
| 域作业状态 | NOT_STARTED / IN_PROGRESS / GRADED | 由「是否已开始 / 是否读到域引擎得分」派生（不存 score 列） |
| 域作业不存在 / 参数缺失 / 域不支持 | ASSIGNMENT_NOT_FOUND / ASSIGNMENT_PARAMS_MISSING / ASSIGNMENT_DOMAIN_UNSUPPORTED | 错误码 |

- 归属 `finlab-bootstrap` 的 `com.finlab.assignment`（教学组织闭环编排器，承 ADR-026），**只调各域公开接口**（accounting-api 建账 + tax/cost 建题 + 各域引擎判分），不碰任一域 infra/domain/core，**不改 training 内核**。
- 得分**按 account_set_id+period 服务端只读读取**各域确定性引擎结果并轨（`TaxService.latestVatScore` 等，前端不传分防刷分，承 S8b-2/capstone 范式），不存 score 列、按需实时取。
- 教师端点（`/api/teaching/assignments`→ROLE_TEACHER）：`GET/POST /`（列表/发布）、`DELETE /{id}`（软删）、`GET /{id}/submissions`（批改看板）。学生端点（`/api/assignments`，requireUserId 堵越权）：`GET /`（我的作业）、`POST /{id}/start`（开始）。
- ArchUnit 规则11 `assignment_is_outermost`；规则8（tax outermost）S11-1 起加 `com.finlab.assignment..` 例外。
