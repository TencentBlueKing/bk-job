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

package com.tencent.bk.job.file_gateway.api.web;

import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.model.InternalResponse;
import com.tencent.bk.job.common.model.dto.AppResourceScope;
import com.tencent.bk.job.common.model.dto.ResourceScope;
import com.tencent.bk.job.common.service.AppScopeMappingService;
import com.tencent.bk.job.common.util.ApplicationContextRegister;
import com.tencent.bk.job.common.util.I18nUtil;
import com.tencent.bk.job.common.util.JobContextUtil;
import com.tencent.bk.job.file_gateway.auth.FileSourceAuthService;
import com.tencent.bk.job.file_gateway.model.dto.FileSourceDTO;
import com.tencent.bk.job.file_gateway.model.dto.FileSourceTypeDTO;
import com.tencent.bk.job.file_gateway.service.FileSourceService;
import com.tencent.bk.job.manage.api.inner.ServiceApplicationResource;
import com.tencent.bk.job.manage.model.inner.resp.ServiceApplicationDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("文件源业务范围与可用列表")
class WebFileSourceResourceImplTest {

    @Test
    @DisplayName("默认转换通过业务映射服务解析归属业务和共享对象")
    void resolveFileSourceScopes() {
        assertThat(FileSourceDTO.toVO(null)).isNull();
        FileSourceDTO source = new FileSourceDTO();
        source.setAppId(1L);
        source.setStatus(1);
        source.setFileSourceType(new FileSourceTypeDTO());
        source.setSharedAppIdList(List.of(2L));
        AppScopeMappingService mapping = mock(AppScopeMappingService.class);
        ResourceScope target = new ResourceScope("biz_set", "20");
        when(mapping.getScopeByAppId(1L)).thenReturn(new ResourceScope("biz", "10"));
        when(mapping.getScopeByAppIds(List.of(2L))).thenReturn(Map.of(2L, target));
        try (var context = mockStatic(ApplicationContextRegister.class)) {
            context.when(() -> ApplicationContextRegister.getBean(AppScopeMappingService.class)).thenReturn(mapping);
            var item = FileSourceDTO.toVO(source);
            assertThat(item.getScopeId()).isEqualTo("10");
            assertThat(item.getSharedScopeList()).containsExactly(target);
        }
    }

    @Test
    @DisplayName("可用列表按有效归属业务计数和分页，并跳过已归档的共享对象")
    void listAvailableSources() {
        FileSourceService sources = mock(FileSourceService.class);
        FileSourceAuthService auth = mock(FileSourceAuthService.class);
        ServiceApplicationResource apps = mock(ServiceApplicationResource.class);
        WebFileSourceResourceImpl resource = new WebFileSourceResourceImpl(
            sources, auth, mock(AppScopeMappingService.class), apps);
        AppResourceScope scope = new AppResourceScope("biz", "1", 1L);
        ServiceApplicationDTO owner = new ServiceApplicationDTO();
        owner.setId(1L);
        owner.setScopeType("biz");
        owner.setScopeId("1");
        ServiceApplicationDTO sharedOwner = new ServiceApplicationDTO();
        sharedOwner.setId(3L);
        sharedOwner.setScopeType("biz_set");
        sharedOwner.setScopeId("30");
        FileSourceDTO source = new FileSourceDTO();
        source.setId(10);
        source.setAppId(3L);
        source.setStatus(1);
        source.setFileSourceType(new FileSourceTypeDTO());
        // 业务 3 共享给当前业务 1 和已归档业务 2，归档业务不能参与计数、分页或展示。
        source.setPublicFlag(true);
        source.setSharedAppIdList(List.of(1L, 2L));
        Set<Long> activeIds = Set.of(1L, 3L);
        when(sources.countAvailableFileSource(1L, null, null, activeIds)).thenReturn(3);
        when(sources.listAvailableFileSource(1L, null, null, 2, 2, activeIds)).thenReturn(List.of(source));
        AuthResult createPermission = mock(AuthResult.class);
        when(auth.authCreateFileSource(null, scope)).thenReturn(createPermission);
        when(auth.authManageFileSource(isNull(), any(), eq(10), isNull())).thenReturn(createPermission);
        when(auth.authViewFileSource(isNull(), any(), eq(10), isNull())).thenReturn(createPermission);

        try (var context = mockStatic(JobContextUtil.class); var i18n = mockStatic(I18nUtil.class)) {
            var activeApps = InternalResponse.buildSuccessResp(List.of(owner, sharedOwner));
            when(apps.listAppByTenant("default")).thenReturn(activeApps);
            context.when(JobContextUtil::getTenantId).thenReturn("default");
            var page = resource.listAvailableFileSource("user", scope, "biz", "1", null, null, 2, 2).getData();
            assertThat(page.getTotal()).isEqualTo(3L);
            assertThat(page.getData()).hasSize(1);
            var item = page.getData().get(0);
            assertThat(item.getScopeType()).isEqualTo("biz_set");
            assertThat(item.getScopeId()).isEqualTo("30");
            assertThat(item.getSharedScopeList()).hasSize(1);
            assertThat(item.getSharedScopeList().get(0).getId()).isEqualTo("1");
            verify(auth).authViewFileSource(isNull(), any(), eq(10), isNull());
        }
    }
}
