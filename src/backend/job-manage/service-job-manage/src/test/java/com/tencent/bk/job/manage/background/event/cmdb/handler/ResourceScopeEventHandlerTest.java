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

package com.tencent.bk.job.manage.background.event.cmdb.handler;

import com.tencent.bk.job.common.cc.config.CmdbConfig;
import com.tencent.bk.job.common.cc.model.req.ResourceWatchReq;
import com.tencent.bk.job.common.cc.model.result.BizEventDetail;
import com.tencent.bk.job.common.cc.model.result.BizSetEventDetail;
import com.tencent.bk.job.common.cc.model.result.ResourceEvent;
import com.tencent.bk.job.common.model.dto.ApplicationDTO;
import com.tencent.bk.job.manage.background.event.cmdb.handler.factory.EventHandlerFactory;
import com.tencent.bk.job.manage.service.ApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResourceScopeEventHandlerTest {
    @Mock
    private ApplicationService applicationService;
    @Mock
    private CmdbConfig cmdbConfig;
    @InjectMocks
    private EventHandlerFactory factory;

    @BeforeEach
    void setUp() {
        when(cmdbConfig.getDefaultSupplierAccount()).thenReturn("42");
    }

    @Test
    void createBizWithTenantAndLocalSupplierAccount() {
        BizEventDetail detail = new BizEventDetail();
        detail.setBizId(2L);
        ResourceEvent<BizEventDetail> event = new ResourceEvent<>();
        event.setEventType(ResourceWatchReq.EVENT_TYPE_CREATE);
        event.setDetail(detail);

        factory.getOrCreateBizEventHandler("tenant").handleEvent(event);

        ArgumentCaptor<ApplicationDTO> app = ArgumentCaptor.forClass(ApplicationDTO.class);
        verify(applicationService).createApp(app.capture());
        assertEquals("tenant", app.getValue().getTenantId());
        assertEquals("42", app.getValue().getBkSupplierAccount());
    }

    @Test
    void updateBizSetWithLocalSupplierAccount() {
        ApplicationDTO oldApp = new ApplicationDTO();
        oldApp.setBkSupplierAccount("old");
        when(applicationService.getAppByScopeIncludingDeleted(any())).thenReturn(oldApp);
        BizSetEventDetail detail = new BizSetEventDetail();
        detail.setBizSetId(3L);
        detail.setBizSetName("new name");
        ResourceEvent<BizSetEventDetail> event = new ResourceEvent<>();
        event.setEventType(ResourceWatchReq.EVENT_TYPE_UPDATE);
        event.setDetail(detail);

        factory.getOrCreateBizSetEventHandler("tenant").handleEvent(event);

        verify(applicationService).updateApp(oldApp);
        assertEquals("new name", oldApp.getName());
        assertEquals("42", oldApp.getBkSupplierAccount());
    }
}
