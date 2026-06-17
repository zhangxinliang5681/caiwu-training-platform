package com.finlab.grading;

import com.finlab.grading.dto.GradeRequest;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.StandardLineDto;

import java.util.List;

/**
 * 自动判分引擎契约（读 accounting-api 的科目余额表，禁直接改账）。
 * 外围域（training/teaching）只依赖本接口。
 */
public interface GradingService {

    /** 维护某任务的标准答案（按科目期末余额）。覆盖式：重设清空旧答案。 */
    void setStandard(Long tenantId, Long taskId, List<StandardLineDto> lines);

    /** 读取某任务已存的标准答案（教师维护页回显；无则返回空列表）。按科目编码升序。 */
    List<StandardLineDto> getStandard(Long tenantId, Long taskId);

    /**
     * 对一次作答判分：拉取该账套期末科目余额，与任务标准答案比对，落库判分结果并返回。
     * 幂等：同一 studentTaskId 重判覆盖旧结果。
     */
    GradingResultView grade(GradeRequest req);

    /** 查询某次作答的判分结果（学生看分/错误，教师复核）；未判分返回 null。 */
    GradingResultView getResult(Long studentTaskId);

    /**
     * 教师人工复核改分：在自动判分结果上叠加人工分（保留自动分作可追溯），返回生效结果。
     * 须已判分（否则抛 RESULT_NOT_FOUND）；幂等：可反复改分覆盖。
     */
    GradingResultView review(Long studentTaskId, int reviewedScore, Long reviewerId, String comment);
}
