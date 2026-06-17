package com.finlab.audit;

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

/**
 * 操作审计日志集成测试（真 MySQL）：
 * 1. 管理员新建用户(写操作 OK) → 审计含该条 result=OK；
 * 2. 管理员给用户配 出纳+记账(不相容职务分离 400) → 审计含 result=DENY；
 * 3. 非管理员 / 未认证 查审计日志 → 403 / 401。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuditLogIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    private String token(String username) throws Exception {
        String resp = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"finlab123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return om.readTree(resp).get("token").asText();
    }
    private String bearer(String u) throws Exception { return "Bearer " + token(u); }

    @Test
    void 成功写操作记OK_业务驳回记DENY() throws Exception {
        String admin = bearer("admin");

        // 写操作①：新建用户 → 成功（200）
        String resp = mvc.perform(post("/api/iam/users").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"audit_probe","displayName":"审计探针","role":"STUDENT","password":"finlab123","posts":["CASHIER"]}"""))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long uid = om.readTree(resp).get("id").asLong();

        // 写操作②：分配 出纳+记账 → 不相容职务分离 400
        mvc.perform(put("/api/iam/users/" + uid + "/posts").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"posts":["CASHIER","BOOKKEEPER"]}"""))
                .andExpect(status().isBadRequest());

        // 审计日志含"新建用户/OK"（按动作标签过滤——用户名在请求体里不入审计，故不能按它检索）
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", admin).param("kw", "新建用户"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.action=='新建用户' && @.result=='OK' && @.username=='admin')]").exists());

        // 审计日志含"分配岗位/DENY"
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", admin)
                        .param("result", "DENY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.action=='分配岗位' && @.result=='DENY')]").exists());
    }

    @Test
    void GET不被审计_降噪() throws Exception {
        String admin = bearer("admin");
        // 连查两次审计日志（GET），不应把"查审计日志"本身记进表
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", admin).param("kw", "audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 非管理员或未认证被拒() throws Exception {
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", bearer("teacher")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/audit-logs")).andExpect(status().isUnauthorized());
    }
}
