/*
 * Tencent is pleased to support the open source community by making BK-JOB蓝鲸智云作业平台 available.
 *
 * Copyright (C) 2021 Tencent.  All rights reserved.
 *
 * BK-JOB蓝鲸智云作业平台 is licensed under the MIT License.
 *
 * License for BK-JOB蓝鲸智云作业平台:
 * --------------------------------------------------------------------
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
 * documentation files (the "Software"), to deal in the Software without restriction, including without limitation
 * the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and
 * to permit persons to whom the Software is furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or substantial portions of
 * the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO
 * THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF
 * CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS
 * IN THE SOFTWARE.
 */

package com.tencent.bk.job.config;

import com.tencent.bk.job.consts.CommonHeader;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 接口文档（OpenAPI 3）配置。
 *
 * <p>文档端点 /v3/api-docs 与 /swagger-ui/** 只读放行，不经过 /api/** 与 /web/** 的鉴权拦截器：
 * 浏览器加载Swagger UI及其静态资源时无法携带自定义请求头，且文档本身不包含运行时数据。
 * 不希望暴露接口文档的环境可通过 JOB_OP_OPENAPI_ENABLED=false 整体关闭。</p>
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    /**
     * /api/** 接口使用的API Key鉴权方案名称，供各Resource的 @SecurityRequirement 引用
     */
    public static final String API_KEY_SECURITY_SCHEME = "ApiKeyAuth";

    static final String DESCRIPTION = "BK-JOB OP 系统对外提供的 HTTP 接口。\n\n"
        + "### 鉴权说明\n"
        + "- `/api/**`：需携带请求头 `" + CommonHeader.OP_API_AUTH_HEADER_KEY + "`，"
        + "缺失或错误返回 HTTP `401`，服务端未配置API Key时返回 HTTP `503`。"
        + "在线调试时可点击右上角 **Authorize** 统一填写。\n"
        + "- `/web/**`：OP Web页面使用，依赖登录态Cookie与用户白名单鉴权，"
        + "未登录返回 HTTP `401`，不在白名单返回 HTTP `403`。\n"
        + "- `/public/**`：公开接口，无需鉴权。\n"
        + "- 文档端点 `/v3/api-docs` 与 `/swagger-ui/**` 只读放行，"
        + "可通过环境变量 `JOB_OP_OPENAPI_ENABLED=false` 关闭（关闭后返回 `404`）。\n\n"
        + "### 错误约定\n"
        + "- 仓库Tag管理（`/api/repoTag/**`）等采用业务封装体的接口：除鉴权失败返回 HTTP `401`"
        + "（服务端未配置返回 `503`）外，业务与参数错误一律返回 HTTP `200`，"
        + "错误体现为响应体的 `result=false` 与 `message` 字段。\n"
        + "- 版本分支管理（`/api/versionBranch/**`）等基于统一异常处理的接口："
        + "参数错误返回 HTTP `400`、记录不存在返回 `404`、重复创建返回 `409`，"
        + "响应体为 `{\"error\", \"message\", \"status\"}` 结构，与鉴权失败的响应体结构一致。";

    @Bean
    public OpenAPI opOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("BK-JOB OP 系统接口文档")
                .version("v1")
                .description(DESCRIPTION))
            .components(new Components()
                .addSecuritySchemes(API_KEY_SECURITY_SCHEME, new SecurityScheme()
                    .type(SecurityScheme.Type.APIKEY)
                    .in(SecurityScheme.In.HEADER)
                    .name(CommonHeader.OP_API_AUTH_HEADER_KEY)
                    .description("OP系统 /api/** 接口的API Key")));
    }
}
