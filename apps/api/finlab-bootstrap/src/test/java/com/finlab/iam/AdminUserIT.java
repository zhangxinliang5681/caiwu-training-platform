package com.finlab.iam;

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

/** S?(管理端) 用户/岗位管理集成测试：列表/建用户/分配岗位（职务分离）/RBAC。 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AdminUserIT {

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
    void 列表含种子_建用户_分配岗位职务分离() throws Exception {
        String admin = bearer("admin");

        // 列表：含种子 student（PREPARER）
        mvc.perform(get("/api/iam/users").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username=='student')].posts[0]").value("PREPARER"));

        // 建用户
        String resp = mvc.perform(post("/api/iam/users").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"cashier01","displayName":"出纳张三","role":"STUDENT","password":"finlab123","posts":["CASHIER"]}"""))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long uid = om.readTree(resp).get("id").asLong();

        // 给该用户分配 出纳+记账 → 不相容职务分离 400
        mvc.perform(put("/api/iam/users/" + uid + "/posts").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"posts":["CASHIER","BOOKKEEPER"]}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INCOMPATIBLE_DUTIES"));

        // 相容岗位（制单+记账）→ 通过
        mvc.perform(put("/api/iam/users/" + uid + "/posts").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"posts":["PREPARER","BOOKKEEPER"]}"""))
                .andExpect(status().isOk());
    }

    @Test
    void 非管理员访问被拒() throws Exception {
        mvc.perform(get("/api/iam/users").header("Authorization", bearer("teacher")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/iam/users")).andExpect(status().isUnauthorized());
    }
}
