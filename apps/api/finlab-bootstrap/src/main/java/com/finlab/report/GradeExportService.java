package com.finlab.report;

import com.finlab.training.TrainingService;
import com.finlab.training.dto.SubmissionView;
import com.finlab.training.dto.TrainingTaskView;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * 成绩统计导出（S9a-2，承 ADR-019 范式）。只经 {@link TrainingService} 公开接口取数（listTaskSubmissions/listTasks），
 * 用 Apache POI 序列化班级成绩单 xlsx。导出/POI 属基础设施，隔离在 bootstrap，training 域零改。
 */
@Service
public class GradeExportService {

    private final TrainingService trainingService;

    public GradeExportService(TrainingService trainingService) {
        this.trainingService = trainingService;
    }

    public byte[] taskGrades(Long taskId) {
        List<SubmissionView> subs = trainingService.listTaskSubmissions(taskId);
        String title = trainingService.listTasks().stream()
                .filter(t -> t.id().equals(taskId)).map(TrainingTaskView::title).findFirst().orElse("");

        try (Workbook wb = new XSSFWorkbook()) {
            Styles s = new Styles(wb);
            Sheet sheet = wb.createSheet("班级成绩单");
            int r = 0;

            Cell t = sheet.createRow(r++).createCell(0);
            t.setCellValue("班级成绩单  任务#" + taskId + (title.isBlank() ? "" : "  " + title));
            t.setCellStyle(s.title);

            Row h = sheet.createRow(r++);
            header(h, s, "序号", "学号", "状态", "得分");
            int seq = 1;
            for (SubmissionView v : subs) {
                Row dr = sheet.createRow(r++);
                num(dr, 0, seq++, s);
                num(dr, 1, v.studentId(), s);
                text(dr, 2, statusLabel(v.status()), s);
                if (v.score() != null) num(dr, 3, v.score(), s); // 未判分留空
            }

            // 统计行：应交/已判分/平均/最高/最低/及格率(≥60)
            List<Integer> scores = subs.stream().map(SubmissionView::score).filter(java.util.Objects::nonNull).toList();
            r++;
            kvNum(sheet, r++, "应交人数", subs.size(), s);
            kvNum(sheet, r++, "已判分人数", scores.size(), s);
            if (!scores.isEmpty()) {
                double avg = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
                int max = scores.stream().mapToInt(Integer::intValue).max().orElse(0);
                int min = scores.stream().mapToInt(Integer::intValue).min().orElse(0);
                long pass = scores.stream().filter(x -> x >= 60).count();
                Row avgRow = sheet.createRow(r++);
                text(avgRow, 0, "平均分", s);
                Cell ac = avgRow.createCell(1);
                ac.setCellValue(Math.round(avg * 100.0) / 100.0);
                ac.setCellStyle(s.num2);
                kvNum(sheet, r++, "最高分", max, s);
                kvNum(sheet, r++, "最低分", min, s);
                Row pr = sheet.createRow(r);
                text(pr, 0, "及格率(≥60)", s);
                Cell pc = pr.createCell(1);
                pc.setCellValue((double) pass / scores.size());
                pc.setCellStyle(s.percent);
            }
            for (int i = 0; i < 4; i++) sheet.autoSizeColumn(i);

            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                wb.write(out);
                return out.toByteArray();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void header(Row row, Styles s, String... cols) {
        for (int i = 0; i < cols.length; i++) {
            Cell c = row.createCell(i);
            c.setCellValue(cols[i]);
            c.setCellStyle(s.header);
        }
    }

    private void text(Row row, int col, String val, Styles s) {
        Cell c = row.createCell(col);
        c.setCellValue(val == null ? "" : val);
    }

    private void num(Row row, int col, long val, Styles s) {
        row.createCell(col).setCellValue(val);
    }

    private void kvNum(Sheet sheet, int r, String key, long val, Styles s) {
        Row row = sheet.createRow(r);
        text(row, 0, key, s);
        num(row, 1, val, s);
    }

    private String statusLabel(String status) {
        if (status == null) return "";
        return switch (status) {
            case "NOT_STARTED" -> "未开始";
            case "IN_PROGRESS" -> "作答中";
            case "SUBMITTED" -> "已提交";
            case "GRADED" -> "已判分";
            default -> status;
        };
    }

    private static final class Styles {
        final CellStyle title;
        final CellStyle header;
        final CellStyle num2;
        final CellStyle percent;

        Styles(Workbook wb) {
            Font tf = wb.createFont();
            tf.setBold(true);
            tf.setFontHeightInPoints((short) 14);
            title = wb.createCellStyle();
            title.setFont(tf);

            Font hf = wb.createFont();
            hf.setBold(true);
            header = wb.createCellStyle();
            header.setFont(hf);
            header.setBorderBottom(BorderStyle.THIN);

            num2 = wb.createCellStyle();
            num2.setDataFormat(wb.createDataFormat().getFormat("0.00"));
            percent = wb.createCellStyle();
            percent.setDataFormat(wb.createDataFormat().getFormat("0.0%"));
        }
    }
}
