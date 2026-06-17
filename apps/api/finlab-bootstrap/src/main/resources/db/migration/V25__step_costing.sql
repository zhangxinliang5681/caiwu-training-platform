-- S6f 分步法（逐步结转法）：分步题 + 生产步骤 + 学生作答(+逐项答值)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version；金额 DECIMAL；幂等键唯一。
-- 迁移号：V23=cost_batch_prior_wip(本族 S6e) / V24=tax_iit(并发 S7) 已占；本脚本用 V25。

CREATE TABLE step_cost_task (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT       NOT NULL,
  account_set_id BIGINT       NOT NULL,
  period         CHAR(7)      NOT NULL,
  title          VARCHAR(128) NOT NULL,
  mode           VARCHAR(16)  NOT NULL DEFAULT 'PRACTICE',
  status         VARCHAR(16)  NOT NULL DEFAULT 'OPEN',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_step_task (account_set_id, period, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分步法成本核算题';

CREATE TABLE step_cost_step (
  id                     BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id              BIGINT        NOT NULL,
  task_id                BIGINT        NOT NULL,
  seq                    INT           NOT NULL COMMENT '结转顺序(0 起，末步=产成品)',
  name                   VARCHAR(64)   NOT NULL COMMENT '步骤名(工序/车间)',
  direct_material        DECIMAL(18,2) NOT NULL COMMENT '本步直接材料(一次投入)',
  direct_labor           DECIMAL(18,2) NOT NULL COMMENT '本步直接人工',
  manufacturing_overhead DECIMAL(18,2) NOT NULL COMMENT '本步制造费用',
  completed_quantity     DECIMAL(18,4) NOT NULL COMMENT '本步完工(转出/产成品)数量',
  wip_quantity           DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '本步月末在产品数量',
  wip_completion_rate    DECIMAL(9,6)  NOT NULL DEFAULT 1 COMMENT '在产品加工完工程度 0..1',
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_step_step (task_id, seq, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分步法生产步骤';

CREATE TABLE step_cost_submission (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id       BIGINT       NOT NULL,
  account_set_id  BIGINT       NOT NULL,
  task_id         BIGINT       NOT NULL,
  student_id      BIGINT       NULL,
  score           DECIMAL(5,2) NOT NULL,
  earned_weight   INT          NOT NULL,
  total_weight    INT          NOT NULL,
  status          VARCHAR(16)  NOT NULL DEFAULT 'GRADED',
  idempotency_key VARCHAR(64)  NULL,
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_step_sub (task_id, id),
  UNIQUE KEY uk_step_sub_idem (account_set_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分步法作答与判分';

CREATE TABLE step_cost_submission_answer (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  submission_id BIGINT        NOT NULL,
  line_key      VARCHAR(96)   NOT NULL,
  line_value    DECIMAL(18,4) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_step_ans (submission_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分步法作答逐项答值';
