-- S6a 成本核算实训（品种法）：成本核算题(+产品参数) + 学生作答(+逐环节答值)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version(乐观锁)；金额 DECIMAL；幂等键唯一。
-- 迁移号：V11=出纳 / V12=助教 / V13=审计 / V14=助教配额(assistant_config) 已占；本脚本用 V15
-- （2026-06-16 并发协调：原占 V14 与 S10c assistant_config 撞号，礼让顺延至 V15）。

-- 成本核算题（业务参数总表）。method=VARIETY 品种法；mode=PRACTICE/EXAM；结转幂等列内置。
CREATE TABLE cost_task (
  id                    BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id             BIGINT       NOT NULL,
  account_set_id        BIGINT       NOT NULL,
  period                CHAR(7)      NOT NULL,
  title                 VARCHAR(128) NOT NULL,
  method                VARCHAR(16)  NOT NULL DEFAULT 'VARIETY' COMMENT '品种法VARIETY/分批法BATCH/分步法STEP',
  mode                  VARCHAR(16)  NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  total_overhead        DECIMAL(18,2) NOT NULL COMMENT '待分配制造费用总额',
  status                VARCHAR(16)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/CARRIED 已结转',
  carry_voucher_id      BIGINT       NULL COMMENT '完工成本结转凭证 id（结转后回填）',
  carry_idempotency_key VARCHAR(64)  NULL COMMENT '结转幂等键',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_cost_task (account_set_id, period, id),
  UNIQUE KEY uk_cost_task_carry (account_set_id, carry_idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成本核算题(品种法)';

-- 题目产品参数（一题多产品）。数量/工时 DECIMAL(18,4) 允许小数；完工程度 0..1。
CREATE TABLE cost_task_product (
  id                          BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id                   BIGINT        NOT NULL,
  task_id                     BIGINT        NOT NULL,
  seq                         INT           NOT NULL COMMENT '产品顺序（结果顺序稳定）',
  name                        VARCHAR(64)   NOT NULL,
  completed_quantity          DECIMAL(18,4) NOT NULL COMMENT '完工产量',
  wip_quantity                DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '月末在产品数量',
  material_completion_rate    DECIMAL(9,6)  NOT NULL DEFAULT 1 COMMENT '在产品材料完工程度',
  processing_completion_rate  DECIMAL(9,6)  NOT NULL DEFAULT 0 COMMENT '在产品加工完工程度',
  direct_material             DECIMAL(18,2) NOT NULL DEFAULT 0,
  direct_labor                DECIMAL(18,2) NOT NULL DEFAULT 0,
  labor_hours                 DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '生产工时(制造费用分配标准)',
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_cost_task_product (task_id, seq, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成本核算题-产品参数';

-- 学生作答 + 确定性判分结果（按账套×幂等键唯一，防重复判分）。
CREATE TABLE cost_submission (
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
  KEY idx_cost_sub (task_id, id),
  UNIQUE KEY uk_cost_sub_idem (account_set_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成本核算作答与判分';

-- 学生逐环节答值（键义见判分引擎：OVERHEAD_RATE / OVERHEAD:名 / FINISHED:名 / WIP:名 / UNIT:名 / CARRY）。
CREATE TABLE cost_submission_answer (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  submission_id BIGINT        NOT NULL,
  line_key      VARCHAR(64)   NOT NULL,
  line_value    DECIMAL(18,4) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_cost_ans (submission_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成本核算作答逐环节答值';
