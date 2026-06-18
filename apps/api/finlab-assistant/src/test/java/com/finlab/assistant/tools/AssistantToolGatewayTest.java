package com.finlab.assistant.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.dto.AccountSetView;
import com.finlab.accounting.api.dto.AccountView;
import com.finlab.assistant.domain.AssistantTool;
import com.finlab.assistant.domain.AssistantToolContext;
import com.finlab.assistant.domain.ToolExecutor;
import com.finlab.assistant.spi.LlmToolCall;
import com.finlab.common.BusinessException;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.GradeRequest;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.LineResultView;
import com.finlab.grading.dto.StandardLineDto;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** 工具网关白盒单测：账套隔离取上下文 / 入参只收 accountCode / findings 不泄标准答案 / 白名单二次防御 / 缺上下文拒。 */
class AssistantToolGatewayTest {

    private final ObjectMapper json = new ObjectMapper();
    private final AssistantToolContext ctx = new AssistantToolContext(7L, "2026-03", 99L);

    private AssistantToolGateway gateway(GradingService grading) {
        return new AssistantToolGateway(new FakeReporting(), new FakeAccountSet(), grading, json);
    }

    private static LlmToolCall call(String tool, String args) { return new LlmToolCall("id", tool, args); }

    @Test
    void 科目余额表用上下文账套并序列化() {
        ToolExecutor ex = gateway(new FakeGrading(null)).boundTo(ctx, Set.of(AssistantTool.TRIAL_BALANCE));
        String out = ex.execute(call("TRIAL_BALANCE", "{}"));
        assertTrue(out.contains("2026-03"));
        assertTrue(out.contains("1001 库存现金"));
        assertTrue(out.contains("期末400.00"));
        assertTrue(out.contains("试算平衡"));
    }

    @Test
    void 明细账从入参取科目编码() {
        ToolExecutor ex = gateway(new FakeGrading(null)).boundTo(ctx, Set.of(AssistantTool.SUBSIDIARY_LEDGER));
        String out = ex.execute(call("SUBSIDIARY_LEDGER", "{\"accountCode\":\"1001\"}"));
        assertTrue(out.contains("明细账 1001"));
    }

    @Test
    void 明细账缺科目编码报错() {
        ToolExecutor ex = gateway(new FakeGrading(null)).boundTo(ctx, Set.of(AssistantTool.SUBSIDIARY_LEDGER));
        var e = assertThrows(BusinessException.class, () -> ex.execute(call("SUBSIDIARY_LEDGER", "{}")));
        assertEquals(AssistantToolGateway.ERR_BAD_ARG, e.getCode());
    }

    @Test
    void 判分结论不泄露标准答案数字() {
        // 标准期末 500（不该出现），实际期末 400（该出现）
        var line = new LineResultView("1122", "应收账款", "DEBIT", Money.of("500"), Money.of("400"),
                "WRONG_AMOUNT", 0, 30, "金额错");
        var result = new GradingResultView(0, 0, null, null, 30, 0, List.of(line));
        ToolExecutor ex = gateway(new FakeGrading(result)).boundTo(ctx, Set.of(AssistantTool.GRADING_FINDINGS));

        String out = ex.execute(call("GRADING_FINDINGS", "{}"));

        assertTrue(out.contains("WRONG_AMOUNT"));
        assertTrue(out.contains("400.00"));      // 实际期末可见
        assertFalse(out.contains("500.00"));     // 标准答案数字不可见
    }

    @Test
    void 标准答案工具给出期末与方向() {
        var line = new LineResultView("1122", "应收账款", "DEBIT", Money.of("500"), Money.of("400"),
                "WRONG_AMOUNT", 0, 30, "金额错");
        var result = new GradingResultView(0, 0, null, null, 30, 0, List.of(line));
        ToolExecutor ex = gateway(new FakeGrading(result)).boundTo(ctx, Set.of(AssistantTool.STANDARD_ANSWER));

        String out = ex.execute(call("STANDARD_ANSWER", "{}"));

        assertTrue(out.contains("500.00"));      // 标准答案数字
        assertTrue(out.contains("DEBIT"));
    }

    @Test
    void 白名单外工具二次防御被拒() {
        // 白名单只给 TRIAL_BALANCE，却调 STANDARD_ANSWER
        ToolExecutor ex = gateway(new FakeGrading(null)).boundTo(ctx, Set.of(AssistantTool.TRIAL_BALANCE));
        var e = assertThrows(BusinessException.class, () -> ex.execute(call("STANDARD_ANSWER", "{}")));
        assertEquals(AssistantToolGateway.ERR_TOOL_FORBIDDEN, e.getCode());
    }

    @Test
    void 无账套上下文取数被拒() {
        var noAcct = new AssistantToolContext(null, "2026-03", 99L);
        ToolExecutor ex = gateway(new FakeGrading(null)).boundTo(noAcct, Set.of(AssistantTool.TRIAL_BALANCE));
        var e = assertThrows(BusinessException.class, () -> ex.execute(call("TRIAL_BALANCE", "{}")));
        assertEquals(AssistantToolGateway.ERR_NO_ACCOUNT_SET, e.getCode());
    }

    @Test
    void 未判分时结论与标准答案给友好提示() {
        ToolExecutor ex = gateway(new FakeGrading(null)).boundTo(ctx,
                Set.of(AssistantTool.GRADING_FINDINGS, AssistantTool.STANDARD_ANSWER));
        assertTrue(ex.execute(call("GRADING_FINDINGS", "{}")).contains("尚未提交判分"));
        assertTrue(ex.execute(call("STANDARD_ANSWER", "{}")).contains("尚未提交判分"));
    }

    // ---- 极简 fakes（仅实现用到的方法，其余抛 UnsupportedOperationException）----

    static final class FakeReporting implements ReportingService {
        @Override public TrialBalanceView trialBalance(Long accountSetId, String period) {
            var row = new TrialBalanceRow("1001", "库存现金", "DEBIT",
                    Money.ZERO, Money.of("400"), Money.ZERO, Money.of("400"));
            return new TrialBalanceView(List.of(row), Money.of("400"), Money.of("400"), true);
        }
        @Override public SubsidiaryLedgerView subsidiaryLedger(Long accountSetId, String period, String accountCode) {
            return new SubsidiaryLedgerView(accountCode, "库存现金", Money.ZERO, List.of());
        }
        @Override public BalanceSheetView balanceSheet(Long a, String p) { throw new UnsupportedOperationException(); }
        @Override public IncomeStatementView incomeStatement(Long a, String p) { throw new UnsupportedOperationException(); }
        @Override public AuxiliaryBalanceView auxiliaryBalances(Long a, String p, String c) { throw new UnsupportedOperationException(); }
        @Override public CashFlowStatementView cashFlowStatement(Long a, String p) { throw new UnsupportedOperationException(); }
    }

    static final class FakeAccountSet implements AccountSetService {
        @Override public List<AccountView> listAccounts(Long accountSetId) {
            return List.of(new AccountView("1001", "库存现金", "ASSET", "DEBIT", null));
        }
        @Override public Long createAccountSet(Long s, Long c, String i, String p) { throw new UnsupportedOperationException(); }
        @Override public List<AccountSetView> listAccountSets() { throw new UnsupportedOperationException(); }
        @Override public void setOpeningBalance(Long a, String c, DebitCredit d, Money m) { throw new UnsupportedOperationException(); }
        @Override public boolean isOpeningBalanced(Long a) { throw new UnsupportedOperationException(); }
        @Override public void activate(Long a) { throw new UnsupportedOperationException(); }
        @Override public void lock(Long a) { throw new UnsupportedOperationException(); }
    }

    static final class FakeGrading implements GradingService {
        private final GradingResultView result;
        FakeGrading(GradingResultView result) { this.result = result; }
        @Override public GradingResultView getResult(Long studentTaskId) { return result; }
        @Override public void setStandard(Long t, Long taskId, List<StandardLineDto> lines) { throw new UnsupportedOperationException(); }
        @Override public List<StandardLineDto> getStandard(Long t, Long taskId) { throw new UnsupportedOperationException(); }
        @Override public GradingResultView grade(GradeRequest req) { throw new UnsupportedOperationException(); }
        @Override public GradingResultView review(Long s, int r, Long rid, String c) { throw new UnsupportedOperationException(); }
    }
}
