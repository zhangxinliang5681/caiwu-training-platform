-- 课程管理（教学组织）：管理员维护课程/班级，作为后续将实训任务挂接到课程的基础。
-- 归 teaching 域；管理员 CRUD（/api/admin/courses，ROLE_ADMIN）。软删 + 乐观锁 + 审计字段（红线）。

CREATE TABLE course (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id     BIGINT       NOT NULL,
  code          VARCHAR(32)  NOT NULL COMMENT '课程编号',
  name          VARCHAR(100) NOT NULL COMMENT '课程名称',
  term          VARCHAR(32)  NULL COMMENT '学期，如 2026-春',
  teacher_name  VARCHAR(64)  NULL COMMENT '任课教师',
  student_class VARCHAR(64)  NULL COMMENT '授课班级',
  description   VARCHAR(500) NULL COMMENT '课程简介',
  status        VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/ARCHIVED',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL,
  version    BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_course_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程（教学组织）';
