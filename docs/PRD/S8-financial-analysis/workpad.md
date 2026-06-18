# S8 财务分析 — workpad（中断续跑）

> 当前子切片：**S8a 财务分析**（完整实训判分闭环，新模块 finlab-analysis）。
> 并发：另两会话跑 S6 成本（accounting-core）/ S7 纳税（finlab-tax）。本切片只依赖 finlab-common，反应堆隔离。

## 锚定算例（单测 + IT 共用）
报表数据：流动资产 600000 / 存货 200000 / 应收账款 150000 / 资产总额 1000000 /
流动负债 300000 / 负债总额 400000 / 所有者权益 600000 / 营业收入 800000 / 营业成本 500000 / 净利润 120000
（核对会计等式：资产 1000000 = 负债 400000 + 权益 600000 ✓）

标准比率：
- CURRENT_RATIO 2.00（倍）｜ QUICK_RATIO 1.33（倍）｜ ASSET_LIABILITY_RATIO 40.00（%）｜ EQUITY_RATIO 0.67（倍）
- GROSS_PROFIT_MARGIN 37.50（%）｜ NET_PROFIT_MARGIN 15.00（%）｜ RETURN_ON_EQUITY 20.00（%）｜ RETURN_ON_ASSETS 12.00（%）
- RECEIVABLE_TURNOVER 5.33（次）｜ INVENTORY_TURNOVER 2.50（次）｜ TOTAL_ASSET_TURNOVER 0.80（次）

## 步骤进度
- [x] 1 grill-me 立项（批量 4 问）→ spec.md
- [x] 7a 白盒引擎 FinancialRatio + 单测（5 绿）
- [x] 7b 判分 FinancialAnalysisGrading + 单测（4 绿）
- [x] 7c 契约/DTO/impl/infra/web
- [x] 6 Flyway V27__financial_analysis.sql（V26=tax_surtax 已占，顺延 V27）
- [x] 父 POM + bootstrap pom + ArchitectureTest 规则9（改前重读，ArchUnit 9/9）
- [x] mvn -pl finlab-analysis -am test 绿（隔离：只编译 common+analysis）
- [x] FinancialAnalysisIT 真 MySQL 绿（3/3）
- [x] 前端 modules/analysis + AnalysisWorkspace + 路由 + StudentHome 入口
- [x] vue-tsc + vite build 绿
- [x] Playwright analysis-closure E2E **实跑绿 1/1**（起隔离实例 S10d 范式：后端 8889+独立库 finlab_s8 Flyway 至 V27 / throwaway vite 5176→8889；登录→建题→填11比率→判分100→标答精讲；未扰动共享 8888/5173。跑后清理：停 8889/5176 进程 + 删 vite.s8/playwright.s8 config；finlab_s8 throwaway DB 残留无害本机 mysql 无 CLI 未 drop）
- [x] §7 十问复核 + Act 回写三层记忆 + ADR-018

## S8a-2 发展能力（2026-06-17 续做，承 ADR-018）
- [x] 引擎 FinancialRatio 加 4 增长率(营收/净利润/总资产增长率+资本积累率,PERCENT,分母为0跳过) + FinancialData 4 对比项 + 向后兼容构造
- [x] DTO/PO 加 4 对比项 + 向后兼容构造；V28__analysis_growth.sql ALTER 加 4 列
- [x] 单测 11/11（+发展能力 2）；ArchUnit 9/9；FinancialAnalysisIT 4/4 真库（+发展能力 4 增长率 25/20/25/20）
- [x] 前端 15 比率分 4 类（RATIO_META+GROWTH 族+SAMPLE priors+材料区对比项表）；vite build 绿
- [x] analysis-closure E2E 15 比率（含发展能力）隔离实例实跑绿 1/1（教训：只 install finlab-analysis 不 install bootstrap，避免瘦 jar 误伤共享 8888）
- 锚定算例 priors：上期营收 640000 / 上期净利 100000 / 期初资产 800000 / 期初权益 500000 → 增长率 25.00/20.00/25.00/20.00
- **剩余 S8a-2 第二轨**：账上取数预填（加 accounting-api 依赖，从 trialBalance/三表归集报表项）。**剩余 S8b**：分行业综合案例（落 finlab-teaching）。

## S8a-2 账上取数（2026-06-17 续做，承 ADR-018）
- [x] pom 加 finlab-accounting-api（analysis 仍守 analysis_is_outermost，无人依赖、无环）
- [x] 白盒 FinancialDataFromBooks（按 COA 编码从 trialBalance/三表归集 10 报表项，前缀互斥防重复）+ 单测 3
- [x] 契约 prefillFromBooks+PrefillView；impl 注入 ReportingService（只读不改账）；REST GET …/prefill
- [x] 单测 14/14；ArchUnit 9/9；FinancialAnalysisIT 5/5 真库（+账上取数：建账+过两笔无现金凭证→归集校验）
- [x] 前端 analysis.ts +analysisPrefill；AnalysisWorkspace reactive figures+「账上取数建题」按钮+数据来源徽标；vite build 绿
- [x] **跨会话修复**：父 POM 加 commons-lang3 3.14.0（解 S9a poi-ooxml 5.3.0 致 bootstrap 上下文 ArrayFill NoClassDefFound 阻塞全 IT）
- [~] 账上取数 E2E 未单独实跑（需 UI 先建账记账，后端真路径已被 IT 5/5 覆盖、前端按钮 build 验证）
- **剩余 S8**：S8b 分行业综合案例（落 finlab-teaching 案例库）；VAT 销项/进项账上取数（需 COA 子科目，留专项）。

## §7 十问复核结论
1 module-map 需更新：是（新增 finlab-analysis 外围域，建议同步 docs/module-map.md，本次未改——待确认）。2 术语 §8 已补。3 无浅模块。4 无跨模块内部 import（ArchUnit 9/9 守）。5 project-memory 已补红线无新增（判分确定性沿用）。6 ADR-018 已补。7 视觉对齐 S6/S7 工作区壳（绿色系区分财务分析）。8 无 signoff。9 S8a 范围内开放问题全实现。10 无未确认新视觉（沿用既有工作区范式）。
**整改项**：docs/module-map.md 加 finlab-analysis 边界（依赖方向 analysis→common；S8a-2 起 analysis→accounting-api）——待用户确认后补。
