package com.finlab.accounting.core;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.core.domain.*;
import com.finlab.accounting.core.infra.*;
import com.finlab.accounting.core.support.AccountBalanceQuery;
import com.finlab.common.BusinessException;
import com.finlab.common.Money;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 账簿与报表查询实现：读 account_balance / voucher(_entry)，复用领域类汇总。 */
@Service
public class ReportingServiceImpl implements ReportingService {

    private static final BigDecimal Z = BigDecimal.ZERO.setScale(2);

    private final AccountBalanceQuery balanceQuery;
    private final AccountBalanceMapper balanceMapper;
    private final AccountMapper accountMapper;
    private final VoucherMapper voucherMapper;
    private final VoucherEntryMapper entryMapper;
    private final AuxiliaryBalanceMapper auxBalanceMapper;
    private final AuxiliaryItemMapper auxItemMapper;
    private final CashFlowItemMapper cashFlowItemMapper;

    public ReportingServiceImpl(AccountBalanceQuery balanceQuery, AccountBalanceMapper balanceMapper,
                                AccountMapper accountMapper, VoucherMapper voucherMapper,
                                VoucherEntryMapper entryMapper, AuxiliaryBalanceMapper auxBalanceMapper,
                                AuxiliaryItemMapper auxItemMapper, CashFlowItemMapper cashFlowItemMapper) {
        this.balanceQuery = balanceQuery;
        this.balanceMapper = balanceMapper;
        this.accountMapper = accountMapper;
        this.voucherMapper = voucherMapper;
        this.entryMapper = entryMapper;
        this.auxBalanceMapper = auxBalanceMapper;
        this.auxItemMapper = auxItemMapper;
        this.cashFlowItemMapper = cashFlowItemMapper;
    }

    @Override
    public TrialBalanceView trialBalance(Long accountSetId, String period) {
        List<AccountBalance> doms = balanceQuery.load(accountSetId, period);
        List<TrialBalanceRow> rows = new ArrayList<>();
        Money debitTotal = Money.ZERO, creditTotal = Money.ZERO;
        for (AccountBalance b : doms) {
            Account a = b.account();
            rows.add(new TrialBalanceRow(a.code(), a.name(), a.element().normalSide().name(),
                    b.opening(), b.debitIncurred(), b.creditIncurred(), b.closing()));
            if (a.element().isDebitNormal()) debitTotal = debitTotal.add(b.closing());
            else creditTotal = creditTotal.add(b.closing());
        }
        return new TrialBalanceView(rows, debitTotal, creditTotal, debitTotal.equalsAmount(creditTotal));
    }

    @Override
    public BalanceSheetView balanceSheet(Long accountSetId, String period) {
        BalanceSheet bs = new BalanceSheet(balanceQuery.load(accountSetId, period));
        return new BalanceSheetView(bs.totalAssets(), bs.totalLiabilities(), bs.totalEquity(), bs.equationHolds());
    }

    @Override
    public IncomeStatementView incomeStatement(Long accountSetId, String period) {
        IncomeStatement is = new IncomeStatement(balanceQuery.load(accountSetId, period));
        return new IncomeStatementView(is.revenue(), is.expense(), is.netProfit());
    }

    @Override
    public SubsidiaryLedgerView subsidiaryLedger(Long accountSetId, String period, String accountCode) {
        AccountPO acc = accountMapper.selectOne(Wrappers.<AccountPO>lambdaQuery()
                .eq(AccountPO::getAccountSetId, accountSetId).eq(AccountPO::getCode, accountCode));
        if (acc == null) throw new BusinessException("ACCOUNT_NOT_FOUND", "科目不存在：" + accountCode);

        AccountBalancePO bal = balanceMapper.selectOne(Wrappers.<AccountBalancePO>lambdaQuery()
                .eq(AccountBalancePO::getAccountSetId, accountSetId)
                .eq(AccountBalancePO::getPeriod, period)
                .eq(AccountBalancePO::getAccountId, acc.getId()));
        BigDecimal opening = bal != null ? bal.getOpening() : Z;

        List<VoucherPO> vouchers = voucherMapper.selectList(Wrappers.<VoucherPO>lambdaQuery()
                .eq(VoucherPO::getAccountSetId, accountSetId)
                .eq(VoucherPO::getPeriod, period)
                .eq(VoucherPO::getStatus, "POSTED"));

        List<LedgerRow> rows = new ArrayList<>();
        BigDecimal running = opening;
        boolean debitNormal = "DEBIT".equals(acc.getDirection());
        if (!vouchers.isEmpty()) {
            Map<Long, VoucherPO> vmap = vouchers.stream().collect(Collectors.toMap(VoucherPO::getId, v -> v));
            List<VoucherEntryPO> entries = entryMapper.selectList(Wrappers.<VoucherEntryPO>lambdaQuery()
                    .eq(VoucherEntryPO::getAccountSetId, accountSetId)
                    .eq(VoucherEntryPO::getAccountId, acc.getId())
                    .in(VoucherEntryPO::getVoucherId, vmap.keySet()));
            entries.sort(Comparator
                    .comparing((VoucherEntryPO e) -> vmap.get(e.getVoucherId()).getVoucherDate())
                    .thenComparing(e -> vmap.get(e.getVoucherId()).getVoucherNo())
                    .thenComparing(VoucherEntryPO::getLineNo));
            for (VoucherEntryPO e : entries) {
                BigDecimal d = e.getDebitAmount() == null ? Z : e.getDebitAmount();
                BigDecimal c = e.getCreditAmount() == null ? Z : e.getCreditAmount();
                running = debitNormal ? running.add(d).subtract(c) : running.add(c).subtract(d);
                VoucherPO v = vmap.get(e.getVoucherId());
                rows.add(new LedgerRow(v.getVoucherDate(), v.getVoucherNo(), e.getSummary(),
                        new Money(d), new Money(c), new Money(running)));
            }
        }
        return new SubsidiaryLedgerView(acc.getCode(), acc.getName(), new Money(opening), rows);
    }

    @Override
    public AuxiliaryBalanceView auxiliaryBalances(Long accountSetId, String period, String accountCode) {
        AccountPO acc = accountMapper.selectOne(Wrappers.<AccountPO>lambdaQuery()
                .eq(AccountPO::getAccountSetId, accountSetId).eq(AccountPO::getCode, accountCode));
        if (acc == null) throw new BusinessException("ACCOUNT_NOT_FOUND", "科目不存在：" + accountCode);

        List<AuxiliaryBalancePO> bals = auxBalanceMapper.selectList(Wrappers.<AuxiliaryBalancePO>lambdaQuery()
                .eq(AuxiliaryBalancePO::getAccountSetId, accountSetId)
                .eq(AuxiliaryBalancePO::getPeriod, period)
                .eq(AuxiliaryBalancePO::getAccountId, acc.getId()));
        List<AuxiliaryBalanceRow> rows = new ArrayList<>();
        if (!bals.isEmpty()) {
            List<Long> itemIds = bals.stream().map(AuxiliaryBalancePO::getAuxItemId).distinct().toList();
            Map<Long, AuxiliaryItemPO> itemMap = auxItemMapper.selectBatchIds(itemIds).stream()
                    .collect(Collectors.toMap(AuxiliaryItemPO::getId, i -> i));
            for (AuxiliaryBalancePO b : bals) {
                AuxiliaryItemPO it = itemMap.get(b.getAuxItemId());
                rows.add(new AuxiliaryBalanceRow(
                        it != null ? it.getAuxType() : null,
                        it != null ? it.getCode() : null,
                        it != null ? it.getName() : null,
                        new Money(b.getOpening()), new Money(b.getDebitIncurred()),
                        new Money(b.getCreditIncurred()), new Money(b.getClosing())));
            }
        }
        return new AuxiliaryBalanceView(acc.getCode(), acc.getName(), rows);
    }

    @Override
    public CashFlowStatementView cashFlowStatement(Long accountSetId, String period) {
        // 现金类科目：1001 库存现金 / 1002 银行存款
        List<AccountPO> cashAccounts = accountMapper.selectList(Wrappers.<AccountPO>lambdaQuery()
                .eq(AccountPO::getAccountSetId, accountSetId)
                .in(AccountPO::getCode, List.of("1001", "1002")));

        List<CashFlowSection> sections = new ArrayList<>();
        Money netIncrease = Money.ZERO;

        if (!cashAccounts.isEmpty()) {
            List<Long> cashIds = cashAccounts.stream().map(AccountPO::getId).toList();
            List<VoucherPO> vouchers = voucherMapper.selectList(Wrappers.<VoucherPO>lambdaQuery()
                    .eq(VoucherPO::getAccountSetId, accountSetId)
                    .eq(VoucherPO::getPeriod, period)
                    .eq(VoucherPO::getStatus, "POSTED"));
            if (!vouchers.isEmpty()) {
                List<Long> vids = vouchers.stream().map(VoucherPO::getId).toList();
                List<VoucherEntryPO> entries = entryMapper.selectList(Wrappers.<VoucherEntryPO>lambdaQuery()
                        .eq(VoucherEntryPO::getAccountSetId, accountSetId)
                        .in(VoucherEntryPO::getAccountId, cashIds)
                        .isNotNull(VoucherEntryPO::getCashFlowItemId)
                        .in(VoucherEntryPO::getVoucherId, vids));
                if (!entries.isEmpty()) {
                    List<Long> itemIds = entries.stream().map(VoucherEntryPO::getCashFlowItemId).distinct().toList();
                    Map<Long, CashFlowItemPO> itemMap = cashFlowItemMapper.selectBatchIds(itemIds).stream()
                            .collect(Collectors.toMap(CashFlowItemPO::getId, i -> i));

                    // 按现金流量项目聚合：借=现金流入，贷=现金流出
                    Map<Long, Money[]> agg = new LinkedHashMap<>();
                    for (VoucherEntryPO e : entries) {
                        Money[] io = agg.computeIfAbsent(e.getCashFlowItemId(), k -> new Money[]{Money.ZERO, Money.ZERO});
                        if (e.getDebitAmount() != null) io[0] = io[0].add(new Money(e.getDebitAmount()));
                        if (e.getCreditAmount() != null) io[1] = io[1].add(new Money(e.getCreditAmount()));
                    }
                    // 按活动分组
                    Map<String, List<CashFlowLine>> byActivity = new LinkedHashMap<>();
                    for (Map.Entry<Long, Money[]> en : agg.entrySet()) {
                        CashFlowItemPO item = itemMap.get(en.getKey());
                        if (item == null) continue;
                        byActivity.computeIfAbsent(item.getActivity(), k -> new ArrayList<>())
                                .add(new CashFlowLine(item.getCode(), item.getName(), en.getValue()[0], en.getValue()[1]));
                    }
                    for (String activity : List.of("OPERATING", "INVESTING", "FINANCING")) {
                        List<CashFlowLine> lines = byActivity.get(activity);
                        if (lines == null || lines.isEmpty()) continue;
                        Money net = Money.ZERO;
                        for (CashFlowLine l : lines) net = net.add(l.inflow()).subtract(l.outflow());
                        sections.add(new CashFlowSection(activity, lines, net));
                        netIncrease = netIncrease.add(net);
                    }
                }
            }
        }

        // 货币资金变动（期末-期初）用于勾稽
        Money cashChange = Money.ZERO;
        for (AccountPO ca : cashAccounts) {
            AccountBalancePO b = balanceMapper.selectOne(Wrappers.<AccountBalancePO>lambdaQuery()
                    .eq(AccountBalancePO::getAccountSetId, accountSetId)
                    .eq(AccountBalancePO::getPeriod, period)
                    .eq(AccountBalancePO::getAccountId, ca.getId()));
            if (b != null) {
                cashChange = cashChange.add(new Money(b.getClosing()).subtract(new Money(b.getOpening())));
            }
        }

        return new CashFlowStatementView(sections, netIncrease, cashChange, netIncrease.equalsAmount(cashChange));
    }
}
