package com.tencent.bk.job.manage.service.impl.sync;

import com.tencent.bk.job.common.cc.config.CmdbConfig;
import com.tencent.bk.job.common.cc.model.req.ResourceWatchReq;
import com.tencent.bk.job.common.cc.model.result.BizEventDetail;
import com.tencent.bk.job.common.cc.model.result.BizSetEventDetail;
import com.tencent.bk.job.common.cc.model.result.ResourceEvent;
import com.tencent.bk.job.common.model.dto.ApplicationDTO;
import com.tencent.bk.job.manage.service.ApplicationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BizEventWatcherTest {
    private final ApplicationService apps = mock(ApplicationService.class);
    private final CmdbConfig config = new CmdbConfig();

    @Test
    void useConfiguredAccountForBizEvents() {
        config.setDefaultSupplierAccount("42");
        BizEventWatcher watcher = new BizEventWatcher(null, null, null, null, apps, config);
        BizEventDetail detail = new BizEventDetail();
        detail.setBizId(2L);
        ResourceEvent<BizEventDetail> event = new ResourceEvent<>();
        event.setDetail(detail);
        event.setEventType(ResourceWatchReq.EVENT_TYPE_CREATE);
        watcher.handleEvent(event);
        ArgumentCaptor<ApplicationDTO> created = ArgumentCaptor.forClass(ApplicationDTO.class);
        verify(apps).createApp(created.capture());
        assertEquals("42", created.getValue().getBkSupplierAccount());

        ApplicationDTO existing = new ApplicationDTO();
        when(apps.getAppByScope(any())).thenReturn(existing);
        event.setEventType(ResourceWatchReq.EVENT_TYPE_UPDATE);
        watcher.handleEvent(event);
        verify(apps).updateApp(existing);
        assertEquals("42", existing.getBkSupplierAccount());
    }

    @Test
    void useConfiguredAccountForBizSetEvents() {
        config.setDefaultSupplierAccount("42");
        BizSetEventWatcher watcher = new BizSetEventWatcher(null, null, null, apps, null, null, config);
        BizSetEventDetail detail = new BizSetEventDetail();
        detail.setBizSetId(3L);
        ResourceEvent<BizSetEventDetail> event = new ResourceEvent<>();
        event.setDetail(detail);
        event.setEventType(ResourceWatchReq.EVENT_TYPE_CREATE);
        watcher.handleEvent(event);
        ArgumentCaptor<ApplicationDTO> created = ArgumentCaptor.forClass(ApplicationDTO.class);
        verify(apps).createApp(created.capture());
        assertEquals("42", created.getValue().getBkSupplierAccount());

        ApplicationDTO existing = new ApplicationDTO();
        when(apps.getAppByScopeIncludingDeleted(any())).thenReturn(existing);
        event.setEventType(ResourceWatchReq.EVENT_TYPE_UPDATE);
        watcher.handleEvent(event);
        verify(apps).updateApp(existing);
        assertEquals("42", existing.getBkSupplierAccount());
    }
}
