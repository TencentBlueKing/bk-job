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

package com.tencent.bk.job.common.web.config;

import com.tencent.bk.job.common.jwt.JwtManager;
import com.tencent.bk.job.common.paas.user.UserLocalCache;
import com.tencent.bk.job.common.security.annotation.ConditionalOnSecurityEnabled;
import com.tencent.bk.job.common.service.SpringProfile;
import com.tencent.bk.job.common.web.interceptor.ControllerInfoInterceptor;
import com.tencent.bk.job.common.web.interceptor.EsbApiLogInterceptor;
import com.tencent.bk.job.common.web.interceptor.IamV4CallbackInterceptor;
import com.tencent.bk.job.common.web.interceptor.JobCommonInterceptor;
import com.tencent.bk.job.common.web.interceptor.ServiceSecurityInterceptor;
import lombok.extern.slf4j.Slf4j;
import io.micrometer.tracing.Tracer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


/**
 * 拦截器 AutoConfiguration
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
public class WebInterceptorAutoConfiguration {
    @Bean
    public JobCommonInterceptor jobCommonInterceptor(Tracer tracer, UserLocalCache userLocalCache) {
        return new JobCommonInterceptor(tracer, userLocalCache);
    }

    @Bean
    public EsbApiLogInterceptor esbApiLogInterceptor() {
        return new EsbApiLogInterceptor();
    }

    @Bean
    public ControllerInfoInterceptor controllerInfoInterceptor() {
        return new ControllerInfoInterceptor();
    }

    @Bean
    public IamV4CallbackInterceptor iamV4CallbackInterceptor(JwtManager jwtManager) {
        return new IamV4CallbackInterceptor(jwtManager);
    }

    @ConditionalOnSecurityEnabled
    @Bean
    public ServiceSecurityInterceptor serviceSecurityInterceptor(JwtManager jwtManager, SpringProfile springProfile) {
        log.info("ServiceSecurityInterceptor inited");
        return new ServiceSecurityInterceptor(jwtManager, springProfile);
    }
}
