-- S2 自动判分：任务标准答案（按科目期末余额）+ 学生作答判分结果（总分 + 逐科目明细）。

-- 标准答案：每个实训任务一份，逐科目期末余额 + 考点权重。覆盖式维护。
CREATE TABLE grading_standard_line (
  id               BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id        BIGINT        NOT NULL,
  task_id          BIGINT        NOT NULL,
  account_code     VARCHAR(20)   NOT NULL,
  account_name     VARCHAR(100)  NOT NULL,
  direction        VARCHAR(8)    NOT NULL COMMENT 'DEBIT/CREDIT 余额应在方向',
  expected_closing DECIMAL(18,2) NOT NULL COMMENT '正常方向上的期末余额',
  weight           INT           NOT NULL DEFAULT 1 COMMENT '考点权重',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_std_task (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='判分标准答案行';

-- 判分结果（表头）：一次作答一条；student_task_id 唯一 → 重判覆盖（幂等）。
CREATE TABLE grading_result (
  id              BIGINT      NOT NULL AUTO_INCREMENT,
  tenant_id       BIGINT      NOT NULL,
  student_task_id BIGINT      NOT NULL,
  task_id         BIGINT      NOT NULL,
  student_id      BIGINT      NOT NULL,
  account_set_id  BIGINT      NOT NULL,
  score           INT         NOT NULL COMMENT '百分制',
  total_weight    INT         NOT NULL,
  earned_weight   INT         NOT NULL,
  graded_at       DATETIME(3) NOT NULL,
  version         BIGINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_grading_student_task (student_task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='判分结果';

-- 判分明细：逐科目结论（错误定位）。重判随表头一并删除重建。
CREATE TABLE grading_result_line (
  id                 BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id          BIGINT        NOT NULL,
  grading_result_id  BIGINT        NOT NULL,
  account_code       VARCHAR(20)   NOT NULL,
  account_name       VARCHAR(100)  NOT NULL,
  expected_direction VARCHAR(8)    NOT NULL,
  expected_closing   DECIMAL(18,2) NOT NULL,
  actual_closing     DECIMAL(18,2) NULL,
  status             VARCHAR(16)   NOT NULL COMMENT 'CORRECT/WRONG_AMOUNT/WRONG_DIRECTION/MISSING',
  earned_points      INT           NOT NULL,
  weight             INT           NOT NULL,
  message            VARCHAR(255),
  PRIMARY KEY (id),
  KEY idx_grl_result (grading_result_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='判分明细';
