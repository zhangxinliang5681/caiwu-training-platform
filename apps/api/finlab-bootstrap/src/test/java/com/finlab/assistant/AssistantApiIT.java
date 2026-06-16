package com.finlab.assistant;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** S10 助教 REST 集成测试（MockMvc + 真 JWT + 真 MySQL）：认证可问概念 / 未认证 401。任务上下文路径见 AssistantServiceIT。 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AssistantApiIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    private String login(String username) throws Exception {
        String body = """
                {"username":"%s","password":"finlab123"}""".formatted(username);
        String resp = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return om.readTree(resp).get("token").asText();
    }

    @Test
    void 认证学生可问概念_200放行() throws Exception {
        String token = login("student");
        mvc.perform(post("/api/assistant/messages").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"什么是结转损益？"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.status").value("OK"))
                .andExpect(jsonPath("$.conversationId").isNumber());
    }

    @Test
    void 未认证401() throws Exception {
        mvc.perform(post("/api/assistant/messages").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"hi"}"""))
                .andExpect(status().isUnauthorized());
    }
}
