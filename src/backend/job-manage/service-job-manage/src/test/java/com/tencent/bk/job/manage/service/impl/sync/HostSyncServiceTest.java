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

package com.tencent.bk.job.manage.service.impl.sync;

import com.tencent.bk.job.common.cc.model.result.HostProp;
import com.tencent.bk.job.common.cc.model.result.HostWithModules;
import com.tencent.bk.job.common.cc.sdk.BizCmdbClient;
import com.tencent.bk.job.common.constant.ResourceScopeTypeEnum;
import com.tencent.bk.job.common.model.dto.ApplicationDTO;
import com.tencent.bk.job.common.model.dto.ApplicationHostDTO;
import com.tencent.bk.job.common.model.dto.BasicHostDTO;
import com.tencent.bk.job.common.model.dto.ResourceScope;
import com.tencent.bk.job.manage.dao.ApplicationHostDAO;
import com.tencent.bk.job.manage.dao.HostTopoDAO;
import com.tencent.bk.job.manage.service.host.HostService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HostSyncServiceTest {

    private static final long LAST_TIME = 1704067200000L; // 2024-01-01T00:00:00Z
    private final ApplicationHostDAO hostDAO = mock(ApplicationHostDAO.class);
    private final HostService hostService = mock(HostService.class);
    private final BizCmdbClient cmdbClient = mock(BizCmdbClient.class);
    private final HostSyncService syncService = new HostSyncService(
        mock(AppHostsUpdateHelper.class), hostDAO, mock(HostTopoDAO.class), hostService, cmdbClient
    );

    @Test
    @DisplayName("全量同步只更新本地较旧或时间戳相同且管控区变化的主机")
    void syncCloudAreaChanges() {
        when(hostDAO.listBasicHostInfo(new HashSet<>(Arrays.asList(1L, 2L, 3L, 4L, 5L))))
            .thenReturn(Arrays.asList(
                new BasicHostDTO(1L, LAST_TIME, 90000001L),
                new BasicHostDTO(2L, LAST_TIME, 90000001L),
                new BasicHostDTO(3L, LAST_TIME + 1, 90000001L),
                new BasicHostDTO(4L, LAST_TIME - 1, 0L),
                new BasicHostDTO(5L, LAST_TIME, 0L)
            ));
        when(cmdbClient.getHostRelationsByTopology(eq(2L), anyList())).thenReturn(Arrays.asList(
            host(1L, -1L), host(2L, 90000001L), host(3L, -1L), host(4L, 0L), host(5L, null)
        ));

        assertThat(syncService.syncBizHostsAtOnce(biz())).isNotNull();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ApplicationHostDTO>> updates = ArgumentCaptor.forClass(List.class);
        verify(hostService).batchUpdateHostsBeforeLastTime(updates.capture());
        assertThat(updates.getValue()).extracting(ApplicationHostDTO::getHostId).containsExactly(1L, 4L);
        assertThat(updates.getValue().get(0).getCloudIp()).isEqualTo("-1:10.0.0.1");
    }

    @Test
    @DisplayName("批量更新失败时，逐条修复未分配管控区")
    void retryCloudAreaChangeIndividually() {
        when(hostDAO.listBasicHostInfo(Collections.singleton(1L)))
            .thenReturn(Collections.singletonList(new BasicHostDTO(1L, LAST_TIME, 90000001L)));
        when(cmdbClient.getHostRelationsByTopology(eq(2L), anyList()))
            .thenReturn(Collections.singletonList(host(1L, -1L)));
        when(hostService.batchUpdateHostsBeforeLastTime(anyList())).thenThrow(new RuntimeException("batch failed"));

        assertThat(syncService.syncBizHostsAtOnce(biz())).isNotNull();

        ArgumentCaptor<ApplicationHostDTO> update = ArgumentCaptor.forClass(ApplicationHostDTO.class);
        verify(hostService).updateHostAttrsBeforeLastTime(update.capture());
        assertThat(update.getValue().getCloudAreaId()).isEqualTo(-1L);
        assertThat(update.getValue().getLastTime()).isEqualTo(LAST_TIME);
    }

    private ApplicationDTO biz() {
        ApplicationDTO biz = new ApplicationDTO();
        biz.setScope(new ResourceScope(ResourceScopeTypeEnum.BIZ, "2"));
        return biz;
    }

    private HostWithModules host(Long hostId, Long cloudAreaId) {
        HostProp host = new HostProp();
        host.setHostId(hostId);
        host.setIp("10.0.0." + hostId);
        host.setCloudAreaId(cloudAreaId);
        host.setLastTime("2024-01-01T00:00:00Z");
        HostWithModules result = new HostWithModules();
        result.setHost(host);
        result.setModules(Collections.emptyList());
        return result;
    }
}
