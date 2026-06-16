-- S1b 辅助核算：客户/部门/项目。account_balance 保持科目级不动；新增 auxiliary_balance 记"科目×辅助项"。
-- 辅助核算为可选维度：账户标记 aux_type 表示"支持该类辅助"，分录可挂辅助项。

ALTER TABLE coa_template_account ADD COLUMN aux_type VARCHAR(16) NULL COMMENT 'CUSTOMER/DEPARTMENT/PROJECT';
ALTER TABLE account             ADD COLUMN aux_type VARCHAR(16) NULL;
ALTER TABLE voucher_entry       ADD COLUMN aux_item_id BIGINT NULL;

-- 模板标记：往来款按客户、费用按部门
UPDATE coa_template_account SET aux_type = 'CUSTOMER'   WHERE code IN ('1122', '2202');
UPDATE coa_template_account SET aux_type = 'DEPARTMENT' WHERE code IN ('6601', '6602');

-- 辅助核算项（客户/部门/项目档案）
CREATE TABLE auxiliary_item (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT       NOT NULL,
  account_set_id BIGINT       NOT NULL,
  aux_type       VARCHAR(16)  NOT NULL COMMENT 'CUSTOMER/DEPARTMENT/PROJECT',
  code           VARCHAR(32)  NOT NULL,
  name           VARCHAR(128) NOT NULL,
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_aux_item (account_set_id, aux_type, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='辅助核算项';

-- 辅助余额（科目×辅助项，记账增量更新）
CREATE TABLE auxiliary_balance (
  id              BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id       BIGINT NOT NULL,
  account_set_id  BIGINT NOT NULL,
  period          CHAR(7) NOT NULL,
  account_id      BIGINT NOT NULL,
  aux_item_id     BIGINT NOT NULL,
  opening         DECIMAL(18,2) NOT NULL DEFAULT 0,
  debit_incurred  DECIMAL(18,2) NOT NULL DEFAULT 0,
  credit_incurred DECIMAL(18,2) NOT NULL DEFAULT 0,
  closing         DECIMAL(18,2) NOT NULL DEFAULT 0,
  version         BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_aux_balance (account_set_id, period, account_id, aux_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='辅助核算余额';
