package com.finlab.report;

import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.ReportingService.*;
import com.finlab.common.Money;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * 报表导出（S9a，承 ADR-019）。只经 {@link ReportingService} 公开接口（accounting-api）取数，
 * 用 Apache POI 序列化为 xlsx 字节。序列化基础设施隔离在 bootstrap，accounting-core 零改。
 *
 * <p>金额写数值单元格（{@code BigDecimal.doubleValue()} 仅用于展示序列化、非金额计算，不违红线）
 * + {@code #,##0.00} 格式，保持可在 Excel 求和。
 */
@Service
public class ReportExportService {

    private final ReportingService reporting;

    public ReportExportService(ReportingService reporting) {
        this.reporting = reporting;
    }

    // ---- 单报表导出 ----

    public byte[] trialBalance(Long setId, String period) {
        try (Workbook wb = new XSSFWorkbook()) {
            writeTrialBalance(wb, reporting.trialBalance(setId, period), period);
            return toBytes(wb);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public byte[] balanceSheet(Long setId, String period) {
        try (Workbook wb = new XSSFWorkbook()) {
            writeBalanceSheet(wb, reporting.balanceSheet(setId, period), period);
            return toBytes(wb);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public byte[] incomeStatement(Long setId, String period) {
        try (Workbook wb = new XSSFWorkbook()) {
            writeIncomeStatement(wb, reporting.incomeStatement(setId, period), period);
            return toBytes(wb);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public byte[] cashFlow(Long setId, String period) {
        try (Workbook wb = new XSSFWorkbook()) {
            writeCashFlow(wb, reporting.cashFlowStatement(setId, period), period);
            return toBytes(wb);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public byte[] subsidiaryLedger(Long setId, String period, String accountCode) {
        try (Workbook wb = new XSSFWorkbook()) {
            Styles s = new Styles(wb);
            writeOneLedger(wb.createSheet("明细账"), reporting.subsidiaryLedger(setId, period, accountCode), period, s);
            return toBytes(wb);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public byte[] auxiliary(Long setId, String period, String accountCode) {
        try (Workbook wb = new XSSFWorkbook()) {
            Styles s = new Styles(wb);
            Sheet sheet = wb.createSheet("辅助账");
            int[] row = {0};
            writeOneAux(sheet, reporting.auxiliaryBalances(setId, period, accountCode), period, s, row);
            return toBytes(wb);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    // ---- 全套账表打包（多 sheet）----

    public byte[] workbook(Long setId, String period) {
        try (Workbook wb = new XSSFWorkbook()) {
            Styles s = new Styles(wb);
            TrialBalanceView tb = reporting.trialBalance(setId, period);
            writeTrialBalance(wb, tb, period);
            writeBalanceSheet(wb, reporting.balanceSheet(setId, period), period);
            writeIncomeStatement(wb, reporting.incomeStatement(setId, period), period);
            writeCashFlow(wb, reporting.cashFlowStatement(setId, period), period);

            // 明细账：遍历科目余额表全部科目，逐科目堆叠到一个 sheet
            Sheet ledgerSheet = wb.createSheet("明细账");
            for (TrialBalanceRow r : tb.rows()) {
                writeOneLedger(ledgerSheet, reporting.subsidiaryLedger(setId, period, r.accountCode()), period, s);
            }

            // 辅助账：遍历科目，仅收录有辅助行的科目
            Sheet auxSheet = wb.createSheet("辅助账");
            int[] auxRow = {0};
            boolean anyAux = false;
            for (TrialBalanceRow r : tb.rows()) {
                AuxiliaryBalanceView av = reporting.auxiliaryBalances(setId, period, r.accountCode());
                if (av.rows() != null && !av.rows().isEmpty()) {
                    writeOneAux(auxSheet, av, period, s, auxRow);
                    anyAux = true;
                }
            }
            if (!anyAux) {
                Cell c = auxSheet.createRow(0).createCell(0);
                c.setCellValue("本期无辅助核算数据");
            }
            return toBytes(wb);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    // ---- 各报表 sheet 写法 ----

    private void writeTrialBalance(Workbook wb, TrialBalanceView v, String period) {
        Styles s = new Styles(wb);
        Sheet sheet = wb.createSheet("科目余额表");
        int r = 0;
        title(sheet, r++, "科目余额表（试算平衡）  期间：" + period, s, 7);
        Row h = sheet.createRow(r++);
        header(h, s, "科目编码", "科目名称", "余额方向", "期初余额", "本期借方", "本期贷方", "期末余额");
        for (TrialBalanceRow row : v.rows()) {
            Row dr = sheet.createRow(r++);
            text(dr, 0, row.accountCode(), s);
            text(dr, 1, row.accountName(), s);
            text(dr, 2, dir(row.direction()), s);
            money(dr, 3, row.opening(), s);
            money(dr, 4, row.debitIncurred(), s);
            money(dr, 5, row.creditIncurred(), s);
            money(dr, 6, row.closing(), s);
        }
        Row total = sheet.createRow(r++);
        text(total, 0, "合计", s);
        money(total, 5, v.totalDebitClosing(), s);  // 期末借方合计列对齐：借合计放第5列、贷合计放第6列
        money(total, 6, v.totalCreditClosing(), s);
        Row balRow = sheet.createRow(r);
        text(balRow, 0, "试算平衡", s);
        text(balRow, 1, v.balanced() ? "平衡" : "不平衡", s);
        autosize(sheet, 7);
    }

    private void writeBalanceSheet(Workbook wb, BalanceSheetView v, String period) {
        Styles s = new Styles(wb);
        Sheet sheet = wb.createSheet("资产负债表");
        int r = 0;
        title(sheet, r++, "资产负债表  期间：" + period, s, 2);
        kv(sheet, r++, "资产总计", v.totalAssets(), s);
        kv(sheet, r++, "负债总计", v.totalLiabilities(), s);
        kv(sheet, r++, "所有者权益总计", v.totalEquity(), s);
        Row eq = sheet.createRow(r);
        text(eq, 0, "会计恒等式（资产=负债+权益）", s);
        text(eq, 1, v.equationHolds() ? "成立" : "不成立", s);
        autosize(sheet, 2);
    }

    private void writeIncomeStatement(Workbook wb, IncomeStatementView v, String period) {
        Styles s = new Styles(wb);
        Sheet sheet = wb.createSheet("利润表");
        int r = 0;
        title(sheet, r++, "利润表  期间：" + period, s, 2);
        kv(sheet, r++, "营业收入", v.revenue(), s);
        kv(sheet, r++, "营业费用", v.expense(), s);
        kv(sheet, r, "净利润", v.netProfit(), s);
        autosize(sheet, 2);
    }

    private void writeCashFlow(Workbook wb, CashFlowStatementView v, String period) {
        Styles s = new Styles(wb);
        Sheet sheet = wb.createSheet("现金流量表");
        int r = 0;
        title(sheet, r++, "现金流量表（直接法）  期间：" + period, s, 4);
        Row h = sheet.createRow(r++);
        header(h, s, "项目编码", "项目名称", "流入", "流出");
        for (CashFlowSection sec : v.sections()) {
            Row secRow = sheet.createRow(r++);
            text(secRow, 0, sec.activity(), s);
            for (CashFlowLine line : sec.lines()) {
                Row lr = sheet.createRow(r++);
                text(lr, 0, line.itemCode(), s);
                text(lr, 1, line.itemName(), s);
                money(lr, 2, line.inflow(), s);
                money(lr, 3, line.outflow(), s);
            }
            Row net = sheet.createRow(r++);
            text(net, 1, sec.activity() + " 净额", s);
            money(net, 2, sec.netAmount(), s);
        }
        kv(sheet, r++, "现金净增加额（各活动合计）", v.netIncrease(), s);
        kv(sheet, r++, "货币资金变动（期末-期初）", v.cashNetChangeByBalance(), s);
        Row rec = sheet.createRow(r);
        text(rec, 0, "勾稽", s);
        text(rec, 1, v.reconciled() ? "相等" : "不等", s);
        autosize(sheet, 4);
    }

    /** 明细账：一个科目一块（标题行 + 期初 + 表头 + 逐笔）。可在同一 sheet 连续堆叠。 */
    private void writeOneLedger(Sheet sheet, SubsidiaryLedgerView v, String period, Styles s) {
        // 空 sheet 时 getLastRowNum() 返回 -1；从 0 起，非空则与上一块留空行
        int r = sheet.getPhysicalNumberOfRows() == 0 ? 0 : sheet.getLastRowNum() + 2;
        title(sheet, r++, "明细账  " + v.accountCode() + " " + v.accountName() + "  期间：" + period, s, 6);
        Row opening = sheet.createRow(r++);
        text(opening, 0, "期初余额", s);
        money(opening, 5, v.opening(), s);
        Row h = sheet.createRow(r++);
        header(h, s, "日期", "凭证号", "摘要", "借方", "贷方", "余额");
        for (LedgerRow row : v.rows()) {
            Row dr = sheet.createRow(r++);
            text(dr, 0, row.voucherDate() == null ? "" : row.voucherDate().toString(), s);
            text(dr, 1, row.voucherNo() == null ? "" : String.valueOf(row.voucherNo()), s);
            text(dr, 2, row.summary(), s);
            money(dr, 3, row.debit(), s);
            money(dr, 4, row.credit(), s);
            money(dr, 5, row.balance(), s);
        }
        autosize(sheet, 6);
    }

    /** 辅助账：一个科目一块。row[0] 为当前 sheet 写入游标（堆叠用）。 */
    private void writeOneAux(Sheet sheet, AuxiliaryBalanceView v, String period, Styles s, int[] row) {
        int r = row[0];
        if (r > 0) r += 2;
        title(sheet, r++, "辅助账  " + v.accountCode() + " " + v.accountName() + "  期间：" + period, s, 7);
        Row h = sheet.createRow(r++);
        header(h, s, "辅助类型", "辅助编码", "辅助名称", "期初", "本期借方", "本期贷方", "期末");
        for (AuxiliaryBalanceRow ar : v.rows()) {
            Row dr = sheet.createRow(r++);
            text(dr, 0, ar.auxType(), s);
            text(dr, 1, ar.auxCode(), s);
            text(dr, 2, ar.auxName(), s);
            money(dr, 3, ar.opening(), s);
            money(dr, 4, ar.debitIncurred(), s);
            money(dr, 5, ar.creditIncurred(), s);
            money(dr, 6, ar.closing(), s);
        }
        autosize(sheet, 7);
        row[0] = r;
    }

    // ---- 单元格小工具 ----

    private void title(Sheet sheet, int r, String text, Styles s, int span) {
        Row row = sheet.createRow(r);
        Cell c = row.createCell(0);
        c.setCellValue(text);
        c.setCellStyle(s.title);
    }

    private void header(Row row, Styles s, String... cols) {
        for (int i = 0; i < cols.length; i++) {
            Cell c = row.createCell(i);
            c.setCellValue(cols[i]);
            c.setCellStyle(s.header);
        }
    }

    private void kv(Sheet sheet, int r, String key, Money val, Styles s) {
        Row row = sheet.createRow(r);
        text(row, 0, key, s);
        money(row, 1, val, s);
    }

    private void text(Row row, int col, String val, Styles s) {
        Cell c = row.createCell(col);
        c.setCellValue(val == null ? "" : val);
    }

    private void money(Row row, int col, Money val, Styles s) {
        Cell c = row.createCell(col);
        if (val != null) {
            c.setCellValue(val.value().doubleValue());  // 展示序列化，非金额计算
            c.setCellStyle(s.money);
        }
    }

    private String dir(String d) {
        if (d == null) return "";
        return switch (d) {
            case "DEBIT" -> "借";
            case "CREDIT" -> "贷";
            default -> d;
        };
    }

    private void autosize(Sheet sheet, int cols) {
        for (int i = 0; i < cols; i++) sheet.autoSizeColumn(i);
    }

    private byte[] toBytes(Workbook wb) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.write(out);
            return out.toByteArray();
        }
    }

    /** 复用样式（POI 样式应每工作簿创建一次，不可每单元格新建）。 */
    private static final class Styles {
        final CellStyle title;
        final CellStyle header;
        final CellStyle money;

        Styles(Workbook wb) {
            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            title = wb.createCellStyle();
            title.setFont(titleFont);

            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            header = wb.createCellStyle();
            header.setFont(headerFont);
            header.setBorderBottom(BorderStyle.THIN);

            money = wb.createCellStyle();
            money.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
        }
    }
}
