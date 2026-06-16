-- S5a 出纳实训：出纳收付单(=出纳日记账明细) + 银行对账单(+明细行) + 银行对账/余额调节表(+未达账项)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version(乐观锁)。
-- 注：S10a 助教用 V12（与本脚本错开，2026-06-16 协调）。

-- 出纳收付单：现金/银行 收/付，逐笔登记；出纳银行/现金日记账由本表派生(三栏日清月结)。
CREATE TABLE cashier_receipt_payment (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT       NOT NULL,
  account_set_id BIGINT       NOT NULL,
  period         CHAR(7)      NOT NULL,
  kind           VARCHAR(8)   NOT NULL COMMENT 'CASH/BANK 现金/银行',
  direction      VARCHAR(8)   NOT NULL COMMENT 'RECEIPT/PAYMENT 收/付(对货币资金增/减)',
  biz_date       DATE         NOT NULL,
  summary        VARCHAR(255) NOT NULL,
  amount         DECIMAL(18,2) NOT NULL,
  counterparty   VARCHAR(128) NULL,
  settle_method  VARCHAR(32)  NULL COMMENT '结算方式：转账支票/电汇/现金…',
  bill_no        VARCHAR(64)  NULL COMMENT '票据号',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_crp (account_set_id, period, kind, biz_date, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='出纳收付单(出纳日记账明细)';

-- 银行对账单：按账套×期间一张(幂等覆盖)；手工录入或 Excel/CSV 导入。
CREATE TABLE bank_statement (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT        NOT NULL,
  account_set_id BIGINT        NOT NULL,
  period         CHAR(7)       NOT NULL,
  ending_balance DECIMAL(18,2) NOT NULL COMMENT '银行对账单期末余额',
  source         VARCHAR(16)   NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/IMPORT',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_bank_stmt (account_set_id, period)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='银行对账单(账套×期间)';

-- 银行对账单明细行(银行视角，方向折算为对企业账户的增/减)。
CREATE TABLE bank_statement_line (
  id           BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id    BIGINT        NOT NULL,
  statement_id BIGINT        NOT NULL,
  biz_date     DATE          NOT NULL,
  summary      VARCHAR(255)  NULL,
  direction    VARCHAR(8)    NOT NULL COMMENT 'RECEIPT/PAYMENT 银行进账/扣款',
  amount       DECIMAL(18,2) NOT NULL,
  counterparty VARCHAR(128)  NULL,
  version      BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_bsl (statement_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='银行对账单明细行';

-- 银行存款余额调节表(对账结果，按账套×期间幂等覆盖)。
CREATE TABLE bank_reconciliation (
  id               BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id        BIGINT        NOT NULL,
  account_set_id   BIGINT        NOT NULL,
  period           CHAR(7)       NOT NULL,
  statement_id     BIGINT        NOT NULL,
  company_balance  DECIMAL(18,2) NOT NULL COMMENT '企业银行日记账期末余额',
  bank_balance     DECIMAL(18,2) NOT NULL COMMENT '银行对账单期末余额',
  company_adjusted DECIMAL(18,2) NOT NULL COMMENT '企业方调节后',
  bank_adjusted    DECIMAL(18,2) NOT NULL COMMENT '银行方调节后',
  balanced         TINYINT(1)    NOT NULL COMMENT '两侧是否调平',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_recon (account_set_id, period)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='银行存款余额调节表';

-- 未达账项(四类，对账留痕；随对账幂等重建)。
CREATE TABLE bank_reconciliation_outstanding (
  id                BIGINT        NOT NULL AUTO_INCREMENT,
  reconciliation_id BIGINT        NOT NULL,
  type              VARCHAR(32)   NOT NULL COMMENT 'OutstandingType 四类',
  source_side       VARCHAR(8)    NOT NULL COMMENT 'COMPANY/BANK',
  source_ref        VARCHAR(64)   NOT NULL,
  direction         VARCHAR(8)    NOT NULL,
  amount            DECIMAL(18,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_recon_out (reconciliation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='未达账项';
