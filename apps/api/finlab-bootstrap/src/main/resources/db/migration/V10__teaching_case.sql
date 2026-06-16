-- S4 教师端：题库/案例库。案例 = 可复用的实训模板（行业/难度/期间/默认模式/业务描述 + 标准答案模板）。
-- 发布案例时：复制为 training_task + 复制 case_standard_line 为该任务的 grading 标准答案。

CREATE TABLE training_case (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id     BIGINT       NOT NULL,
  title         VARCHAR(200) NOT NULL,
  industry      VARCHAR(20)  NOT NULL COMMENT 'MANUFACTURING/COMMERCE/SERVICE',
  difficulty    VARCHAR(8)   NULL,
  period        CHAR(7)      NOT NULL,
  mode          VARCHAR(16)  NOT NULL DEFAULT 'PRACTICE' COMMENT '默认模式 PRACTICE/EXAM',
  business_desc VARCHAR(1000) NULL COMMENT '业务描述/做题依据',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_case_industry (industry)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实训案例（题库）';

CREATE TABLE case_standard_line (
  id               BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id        BIGINT        NOT NULL,
  case_id          BIGINT        NOT NULL,
  account_code     VARCHAR(20)   NOT NULL,
  account_name     VARCHAR(100)  NOT NULL,
  direction        VARCHAR(8)    NOT NULL COMMENT 'DEBIT/CREDIT',
  expected_closing DECIMAL(18,2) NOT NULL,
  weight           INT           NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  KEY idx_csl_case (case_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='案例标准答案模板';
