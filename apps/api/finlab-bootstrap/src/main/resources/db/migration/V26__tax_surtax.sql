-- S7e 纳税申报实训（附加税费：城建税 + 教育费附加 + 地方教育附加）：申报题 + 学生申报作答(+逐环节答值)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version(乐观锁)；金额 DECIMAL；幂等键唯一。
-- 迁移号：V24=tax_iit / V25=step_costing 已占；本脚本用 V26。
-- 计提走凭证引擎（借 6403 税金及附加 / 贷 2221 应交税费）；缴款（借 2221 / 贷 1002 挂 C06）。

-- 附加税费申报题（手工录入轨：增值税额计税依据 + 三档率）。status：PENDING → DECLARED → PAID。
CREATE TABLE surtax_task (
  id                      BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id               BIGINT        NOT NULL,
  account_set_id          BIGINT        NOT NULL,
  period                  CHAR(7)       NOT NULL,
  title                   VARCHAR(128)  NOT NULL,
  mode                    VARCHAR(16)   NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  vat_paid                DECIMAL(18,2) NOT NULL COMMENT '计税依据：实际缴纳增值税额',
  urban_rate              DECIMAL(9,6)  NOT NULL DEFAULT 0.07 COMMENT '城建税率(市区7%/县镇5%/其他1%)',
  education_rate          DECIMAL(9,6)  NOT NULL DEFAULT 0.03 COMMENT '教育费附加 3%',
  local_education_rate    DECIMAL(9,6)  NOT NULL DEFAULT 0.02 COMMENT '地方教育附加 2%',
  status                  VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/DECLARED/PAID',
  accrual_voucher_id      BIGINT        NULL COMMENT '计提凭证 id（借6403/贷2221）',
  accrual_idempotency_key VARCHAR(64)   NULL COMMENT '计提幂等键',
  payment_voucher_id      BIGINT        NULL COMMENT '缴款凭证 id（借2221/贷1002）',
  payment_idempotency_key VARCHAR(64)   NULL COMMENT '缴款幂等键',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_surtax_task (account_set_id, period, id),
  UNIQUE KEY uk_surtax_accrual (account_set_id, accrual_idempotency_key),
  UNIQUE KEY uk_surtax_pay (account_set_id, payment_idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附加税费申报题';

-- 学生申报作答 + 确定性判分结果（按账套×幂等键唯一，防重复判分）。
CREATE TABLE surtax_submission (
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
  KEY idx_surtax_sub (task_id, id),
  UNIQUE KEY uk_surtax_sub_idem (account_set_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附加税费申报作答与判分';

-- 学生逐环节答值（键义见判分引擎：URBAN_MAINTENANCE_TAX/EDUCATION_SURCHARGE/LOCAL_EDUCATION_SURCHARGE/TOTAL_SURTAX）。
CREATE TABLE surtax_submission_answer (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  submission_id BIGINT        NOT NULL,
  line_key      VARCHAR(64)   NOT NULL,
  line_value    DECIMAL(18,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_surtax_ans (submission_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附加税费申报作答逐环节答值';
