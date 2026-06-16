-- S0 认证授权：系统用户 + 用户岗位（不相容职务分离在应用层 IncompatibleDuties 校验）。
-- 种子用户由 DemoUserSeeder 启动时幂等创建（BCrypt 口令，固定 id 对齐前端 Demo），故此处仅建表。

CREATE TABLE sys_user (
  id            BIGINT       NOT NULL COMMENT '固定 id（admin=1/teacher=1001/student=2023310101 对齐前端）',
  tenant_id     BIGINT       NOT NULL,
  username      VARCHAR(64)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt',
  display_name  VARCHAR(64)  NOT NULL,
  role          VARCHAR(16)  NOT NULL COMMENT 'STUDENT/TEACHER/ADMIN',
  status        VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户';

CREATE TABLE user_post (
  id        BIGINT      NOT NULL AUTO_INCREMENT,
  tenant_id BIGINT      NOT NULL,
  user_id   BIGINT      NOT NULL,
  post      VARCHAR(16) NOT NULL COMMENT 'PREPARER/AUDITOR/BOOKKEEPER/CASHIER/CHIEF',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_post (user_id, post)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户岗位（不相容职务分离应用层校验）';
