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

package com.tencent.bk.job.common.web.filter;

import com.tencent.bk.job.common.web.model.RepeatableReadWriteHttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class RepeatableReadWriteServletRequestResponseFilterTest {
    private final RepeatableReadWriteServletRequestResponseFilter filter =
        new RepeatableReadWriteServletRequestResponseFilter();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    @ParameterizedTest
    @ValueSource(strings = {"application/json", "application/json;charset=UTF-8", "Application/Json; charset=utf-8"})
    void wrapsEsbJson(String contentType) throws Exception {
        MockHttpServletRequest request = request("POST", "/esb/api/v3/test", contentType);
        request.setContent("{}".getBytes(StandardCharsets.UTF_8));

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isInstanceOf(RepeatableReadWriteHttpServletRequest.class);
        assertThat(((RepeatableReadWriteHttpServletRequest) chain.getRequest()).getBody()).isEqualTo("{}");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"application/merge-patch+json", "application/problem+json", "application/vnd.api+json",
        "application/jsonp", "application/*", "text/plain", "invalid", "application/json;charset=UTF-16",
        "application/json;foo=bar"})
    void rejectsUnsupportedEsbBodyBeforeFilterChain(String contentType) throws Exception {
        MockHttpServletRequest request = request("POST", "/esb/api/v3/test", contentType);
        request.setContent("{}".getBytes(StandardCharsets.UTF_8));

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(415);
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void rejectsChunkedEsbPutWithoutContentType() throws Exception {
        MockHttpServletRequest request = request("PUT", "/esb/api/v4/test", null);
        request.addHeader("Transfer-Encoding", "chunked");
        filter.doFilter(request, response, chain);
        assertThat(response.getStatus()).isEqualTo(415);
        assertThat(chain.getRequest()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"GET,/esb/api/v3/test,application/problem+json", "POST,/service/test,application/problem+json",
        "POST,/esb/api/v3/get_latest_service_version,"})
    void preservesOtherRequests(String method, String path, String contentType) throws Exception {
        MockHttpServletRequest request = request(method, path, contentType);
        filter.doFilter(request, response, chain);
        assertThat(chain.getRequest()).isSameAs(request);
    }

    private MockHttpServletRequest request(String method, String path, String contentType) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        request.setContentType(contentType);
        return request;
    }
}
