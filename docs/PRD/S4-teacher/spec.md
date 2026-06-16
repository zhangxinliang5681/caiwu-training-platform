# S4 · 教师端 — spec

切片：S4-teacher ｜ 阶段三 ｜ 开始：2026-06-16

## 已有（S2 已做，不重复）
- 任务发布（TeacherTasks + training.publishTask）✅
- 标准答案维护 + 全班看板 + 人工复核改分（TeacherGrading + grading.review）✅

## 本切片做（S4 新增）
1. **题库 / 案例库**（finlab-teaching，新建）：可复用案例 = 标题/行业/难度/期间/默认模式/业务描述 + **标准答案模板**。教师建案例、列案例、**一键发布为实训任务**（复制案例字段→新任务 + 复制标准答案→该任务 grading 标准）。
2. **进度看板**：所有已发布任务的概览（总人数/已评分/平均分）。
3. **成绩统计**：选任务 → 状态分布（未开始/进行中/已提交/已评分）+ 平均/最高/最低分 + **分数段分布**（<60/60-69/70-79/80-89/90-100）。

## 设计
- teaching 域**只复用 TrainingService / GradingService 公开接口**（publishTask / listTasks / listTaskSubmissions / setStandard），不碰 training/grading 内部表（守 ArchUnit 边界）。
- 自有表：`training_case` + `case_standard_line`（V10）。
- 案例标准答案复用 `grading.dto.StandardLineDto`。
- /api/teaching/** 仅 ROLE_TEACHER。

## 不做（后续）
- 案例的原始单据附件/图片上传（无对象存储）。
- 班级/学生分组管理（无 class 表）→ later。
- 跨任务的学生纵向成长分析 → later。

## 验收
- 后端 IT（建案例→发布→任务带标准→学生提交→统计反映）真 MySQL 绿；ArchUnit 4/4 不破边界。
- 前端 TeacherCases / TeacherStats 替换占位；typecheck+build 绿；verify.sh exit 0；既有 E2E 3 不破。
