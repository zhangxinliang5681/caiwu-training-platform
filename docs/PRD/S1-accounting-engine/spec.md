# S1 · 会计核算引擎地基 — spec

> 切片来源：CLAUDE.md 第 12 节 S1。命名遵 docs/ubiquitous-language.md，边界遵 docs/module-map.md。
> 本切片范围由业务方拍板（2026-06-15）：**三套行业科目模板 + 三大报表全做（含现金流量表）+ 辅助核算纳入**。

## 1. 目标

实现会计核算引擎：从 **建账 → 录期初 → 填制凭证 → 审核 → 记账 → 账簿 → 期末结转 → 三大报表** 的完整核算主链，保证 **账证相符、账账相符、账表相符**。它是 S2+ 全部实训的底座。

## 2. 范围（做）

1. **科目表模板**：内置工业/商业/服务业三套《企业会计准则·一般企业》科目模板（平台级）；建账时选行业复制到账套。
2. **建账**：基于模板生成账套科目、可启用科目的辅助核算；录入期初余额；**期初试算平衡**校验。
3. **辅助核算**：客户 / 部门 / 项目三类；凭证分录可挂辅助项；明细账可按辅助项查询。
4. **记账凭证**：多分录录入、借贷平衡校验、保存/修改（未记账前）/删除、审核、记账过账、反记账、红字冲销。
5. **账簿**：总账、明细账（支持按辅助项）、现金/银行日记账、科目余额表（=试算平衡表）。
6. **期末**：结转损益、期末结账、反结账（保证资产负债表未分配利润口径正确）。
7. **三大报表**：资产负债表、利润表、现金流量表（现金流量表采用**分录级现金流量项目标注法/直接法**）。
8. **报表取数配置**：报表项目↔科目映射表，使报表由账簿实时取数、可下钻。

### 建议内部里程碑（同一切片内分段验收，非拆切片）
- **S1a 主链**：单行业模板 + 凭证 + 记账 + 账簿 + 试算平衡 + 资产负债表/利润表（不含辅助、不含现金流量表）。
- **S1b 完整**：补三套行业模板 + 辅助核算 + 期末结转结账 + 现金流量表。

## 3. 不做的事（明确排除，红线要求）

- 成本核算与分配（→ S6）、纳税申报与计税（→ S7）、自动判分（→ S2）。
- 多币种/外币折算；数量金额式核算（存货数量，→ 后续）。
- 合并报表、多套账；报表"上年同期"列（S1 仅本期数 + 年初数）。
- 凭证录入界面的精细仿真交互与 F7 体验打磨（→ S3）；S1 前端仅提供能验证闭环的最小操作页。
- 完整岗位 RBAC 拦截（→ S0/S4）；S1 仅做账套隔离 + 最小岗位校验。

## 4. 核心业务规则

- **借贷必平方可保存/记账**（红线）：Σ`debitAmount` = Σ`creditAmount`，否则 `VOUCHER_UNBALANCED`。
- 科目只能选**末级**；凭证日期须落在账套当前期间内。
- **记账后凭证锁定**，修改只能反记账或红字冲销（`VOUCHER_LOCKED`）。
- 记账=增量更新 `account_balance`（维度：期间 × 科目 × 辅助项）；账簿/报表基于余额 + 凭证汇总。
- **试算平衡**：全表 期末借方合计=期末贷方合计、本期借方发生=本期贷方发生。
- **会计等式**恒成立：`资产 = 负债 + 所有者权益`（含期末结转后的未分配利润）。
- **现金流量勾稽**：Σ各活动现金净流量 = 货币资金期末 − 期初。
- 已结账期间禁止再记账（`PERIOD_CLOSED`）；反结账后方可。
- 期初试算平衡：Σ借方期初 = Σ贷方期初，方可完成建账。

## 5. 数据模型（均含红线字段：tenant_id、created/updated_by/at、deleted_at、version；学生业务数据含 account_set_id）

| 表 | 关键字段 | 备注 |
|---|---|---|
| `coa_template` / `coa_template_account` | industry, code, name, direction, parent_code, is_leaf | 平台级三套模板，不属账套 |
| `account_set` | student_id, case_id, industry, period, status(BUILDING/ACTIVE/CLOSED) | 账套 |
| `account` | account_set_id, code, name, direction, parent_id, is_leaf, aux_types | 账套内科目 |
| `auxiliary_type` / `auxiliary_item` | type(CUSTOMER/DEPARTMENT/PROJECT), code, name | 辅助核算 |
| `opening_balance` | account_id, aux_ref, direction, amount | 期初余额 |
| `voucher` | voucher_word, voucher_no, voucher_date, attachment_count, status(DRAFT/AUDITED/POSTED/VOID) | 凭证头 |
| `voucher_entry` | voucher_id, line_no, summary, account_id, aux_ref, debit_amount, credit_amount, cash_flow_item_id | 分录 |
| `account_balance` | period, account_id, aux_ref, opening, debit_incurred, credit_incurred, closing | 余额（记账增量更新） |
| `cash_flow_item` | code, name, activity(OPERATING/INVESTING/FINANCING) | 现金流量项目字典 |
| `report_line` / `report_mapping` | report_type, line_code, line_name, formula/account_range | 报表项目取数配置 |

## 6. 功能清单（能力，OpenAPI 在 step 5 定）

- 建账域：选行业建账、查/改账套科目、启用辅助、录期初、期初试算平衡
- 凭证域：增删改查凭证、平衡校验、审核、记账、反记账、红字冲销
- 账簿域：总账、明细账（按辅助）、现金/银行日记账、科目余额表/试算平衡
- 期末域：结转损益、结账、反结账
- 报表域：资产负债表、利润表、现金流量表（可下钻取数明细）

## 7. 异常 / 边界 / 并发 / 越权

| 场景 | 处理 |
|---|---|
| 借贷不平保存/记账 | 拒绝，`VOUCHER_UNBALANCED` |
| 改/删已记账凭证 | 拒绝，`VOUCHER_LOCKED`，引导红冲 |
| 已结账期间记账 | 拒绝，`PERIOD_CLOSED` |
| 跨账套读写 | 拒绝（account_set_id 隔离），`ACCOUNT_SET_FORBIDDEN` |
| 重复记账（重试/并发） | `Idempotency-Key` + 凭证状态判定，已记账再记账无副作用 |
| 删除被引用科目 | 拒绝，`ACCOUNT_IN_USE` |
| 并发改同一凭证/余额 | `version` 乐观锁，冲突报错重试 |
| 选非末级科目 | 拒绝，`ACCOUNT_NOT_LEAF` |
| 现金类分录未标现金流量项目 | 出表时告警/校验（可配为强制） |

## 8. 验收标准（DoD）

1. 选行业建账→录平衡期初→期初试算平衡通过。
2. 录入 ≥10 笔含辅助核算的平衡凭证→审核→记账，**科目余额表试算平衡（借=贷）**。
3. **账账相符**：明细账合计 = 总账 = 科目余额表。
4. 期末结转损益+结账后，**资产负债表平衡且 资产=负债+所有者权益**。
5. **三表勾稽**：利润表净利润=收入−费用；现金流量表 现金净增加额 = 资产负债表货币资金 期末−期初。
6. 改一笔已记账凭证（红冲+重录）→ 账簿/报表联动正确（**数据闭环**）。
7. 脚本随机批量流转 N 次后差额恒为 0；JUnit 覆盖核心规则；**ArchUnit 边界保持全绿**；Testcontainers(MySQL) 集成测试通过。

## 9. 模块影响清单（依 module-map）

- **后端**：`finlab-accounting-api`（DTO/接口扩展）、`finlab-accounting-core`（domain + service + mapper/infra + Flyway `V2__accounting.sql`…，主要工作量）、`finlab-common`（如增 AccountingEquation/试算平衡校验工具）、`finlab-bootstrap`（wiring + 集成测试）。
- **前端**：`modules/accounting`（凭证/账簿/报表 api+stores+组件）+ 最小验证页。精细 UI 留 S3。
- **不动**：tax / training / grading / teaching（iam 仅最小账套/岗位读取）。
- 依赖方向不变：仅 accounting-* 内部 + 依赖 common；不得反向。

## 10. HTML demo 焦点清单（step 2 / P1）

1. 建账选行业 → 展开科目表（含辅助核算开关）
2. 凭证录入 + F7 科目参照 + 实时借贷平衡条（不平不让存）
3. 记账后 总账/明细账/科目余额表 联动
4. 三表自动取数 + 勾稽校验提示
5. **主打数据闭环**：改一笔凭证 → 重算 → 三表联动变化

## 11. 开放问题（待确认/已默认）

- 现金流量表口径：默认**分录级现金流量项目标注（直接法）**，间接法附表暂不做。
- 期末结转结账：**已纳入 S1**（否则资产负债表未分配利润难平）。
- 现金类分录现金流量项目：S1 出表时**告警**，是否升级为**强制**待定。
- 报表年初数取自期初余额；上年同期列不做。
