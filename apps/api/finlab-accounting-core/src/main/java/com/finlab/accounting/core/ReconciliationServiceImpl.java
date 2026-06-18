package com.finlab.accounting.core;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.ReconciliationService;
import com.finlab.accounting.api.dto.BankStatementDto;
import com.finlab.accounting.core.domain.AccountBalance;
import com.finlab.accounting.core.domain.BankReconciliation;
import com.finlab.accounting.core.domain.BankReconciliationStatement;
import com.finlab.accounting.core.domain.OutstandingItem;
import com.finlab.accounting.core.domain.ReceiptPayment;
import com.finlab.accounting.core.domain.ReconciliationEntry;
import com.finlab.accounting.core.domain.ReconciliationGrading;
import com.finlab.accounting.core.domain.ReconciliationResult;
import com.finlab.accounting.core.infra.*;
import com.finlab.accounting.core.support.AccountBalanceQuery;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 银行对账实现：录对账单 + 勾对(复用 {@link BankReconciliation}) + 编余额调节表(复用 {@link BankReconciliationStatement})。
 * 企业方 = 出纳银行日记账(收付单 BANK)：期末 = 1002 总账期初 + Σ收 − Σ付；银行方 = 对账单期末余额。
 * 录对账单与对账均按账套×期间幂等覆盖（删旧重建）。
 */
@Service
public class ReconciliationServiceImpl implements ReconciliationService {

    private final CashierReceiptPaymentMapper rpMapper;
    private final BankStatementMapper stmtMapper;
    private final BankStatementLineMapper lineMapper;
    private final BankReconciliationMapper reconMapper;
    private final BankReconciliationOutstandingMapper outMapper;
    private final AccountBalanceQuery balanceQuery;
    private final ReconStandardMapper reconStandardMapper;
    private final ReconStandardOutstandingMapper reconStdOutMapper;
    private final ReconSubmissionMapper reconSubmissionMapper;

    public ReconciliationServiceImpl(CashierReceiptPaymentMapper rpMapper, BankStatementMapper stmtMapper,
                                     BankStatementLineMapper lineMapper, BankReconciliationMapper reconMapper,
                                     BankReconciliationOutstandingMapper outMapper, AccountBalanceQuery balanceQuery,
                                     ReconStandardMapper reconStandardMapper, ReconStandardOutstandingMapper reconStdOutMapper,
                                     ReconSubmissionMapper reconSubmissionMapper) {
        this.rpMapper = rpMapper;
        this.stmtMapper = stmtMapper;
        this.lineMapper = lineMapper;
        this.reconMapper = reconMapper;
        this.outMapper = outMapper;
        this.balanceQuery = balanceQuery;
        this.reconStandardMapper = reconStandardMapper;
        this.reconStdOutMapper = reconStdOutMapper;
        this.reconSubmissionMapper = reconSubmissionMapper;
    }

    @Override
    @Transactional
    public Long recordBankStatement(Long accountSetId, BankStatementDto dto) {
        Long tenant = CurrentContext.tenantId();
        BankStatementPO existing = findStatement(accountSetId, dto.period());
        if (existing != null) {           // 幂等覆盖
            lineMapper.delete(Wrappers.<BankStatementLinePO>lambdaQuery()
                    .eq(BankStatementLinePO::getStatementId, existing.getId()));
            stmtMapper.deleteById(existing.getId());
        }
        BankStatementPO po = new BankStatementPO();
        po.setTenantId(tenant);
        po.setAccountSetId(accountSetId);
        po.setPeriod(dto.period());
        po.setEndingBalance(dto.endingBalance().value());
        po.setSource(dto.source() == null ? "MANUAL" : dto.source());
        po.setCreatedAt(LocalDateTime.now());
        stmtMapper.insert(po);
        if (dto.lines() != null) {
            for (BankStatementDto.Line l : dto.lines()) {
                ReceiptPayment.valueOf(l.direction());     // 校验方向取值
                BankStatementLinePO lp = new BankStatementLinePO();
                lp.setTenantId(tenant);
                lp.setStatementId(po.getId());
                lp.setBizDate(l.date());
                lp.setSummary(l.summary());
                lp.setDirection(l.direction());
                lp.setAmount(l.amount().value());
                lp.setCounterparty(l.counterparty());
                lineMapper.insert(lp);
            }
        }
        return po.getId();
    }

    @Override
    @Transactional
    public BankReconciliationView reconcile(Long accountSetId, String period) {
        Long tenant = CurrentContext.tenantId();
        Computed c = compute(accountSetId, period);
        BankStatementPO stmt = c.stmt();
        Money companyBalance = c.companyBalance();
        Money bankBalance = c.bankBalance();
        ReconciliationResult rr = c.result();
        BankReconciliationStatement bs = c.statement();

        // 幂等覆盖：删旧对账结果(+未达)
        BankReconciliationPO old = findRecon(accountSetId, period);
        if (old != null) {
            outMapper.delete(Wrappers.<BankReconciliationOutstandingPO>lambdaQuery()
                    .eq(BankReconciliationOutstandingPO::getReconciliationId, old.getId()));
            reconMapper.deleteById(old.getId());
        }
        BankReconciliationPO recon = new BankReconciliationPO();
        recon.setTenantId(tenant);
        recon.setAccountSetId(accountSetId);
        recon.setPeriod(period);
        recon.setStatementId(stmt.getId());
        recon.setCompanyBalance(companyBalance.value());
        recon.setBankBalance(bankBalance.value());
        recon.setCompanyAdjusted(bs.companyAdjusted().value());
        recon.setBankAdjusted(bs.bankAdjusted().value());
        recon.setBalanced(bs.balanced());
        recon.setCreatedAt(LocalDateTime.now());
        reconMapper.insert(recon);

        List<OutstandingRow> outRows = new ArrayList<>();
        for (OutstandingItem it : rr.outstanding()) {
            String adjustSide = it.type().side().name();
            BankReconciliationOutstandingPO op = new BankReconciliationOutstandingPO();
            op.setReconciliationId(recon.getId());
            op.setType(it.type().name());
            op.setSourceSide(adjustSide);
            op.setSourceRef(it.source().ref());
            op.setDirection(it.source().direction().name());
            op.setAmount(it.amount().value());
            outMapper.insert(op);
            outRows.add(new OutstandingRow(it.type().name(), adjustSide,
                    it.source().ref(), it.source().direction().name(), it.amount()));
        }

        return new BankReconciliationView(companyBalance, bankBalance,
                bs.companyAdjusted(), bs.bankAdjusted(), bs.balanced(), bs.difference(), outRows);
    }

    @Override
    @Transactional
    public void setReconStandard(Long accountSetId, String period, ReconStandardDto standard) {
        Long tenant = CurrentContext.tenantId();
        ReconStandardPO existing = reconStandardMapper.selectOne(Wrappers.<ReconStandardPO>lambdaQuery()
                .eq(ReconStandardPO::getAccountSetId, accountSetId).eq(ReconStandardPO::getPeriod, period));
        if (existing != null) {           // 幂等覆盖（删旧标准+未达）
            reconStdOutMapper.delete(Wrappers.<ReconStandardOutstandingPO>lambdaQuery()
                    .eq(ReconStandardOutstandingPO::getStandardId, existing.getId()));
            reconStandardMapper.deleteById(existing.getId());
        }
        ReconStandardPO po = new ReconStandardPO();
        po.setTenantId(tenant);
        po.setAccountSetId(accountSetId);
        po.setPeriod(period);
        po.setExpectBalanced(standard.expectBalanced());
        po.setExpectedAdjusted(standard.expectedAdjusted() == null ? null : standard.expectedAdjusted().value());
        po.setBalanceWeight(standard.balanceWeight());
        po.setCreatedAt(LocalDateTime.now());
        reconStandardMapper.insert(po);
        if (standard.outstanding() != null) for (StandardOutstandingDto o : standard.outstanding()) {
            ReconStandardOutstandingPO op = new ReconStandardOutstandingPO();
            op.setStandardId(po.getId());
            op.setType(o.type());
            op.setAmount(o.amount() == null ? BigDecimal.ZERO : o.amount().value());
            op.setWeight(o.weight());
            reconStdOutMapper.insert(op);
        }
    }

    @Override
    @Transactional
    public ReconSubmitView gradeReconciliation(Long accountSetId, String period, String idempotencyKey) {
        ReconStandardPO stdPo = reconStandardMapper.selectOne(Wrappers.<ReconStandardPO>lambdaQuery()
                .eq(ReconStandardPO::getAccountSetId, accountSetId).eq(ReconStandardPO::getPeriod, period));
        if (stdPo == null) throw new BusinessException("RECON_STANDARD_NOT_SET", "未设银行对账标准答案：" + period);
        List<ReconciliationGrading.StandardOutstanding> stdOut = new ArrayList<>();
        for (ReconStandardOutstandingPO o : reconStdOutMapper.selectList(Wrappers.<ReconStandardOutstandingPO>lambdaQuery()
                .eq(ReconStandardOutstandingPO::getStandardId, stdPo.getId())))
            stdOut.add(new ReconciliationGrading.StandardOutstanding(o.getType(), new Money(o.getAmount()), o.getWeight()));
        ReconciliationGrading.Standard std = new ReconciliationGrading.Standard(
                Boolean.TRUE.equals(stdPo.getExpectBalanced()),
                new Money(stdPo.getExpectedAdjusted() == null ? BigDecimal.ZERO : stdPo.getExpectedAdjusted()),
                stdPo.getBalanceWeight() == null ? 0 : stdPo.getBalanceWeight(), stdOut);

        // 学生录入的收付单/对账单确定性导出实际对账结果，与标准逐项比对（白盒判分）
        Computed c = compute(accountSetId, period);
        ReconciliationGrading.GradeResult g = ReconciliationGrading.grade(std, c.statement(), c.result());

        ReconSubmissionPO sub = new ReconSubmissionPO();
        sub.setTenantId(CurrentContext.tenantId());
        sub.setAccountSetId(accountSetId);
        sub.setPeriod(period);
        sub.setScore(g.score());
        sub.setEarnedWeight(g.earnedWeight());
        sub.setTotalWeight(g.totalWeight());
        sub.setStatus("GRADED");
        sub.setIdempotencyKey(idempotencyKey);
        sub.setCreatedAt(LocalDateTime.now());
        reconSubmissionMapper.insert(sub);

        List<ReconLineView> lines = new ArrayList<>();
        for (ReconciliationGrading.LineResult lr : g.lines())
            lines.add(new ReconLineView(lr.key(), lr.weight(), lr.earned(), lr.status(), lr.message()));
        return new ReconSubmitView(g.score(), g.earnedWeight(), g.totalWeight(), lines);
    }

    @Override
    public BigDecimal latestReconScore(Long accountSetId, String period) {
        ReconSubmissionPO sub = reconSubmissionMapper.selectOne(Wrappers.<ReconSubmissionPO>lambdaQuery()
                .eq(ReconSubmissionPO::getAccountSetId, accountSetId).eq(ReconSubmissionPO::getPeriod, period)
                .orderByDesc(ReconSubmissionPO::getId).last("limit 1"));
        return sub == null ? null : sub.getScore();
    }

    /** 计算实际对账结果（不落库）：复用 reconcile 的取数+勾对逻辑，供 reconcile() 持久化与 gradeReconciliation() 判分共用。 */
    private Computed compute(Long accountSetId, String period) {
        BankStatementPO stmt = findStatement(accountSetId, period);
        if (stmt == null) throw new BusinessException("BANK_STATEMENT_NOT_FOUND", "银行对账单未录入：" + period);
        List<CashierReceiptPaymentPO> rps = rpMapper.selectList(Wrappers.<CashierReceiptPaymentPO>lambdaQuery()
                .eq(CashierReceiptPaymentPO::getAccountSetId, accountSetId)
                .eq(CashierReceiptPaymentPO::getPeriod, period)
                .eq(CashierReceiptPaymentPO::getKind, "BANK")
                .orderByAsc(CashierReceiptPaymentPO::getId));
        List<ReconciliationEntry> company = new ArrayList<>();
        Money companyBalance = bankOpening(accountSetId, period);
        for (CashierReceiptPaymentPO p : rps) {
            ReceiptPayment d = ReceiptPayment.valueOf(p.getDirection());
            Money amt = new Money(p.getAmount());
            company.add(new ReconciliationEntry("RP" + p.getId(), d, amt));
            companyBalance = d == ReceiptPayment.RECEIPT ? companyBalance.add(amt) : companyBalance.subtract(amt);
        }
        List<BankStatementLinePO> lines = lineMapper.selectList(Wrappers.<BankStatementLinePO>lambdaQuery()
                .eq(BankStatementLinePO::getStatementId, stmt.getId())
                .orderByAsc(BankStatementLinePO::getId));
        List<ReconciliationEntry> bank = new ArrayList<>();
        for (BankStatementLinePO l : lines)
            bank.add(new ReconciliationEntry("BL" + l.getId(), ReceiptPayment.valueOf(l.getDirection()), new Money(l.getAmount())));
        Money bankBalance = new Money(stmt.getEndingBalance());
        ReconciliationResult rr = BankReconciliation.reconcile(company, bank);
        BankReconciliationStatement bs = new BankReconciliationStatement(companyBalance, bankBalance, rr.outstanding());
        return new Computed(stmt, companyBalance, bankBalance, bs, rr);
    }

    private record Computed(BankStatementPO stmt, Money companyBalance, Money bankBalance,
                            BankReconciliationStatement statement, ReconciliationResult result) {}

    private BankStatementPO findStatement(Long set, String period) {
        return stmtMapper.selectOne(Wrappers.<BankStatementPO>lambdaQuery()
                .eq(BankStatementPO::getAccountSetId, set)
                .eq(BankStatementPO::getPeriod, period));
    }

    private BankReconciliationPO findRecon(Long set, String period) {
        return reconMapper.selectOne(Wrappers.<BankReconciliationPO>lambdaQuery()
                .eq(BankReconciliationPO::getAccountSetId, set)
                .eq(BankReconciliationPO::getPeriod, period));
    }

    /** 出纳银行日记账期初 = 总账银行存款(1002)期初。 */
    private Money bankOpening(Long set, String period) {
        return balanceQuery.load(set, period).stream()
                .filter(b -> "1002".equals(b.account().code()))
                .map(AccountBalance::opening).findFirst().orElse(Money.ZERO);
    }
}
