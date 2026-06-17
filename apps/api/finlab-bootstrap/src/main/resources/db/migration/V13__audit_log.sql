-- 操作审计日志：集中记录"谁在何时对什么做了什么、结果如何"。
-- 由 bootstrap 的 AuditInterceptor 在 afterCompletion 写入，只记 POST/PUT/DELETE /api/**（GET 降噪不记）。
-- 审计表只增不改：无 updated/软删/乐观锁；result=OK/DENY/FAIL（2xx=OK / 4xx=DENY 拒绝或业务驳回 / 5xx=FAIL）。

CREATE TABLE audit_log (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id  BIGINT       NOT NULL,
  user_id    BIGINT       NULL COMMENT '操作人 id；未认证为 NULL',
  username   VARCHAR(64)  NULL COMMENT '操作人登录账号',
  role       VARCHAR(16)  NULL COMMENT 'STUDENT/TEACHER/ADMIN',
  action     VARCHAR(64)  NOT NULL COMMENT '中文动作标签（路径映射，未命中存"其他操作"）',
  method     VARCHAR(8)   NOT NULL COMMENT 'POST/PUT/DELETE',
  path       VARCHAR(200) NOT NULL COMMENT '请求路径',
  target     VARCHAR(200) NULL COMMENT '操作对象（MVP 存请求路径）',
  result     VARCHAR(8)   NOT NULL COMMENT 'OK/DENY/FAIL',
  ip         VARCHAR(45)  NULL COMMENT 'X-Forwarded-For 优先，否则 remoteAddr',
  created_at DATETIME(3)  NOT NULL,
  PRIMARY KEY (id),
  KEY idx_audit_time (created_at),
  KEY idx_audit_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作审计日志（只增不改）';
