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

package com.tencent.bk.job.crontab.service.impl;

import com.tencent.bk.audit.context.ActionAuditContext;
import com.tencent.bk.job.common.constant.TaskVariableTypeEnum;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.crontab.auth.CronAuthService;
import com.tencent.bk.job.crontab.dao.CronJobDAO;
import com.tencent.bk.job.crontab.model.BatchUpdateCronJobReq;
import com.tencent.bk.job.crontab.model.CronJobCreateUpdateReq;
import com.tencent.bk.job.crontab.model.CronJobVariableVO;
import com.tencent.bk.job.crontab.model.dto.CronJobInfoDTO;
import com.tencent.bk.job.crontab.model.dto.NeedScheduleCronInfo;
import com.tencent.bk.job.crontab.service.ExecuteTaskService;
import com.tencent.bk.job.crontab.service.QuartzService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BatchCronJobServiceImplTest {

    @Test
    @DisplayName("同步方案时忽略页面辅助信息，按启停状态分别刷新调度")
    void batchUpdateVariableAndEnable() {
        CronJobDAO dao = mock(CronJobDAO.class);
        ExecuteTaskService executeTaskService = mock(ExecuteTaskService.class);
        BatchCronJobServiceImpl service = new BatchCronJobServiceImpl(
            dao, mock(CronAuthService.class), executeTaskService, mock(QuartzService.class));
        User user = new User("tenant-1", "operator", "operator");
        CronJobInfoDTO first = new CronJobInfoDTO();
        first.setName("original");
        first.setTaskPlanId(100L);
        when(dao.getCronJobById(2L, 1L)).thenReturn(first);
        when(dao.getCronJobById(2L, 3L)).thenReturn(new CronJobInfoDTO());
        when(dao.updateVariableAndEnableById(any())).thenReturn(true);

        CronJobVariableVO variable = new CronJobVariableVO();
        variable.setType(TaskVariableTypeEnum.STRING.getType());
        variable.setValue("new-value");
        CronJobCreateUpdateReq enable = new CronJobCreateUpdateReq();
        enable.setId(1L);
        enable.setName("display-name");
        enable.setTaskPlanId(200L);
        enable.setVariableValue(List.of(variable));
        enable.setEnable(true);
        CronJobCreateUpdateReq disable = new CronJobCreateUpdateReq();
        disable.setId(3L);
        disable.setEnable(false);
        BatchUpdateCronJobReq request = new BatchUpdateCronJobReq();
        request.setCronJobInfoList(List.of(enable, disable));

        ActionAuditContext audit = mock(ActionAuditContext.class);
        try (var mocked = mockStatic(ActionAuditContext.class)) {
            mocked.when(ActionAuditContext::current).thenReturn(audit);
            NeedScheduleCronInfo result = service.batchUpdateCronJob(user, 2L, request);
            assertThat(result.getNeedAddCronIdList()).containsExactly(1L);
            assertThat(result.getNeedDeleteCronIdList()).containsExactly(3L);
        }
        verify(executeTaskService).authExecuteTask(eq(2L), eq(100L), eq(1L), eq("original"), any(), eq("operator"));
        verify(audit).addInstanceInfo("1", "original", first, first);
        verify(dao, never()).updateCronJobById(any());
        ArgumentCaptor<CronJobInfoDTO> updates = ArgumentCaptor.forClass(CronJobInfoDTO.class);
        verify(dao, times(2)).updateVariableAndEnableById(updates.capture());
        CronJobInfoDTO update = updates.getAllValues().get(0);
        assertThat(update.getId()).isEqualTo(1L);
        assertThat(update.getAppId()).isEqualTo(2L);
        assertThat(update.getLastModifyUser()).isEqualTo("operator");
        assertThat(update.getLastModifyTime()).isNotNull();
        assertThat(update.getName()).isNull();
        assertThat(update.getTaskPlanId()).isNull();
        assertThat(update.getVariableValue().get(0).getValue()).isEqualTo("new-value");
        assertThat(update.getEnable()).isTrue();
        assertThat(updates.getAllValues().get(1).getEnable()).isFalse();
    }
}
