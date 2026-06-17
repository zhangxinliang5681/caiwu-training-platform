package com.finlab.teaching;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 课程管理集成测试（真 MySQL）：建/查/改/删 + code 唯一 + RBAC。 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CourseIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    private String bearer(String username) throws Exception {
        String resp = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"finlab123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return "Bearer " + om.readTree(resp).get("token").asText();
    }

    @Test
    void 建查改删_code唯一() throws Exception {
        String admin = bearer("admin");

        // 建课程
        String resp = mvc.perform(post("/api/admin/courses").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"code":"FIN101","name":"基础会计","term":"2026-春","teacherName":"张老师","studentClass":"会计2401","description":"入门"}"""))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = om.readTree(resp).get("id").asLong();

        // 列表含该课程，默认 ACTIVE
        mvc.perform(get("/api/admin/courses").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code=='FIN101' && @.name=='基础会计' && @.status=='ACTIVE')]").exists());

        // 同 code 再建 → 409 业务驳回 COURSE_CODE_DUPLICATE（400）
        mvc.perform(post("/api/admin/courses").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"code":"FIN101","name":"重复"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COURSE_CODE_DUPLICATE"));

        // 改名 + 归档
        mvc.perform(put("/api/admin/courses/" + id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"code":"FIN101","name":"基础会计(修订)","status":"ARCHIVED"}"""))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/courses").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.id==" + id + " && @.name=='基础会计(修订)' && @.status=='ARCHIVED')]").exists());

        // 软删 → 列表不再出现
        mvc.perform(delete("/api/admin/courses/" + id).header("Authorization", admin))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/courses").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.id==" + id + ")]").doesNotExist());
    }

    @Test
    void 非管理员或未认证被拒() throws Exception {
        mvc.perform(get("/api/admin/courses").header("Authorization", bearer("teacher")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/courses")).andExpect(status().isUnauthorized());
    }
}
