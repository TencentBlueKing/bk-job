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
import com.tencent.bk.job.common.esb.config.EsbProperties;
import com.tencent.bk.job.common.tenant.TenantEnvService;
import com.tencent.bk.job.gateway.config.BkGatewayConfig;
import com.tencent.bk.job.gateway.model.esb.BkGwJwtInfo;
import com.tencent.bk.job.gateway.service.OpenApiJwtPublicKeyService;
import com.tencent.bk.job.gateway.service.impl.OpenApiJwtServiceImpl;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.security.KeyPair;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CheckOpenApiJwtWithoutUserGatewayFilterFactoryTest {

    private static final String PATH = "/api/test";
    private static final KeyPair APIGW = Jwts.SIG.RS256.keyPair().build();
    private static final Map<String, Object> APP = Map.of("app_code", "bk_iam_v4", "verified", true);
    private OpenApiJwtServiceImpl jwtService;
    private GatewayFilter filter;

    @BeforeEach
    void setUp() {
        OpenApiJwtPublicKeyService keys = mock(OpenApiJwtPublicKeyService.class);
        when(keys.getBkApiGatewayJWTPublicKey()).thenReturn("-----BEGIN PUBLIC KEY-----\n"
            + Base64.getEncoder().encodeToString(APIGW.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----");
        BkGatewayConfig config = new BkGatewayConfig();
        config.setEnabled(true);
        TenantEnvService tenants = mock(TenantEnvService.class);
        when(tenants.isTenantEnabled()).thenReturn(true);
        jwtService = new OpenApiJwtServiceImpl(keys, config, mock(EsbProperties.class), tenants);
        filter = new CheckOpenApiJwtWithoutUserGatewayFilterFactory(jwtService)
            .apply(new CheckOpenApiJwtWithoutUserGatewayFilterFactory.Config());
    }

    @Test
    void verifiesApplicationWithoutUserOrSourceHeader() {
        assertForwarded(Map.of("app_code", "demo_app", "verified", true), "demo_app", false);
        assertForwarded(APP, "bk_iam_v4", false);
        assertForwarded(Map.of("bk_app_code", "bk_audit", "verified", true), "bk_audit", true);
    }

    @Test
    void ordinaryOpenApiStillExtractsUserWhenAppCodeIsMissing() {
        String token = Jwts.builder().claim("app", Map.of("verified", true))
            .claim("user", Map.of("username", "demo", "verified", true))
            .expiration(new Date(System.currentTimeMillis() + 60000L))
            .signWith(APIGW.getPrivate()).compact();
        BkGwJwtInfo info = jwtService.extractFromJwt(token, APIGW.getPublic());
        assertThat(info.getUsername()).isEqualTo("demo");
        assertThat(info.getAppCode()).isNull();
        assertRejected(token);
    }

    @Test
    void rejectsBasicOnlyAndInvalidJwt() {
        assertRejected(null);
        assertRejected("not-a-jwt");
        assertRejected(signed(APIGW, APP, -60));
        assertRejected(Jwts.builder().claim("app", APP).signWith(APIGW.getPrivate()).compact());
    }

    @Test
    void rejectsInvalidApplication() {
        assertRejected(signed(APIGW, null, 60));
        assertRejected(signed(APIGW, Map.of("verified", true), 60));
        assertRejected(signed(APIGW, Map.of("verified", true, "app_code", " "), 60));
        assertRejected(signed(APIGW, Map.of("verified", false, "app_code", "bk_iam_v4"), 60));
        assertRejected(signed(APIGW, Map.of("verified", "true", "app_code", "bk_iam_v4"), 60));
    }

    @Test
    void rejectsTokensAlreadyCachedUnderAnotherPublicKey() {
        KeyPair other = Jwts.SIG.RS256.keyPair().build();
        String token = signed(other, APP, 60);
        assertThat(jwtService.extractFromJwt(token, other.getPublic())).isNotNull();
        assertRejected(token);
    }

    private String signed(KeyPair key, Map<String, Object> app, int seconds) {
        return Jwts.builder().claim("app", app).expiration(new Date(System.currentTimeMillis() + seconds * 1000L))
            .signWith(key.getPrivate()).compact();
    }

    private void assertForwarded(Map<String, Object> app, String expectedCode, boolean withBasic) {
        MockServerHttpRequest.BodyBuilder request = MockServerHttpRequest.post(PATH)
            .header(JobCommonHeaders.BK_GATEWAY_JWT, signed(APIGW, app, 60))
            .header(JobCommonHeaders.APP_CODE, "untrusted")
            .header("X-Request-Id", "req-1")
            .header(JobCommonHeaders.BK_TENANT_ID, "tenant-a");
        if (withBasic) {
            request.header(HttpHeaders.AUTHORIZATION, "Basic x");
        }
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        filter.filter(exchange, forwarded -> {
            HttpHeaders headers = forwarded.getRequest().getHeaders();
            assertThat(headers.getFirst(JobCommonHeaders.APP_CODE)).isEqualTo(expectedCode);
            assertThat(headers.getFirst(JobCommonHeaders.BK_GATEWAY_JWT)).isNull();
            assertThat(headers.getFirst(HttpHeaders.AUTHORIZATION)).isNull();
            assertThat(headers.getFirst("X-Request-Id")).isEqualTo("req-1");
            assertThat(headers.getFirst(JobCommonHeaders.BK_TENANT_ID)).isEqualTo("tenant-a");
            forwarded.getResponse().setStatusCode(HttpStatus.OK);
            return Mono.empty();
        }).block();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private void assertRejected(String token) {
        MockServerHttpRequest.BodyBuilder request = MockServerHttpRequest.post(PATH)
            .header(HttpHeaders.AUTHORIZATION, "Basic x")
            .header(JobCommonHeaders.APP_CODE, "bk_iam_v4")
            .header("X-Request-Id", "req-2");
        if (token != null) {
            request.header(JobCommonHeaders.BK_GATEWAY_JWT, token);
        }
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        filter.filter(exchange, forwarded -> Mono.error(new AssertionError("Unexpected forwarding"))).block();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getHeaders().getFirst("X-Request-Id")).isEqualTo("req-2");
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("UNAUTHORIZED");
    }
}
