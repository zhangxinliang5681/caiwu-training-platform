package com.finlab.accounting;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 导出 OpenAPI 契约到 docs/openapi.yaml（springdoc 生成）。
 * 复用 Testcontainers 启动完整上下文，避免手工起服务/占端口。运行：mvn verify -Dit.test=OpenApiExportIT
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class OpenApiExportIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired MockMvc mvc;

    @Test
    void exportOpenApiYaml() throws Exception {
        String yaml = mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertTrue(yaml.contains("/api/account-sets"), "OpenAPI 应包含核算接口");

        // finlab-bootstrap → apps/api → apps → 仓库根(anhui)/docs
        Path out = Paths.get("..", "..", "..", "docs", "openapi.yaml").toAbsolutePath().normalize();
        Files.createDirectories(out.getParent());
        Files.writeString(out, yaml, StandardCharsets.UTF_8);
        System.out.println("[OpenApiExportIT] OpenAPI 已写入 " + out);
    }
}
