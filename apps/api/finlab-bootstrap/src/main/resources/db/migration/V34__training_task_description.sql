-- 教师发布实训任务可带「题目说明」：学生进入工作区时常驻可见、不挡操作。
-- 向后兼容：列可空（null=学生端用系统按实训类型的标准说明）。
ALTER TABLE training_task ADD COLUMN description VARCHAR(1000) NULL COMMENT '题目说明(学生操作时常驻可见)';
