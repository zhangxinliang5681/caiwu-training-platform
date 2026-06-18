-- S8b 分行业综合案例（capstone）：综合案例 + 案例业务事件（原始单据清单）。
-- 编排器在 bootstrap com.finlab.capstone，只调各域公开接口（teaching/training/grading/accounting-api），不碰他域 infra。
-- 综合案例的会计标准答案复用 teaching 的 training_case/case_standard_line（capstone_case.teaching_case_id 引用），不在此重复存。
-- 迁移号：V28=analysis_growth 已占；本脚本用 V29。

-- 综合案例（行业无关：industry 为字段）。weights：会计/纳税/财务分析三环节权重（S8b-1 仅会计生效，税/分析 S8b-2 联动）。
CREATE TABLE capstone_case (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id         BIGINT       NOT NULL,
  teaching_case_id  BIGINT       NOT NULL COMMENT '底层会计案例 id（teaching.training_case），其 case_standard_line 即会计标准答案',
  seed_key          VARCHAR(64)  NULL COMMENT '种子幂等键（教师新建为 NULL）',
  title             VARCHAR(128) NOT NULL,
  industry          VARCHAR(32)  NOT NULL COMMENT 'MANUFACTURING/COMMERCE/SERVICE/... 行业无关',
  period            CHAR(7)      NOT NULL,
  mode              VARCHAR(16)  NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  business_desc     VARCHAR(1024) NULL COMMENT '案例总述（含期初建账资料）',
  accounting_weight INT          NOT NULL DEFAULT 50 COMMENT '会计环节权重',
  tax_weight        INT          NOT NULL DEFAULT 25 COMMENT '纳税环节权重（S8b-2 联动）',
  analysis_weight   INT          NOT NULL DEFAULT 25 COMMENT '财务分析环节权重（S8b-2 联动）',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_capstone_case (tenant_id, industry, id),
  UNIQUE KEY uk_capstone_seed (tenant_id, seed_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分行业综合案例';

-- 案例业务事件（原始单据清单）：学生据此逐笔做账。
CREATE TABLE capstone_business_event (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  case_id     BIGINT        NOT NULL,
  seq         INT           NOT NULL COMMENT '业务序号',
  event_date  CHAR(10)      NOT NULL COMMENT 'yyyy-MM-dd',
  doc_type    VARCHAR(32)   NOT NULL COMMENT '单据类型（采购入库单/销售发票/工资分配表…）',
  summary     VARCHAR(512)  NOT NULL COMMENT '业务摘要',
  amount      DECIMAL(18,2) NULL COMMENT '涉及金额（含税合计或主额，参考用）',
  note        VARCHAR(256)  NULL,
  PRIMARY KEY (id),
  KEY idx_capstone_event (case_id, seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='综合案例业务事件（原始单据）';
