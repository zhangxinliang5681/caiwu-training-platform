package com.finlab.teaching;

import com.finlab.teaching.dto.CaseView;
import com.finlab.teaching.dto.CreateCaseRequest;
import com.finlab.teaching.dto.ProgressRow;
import com.finlab.teaching.dto.TaskStatsView;

import java.util.List;

/** 教师端：题库/案例库 + 发布为任务 + 进度看板 + 成绩统计。复用 training/grading 公开接口。 */
public interface TeachingService {

    /** 案例库列表。 */
    List<CaseView> listCases();

    /** 新建案例（基本信息 + 标准答案模板），返回案例 id。 */
    Long createCase(CreateCaseRequest req);

    /** 把案例发布为实训任务：复制为 training_task + 复制标准答案到该任务，返回新任务 id。 */
    Long publishCase(Long caseId);

    /** 单任务成绩统计（状态分布 + 平均/最高/最低 + 分数段分布）。 */
    TaskStatsView taskStats(Long taskId);

    /** 进度看板：所有任务的总人数/已评分/平均分。 */
    List<ProgressRow> progress();
}
