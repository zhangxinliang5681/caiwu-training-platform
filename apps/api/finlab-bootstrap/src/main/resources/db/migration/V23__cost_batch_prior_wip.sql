-- S6e 分批法：产品(批次)加期初在产品成本（上期转入，跨期累计用）。
-- 迁移号：V21=tax_vat / V22=tax_cit(并发 S7) 已占；本脚本礼让顺延 V23。

ALTER TABLE cost_task_product
  ADD COLUMN prior_wip_cost DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '期初在产品成本(上期转入,分批法)' AFTER fixed_wip_cost;
