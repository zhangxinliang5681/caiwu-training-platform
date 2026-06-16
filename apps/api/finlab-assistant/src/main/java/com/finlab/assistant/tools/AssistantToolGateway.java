package com.finlab.assistant.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.ReportingService.TrialBalanceView;
import com.finlab.accounting.api.dto.AccountView;
import com.finlab.assistant.domain.AssistantTool;
import com.finlab.assistant.domain.AssistantToolContext;
import com.finlab.assistant.domain.ToolExecutor;
import com.finlab.assistant.spi.LlmToolCall;
import com.finlab.common.BusinessException;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.LineResultView;

import java.util.Set;

/**
 * 工具网关：把模型的工具调用映射到他域只读服务（只用其公开接口，不碰 infra），并落地两道安全：
 * <ol>
 *   <li><b>账套隔离</b>：账套/期间/作答 id 一律取服务端 {@link AssistantToolContext}，绝不用模型入参；
 *       唯一允许模型给的入参是 accountCode（账套内非敏感）。</li>
 *   <li><b>白名单二次防御</b>：即便引擎已校验，网关再核对工具在白名单内（尤其 STANDARD_ANSWER）。</li>
 * </ol>
 * 本类无 Spring 注解，由上层 AssistantService 构造并 {@link #boundTo} 出按请求绑定的 {@link ToolExecutor}。
 */
public final class AssistantToolGateway {

    public static final String ERR_TOOL_FORBIDDEN = "ASSISTANT_TOOL_FORBIDDEN";
    public static final String ERR_NO_ACCOUNT_SET = "ASSISTANT_NO_ACCOUNT_SET";
    public static final String ERR_NO_TASK = "ASSISTANT_NO_TASK";
    public static final String ERR_BAD_ARG = "ASSISTANT_BAD_TOOL_ARG";

    private final ReportingService reporting;
    private final AccountSetService accountSets;
    private final GradingService grading;
    private final ObjectMapper json;

    public AssistantToolGateway(ReportingService reporting, AccountSetService accountSets,
                                GradingService grading, ObjectMapper json) {
        this.reporting = reporting;
        this.accountSets = accountSets;
        this.grading = grading;
        this.json = json;
    }

    /** 返回绑定到本次请求上下文 + 白名单的工具执行器（喂给 AssistantConversationEngine）。 */
    public ToolExecutor boundTo(AssistantToolContext ctx, Set<AssistantTool> whitelist) {
        return call -> dispatch(call, ctx, whitelist);
    }

    private String dispatch(LlmToolCall call, AssistantToolContext ctx, Set<AssistantTool> whitelist) {
        AssistantTool tool;
        try {
            tool = AssistantTool.valueOf(call.toolName());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ERR_TOOL_FORBIDDEN, "未知工具：" + call.toolName());
        }
        if (!whitelist.contains(tool)) {
            throw new BusinessException(ERR_TOOL_FORBIDDEN, "工具不在白名单：" + tool);
        }
        return switch (tool) {
            case TRIAL_BALANCE -> trialBalance(ctx);
            case SUBSIDIARY_LEDGER -> subsidiaryLedger(ctx, call);
            case CHART_OF_ACCOUNTS -> chartOfAccounts(ctx);
            case GRADING_FINDINGS -> gradingFindings(ctx);
            case STANDARD_ANSWER -> standardAnswer(ctx);
        };
    }

    // ---- 账套相关（取 ctx.accountSetId/period，绝不取模型入参）----

    private String trialBalance(AssistantToolContext ctx) {
        TrialBalanceView tb = reporting.trialBalance(requireAccountSet(ctx), ctx.period());
        StringBuilder sb = new StringBuilder("科目余额表(期间 ").append(ctx.period()).append(")：\n");
        for (var r : tb.rows()) {
            sb.append(r.accountCode()).append(' ').append(r.accountName())
              .append(' ').append(r.direction())
              .append(" 期初").append(r.opening())
              .append(" 借发生").append(r.debitIncurred())
              .append(" 贷发生").append(r.creditIncurred())
              .append(" 期末").append(r.closing()).append('\n');
        }
        sb.append("合计：借方期末").append(tb.totalDebitClosing())
          .append(" 贷方期末").append(tb.totalCreditClosing())
          .append(tb.balanced() ? " 试算平衡" : " 不平衡");
        return sb.toString();
    }

    private String subsidiaryLedger(AssistantToolContext ctx, LlmToolCall call) {
        Long accountSetId = requireAccountSet(ctx);
        String code = readStringArg(call, "accountCode");
        if (code == null || code.isBlank()) {
            throw new BusinessException(ERR_BAD_ARG, "SUBSIDIARY_LEDGER 需提供 accountCode");
        }
        var sl = reporting.subsidiaryLedger(accountSetId, ctx.period(), code);
        StringBuilder sb = new StringBuilder("明细账 ").append(sl.accountCode()).append(' ')
                .append(sl.accountName()).append("(期间 ").append(ctx.period())
                .append(")：期初").append(sl.opening()).append('\n');
        for (var row : sl.rows()) {
            sb.append(row.voucherDate()).append(" 第").append(row.voucherNo()).append("号 ")
              .append(row.summary()).append(" 借").append(row.debit())
              .append(" 贷").append(row.credit()).append(" 余").append(row.balance()).append('\n');
        }
        return sb.toString();
    }

    private String chartOfAccounts(AssistantToolContext ctx) {
        StringBuilder sb = new StringBuilder("科目表：\n");
        for (AccountView a : accountSets.listAccounts(requireAccountSet(ctx))) {
            sb.append(a.code()).append(' ').append(a.name())
              .append(" [").append(a.element()).append('/').append(a.direction()).append("]\n");
        }
        return sb.toString();
    }

    // ---- 判分相关（取 ctx.studentTaskId）----

    /** 判分结论：只给逐科目对错 + 实际期末 + 错误定位，<b>不</b>给标准答案数字（标准答案走 STANDARD_ANSWER 工具，单独受控）。 */
    private String gradingFindings(AssistantToolContext ctx) {
        GradingResultView r = grading.getResult(requireTask(ctx));
        if (r == null) return "尚未提交判分，暂无判分结论。";
        StringBuilder sb = new StringBuilder("判分结论：本次得分 ").append(r.score())
                .append("（满分100，得权重 ").append(r.earnedWeight()).append('/').append(r.totalWeight()).append("）\n");
        for (LineResultView l : r.lines()) {
            sb.append(l.accountCode()).append(' ').append(l.accountName())
              .append(' ').append(l.status())
              .append(" 实际期末").append(l.actualClosing())
              .append(" 得分").append(l.earnedPoints()).append('/').append(l.weight());
            if (l.message() != null && !l.message().isBlank()) sb.append(" (").append(l.message()).append(')');
            sb.append('\n');
        }
        return sb.toString();
    }

    /** 标准答案：各科目应在方向 + 期末余额。仅在白名单含 STANDARD_ANSWER 时可达（教师 / 学生交卷后）。 */
    private String standardAnswer(AssistantToolContext ctx) {
        GradingResultView r = grading.getResult(requireTask(ctx));
        if (r == null) return "尚未提交判分，暂无标准答案。";
        StringBuilder sb = new StringBuilder("标准答案（各科目应在方向与期末余额）：\n");
        for (LineResultView l : r.lines()) {
            sb.append(l.accountCode()).append(' ').append(l.accountName())
              .append(' ').append(l.expectedDirection())
              .append(" 期末").append(l.expectedClosing())
              .append(" 权重").append(l.weight()).append('\n');
        }
        return sb.toString();
    }

    // ---- helpers ----

    private static Long requireAccountSet(AssistantToolContext ctx) {
        if (ctx.accountSetId() == null) throw new BusinessException(ERR_NO_ACCOUNT_SET, "当前无账套上下文，无法取数。");
        return ctx.accountSetId();
    }

    private static Long requireTask(AssistantToolContext ctx) {
        if (ctx.studentTaskId() == null) throw new BusinessException(ERR_NO_TASK, "当前无作答上下文，无法取判分数据。");
        return ctx.studentTaskId();
    }

    private String readStringArg(LlmToolCall call, String name) {
        String args = call.argumentsJson();
        if (args == null || args.isBlank()) return null;
        try {
            JsonNode node = json.readTree(args).get(name);
            return node == null || node.isNull() ? null : node.asText();
        } catch (Exception e) {
            throw new BusinessException(ERR_BAD_ARG, "工具入参解析失败：" + args);
        }
    }
}
