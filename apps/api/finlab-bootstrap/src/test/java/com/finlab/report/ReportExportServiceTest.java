package com.finlab.report;

import com.finlab.accounting.api.ReportingService;
import com.finlab.common.Money;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 报表导出灰盒测试（§6 报表展示=灰盒）：stub {@link ReportingService} 返回 fixture，
 * 导出 → POI 回读 → 断言 sheet 名 + 关键单元格。无需 DB（数据正确性已由 ReportingServiceIT 覆盖）。
 */
class ReportExportServiceTest {

    private final ReportExportService service = new ReportExportService(new StubReporting());
    private static final String PERIOD = "2026-03";
    private static final Long SET = 1L;

    @Test
    void trialBalance_hasSheetAndCells() throws IOException {
        Workbook wb = read(service.trialBalance(SET, PERIOD));
        Sheet sheet = wb.getSheet("科目余额表");
        assertNotNull(sheet, "应有科目余额表 sheet");
        assertTrue(containsText(sheet, "库存现金"), "应含科目名称");
        assertTrue(containsText(sheet, "试算平衡"), "应含试算平衡行");
        assertEquals(1000.00, findNumeric(sheet, 1000.00), 0.001, "期末余额数值应原样导出");
        wb.close();
    }

    @Test
    void balanceSheet_keyValues() throws IOException {
        Workbook wb = read(service.balanceSheet(SET, PERIOD));
        Sheet sheet = wb.getSheet("资产负债表");
        assertNotNull(sheet);
        assertTrue(containsText(sheet, "资产总计"));
        assertEquals(5000.00, findNumeric(sheet, 5000.00), 0.001);
        wb.close();
    }

    @Test
    void cashFlow_sectionsAndReconcile() throws IOException {
        Workbook wb = read(service.cashFlow(SET, PERIOD));
        Sheet sheet = wb.getSheet("现金流量表");
        assertNotNull(sheet);
        assertTrue(containsText(sheet, "经营活动"));
        assertTrue(containsText(sheet, "销售商品收到的现金"));
        wb.close();
    }

    @Test
    void singleLedger_hasLedgerSheet() throws IOException {
        Workbook wb = read(service.subsidiaryLedger(SET, PERIOD, "1001"));
        Sheet sheet = wb.getSheet("明细账");
        assertNotNull(sheet);
        assertTrue(containsText(sheet, "1001"));
        assertTrue(containsText(sheet, "收款"));
        wb.close();
    }

    @Test
    void workbook_hasAllSheets() throws IOException {
        Workbook wb = read(service.workbook(SET, PERIOD));
        for (String name : List.of("科目余额表", "资产负债表", "利润表", "现金流量表", "明细账", "辅助账")) {
            assertNotNull(wb.getSheet(name), "全套工作簿应含 sheet：" + name);
        }
        // 明细账遍历科目余额表科目堆叠：1001 与 1122 两块都应出现
        Sheet ledger = wb.getSheet("明细账");
        assertTrue(containsText(ledger, "1001"));
        assertTrue(containsText(ledger, "1122"));
        // 辅助账仅收录有辅助行的科目（fixture 仅 1122 有）
        Sheet aux = wb.getSheet("辅助账");
        assertTrue(containsText(aux, "甲公司"), "应含辅助项名称");
        assertFalse(containsText(aux, "本期无辅助核算数据"), "有辅助数据时不应出现空占位");
        wb.close();
    }

    // ---- 工具 ----

    private Workbook read(byte[] bytes) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(bytes));
    }

    private boolean containsText(Sheet sheet, String needle) {
        for (Row row : sheet) {
            for (Cell cell : row) {
                if (cell.getCellType() == CellType.STRING && cell.getStringCellValue().contains(needle)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 返回首个等于 target 的数值单元格值（找不到返回 NaN，断言会失败）。 */
    private double findNumeric(Sheet sheet, double target) {
        for (Row row : sheet) {
            for (Cell cell : row) {
                if (cell.getCellType() == CellType.NUMERIC && Math.abs(cell.getNumericCellValue() - target) < 0.001) {
                    return cell.getNumericCellValue();
                }
            }
        }
        return Double.NaN;
    }

    /** 内联 stub：返回固定 fixture，覆盖导出所需全部读侧方法。 */
    private static final class StubReporting implements ReportingService {
        @Override public TrialBalanceView trialBalance(Long setId, String period) {
            return new TrialBalanceView(List.of(
                    new TrialBalanceRow("1001", "库存现金", "DEBIT",
                            Money.of("500"), Money.of("800"), Money.of("300"), Money.of("1000")),
                    new TrialBalanceRow("1122", "应收账款", "DEBIT",
                            Money.of("2000"), Money.of("0"), Money.of("0"), Money.of("2000"))),
                    Money.of("3000"), Money.of("3000"), true);
        }
        @Override public BalanceSheetView balanceSheet(Long setId, String period) {
            return new BalanceSheetView(Money.of("5000"), Money.of("2000"), Money.of("3000"), true);
        }
        @Override public IncomeStatementView incomeStatement(Long setId, String period) {
            return new IncomeStatementView(Money.of("8000"), Money.of("6000"), Money.of("2000"));
        }
        @Override public SubsidiaryLedgerView subsidiaryLedger(Long setId, String period, String accountCode) {
            return new SubsidiaryLedgerView(accountCode, accountCode.equals("1001") ? "库存现金" : "应收账款",
                    Money.of("500"),
                    List.of(new LedgerRow(LocalDate.of(2026, 3, 5), 1, "收款", Money.of("800"), Money.ZERO, Money.of("1300"))));
        }
        @Override public AuxiliaryBalanceView auxiliaryBalances(Long setId, String period, String accountCode) {
            if ("1122".equals(accountCode)) {
                return new AuxiliaryBalanceView(accountCode, "应收账款", List.of(
                        new AuxiliaryBalanceRow("CUSTOMER", "C001", "甲公司",
                                Money.of("2000"), Money.ZERO, Money.ZERO, Money.of("2000"))));
            }
            return new AuxiliaryBalanceView(accountCode, accountCode, List.of());
        }
        @Override public CashFlowStatementView cashFlowStatement(Long setId, String period) {
            return new CashFlowStatementView(List.of(
                    new CashFlowSection("经营活动", List.of(
                            new CashFlowLine("C01", "销售商品收到的现金", Money.of("800"), Money.ZERO)),
                            Money.of("800"))),
                    Money.of("800"), Money.of("800"), true);
        }
    }
}
