package com.finlab.assistant;

import com.finlab.assistant.dto.StandardAnswerDraft;

/**
 * 教师助手（S10b）：标准答案草稿 / 学情分析 / 评语建议。仅教师可用。
 * 红线：全部"只读不写"——草稿不直接生效（教师校对后另走 setStandard），学情/评语不写回 score/grading_result。
 */
public interface TeacherAssistantService {

    /** 基于业务描述 + 行业，AI 推断各科目期末余额作为标准答案草稿（建议值 + 理由）。 */
    StandardAnswerDraft draftStandardAnswer(String businessDescription, String industry);

    /** 基于某任务的成绩统计做学情分析（教学建议），返回文本。 */
    String analyzeClass(Long taskId);

    /** 基于某学生作答的判分结果，给一段评语建议，返回文本。 */
    String suggestComment(Long studentTaskId);
}
