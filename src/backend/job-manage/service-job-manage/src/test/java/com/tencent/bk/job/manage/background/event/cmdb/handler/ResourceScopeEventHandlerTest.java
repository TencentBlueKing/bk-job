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
