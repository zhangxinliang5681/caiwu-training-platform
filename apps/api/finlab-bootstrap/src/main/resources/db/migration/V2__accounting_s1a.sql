-- S1a 核算引擎主链建表（MySQL 8）。S1b 的辅助核算/现金流量项目/报表配置/行业模板见后续 V3。
-- 红线：业务表含 tenant_id；学生业务数据含 account_set_id；审计字段；version 乐观锁；deleted_at 软删除。

-- 账套
CREATE TABLE account_set (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id   BIGINT       NOT NULL,
  student_id  BIGINT       NULL,
  case_id     BIGINT       NULL,
  industry    VARCHAR(20)  NOT NULL COMMENT 'MANUFACTURING/COMMERCE/SERVICE',
  period      CHAR(7)      NOT NULL COMMENT 'yyyy-MM 当前会计期间',
  status      VARCHAR(16)  NOT NULL DEFAULT 'BUILDING' COMMENT 'BUILDING/ACTIVE/CLOSED',
  created_by  VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by  VARCHAR(64), updated_at DATETIME(3),
  deleted_at  DATETIME(3)  NULL,
  version     BIGINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_set_tenant (tenant_id, student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账套';

-- 账套内会计科目
CREATE TABLE account (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT       NOT NULL,
  account_set_id BIGINT       NOT NULL,
  code           VARCHAR(32)  NOT NULL,
  name           VARCHAR(128) NOT NULL,
  element        VARCHAR(16)  NOT NULL COMMENT 'ASSET/LIABILITY/EQUITY/REVENUE/EXPENSE',
  direction      VARCHAR(8)   NOT NULL COMMENT 'DEBIT/CREDIT 自然方向',
  parent_id      BIGINT       NULL,
  is_leaf        TINYINT(1)   NOT NULL DEFAULT 1,
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL,
  version    BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_account_code (account_set_id, code),
  KEY idx_account_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会计科目';

-- 期初余额
CREATE TABLE opening_balance (
  id             BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT NOT NULL,
  account_set_id BIGINT NOT NULL,
  account_id     BIGINT NOT NULL,
  direction      VARCHAR(8) NOT NULL,
  amount         DECIMAL(18,2) NOT NULL DEFAULT 0,
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_opening (account_set_id, account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='期初余额';

-- 记账凭证头
CREATE TABLE voucher (
  id               BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id        BIGINT NOT NULL,
  account_set_id   BIGINT NOT NULL,
  period           CHAR(7) NOT NULL,
  voucher_word     VARCHAR(8) NOT NULL DEFAULT '记',
  voucher_no       INT NOT NULL,
  voucher_date     DATE NOT NULL,
  attachment_count INT NOT NULL DEFAULT 0,
  status           VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/AUDITED/POSTED/VOID',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_voucher_no (account_set_id, period, voucher_word, voucher_no),
  KEY idx_voucher_set (account_set_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='记账凭证';

-- 凭证分录
CREATE TABLE voucher_entry (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id     BIGINT NOT NULL,
  account_set_id BIGINT NOT NULL,
  voucher_id    BIGINT NOT NULL,
  line_no       INT NOT NULL,
  summary       VARCHAR(255),
  account_id    BIGINT NOT NULL,
  debit_amount  DECIMAL(18,2) NOT NULL DEFAULT 0,
  credit_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_entry_voucher (voucher_id),
  KEY idx_entry_account (account_set_id, account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='凭证分录';

-- 科目余额（记账增量更新；账簿/报表数据源）
CREATE TABLE account_balance (
  id             BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT NOT NULL,
  account_set_id BIGINT NOT NULL,
  period         CHAR(7) NOT NULL,
  account_id     BIGINT NOT NULL,
  opening        DECIMAL(18,2) NOT NULL DEFAULT 0,
  debit_incurred  DECIMAL(18,2) NOT NULL DEFAULT 0,
  credit_incurred DECIMAL(18,2) NOT NULL DEFAULT 0,
  closing        DECIMAL(18,2) NOT NULL DEFAULT 0,
  version        BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_balance (account_set_id, period, account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='科目余额';
