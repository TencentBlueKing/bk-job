package com.tencent.bk.job.manage.service.impl.sync;

import com.tencent.bk.job.common.cc.config.CmdbConfig;
import com.tencent.bk.job.common.cc.model.bizset.BizSetInfo;
import com.tencent.bk.job.common.cc.sdk.IBizCmdbClient;
import com.tencent.bk.job.common.cc.sdk.IBizSetCmdbClient;
import com.tencent.bk.job.common.constant.ResourceScopeTypeEnum;
import com.tencent.bk.job.common.model.dto.ApplicationDTO;
import com.tencent.bk.job.common.model.dto.ResourceScope;
import com.tencent.bk.job.manage.dao.ApplicationDAO;
import com.tencent.bk.job.manage.dao.ApplicationHostDAO;
import com.tencent.bk.job.manage.service.ApplicationService;
import com.tencent.bk.job.manage.service.impl.BizSetService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BizSetSyncServiceTest {

    @Test
    void useConfiguredSupplierAccountWhenCreatingAndUpdatingBizSets() {
        CmdbConfig config = new CmdbConfig();
        config.setDefaultSupplierAccount("42");
        ApplicationDAO dao = mock(ApplicationDAO.class);
        ApplicationService apps = mock(ApplicationService.class);
        IBizSetCmdbClient client = mock(IBizSetCmdbClient.class);
        BizSetService bizSets = mock(BizSetService.class);
        BizSetSyncService sync = new BizSetSyncService(dao, mock(ApplicationHostDAO.class), apps,
            mock(IBizCmdbClient.class), client, bizSets, config);
        when(bizSets.isBizSetMigratedToCMDB()).thenReturn(true);
        BizSetInfo added = new BizSetInfo();
        added.setId(1L);
        BizSetInfo existing = new BizSetInfo();
        existing.setId(2L);
        when(client.listAllBizSets()).thenReturn(Arrays.asList(added, existing));
        ApplicationDTO local = new ApplicationDTO();
        local.setId(10L);
        local.setScope(new ResourceScope(ResourceScopeTypeEnum.BIZ_SET, "2"));
        when(dao.listAllBizSetAppsWithDeleted()).thenReturn(Collections.singletonList(local));

        sync.syncBizSetFromCMDB();

        ArgumentCaptor<ApplicationDTO> created = ArgumentCaptor.forClass(ApplicationDTO.class);
        ArgumentCaptor<ApplicationDTO> updated = ArgumentCaptor.forClass(ApplicationDTO.class);
        verify(apps).createApp(created.capture());
        verify(apps).updateApp(updated.capture());
        assertEquals("42", created.getValue().getBkSupplierAccount());
        assertEquals("42", updated.getValue().getBkSupplierAccount());
        assertEquals(10L, updated.getValue().getId());
    }
}
