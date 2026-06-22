-- S6h 成本结转两法（定额比例法 + 平行结转分步法）：给既有成本表加列，不建新表。
-- 定额比例法：cost_task_product 加 完工/在产品 的定额材料、定额工时（仅 wip_method=QUOTA_PROPORTION 用）。
-- 平行结转法：step_cost_task 加 结转法判别 + 产成品产量；step_cost_step 加 广义在产品材料层/加工层约当。
-- 红线：金额/数量 DECIMAL（严禁 float）；新列均可空/带缺省，向后兼容既有数据（旧任务 = 逐步结转/0 定额）。

-- 定额比例法（S6h）：四项定额，缺省 0（其余方法不读，零影响）。
ALTER TABLE cost_task_product ADD COLUMN completed_quota_material DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '完工产品定额材料(定额比例法)';
ALTER TABLE cost_task_product ADD COLUMN wip_quota_material       DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '月末在产品定额材料(定额比例法)';
ALTER TABLE cost_task_product ADD COLUMN completed_quota_hours    DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '完工产品定额工时(定额比例法)';
ALTER TABLE cost_task_product ADD COLUMN wip_quota_hours          DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '月末在产品定额工时(定额比例法)';

-- 平行结转分步法（S6h）：任务级结转法 + 产成品产量。
ALTER TABLE step_cost_task ADD COLUMN method                 VARCHAR(16)   NOT NULL DEFAULT 'SEQUENTIAL' COMMENT '结转法 SEQUENTIAL/PARALLEL';
ALTER TABLE step_cost_task ADD COLUMN finished_goods_quantity DECIMAL(18,4) NULL COMMENT '平行结转法产成品产量(逐步法为空)';

-- 平行结转分步法（S6h）：步骤级广义在产品两层约当（逐步法不读，缺省 0）。
ALTER TABLE step_cost_step ADD COLUMN broad_wip_material_equiv   DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '广义在产品材料层约当(平行结转法)';
ALTER TABLE step_cost_step ADD COLUMN broad_wip_processing_equiv DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '广义在产品加工层约当(平行结转法)';
