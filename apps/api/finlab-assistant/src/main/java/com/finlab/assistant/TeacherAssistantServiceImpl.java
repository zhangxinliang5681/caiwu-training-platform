package com.finlab.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlab.assistant.domain.AskerRole;
import com.finlab.assistant.domain.HintLevel;
import com.finlab.assistant.domain.PromptAssembler;
import com.finlab.assistant.dto.StandardAnswerDraft;
import com.finlab.assistant.dto.StandardLineDraft;
import com.finlab.assistant.infra.LlmClientFactory;
import com.finlab.assistant.spi.LlmMessage;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmTurn;
import com.finlab.assistant.spi.ResolvedModel;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.LineResultView;
import com.finlab.teaching.TeachingService;
import com.finlab.teaching.dto.TaskStatsView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 教师助手实现（上下文注入 + 直调 LlmClient，无 tool-calling——教师可见全部数据，无作弊约束）。
 * 仅教师可用（{@link #requireTeacher}）；全部只读，绝不写判分库（草稿走前端校对后另调 setStandard）。
 */
@Service
public class TeacherAssistantServiceImpl implements TeacherAssistantService {

    public static final String ERR_TEACHER_ONLY = "ASSISTANT_TEACHER_ONLY";

    private final AssistantModelService modelService;
    private final LlmClientFactory clientFactory;
    private final TeachingService teaching;
    private final GradingService grading;
    private final ObjectMapper json;
    private final PromptAssembler prompts = new PromptAssembler();
    private final int maxTokens;

    public TeacherAssistantServiceImpl(AssistantModelService modelService, LlmClientFactory clientFactory,
                                       TeachingService teaching, GradingService grading, ObjectMapper json,
                                       @Value("${finlab.assistant.max-tokens:1024}") int maxTokens) {
        this.modelService = modelService;
        this.clientFactory = clientFactory;
        this.teaching = teaching;
        this.grading = grading;
        this.json = json;
        this.maxTokens = maxTokens;
    }

    @Override
    public StandardAnswerDraft draftStandardAnswer(String businessDescription, String industry) {
        requireTeacher();
        String prompt = """
                请基于以下业务描述与行业，推断各相关科目的期末余额，作为标准答案草稿（仅建议，教师将逐行校对后保存）。
                只输出一个 JSON 数组，每项含字段：accountCode、accountName、direction(取值 DEBIT 或 CREDIT)、expectedClosing(数字)、weight(整数考点权重)、reason(简述依据)。不要输出 JSON 以外的内容。
                行业：%s
                业务描述：%s""".formatted(nz(industry), nz(businessDescription));
        String text = chat(prompt);
        List<StandardLineDraft> lines = parseDraft(text);
        return new StandardAnswerDraft(lines, lines.isEmpty() ? text : null);
    }

    @Override
    public String analyzeClass(Long taskId) {
        requireTeacher();
        TaskStatsView s = teaching.taskStats(taskId);
        StringBuilder ctx = new StringBuilder();
        ctx.append("任务：").append(nz(s.title())).append('\n')
           .append("总人数 ").append(s.total())
           .append("（未开始 ").append(s.notStarted())
           .append("/进行中 ").append(s.inProgress())
           .append("/已提交 ").append(s.submitted())
           .append("/已评分 ").append(s.graded()).append("）\n")
           .append("平均分 ").append(s.avgScore()).append(" 最高 ").append(s.maxScore())
           .append(" 最低 ").append(s.minScore()).append('\n').append("分数段：");
        if (s.distribution() != null) {
            for (var b : s.distribution()) ctx.append(b.label()).append('=').append(b.count()).append(' ');
        }
        return chat("请基于以下班级成绩统计做学情分析，给出薄弱环节与教学改进建议（简明分点）：\n" + ctx);
    }

    @Override
    public String suggestComment(Long studentTaskId) {
        requireTeacher();
        GradingResultView r = grading.getResult(studentTaskId);
        if (r == null) throw new BusinessException("RESULT_NOT_FOUND", "该作答尚未判分，无法生成评语：" + studentTaskId);
        StringBuilder ctx = new StringBuilder("得分 ").append(r.score())
                .append("（满分100）。逐科目：\n");
        for (LineResultView l : r.lines()) {
            ctx.append(l.accountCode()).append(' ').append(l.accountName())
               .append(' ').append(l.status()).append('\n');
        }
        return chat("请基于以下某学生的判分结果，写一段简短中肯、鼓励性的评语建议（80字内，供教师参考）：\n" + ctx);
    }

    // ---- helpers ----

    private String chat(String userPrompt) {
        try {
            // S10d 运行时路由：教师侧也按当前租户 active 模型现建 client（无配置回退默认 mock）
            ResolvedModel rm = modelService.resolveActive(CurrentContext.tenantId());
            LlmRequest req = new LlmRequest(rm.modelId(), prompts.system(AskerRole.TEACHER, HintLevel.STANDARD),
                    List.of(LlmMessage.user(userPrompt)), List.of(), maxTokens);
            LlmTurn turn = clientFactory.clientFor(rm).chat(req);
            return turn.text() == null ? "" : turn.text();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("ASSISTANT_UNAVAILABLE", "助手暂时不可用，请稍后再试");
        }
    }

    /** 尽力从模型输出里解析标准答案行（取首个 JSON 数组）；解析失败返回空（保留原文给教师看）。 */
    private List<StandardLineDraft> parseDraft(String text) {
        List<StandardLineDraft> out = new ArrayList<>();
        if (text == null) return out;
        int lb = text.indexOf('['), rb = text.lastIndexOf(']');
        if (lb < 0 || rb <= lb) return out;
        try {
            JsonNode arr = json.readTree(text.substring(lb, rb + 1));
            if (!arr.isArray()) return out;
            for (JsonNode n : arr) {
                out.add(new StandardLineDraft(
                        n.path("accountCode").asText(null),
                        n.path("accountName").asText(null),
                        n.path("direction").asText(null),
                        n.has("expectedClosing") ? new BigDecimal(n.get("expectedClosing").asText("0")) : null,
                        n.path("weight").asInt(0),
                        n.path("reason").asText(null)));
            }
        } catch (Exception ignore) {
            return new ArrayList<>();
        }
        return out;
    }

    private static void requireTeacher() {
        CurrentContext.Ctx c = CurrentContext.get();
        if (c == null || !"TEACHER".equals(c.role())) {
            throw new BusinessException(ERR_TEACHER_ONLY, "仅教师可使用该功能");
        }
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
