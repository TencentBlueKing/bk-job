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

package com.tencent.bk.job.common.api.esb;

import com.tencent.bk.job.common.esb.model.EsbAppScopeReq;
import com.tencent.bk.job.common.esb.model.EsbJobReq;
import com.tencent.bk.job.common.exception.NotFoundException;
import com.tencent.bk.job.common.iam.exception.PermissionDeniedException;
import com.tencent.bk.job.common.iam.interceptor.AuthAppInterceptor;
import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.iam.service.BusinessAuthService;
import com.tencent.bk.job.common.model.BasicApp;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.model.dto.ResourceScope;
import com.tencent.bk.job.common.service.CommonAppService;
import com.tencent.bk.job.common.util.JobContextUtil;
import com.tencent.bk.job.common.util.json.JsonUtils;
import com.tencent.bk.job.common.web.aspects.EsbAppResourceScopeReqAspect;
import com.tencent.bk.job.common.web.filter.RepeatableReadWriteServletRequestResponseFilter;
import com.tencent.bk.job.common.web.interceptor.BasicAppInterceptor;
import com.tencent.bk.job.common.web.model.RepeatableReadWriteHttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EsbAppResourceScopeReqAspectTest {
    private final CommonAppService apps = mock(CommonAppService.class);
    private final BusinessAuthService auth = mock(BusinessAuthService.class);
    private final AuthAppInterceptor interceptor = new AuthAppInterceptor(auth);
    private final User user = new User("tenant", "user", "user");
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/esb/api/v3/test");
    private final TestController target = new TestController();
    private TestController controller;

    @BeforeEach
    void setUp() {
        JobContextUtil.setRequest(request);
        JobContextUtil.setUser(user);
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(new EsbAppResourceScopeReqAspect(apps));
        controller = factory.getProxy();
    }

    @AfterEach
    void tearDown() {
        JobContextUtil.unsetContext();
    }

    @Test
    void standardJsonPassesThroughFilterAndBothInterceptors() throws Exception {
        request.setServletPath(request.getRequestURI());
        request.setContentType("application/json");
        request.setContent("{\"bk_scope_type\":\"biz\",\"bk_scope_id\":\"2\"}".getBytes(StandardCharsets.UTF_8));
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = new MockHttpServletResponse();
        new RepeatableReadWriteServletRequestResponseFilter().doFilter(request, response, chain);
        RepeatableReadWriteHttpServletRequest wrapped = (RepeatableReadWriteHttpServletRequest) chain.getRequest();
        JobContextUtil.setRequest(wrapped);
        BasicApp app = app("tenant", "biz", "2");
        when(apps.getApp(app.getScope())).thenReturn(app);
        when(apps.getAppIdByScope("biz", "2")).thenReturn(app.getId());
        when(auth.authAccessBusiness(user, app.getAppResourceScope())).thenReturn(AuthResult.pass(user));

        assertThat(new BasicAppInterceptor(apps).preHandle(wrapped, response, controller)).isTrue();
        assertThat(interceptor.preHandle(wrapped, response, controller)).isTrue();
        controller.execute(JsonUtils.fromJson(wrapped.getBody(), EsbAppScopeReq.class));

        assertThat(target.called).isTrue();
        verify(auth).authAccessBusiness(user, app.getAppResourceScope());
    }

    @Test
    void publicRequestDoesNotRequireBusinessAuthorization() {
        preHandle();
        controller.execute(new EsbJobReq());
        assertThat(target.called).isTrue();
        verifyNoInteractions(auth, apps);
    }

    @Test
    void missingScopeAtPreHandleCannotBeFilledLater() {
        preHandle();
        assertDenied(scopeRequest("biz", "2"));
        verifyNoInteractions(auth, apps);
    }

    @Test
    void parsedScopeIsNotProofOfAuthorization() {
        JobContextUtil.setApp(app("tenant", "biz", "2"));
        assertDenied(scopeRequest("biz", "2"));
        verifyNoInteractions(auth, apps);
    }

    @Test
    void crossTenantRequestIsRejectedBeforeIam() {
        JobContextUtil.setApp(app("other", "biz", "2"));
        assertThatThrownBy(this::preHandle).isInstanceOf(NotFoundException.class);
        assertThat(AuthAppInterceptor.getAuthorizedScope()).isNull();
        verifyNoInteractions(auth);
    }

    @Test
    void failedAuthorizationDoesNotRetainPreviousGrant() {
        JobContextUtil.setApp(app("tenant", "biz", "2"));
        when(auth.authAccessBusiness(any(), any())).thenReturn(AuthResult.pass(user), AuthResult.fail(user));
        preHandle();
        assertThatThrownBy(this::preHandle).isInstanceOf(PermissionDeniedException.class);
        assertDenied(scopeRequest("biz", "2"));
    }

    @ParameterizedTest
    @CsvSource({"biz,2,false", "biz,2,true", "biz_set,8000001,true"})
    void acceptsAuthorizedScopeWithoutRepeatingIam(String type, String id, boolean legacy) {
        authorize(type, id);
        EsbAppScopeReq req = new EsbAppScopeReq();
        if (legacy) {
            req.setBizId(Long.valueOf(id));
        } else {
            req = scopeRequest(type, id);
        }
        when(apps.getAppIdByScope(type, id)).thenReturn(42L);
        controller.execute(req);
        assertThat(target.called).isTrue();
        assertThat(req.getAppId()).isEqualTo(42L);
        verify(auth).authAccessBusiness(any(), any());
    }

    @ParameterizedTest
    @CsvSource({"biz,3,42", "biz_set,2,42", "biz,2,43", "biz,2,"})
    void rejectsDifferentScopeOrAppId(String type, String id, Long appId) {
        authorize("biz", "2");
        when(apps.getAppIdByScope(type, id)).thenReturn(appId);
        assertDenied(scopeRequest(type, id));
        verify(auth).authAccessBusiness(any(), any());
    }

    private void assertDenied(EsbAppScopeReq req) {
        assertThatThrownBy(() -> controller.execute(req)).isInstanceOf(PermissionDeniedException.class);
        assertThat(target.called).isFalse();
    }

    private void authorize(String type, String id) {
        JobContextUtil.setApp(app("tenant", type, id));
        when(auth.authAccessBusiness(any(), any())).thenReturn(AuthResult.pass(user));
        preHandle();
    }

    private BasicApp app(String tenant, String type, String id) {
        BasicApp app = new BasicApp();
        app.setId(42L);
        app.setScope(new ResourceScope(type, id));
        app.setTenantId(tenant);
        return app;
    }

    private void preHandle() {
        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), controller)).isTrue();
    }

    private EsbAppScopeReq scopeRequest(String type, String id) {
        EsbAppScopeReq req = new EsbAppScopeReq();
        req.setScopeType(type);
        req.setScopeId(id);
        return req;
    }

    // 放在 api.esb 包中，让真实的切点表达式匹配测试 Controller。
    static class TestController {
        private boolean called;

        public void execute(EsbJobReq req) {
            called = true;
        }
    }
}
