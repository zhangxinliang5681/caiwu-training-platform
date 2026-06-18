-- S9b-2 任务时间窗口（防作弊加固）：给 training_task 加 开放/截止时间 + 考试时长。
-- 全部可空：null = 无窗口约束（始终可开始）/ 用前端默认时长。考核(EXAM)倒计时改读 duration_minutes。
-- 迁移号：V28=analysis_growth、V29=capstone（并发 S8b）已占；本脚本用 V30。
ALTER TABLE training_task
  ADD COLUMN open_at          DATETIME(3) NULL COMMENT '任务开放时间（null=立即开放）',
  ADD COLUMN close_at         DATETIME(3) NULL COMMENT '任务截止时间（null=不截止）',
  ADD COLUMN duration_minutes INT         NULL COMMENT '考核时长（分钟，仅 EXAM 用；null=前端默认）';
