/*
 * Tencent is pleased to support the open source community by making BK-JOB蓝鲸智云作业平台 available.
 *
 * Copyright (C) 2021 Tencent.  All rights reserved.
 *
 * BK-JOB蓝鲸智云作业平台 is licensed under the MIT License.
 */

package com.tencent.bk.job.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tencent.bk.job.consts.CommonHeader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "api.auth.apiKey=synthetic-api-key",
    "job.op.web.auth.login.login-url=https://example.com/login",
    "management.health.db.enabled=false",
    "management.health.redis.enabled=false"
})
@AutoConfigureMockMvc
class OpenApiIntegrationTest {

    private static final Pattern CHINESE = Pattern.compile("[\\u4e00-\\u9fff]");

    /**
     * 期望出现在文档中的接口：路径 -> HTTP方法
     */
    private static final Map<String, List<String>> EXPECTED_OPERATIONS = Map.ofEntries(
        Map.entry("/api/versionBranch", List.of("get", "post")),
        Map.entry("/api/versionBranch/list", List.of("get")),
        Map.entry("/api/versionBranch/update", List.of("post")),
        Map.entry("/api/versionBranch/delete", List.of("post")),
        Map.entry("/api/repoTag/batchAddTags", List.of("post")),
        Map.entry("/api/repoTag/batchDeleteTags", List.of("post")),
        Map.entry("/api/repoTag/listTags", List.of("get")),
        Map.entry("/api/repoTag/nextTag", List.of("get")),
        Map.entry("/api/issueStatus", List.of("get", "post")),
        Map.entry("/api/releaseStatus", List.of("get", "post")),
        Map.entry("/api/migrate/add_migrate_biz", List.of("post")),
        Map.entry("/api/migrate/delete_migrate_biz", List.of("post")),
        Map.entry("/api/migrate/is_migrated", List.of("get")),
        Map.entry("/web/issueStatus/list", List.of("get")),
        Map.entry("/web/issueStatus/delete", List.of("post")),
        Map.entry("/web/userInfo", List.of("get")),
        Map.entry("/public/checkServiceDependency", List.of("get"))
    );

    private static final List<String> DOCUMENTED_SCHEMAS = List.of(
        "BatchAddTagResp", "BatchDeleteTagResp", "TagListResp", "NextTagResp", "BatchTagReq",
        "VersionBranchReq", "VersionBranchDTO", "DeleteVersionBranchResp",
        "IssueStatusResp", "SetIssueStatusReq", "DeleteIssueStatusReq", "DeleteIssueStatusResp",
        "ReleaseStatusResp", "MigrateReq", "MigrateResp", "CheckStatusResp", "WebUserInfoResp"
    );

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private JsonNode apiDocs;

    @BeforeEach
    void loadApiDocs() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        apiDocs = objectMapper.readTree(body);
    }

    @Test
    @DisplayName("文档为OpenAPI 3格式，包含中文标题、鉴权说明与错误约定")
    void shouldExposeOpenApiInfo() {
        assertThat(apiDocs.path("openapi").asText()).startsWith("3.");
        assertThat(apiDocs.path("info").path("title").asText()).isNotBlank();
        String description = apiDocs.path("info").path("description").asText();
        assertThat(description)
            .contains(CommonHeader.OP_API_AUTH_HEADER_KEY)
            .contains("result=false")
            .contains("message")
            .contains("401")
            .contains("JOB_OP_OPENAPI_ENABLED");
    }

    @Test
    @DisplayName("API Key鉴权方案配置为请求头X-Job-Op-Api-Key")
    void shouldDeclareApiKeySecurityScheme() {
        JsonNode scheme = apiDocs.path("components").path("securitySchemes")
            .path(OpenApiConfig.API_KEY_SECURITY_SCHEME);
        assertThat(scheme.path("type").asText()).isEqualTo("apiKey");
        assertThat(scheme.path("in").asText()).isEqualTo("header");
        assertThat(scheme.path("name").asText()).isEqualTo(CommonHeader.OP_API_AUTH_HEADER_KEY);

        JsonNode listTags = apiDocs.path("paths").path("/api/repoTag/listTags").path("get");
        assertThat(listTags.path("security").toString()).contains(OpenApiConfig.API_KEY_SECURITY_SCHEME);
    }

    @Test
    @DisplayName("所有OP接口均出现在文档中且有中文摘要与描述")
    void shouldDocumentAllOperations() {
        JsonNode paths = apiDocs.path("paths");
        EXPECTED_OPERATIONS.forEach((path, methods) -> {
            assertThat(paths.has(path)).as("path %s", path).isTrue();
            for (String method : methods) {
                JsonNode operation = paths.path(path).path(method);
                assertThat(operation.isMissingNode()).as("%s %s", method, path).isFalse();
                assertThat(operation.path("summary").asText())
                    .as("summary of %s %s", method, path).containsPattern(CHINESE);
                assertThat(operation.path("description").asText())
                    .as("description of %s %s", method, path).containsPattern(CHINESE);
            }
        });
    }

    @Test
    @DisplayName("文档只包含OP业务接口，不包含MCP与Actuator端点")
    void shouldExcludeMcpAndActuator() {
        Iterator<String> names = apiDocs.path("paths").fieldNames();
        while (names.hasNext()) {
            assertThat(names.next()).matches("^/(api|web|public)/.*");
        }
    }

    @Test
    @DisplayName("错误约定在接口响应中如实声明")
    void shouldDocumentErrorResponses() {
        JsonNode paths = apiDocs.path("paths");
        JsonNode versionBranchGet = paths.path("/api/versionBranch").path("get").path("responses");
        assertThat(versionBranchGet.has("404")).isTrue();
        assertThat(versionBranchGet.has("401")).isTrue();
        JsonNode versionBranchCreate = paths.path("/api/versionBranch").path("post").path("responses");
        assertThat(versionBranchCreate.has("409")).isTrue();
        assertThat(versionBranchCreate.has("400")).isTrue();

        JsonNode listTags = paths.path("/api/repoTag/listTags").path("get").path("responses");
        assertThat(listTags.path("200").path("description").asText()).contains("result=false");
        assertThat(listTags.has("401")).isTrue();
    }

    @Test
    @DisplayName("请求/响应模型及其所有字段均有说明")
    void shouldDescribeAllSchemaProperties() {
        JsonNode schemas = apiDocs.path("components").path("schemas");
        for (String name : DOCUMENTED_SCHEMAS) {
            JsonNode schema = schemas.path(name);
            assertThat(schema.isMissingNode()).as("schema %s", name).isFalse();
            assertThat(schema.path("description").asText()).as("description of %s", name).isNotBlank();
            JsonNode properties = schema.path("properties");
            assertThat(properties.size()).as("properties of %s", name).isPositive();
            properties.fields().forEachRemaining(entry ->
                assertThat(entry.getValue().path("description").asText())
                    .as("description of %s.%s", name, entry.getKey())
                    .isNotBlank());
        }
    }

    @Test
    @DisplayName("YAML格式文档可正常导出")
    void shouldExportYaml() throws Exception {
        String yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(yaml).contains("openapi:").contains("/api/repoTag/listTags");
    }

    @Test
    @DisplayName("Swagger UI无需API Key即可访问")
    void shouldServeSwaggerUiWithoutApiKey() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui.html"))
            .andExpect(status().is3xxRedirection())
            .andExpect(header().string("Location", containsString("/swagger-ui/index.html")));
    }

    @Test
    @DisplayName("开放文档不影响业务接口的API Key鉴权")
    void shouldKeepApiAuthentication() throws Exception {
        mockMvc.perform(get("/api/repoTag/listTags")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/versionBranch/list")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/web/userInfo")).andExpect(status().isUnauthorized());
    }
}
