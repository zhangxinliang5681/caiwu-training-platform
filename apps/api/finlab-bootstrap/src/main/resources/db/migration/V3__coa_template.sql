-- S1b：会计科目行业模板（平台级，不属任何账套）。建账时复制 COMMON + 所选行业 到 account 表。
-- 教学简化：扁平末级科目，暂不含累计折旧等备抵科目（方向=要素自然方向，避免 contra 复杂度；计提折旧属期末，后续补）。

CREATE TABLE coa_template_account (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  industry    VARCHAR(20)  NOT NULL COMMENT 'COMMON/MANUFACTURING/COMMERCE/SERVICE',
  code        VARCHAR(32)  NOT NULL,
  name        VARCHAR(128) NOT NULL,
  element     VARCHAR(16)  NOT NULL COMMENT 'ASSET/LIABILITY/EQUITY/REVENUE/EXPENSE',
  direction   VARCHAR(8)   NOT NULL COMMENT 'DEBIT/CREDIT',
  parent_code VARCHAR(32)  NULL,
  is_leaf     TINYINT(1)   NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tpl (industry, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会计科目行业模板';

-- 通用科目（COMMON）
INSERT INTO coa_template_account (industry, code, name, element, direction) VALUES
('COMMON','1001','库存现金','ASSET','DEBIT'),
('COMMON','1002','银行存款','ASSET','DEBIT'),
('COMMON','1122','应收账款','ASSET','DEBIT'),
('COMMON','1123','预付账款','ASSET','DEBIT'),
('COMMON','1221','其他应收款','ASSET','DEBIT'),
('COMMON','1601','固定资产','ASSET','DEBIT'),
('COMMON','2202','应付账款','LIABILITY','CREDIT'),
('COMMON','2203','预收账款','LIABILITY','CREDIT'),
('COMMON','2211','应付职工薪酬','LIABILITY','CREDIT'),
('COMMON','2221','应交税费','LIABILITY','CREDIT'),
('COMMON','2241','其他应付款','LIABILITY','CREDIT'),
('COMMON','4001','实收资本','EQUITY','CREDIT'),
('COMMON','4101','盈余公积','EQUITY','CREDIT'),
('COMMON','4104','利润分配','EQUITY','CREDIT'),
('COMMON','6001','主营业务收入','REVENUE','CREDIT'),
('COMMON','6051','其他业务收入','REVENUE','CREDIT'),
('COMMON','6301','营业外收入','REVENUE','CREDIT'),
('COMMON','6401','主营业务成本','EXPENSE','DEBIT'),
('COMMON','6403','税金及附加','EXPENSE','DEBIT'),
('COMMON','6601','销售费用','EXPENSE','DEBIT'),
('COMMON','6602','管理费用','EXPENSE','DEBIT'),
('COMMON','6603','财务费用','EXPENSE','DEBIT'),
('COMMON','6711','营业外支出','EXPENSE','DEBIT');

-- 工业特有
INSERT INTO coa_template_account (industry, code, name, element, direction) VALUES
('MANUFACTURING','1403','原材料','ASSET','DEBIT'),
('MANUFACTURING','1405','库存商品','ASSET','DEBIT'),
('MANUFACTURING','5001','生产成本','ASSET','DEBIT'),
('MANUFACTURING','5101','制造费用','ASSET','DEBIT');

-- 商业特有
INSERT INTO coa_template_account (industry, code, name, element, direction) VALUES
('COMMERCE','1405','库存商品','ASSET','DEBIT');

-- 服务业特有
INSERT INTO coa_template_account (industry, code, name, element, direction) VALUES
('SERVICE','5001','劳务成本','ASSET','DEBIT');
