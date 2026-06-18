package com.finlab.report;

import com.finlab.grading.dto.GradingResultView;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.StudentTaskView;
import com.finlab.training.dto.SubmissionView;
import com.finlab.training.dto.TrainingTaskView;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 成绩统计导出灰盒测试（§6 教学仪表盘 UI=灰盒）：stub {@link TrainingService} 返回 fixture，
 * 导出 → POI 回读 → 断言 sheet 名 + 学号/得分 + 统计行。无需 DB。
 */
class GradeExportServiceTest {

    private final GradeExportService service = new GradeExportService(new StubTraining());

    @Test
    void taskGrades_classRosterAndStats() throws IOException {
        Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(service.taskGrades(7L)));
        Sheet sheet = wb.getSheet("班级成绩单");
        assertNotNull(sheet, "应有班级成绩单 sheet");
        assertTrue(containsText(sheet, "工业实训"), "标题应含任务名");
        assertTrue(hasNumeric(sheet, 100), "应含满分学生 100");
        assertTrue(hasNumeric(sheet, 50), "应含 50 分学生");
        assertTrue(containsText(sheet, "作答中"), "未判分学生状态");
        assertTrue(containsText(sheet, "平均分"));
        assertTrue(hasNumeric(sheet, 75.0), "平均分=（100+50)/2=75");
        assertTrue(containsText(sheet, "及格率(≥60)"));
        wb.close();
    }

    private boolean containsText(Sheet sheet, String needle) {
        for (Row row : sheet) for (Cell c : row)
            if (c.getCellType() == CellType.STRING && c.getStringCellValue().contains(needle)) return true;
        return false;
    }

    private boolean hasNumeric(Sheet sheet, double target) {
        for (Row row : sheet) for (Cell c : row)
            if (c.getCellType() == CellType.NUMERIC && Math.abs(c.getNumericCellValue() - target) < 0.001) return true;
        return false;
    }

    /** 内联 stub：仅 listTaskSubmissions/listTasks 返回 fixture，其余返回空/默认（导出不调用）。 */
    private static final class StubTraining implements TrainingService {
        @Override public Long publishTask(PublishTaskRequest req) { return 0L; }
        @Override public List<TrainingTaskView> listTasks() {
            return List.of(new TrainingTaskView(7L, "工业实训", "MANUFACTURING", "★", "2026-03", "EXAM", "TEACHER", "PUBLISHED"));
        }
        @Override public List<StudentTaskView> listStudentTasks(Long studentId) { return List.of(); }
        @Override public Long startTask(Long taskId, Long studentId) { return 0L; }
        @Override public GradingResultView submitTask(Long taskId, Long studentId) { return null; }
        @Override public List<SubmissionView> listTaskSubmissions(Long taskId) {
            return List.of(
                    new SubmissionView(101L, 2023310101L, "GRADED", 100, 9001L),
                    new SubmissionView(102L, 2023310102L, "GRADED", 50, 9002L),
                    new SubmissionView(103L, 2023310103L, "IN_PROGRESS", null, 9003L));
        }
        @Override public GradingResultView reviewScore(Long studentTaskId, int reviewedScore, Long reviewerId, String comment) { return null; }
        @Override public List<ExpiredExam> findExpiredExamAnswers() { return List.of(); }
    }
}
