-- S6b 制造费用多分配标准：成本核算题加分配标准；产品加机器工时（其余标准复用已有列）。
-- 迁移号：V16=course 已占（V14 assistant_config / V15 cost_accounting）；本脚本用 V17。

ALTER TABLE cost_task
  ADD COLUMN allocation_basis VARCHAR(24) NOT NULL DEFAULT 'LABOR_HOURS'
  COMMENT '制造费用分配标准 LABOR_HOURS/MACHINE_HOURS/OUTPUT/DIRECT_LABOR_COST/DIRECT_MATERIAL_COST' AFTER mode;

ALTER TABLE cost_task_product
  ADD COLUMN machine_hours DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '机器工时(分配标准之一)' AFTER labor_hours;
