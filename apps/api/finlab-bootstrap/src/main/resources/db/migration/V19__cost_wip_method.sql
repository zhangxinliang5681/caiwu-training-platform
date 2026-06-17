-- S6d 完工/在产品成本划分多方法：成本核算题加划分方法；产品加在产品固定成本（仅 FIXED_WIP 用）。
-- 迁移号：V17=cost_allocation_basis / V18=assistant_model(并发 S10) 已占；本脚本礼让顺延 V19。

ALTER TABLE cost_task
  ADD COLUMN wip_method VARCHAR(24) NOT NULL DEFAULT 'EQUIVALENT_UNITS'
  COMMENT '完工/在产品划分方法 NOT_COUNT/EQUIVALENT_UNITS/MATERIAL_ONLY/FIXED_WIP' AFTER allocation_basis;

ALTER TABLE cost_task_product
  ADD COLUMN fixed_wip_cost DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '月末在产品固定成本(仅 FIXED_WIP)' AFTER machine_hours;
