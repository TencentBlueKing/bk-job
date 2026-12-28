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

package com.tencent.bk.job.common.web.interceptor;

import com.tencent.bk.job.common.annotation.JobInterceptor;
import com.tencent.bk.job.common.jwt.JwtManager;
import com.tencent.bk.job.common.security.consts.JwtConsts;
import com.tencent.bk.sdk.iamv4.constants.IamV4Header;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.handler.MappedInterceptor;
import org.springframework.web.util.ServletRequestPathUtils;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IamV4CallbackInterceptorTest {

    private final JwtManager jwtManager = mock(JwtManager.class);
    private final IamV4CallbackInterceptor interceptor = new IamV4CallbackInterceptor(jwtManager);

    @Test
    void coversDispatcherAndBothRemoteResourcesButNotV3() {
        String[] paths = IamV4CallbackInterceptor.class.getAnnotation(JobInterceptor.class).pathPatterns();
        MappedInterceptor mapped = new MappedInterceptor(paths, interceptor);
        assertThat(matches(mapped, "/iamv4/api/v1/callback")).isTrue();
        assertThat(matches(mapped, "/iamv4/api/v1/resources/cron")).isTrue();
        assertThat(matches(mapped, "/iamv4/api/v1/resources/file_source")).isTrue();
        assertThat(matches(mapped, "/iam/api/v1/resources/cron/job")).isFalse();
    }

    private boolean matches(MappedInterceptor mapped, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        ServletRequestPathUtils.parseAndCache(request);
        return mapped.matches(request);
    }

    @Test
    void rejectsDirectRequestsEvenWithBasicOrAppCode() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Basic x");
        request.addHeader("X-AppCode", "bk_iam_v4");
        request.addHeader(IamV4Header.X_REQUEST_ID, "req-1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertThat(interceptor.preHandle(request, response, this)).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(response.getHeader(IamV4Header.X_REQUEST_ID)).isEqualTo("req-1");
        assertThat(response.getContentAsString()).contains("UNAUTHORIZED");

        request.addHeader(JwtConsts.HEADER_KEY_SERVICE_JWT_TOKEN, "invalid");
        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), this)).isFalse();
    }

    @Test
    void acceptsValidServiceCredentials() throws IOException {
        when(jwtManager.verifyJwt("valid")).thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(JwtConsts.HEADER_KEY_SERVICE_JWT_TOKEN, "valid");
        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), this)).isTrue();
    }
}
