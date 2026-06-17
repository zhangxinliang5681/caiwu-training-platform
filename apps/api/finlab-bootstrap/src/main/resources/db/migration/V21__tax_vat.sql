-- S7a 纳税申报实训（增值税）：增值税申报题(+销项/进项明细) + 学生申报作答(+逐环节答值)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version(乐观锁)；金额 DECIMAL；幂等键唯一。
-- 迁移号：V11..V20 已占（V20=aux_allocation 并发占用）；本脚本顺延至 V21。
-- 缴款过账走 S1 凭证引擎（借 2221 应交税费 / 贷 1002 银行存款，挂 C06 现金流量项目）；本表仅存缴款凭证 id 与幂等键。

-- 增值税申报题（业务参数总表）。taxpayer_type=GENERAL 一般纳税人/SMALL_SCALE 小规模；mode=PRACTICE/EXAM。
-- status=PENDING 待申报 → DECLARED 已申报(判分) → PAID 已缴款。
CREATE TABLE vat_task (
  id                      BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id               BIGINT        NOT NULL,
  account_set_id          BIGINT        NOT NULL,
  period                  CHAR(7)       NOT NULL,
  title                   VARCHAR(128)  NOT NULL,
  taxpayer_type           VARCHAR(16)   NOT NULL DEFAULT 'GENERAL' COMMENT '一般纳税人GENERAL/小规模SMALL_SCALE',
  mode                    VARCHAR(16)   NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  prior_credit            DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '上期留抵税额（仅一般纳税人）',
  status                  VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/DECLARED/PAID',
  payment_voucher_id      BIGINT        NULL COMMENT '缴款凭证 id（缴款后回填，亦作完税凭证载体）',
  payment_idempotency_key VARCHAR(64)   NULL COMMENT '缴款幂等键',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_vat_task (account_set_id, period, id),
  UNIQUE KEY uk_vat_task_pay (account_set_id, payment_idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='增值税申报题';

-- 销项明细（一题多行）：不含税销售额 × 税率(一般)/征收率(小规模)。
CREATE TABLE vat_task_sales (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id   BIGINT        NOT NULL,
  task_id     BIGINT        NOT NULL,
  seq         INT           NOT NULL COMMENT '行顺序（结果顺序稳定）',
  name        VARCHAR(128)  NOT NULL DEFAULT '' COMMENT '业务/货物名称',
  excl_amount DECIMAL(18,2) NOT NULL COMMENT '不含税销售额',
  rate        DECIMAL(9,6)  NOT NULL COMMENT '税率/征收率（如 0.13/0.03）',
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_vat_sales (task_id, seq, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='增值税申报题-销项明细';

-- 进项明细（一题多行，仅一般纳税人）：可抵扣进项税额。
CREATE TABLE vat_task_input (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT        NOT NULL,
  task_id        BIGINT        NOT NULL,
  seq            INT           NOT NULL,
  name           VARCHAR(128)  NOT NULL DEFAULT '',
  deductible_vat DECIMAL(18,2) NOT NULL COMMENT '可抵扣进项税额',
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_vat_input (task_id, seq, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='增值税申报题-进项明细';

-- 学生申报作答 + 确定性判分结果（按账套×幂等键唯一，防重复判分）。
CREATE TABLE vat_submission (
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
  KEY idx_vat_sub (task_id, id),
  UNIQUE KEY uk_vat_sub_idem (account_set_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='增值税申报作答与判分';

-- 学生逐环节答值（键义见判分引擎：一般 OUTPUT_VAT/INPUT_VAT/TAX_PAYABLE/ENDING_CREDIT；小规模 SALES_TOTAL/TAX_PAYABLE）。
CREATE TABLE vat_submission_answer (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  submission_id BIGINT        NOT NULL,
  line_key      VARCHAR(64)   NOT NULL,
  line_value    DECIMAL(18,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_vat_ans (submission_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='增值税申报作答逐环节答值';
