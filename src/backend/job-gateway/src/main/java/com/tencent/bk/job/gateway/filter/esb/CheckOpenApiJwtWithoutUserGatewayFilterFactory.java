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

package com.tencent.bk.job.gateway.filter.esb;

import com.tencent.bk.job.common.constant.JobCommonHeaders;
import com.tencent.bk.job.common.util.RequestUtil;
import com.tencent.bk.job.gateway.service.OpenApiJwtService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * 校验 APIGW 签发的应用身份，不要求用户身份。资源权限由 APIGW 控制。
 */
@Component
public class CheckOpenApiJwtWithoutUserGatewayFilterFactory
    extends AbstractGatewayFilterFactory<CheckOpenApiJwtWithoutUserGatewayFilterFactory.Config> {

    private static final String REQUEST_ID = "X-Request-Id";
    private final OpenApiJwtService openApiJwtService;

    @Autowired
    public CheckOpenApiJwtWithoutUserGatewayFilterFactory(OpenApiJwtService openApiJwtService) {
        super(Config.class);
        this.openApiJwtService = openApiJwtService;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();
            String token = RequestUtil.getHeaderValue(request, JobCommonHeaders.BK_GATEWAY_JWT);
            String appCode = openApiJwtService.verifyApiGatewayApp(token);
            if (StringUtils.isBlank(appCode)) {
                ServerHttpResponse response = exchange.getResponse();
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                String requestId = RequestUtil.getHeaderValue(request, REQUEST_ID);
                if (StringUtils.isNotBlank(requestId)) {
                    response.getHeaders().set(REQUEST_ID, requestId);
                }
                response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                String error = "{\"error\":{\"code\":\"UNAUTHORIZED\",\"message\":\"Invalid APIGW app identity\"}}";
                byte[] body = error.getBytes(StandardCharsets.UTF_8);
                return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
            }
            ServerHttpRequest verifiedRequest = request.mutate().headers(headers -> {
                headers.set(JobCommonHeaders.APP_CODE, appCode);
                headers.remove(JobCommonHeaders.BK_GATEWAY_JWT);
                headers.remove(HttpHeaders.AUTHORIZATION);
            }).build();
            return chain.filter(exchange.mutate().request(verifiedRequest).build());
        };
    }

    static class Config {
    }
}
