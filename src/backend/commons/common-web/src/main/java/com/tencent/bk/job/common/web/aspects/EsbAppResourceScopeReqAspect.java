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

package com.tencent.bk.job.common.web.aspects;

import com.tencent.bk.job.common.esb.model.EsbAppScopeReq;
import com.tencent.bk.job.common.iam.exception.PermissionDeniedException;
import com.tencent.bk.job.common.iam.interceptor.AuthAppInterceptor;
import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.model.dto.AppResourceScope;
import com.tencent.bk.job.common.service.AppScopeMappingService;
import com.tencent.bk.job.common.util.JobContextUtil;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;

/**
 * 执行ESB Controller之前，对AppResourceScope中的数据进行转换与填充
 */
@Aspect
@Slf4j
public class EsbAppResourceScopeReqAspect {
    private final AppScopeMappingService appScopeMappingService;

    public EsbAppResourceScopeReqAspect(AppScopeMappingService appScopeMappingService) {
        this.appScopeMappingService = appScopeMappingService;
    }

    @Before("within(com.tencent.bk.job..*) && execution(* com.tencent.bk.job.*.api.esb..*.*(..)))")
    public void handleAppScopeReq(JoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        for (Object arg : args) {
            if (arg instanceof EsbAppScopeReq req) {
                AppResourceScope authorizedScope = AuthAppInterceptor.getAuthorizedScope();
                if (authorizedScope == null) {
                    log.warn("Missing ESB business authorization, username: {}, scopeType: {}, scopeId: {}, bizId: {}",
                        JobContextUtil.getUsername(), req.getScopeType(), req.getScopeId(), req.getBizId());
                    throw new PermissionDeniedException(AuthResult.fail(JobContextUtil.getUser()));
                }
                req.fillAppResourceScope(appScopeMappingService);
                // ResourceScope.equals 只比较范围类型和 ID，还需要校验映射后的 JOB 业务 ID。
                if (req.getAppId() == null || !req.getAppId().equals(authorizedScope.getAppId())
                    || !authorizedScope.equals(req.getAppResourceScope())) {
                    log.warn("ESB business scope mismatch, username: {}, authorizedScope: {}, "
                            + "requested scopeType: {}, scopeId: {}, appId: {}",
                        JobContextUtil.getUsername(), authorizedScope, req.getScopeType(), req.getScopeId(),
                        req.getAppId());
                    throw new PermissionDeniedException(AuthResult.fail(JobContextUtil.getUser()));
                }
            }
        }
    }
}
