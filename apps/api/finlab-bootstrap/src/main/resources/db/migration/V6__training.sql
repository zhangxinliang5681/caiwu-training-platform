-- S2 实训任务：教师发布实训任务，学生作答(关联其账套)。

CREATE TABLE training_task (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id   BIGINT       NOT NULL,
  title       VARCHAR(200) NOT NULL,
  industry    VARCHAR(20)  NOT NULL COMMENT 'MANUFACTURING/COMMERCE/SERVICE',
  difficulty  VARCHAR(8)   NULL,
  period      CHAR(7)      NOT NULL,
  mode        VARCHAR(16)  NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  source      VARCHAR(16)  NOT NULL DEFAULT 'TEACHER'  COMMENT 'TEACHER/SYSTEM',
  status      VARCHAR(16)  NOT NULL DEFAULT 'PUBLISHED' COMMENT 'PUBLISHED/CLOSED',
  created_by  VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by  VARCHAR(64), updated_at DATETIME(3),
  deleted_at  DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_task_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实训任务';

CREATE TABLE student_task (
  id             BIGINT      NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT      NOT NULL,
  task_id        BIGINT      NOT NULL,
  student_id     BIGINT      NOT NULL,
  account_set_id BIGINT      NULL,
  status         VARCHAR(16) NOT NULL DEFAULT 'NOT_STARTED' COMMENT 'NOT_STARTED/IN_PROGRESS/SUBMITTED/GRADED',
  score          INT         NULL,
  started_at     DATETIME(3) NULL,
  submitted_at   DATETIME(3) NULL,
  version        BIGINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_student_task (task_id, student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生作答';
