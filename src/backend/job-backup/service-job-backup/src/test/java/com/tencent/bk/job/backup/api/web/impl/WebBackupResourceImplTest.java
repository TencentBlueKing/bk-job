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

package com.tencent.bk.job.backup.api.web.impl;

import com.tencent.bk.job.backup.auth.ExportAuthService;
import com.tencent.bk.job.backup.constant.SecretHandlerEnum;
import com.tencent.bk.job.backup.executor.ExportJobExecutor;
import com.tencent.bk.job.backup.model.dto.BackupTemplateInfoDTO;
import com.tencent.bk.job.backup.model.req.ExportRequest;
import com.tencent.bk.job.backup.model.web.BackupTemplateInfoVO;
import com.tencent.bk.job.backup.service.ExportJobService;
import com.tencent.bk.job.common.iam.exception.PermissionDeniedException;
import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.model.dto.AppResourceScope;
import com.tencent.bk.job.common.util.JobContextUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("作业导出入口")
class WebBackupResourceImplTest {

    @Mock
    private ExportAuthService exportAuthService;
    @Mock
    private ExportJobService exportJobService;
    @Mock
    private ExportJobExecutor exportJobExecutor;

    @InjectMocks
    private WebBackupResourceImpl resource;

    @AfterEach
    void tearDown() {
        JobContextUtil.unsetContext();
    }

    @Test
    @DisplayName("提交导出时按当前用户和所选方案鉴权，拒绝后不创建任务也不启动后台导出")
    void testStartExportPermissionDenied() {
        User user = new User("tenant-a", "tester", "测试用户");
        JobContextUtil.setUser(user);
        AppResourceScope scope = new AppResourceScope("biz", "10", 20L);
        BackupTemplateInfoVO template = new BackupTemplateInfoVO();
        template.setId(1L);
        template.setPlanId(List.of(11L));
        template.setExportAll(0);
        ExportRequest request = new ExportRequest();
        request.setPackageName("backup");
        request.setExpireTime(0L);
        request.setSecretHandler(SecretHandlerEnum.SAVE_NULL.getType());
        request.setTemplateInfo(List.of(template));

        BackupTemplateInfoDTO expected = new BackupTemplateInfoDTO();
        expected.setId(1L);
        expected.setPlanId(List.of(11L));
        expected.setExportAll(false);
        PermissionDeniedException denied = new PermissionDeniedException(AuthResult.fail(user));
        doThrow(denied).when(exportAuthService).authExport(user, scope, List.of(expected));

        assertThatThrownBy(() -> resource.startExport(user.getUsername(), scope, "biz", "10", request))
            .isSameAs(denied);
        verifyNoInteractions(exportJobService, exportJobExecutor);
    }
}
