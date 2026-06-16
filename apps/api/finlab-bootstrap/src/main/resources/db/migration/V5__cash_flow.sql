-- S1b 现金流量表（直接法）：分录挂"现金流量项目"，统计现金类科目(1001/1002)收支并按活动分类。

ALTER TABLE voucher_entry ADD COLUMN cash_flow_item_id BIGINT NULL;

-- 现金流量项目字典（平台级）
CREATE TABLE cash_flow_item (
  id       BIGINT      NOT NULL AUTO_INCREMENT,
  code     VARCHAR(16) NOT NULL,
  name     VARCHAR(128) NOT NULL,
  activity VARCHAR(16) NOT NULL COMMENT 'OPERATING/INVESTING/FINANCING',
  PRIMARY KEY (id),
  UNIQUE KEY uk_cf_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='现金流量项目字典';

INSERT INTO cash_flow_item (code, name, activity) VALUES
('C01','销售商品、提供劳务收到的现金','OPERATING'),
('C02','收到的税费返还','OPERATING'),
('C03','收到其他与经营活动有关的现金','OPERATING'),
('C04','购买商品、接受劳务支付的现金','OPERATING'),
('C05','支付给职工以及为职工支付的现金','OPERATING'),
('C06','支付的各项税费','OPERATING'),
('C07','支付其他与经营活动有关的现金','OPERATING'),
('C11','收回投资收到的现金','INVESTING'),
('C12','购建固定资产、无形资产和其他长期资产支付的现金','INVESTING'),
('C13','投资支付的现金','INVESTING'),
('C21','吸收投资收到的现金','FINANCING'),
('C22','取得借款收到的现金','FINANCING'),
('C23','偿还债务支付的现金','FINANCING'),
('C24','分配股利、利润或偿付利息支付的现金','FINANCING');
