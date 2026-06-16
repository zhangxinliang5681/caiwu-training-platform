package com.finlab.training;

import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.StudentTaskView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S2 实训任务集成测试（真 MySQL）：发布→学生可见→开始作答按任务建账。 */
@SpringBootTest
@Testcontainers
class TrainingServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired TrainingService trainingService;

    @Test
    void 发布_学生可见_开始即建账() {
        long student = 2023310101L;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("工业综合实训", "MANUFACTURING", "★★", "2026-03", "PRACTICE"));
        assertNotNull(taskId);

        List<StudentTaskView> before = trainingService.listStudentTasks(student);
        StudentTaskView t0 = before.stream().filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow();
        assertEquals("NOT_STARTED", t0.status());
        assertNull(t0.accountSetId());

        Long setId = trainingService.startTask(taskId, student);
        assertNotNull(setId, "开始作答应按任务建账返回账套");

        // 续做幂等：再开始返回同一账套
        assertEquals(setId, trainingService.startTask(taskId, student));

        StudentTaskView t1 = trainingService.listStudentTasks(student).stream()
                .filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow();
        assertEquals("IN_PROGRESS", t1.status());
        assertEquals(setId, t1.accountSetId());
    }
}
