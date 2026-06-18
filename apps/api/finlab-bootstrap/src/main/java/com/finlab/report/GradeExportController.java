package com.finlab.report;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 成绩统计导出 REST（S9a-2）。挂 {@code /api/teaching/**}→复用 SecurityConfig 既有 ROLE_TEACHER 门控
 * （零 SecurityConfig 改动，承 ADR-014/019 范式）。返回班级成绩单 xlsx。
 */
@RestController
@RequestMapping("/api/teaching/tasks/{taskId}/grades")
public class GradeExportController {

    private static final String XLSX_MIME =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final GradeExportService export;

    public GradeExportController(GradeExportService export) {
        this.export = export;
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@PathVariable Long taskId) {
        byte[] body = export.taskGrades(taskId);
        String name = "班级成绩单_任务" + taskId + ".xlsx";
        String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"grades.xlsx\"; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(XLSX_MIME))
                .body(body);
    }
}
