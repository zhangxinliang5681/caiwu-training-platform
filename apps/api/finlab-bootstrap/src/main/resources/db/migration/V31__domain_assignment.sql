-- S11 教学组织闭环（domain assignment）：出纳/成本/纳税 教师发布作业 + 学生指派作答 + 得分并轨成绩册。
-- 编排器在 bootstrap com.finlab.assignment，只调各域公开接口（tax/cost/accounting-api/training），不碰他域 infra。
-- 各域自判分（确定性引擎），编排器按 account_set_id+period 只读读取各域最新得分并轨（不重算、AI 不计分）。
-- 迁移号：V30=task_time_window 已占；本脚本用 V31。

-- 域作业（教师发布）。domain=CASHIER/COST/TAX 行业无关字段；params_json 存域案例参数（如增值税销项/进项），开始作答时反序列化建域任务。
CREATE TABLE assignment (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id   BIGINT        NOT NULL,
  teacher_id  BIGINT        NULL COMMENT '发布教师 id',
  domain      VARCHAR(16)   NOT NULL COMMENT 'CASHIER/COST/TAX',
  title       VARCHAR(128)  NOT NULL,
  industry    VARCHAR(32)   NOT NULL DEFAULT 'MANUFACTURING' COMMENT '建账行业模板，受 COA 模板可用性约束',
  period      CHAR(7)       NOT NULL,
  mode        VARCHAR(16)   NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  params_json TEXT          NULL COMMENT '域案例参数（JSON），开始作答时据此建域任务',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_assignment (tenant_id, domain, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='域作业（教师发布：出纳/成本/纳税）';

-- 学生作答（成绩册）：开始即建账套 + 建域任务并记录关联；得分由编排器按账套+期间读各域引擎结果实时取（不在此存）。
CREATE TABLE assignment_submission (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT       NOT NULL,
  assignment_id  BIGINT       NOT NULL,
  student_id     BIGINT       NOT NULL,
  account_set_id BIGINT       NULL COMMENT '开始作答时建的账套 id',
  domain_task_id BIGINT       NULL COMMENT '域任务 id（vat_task/cost_task 等）',
  status         VARCHAR(16)  NOT NULL DEFAULT 'IN_PROGRESS' COMMENT 'IN_PROGRESS/GRADED（GRADED 由读到域得分派生）',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_assignment_student (assignment_id, student_id),
  KEY idx_assignment_sub (tenant_id, student_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='域作业学生作答（成绩册）';
