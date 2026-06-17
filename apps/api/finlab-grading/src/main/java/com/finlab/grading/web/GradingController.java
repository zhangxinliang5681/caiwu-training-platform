package com.finlab.grading.web;

import com.finlab.common.CurrentContext;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.StandardLineDto;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 判分 REST：教师维护标准答案 + 学生/教师查看判分结果。判分触发走实训提交闭环（TrainingController）。 */
@RestController
@RequestMapping("/api/grading")
public class GradingController {

    private final GradingService gradingService;

    public GradingController(GradingService gradingService) {
        this.gradingService = gradingService;
    }

    /** 教师维护某任务标准答案（覆盖式）。租户取自当前登录用户。 */
    @PutMapping("/tasks/{taskId}/standard")
    public void setStandard(@PathVariable Long taskId, @RequestBody List<StandardLineDto> lines) {
        gradingService.setStandard(CurrentContext.tenantId(), taskId, lines);
    }

    /** 读取某任务已存的标准答案（教师维护页回显）。仅教师可读（含标准答案，见 SecurityConfig）。 */
    @GetMapping("/tasks/{taskId}/standard")
    public List<StandardLineDto> getStandard(@PathVariable Long taskId) {
        return gradingService.getStandard(CurrentContext.tenantId(), taskId);
    }

    /** 查看某次作答判分结果（学生看分/错误，教师复核）；未判分返回 204 空。 */
    @GetMapping("/student-tasks/{studentTaskId}/result")
    public GradingResultView result(@PathVariable Long studentTaskId) {
        return gradingService.getResult(studentTaskId);
    }
}
