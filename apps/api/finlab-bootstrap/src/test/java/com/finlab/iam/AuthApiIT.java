package com.finlab.iam;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlab.common.BusinessException;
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
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** S0 认证授权集成测试（MockMvc + 真 MySQL，含 DemoUserSeeder 种子）。 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuthApiIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired UserService userService;

    private String login(String username, String password) throws Exception {
        String body = """
                {"username":"%s","password":"%s"}""".formatted(username, password);
        String resp = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return om.readTree(resp).get("token").asText();
    }

    @Test
    void 登录成功_me返回身份_含角色与岗位() throws Exception {
        String token = login("student", "finlab123");
        assertNotNull(token);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("student"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.posts[0]").value("PREPARER"))
                .andExpect(jsonPath("$.id").value(2023310101L));
    }

    @Test
    void 错误口令拒绝() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"student","password":"wrong"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_BAD_CREDENTIALS"));
    }

    @Test
    void 无token访问受保护接口401() throws Exception {
        mvc.perform(get("/api/training/tasks")).andExpect(status().isUnauthorized());
    }

    @Test
    void 学生不能发布任务403_教师可以() throws Exception {
        String studentToken = login("student", "finlab123");
        String teacherToken = login("teacher", "finlab123");
        String task = """
                {"title":"RBAC 测试","industry":"MANUFACTURING","difficulty":"★","period":"2026-03","mode":"PRACTICE"}""";

        mvc.perform(post("/api/training/tasks").header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON).content(task))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/training/tasks").header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON).content(task))
                .andExpect(status().isOk());
    }

    @Test
    void 不相容职务分离_出纳兼记账被拒() {
        var ex = assertThrows(BusinessException.class,
                () -> userService.assignPosts(1L, 2023310101L, EnumSet.of(Post.CASHIER, Post.BOOKKEEPER)));
        assertEquals("INCOMPATIBLE_DUTIES", ex.getCode());
    }
}
