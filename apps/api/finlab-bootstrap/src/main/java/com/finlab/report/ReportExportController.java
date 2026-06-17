package com.finlab.report;

import com.finlab.common.BusinessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;

/**
 * 报表导出 REST（S9a）。落在既有 {@code /api/account-sets/**}（仅需认证），
 * 学生导本人账套、教师可导任意（租户隔离由 CurrentContext + 服务层保证）。
 * 返回 xlsx 二进制，Content-Disposition 触发下载；中文文件名走 RFC 5987 filename*。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/reports/export")
public class ReportExportController {

    private static final String XLSX_MIME =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ReportExportService export;

    public ReportExportController(ReportExportService export) {
        this.export = export;
    }

    /** 单报表导出。report ∈ trial-balance|balance-sheet|income-statement|cash-flow|subsidiary-ledger|auxiliary。 */
    @GetMapping
    public ResponseEntity<byte[]> single(@PathVariable Long setId,
                                         @RequestParam String period,
                                         @RequestParam String report,
                                         @RequestParam(required = false) String accountCode) {
        byte[] body;
        String name;
        switch (report) {
            case "trial-balance" -> { body = export.trialBalance(setId, period); name = "科目余额表"; }
            case "balance-sheet" -> { body = export.balanceSheet(setId, period); name = "资产负债表"; }
            case "income-statement" -> { body = export.incomeStatement(setId, period); name = "利润表"; }
            case "cash-flow" -> { body = export.cashFlow(setId, period); name = "现金流量表"; }
            case "subsidiary-ledger" -> {
                requireAccountCode(accountCode);
                body = export.subsidiaryLedger(setId, period, accountCode);
                name = "明细账_" + accountCode;
            }
            case "auxiliary" -> {
                requireAccountCode(accountCode);
                body = export.auxiliary(setId, period, accountCode);
                name = "辅助账_" + accountCode;
            }
            default -> throw new BusinessException("REPORT_TYPE_UNKNOWN", "未知报表类型：" + report);
        }
        return download(body, name + "_" + period);
    }

    /** 全套账表打包（多 sheet）。 */
    @GetMapping("/workbook")
    public ResponseEntity<byte[]> workbook(@PathVariable Long setId, @RequestParam String period) {
        return download(export.workbook(setId, period), "全套账表_" + period);
    }

    private void requireAccountCode(String accountCode) {
        if (accountCode == null || accountCode.isBlank()) {
            throw new BusinessException("ACCOUNT_CODE_REQUIRED", "该报表导出需指定科目编码 accountCode");
        }
    }

    private ResponseEntity<byte[]> download(byte[] body, String baseName) {
        String encoded = URLEncoder.encode(baseName + ".xlsx", StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"report.xlsx\"; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(XLSX_MIME))
                .body(body);
    }
}
