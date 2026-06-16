package com.finlab.accounting;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** S1b REST 端到端集成测试（MockMvc + 真 MySQL）：建账→期初→激活→记账→查报表。 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@WithMockUser  // S0：接口已受 Spring Security 保护，IT 以已认证用户访问（account-sets 仅需认证）
class RestApiIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    private long createSet() throws Exception {
        String resp = mvc.perform(post("/api/account-sets").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":20,"caseId":1,"industry":"MANUFACTURING","period":"2026-03"}"""))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return om.readTree(resp).get("id").asLong();
    }

    private void opening(long id, String body) throws Exception {
        mvc.perform(post("/api/account-sets/" + id + "/opening-balances")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
    }

    @Test
    void 端到端_建账到报表() throws Exception {
        long id = createSet();
        opening(id, "{\"accountCode\":\"1002\",\"direction\":\"DEBIT\",\"amount\":100000}");
        opening(id, "{\"accountCode\":\"4001\",\"direction\":\"CREDIT\",\"amount\":100000}");

        mvc.perform(post("/api/account-sets/" + id + "/activate")).andExpect(status().isOk());

        mvc.perform(post("/api/account-sets/" + id + "/vouchers").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"voucherWord":"记","voucherNo":1,"voucherDate":"2026-03-01","attachmentCount":1,
                         "entries":[{"summary":"赊销","accountCode":"1122","debitAmount":1000,"creditAmount":null},
                                    {"summary":"赊销","accountCode":"6001","debitAmount":null,"creditAmount":1000}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber());

        // 科目余额表：试算平衡
        mvc.perform(get("/api/account-sets/" + id + "/reports/trial-balance").param("period", "2026-03"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balanced").value(true));

        // 资产负债表：会计等式成立
        mvc.perform(get("/api/account-sets/" + id + "/reports/balance-sheet").param("period", "2026-03"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equationHolds").value(true));
    }

    @Test
    void 不平衡记账返回400及错误码() throws Exception {
        long id = createSet();
        opening(id, "{\"accountCode\":\"1002\",\"direction\":\"DEBIT\",\"amount\":100000}");
        opening(id, "{\"accountCode\":\"4001\",\"direction\":\"CREDIT\",\"amount\":100000}");
        mvc.perform(post("/api/account-sets/" + id + "/activate")).andExpect(status().isOk());

        mvc.perform(post("/api/account-sets/" + id + "/vouchers").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"voucherWord":"记","voucherNo":1,"voucherDate":"2026-03-01","attachmentCount":1,
                         "entries":[{"summary":"x","accountCode":"1122","debitAmount":1000,"creditAmount":null},
                                    {"summary":"x","accountCode":"6001","debitAmount":null,"creditAmount":999}]}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VOUCHER_UNBALANCED"));
    }
}
