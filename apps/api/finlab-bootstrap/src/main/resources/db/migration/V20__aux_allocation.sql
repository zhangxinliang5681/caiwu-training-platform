-- S6c 辅助生产费用分配：分配题 + 辅助车间 + 耗用矩阵 + 学生作答(+逐项答值)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version；金额 DECIMAL；幂等键唯一。
-- 迁移号：V18=assistant_model(并发 S10) / V19=cost_wip_method 已占；本脚本用 V20。

CREATE TABLE aux_alloc_task (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT       NOT NULL,
  account_set_id BIGINT       NOT NULL,
  period         CHAR(7)      NOT NULL,
  title          VARCHAR(128) NOT NULL,
  method         VARCHAR(16)  NOT NULL DEFAULT 'DIRECT' COMMENT 'DIRECT/RECIPROCAL/ALGEBRAIC/PLANNED',
  mode           VARCHAR(16)  NOT NULL DEFAULT 'PRACTICE',
  status         VARCHAR(16)  NOT NULL DEFAULT 'OPEN',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_aux_task (account_set_id, period, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='辅助生产费用分配题';

CREATE TABLE aux_alloc_dept (
  id                 BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id          BIGINT        NOT NULL,
  task_id            BIGINT        NOT NULL,
  seq                INT           NOT NULL,
  name               VARCHAR(64)   NOT NULL COMMENT '辅助车间名(=劳务名)',
  direct_cost        DECIMAL(18,2) NOT NULL COMMENT '归集(待分配)费用',
  total_supply       DECIMAL(18,4) NOT NULL COMMENT '总供应劳务量',
  planned_unit_price DECIMAL(18,6) NULL COMMENT '计划单价(仅 PLANNED)',
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_aux_dept (task_id, seq, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='辅助生产车间';

-- 耗用矩阵行：from_dept(辅助) 供给 to_consumer(辅助或基本) 的劳务量；is_basic 标记受益方是否基本受益单位。
CREATE TABLE aux_alloc_consumption (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id   BIGINT        NOT NULL,
  task_id     BIGINT        NOT NULL,
  from_dept   VARCHAR(64)   NOT NULL,
  to_consumer VARCHAR(64)   NOT NULL,
  is_basic    TINYINT(1)    NOT NULL COMMENT '受益方是否基本受益单位(非辅助)',
  qty         DECIMAL(18,4) NOT NULL,
  seq         INT           NOT NULL DEFAULT 0 COMMENT '基本受益单位顺序(结果列顺序)',
  PRIMARY KEY (id),
  KEY idx_aux_cons (task_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='辅助生产耗用矩阵';

CREATE TABLE aux_alloc_submission (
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
  KEY idx_aux_sub (task_id, id),
  UNIQUE KEY uk_aux_sub_idem (account_set_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='辅助生产分配作答与判分';

CREATE TABLE aux_alloc_submission_answer (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  submission_id BIGINT        NOT NULL,
  line_key      VARCHAR(96)   NOT NULL,
  line_value    DECIMAL(18,4) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_aux_ans (submission_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='辅助生产分配作答逐项答值';
