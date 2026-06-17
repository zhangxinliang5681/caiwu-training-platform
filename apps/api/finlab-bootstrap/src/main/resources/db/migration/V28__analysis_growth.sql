-- S8a-2 财务分析「发展能力」：analysis_task 增 4 个上期/期初对比项列，引擎据此算增长率/积累率。
-- 迁移号：V27=financial_analysis 已占；本脚本用 V28。纯加列（既有 S8a 题这些列为 NULL → 引擎按 0、增长率因分母为 0 跳过，向后兼容）。
ALTER TABLE analysis_task
  ADD COLUMN prior_revenue       DECIMAL(18,2) NULL COMMENT '上期营业收入（营业收入增长率分母）',
  ADD COLUMN prior_net_profit    DECIMAL(18,2) NULL COMMENT '上期净利润（净利润增长率分母）',
  ADD COLUMN prior_total_assets  DECIMAL(18,2) NULL COMMENT '期初资产总额（总资产增长率分母）',
  ADD COLUMN prior_owner_equity  DECIMAL(18,2) NULL COMMENT '期初所有者权益（资本积累率分母）';
