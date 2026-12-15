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

package com.tencent.bk.job.manage.service.host.impl;

import com.tencent.bk.job.common.cc.model.InstanceTopologyDTO;
import com.tencent.bk.job.common.i18n.service.MessageI18nService;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.model.dto.AppResourceScope;
import com.tencent.bk.job.common.model.dto.ApplicationDTO;
import com.tencent.bk.job.common.model.dto.ApplicationHostDTO;
import com.tencent.bk.job.common.model.dto.ResourceScope;
import com.tencent.bk.job.common.util.JobContextUtil;
import com.tencent.bk.job.manage.common.TopologyHelper;
import com.tencent.bk.job.manage.dao.CurrentTenantHostDAO;
import com.tencent.bk.job.manage.dao.HostTopoDAO;
import com.tencent.bk.job.manage.dao.NoTenantHostDAO;
import com.tencent.bk.job.manage.model.web.vo.CcTopologyNodeVO;
import com.tencent.bk.job.manage.service.ApplicationService;
import com.tencent.bk.job.manage.service.cloudarea.BkNetService;
import com.tencent.bk.job.manage.service.host.BizTopoHostService;
import com.tencent.bk.job.manage.service.impl.agent.AgentStatusService;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ScopeTopoHostServiceImplTest {

    private static final String TENANT_ID = "default";
    private static final String USERNAME = "tester";
    private static final Long BIZ_ID = 2L;
    private static final Long APP_ID = 1L;

    private CurrentTenantHostDAO currentTenantHostDAO;
    private HostTopoDAO hostTopoDAO;
    private BkNetService bkNetService;
    private ScopeTopoHostServiceImpl service;

    @BeforeEach
    void setUp() {
        currentTenantHostDAO = mock(CurrentTenantHostDAO.class);
        hostTopoDAO = mock(HostTopoDAO.class);
        bkNetService = mock(BkNetService.class);
        ApplicationService applicationService = mock(ApplicationService.class);
        TopologyHelper topologyHelper = mock(TopologyHelper.class);
        service = new ScopeTopoHostServiceImpl(
            currentTenantHostDAO, mock(NoTenantHostDAO.class), applicationService, hostTopoDAO,
            topologyHelper, mock(AgentStatusService.class), mock(MessageI18nService.class),
            bkNetService, mock(BizTopoHostService.class)
        );
        JobContextUtil.setUser(new User(TENANT_ID, USERNAME, USERNAME));

        ApplicationDTO app = new ApplicationDTO();
        app.setId(APP_ID);
        app.setScope(new ResourceScope("biz", BIZ_ID.toString()));
        when(applicationService.getAppByAppId(APP_ID)).thenReturn(app);
        InstanceTopologyDTO biz = buildNode("biz", BIZ_ID);
        InstanceTopologyDTO set = buildNode("set", 10L);
        set.setChild(Arrays.asList(buildNode("module", 100L), buildNode("module", 101L)));
        biz.setChild(Collections.singletonList(set));
        when(topologyHelper.getTopologyTreeByApplication(app)).thenReturn(biz);
    }

    @AfterEach
    void tearDown() {
        JobContextUtil.unsetContext();
    }

    @Test
    @DisplayName("拓扑计数沿用列表管控区范围，保留异常 Agent，父节点按主机去重")
    void listAppTopologyHostCountTree_filtersCloudAreasAndDeduplicatesHosts() {
        when(bkNetService.getAnyNameMatchedCloudAreaIds(TENANT_ID, null))
            .thenReturn(Arrays.asList(0L, 5L));
        when(currentTenantHostDAO.listHostInfoByBizId(BIZ_ID)).thenReturn(Arrays.asList(
            buildHost(1L, 0L, 2), buildHost(2L, 5L, -2),
            buildHost(3L, -1L, 2), buildHost(4L, 99L, 2)
        ));
        when(hostTopoDAO.listHostIdAndModuleIdByBizId(BIZ_ID)).thenReturn(Arrays.asList(
            Pair.of(1L, 100L), Pair.of(1L, 101L), Pair.of(2L, 101L),
            Pair.of(3L, 100L), Pair.of(4L, 101L)
        ));

        CcTopologyNodeVO tree = service.listAppTopologyHostCountTree(
            USERNAME, new AppResourceScope("biz", BIZ_ID.toString(), APP_ID)
        );

        assertThat(tree.getCount()).isEqualTo(2);
        CcTopologyNodeVO set = tree.getChild().get(0);
        assertThat(set.getCount()).isEqualTo(2);
        assertThat(set.getChild()).extracting(CcTopologyNodeVO::getCount).containsExactly(1, 2);
        assertThat(set.getChild()).allMatch(node -> node.getIpListStatus() == null);
    }

    @Test
    @DisplayName("管控区缓存为空时拓扑数量为零，与主机列表一致")
    void listAppTopologyHostCountTree_emptyCloudAreas() {
        when(bkNetService.getAnyNameMatchedCloudAreaIds(TENANT_ID, null))
            .thenReturn(Collections.emptyList());
        when(currentTenantHostDAO.listHostInfoByBizId(BIZ_ID))
            .thenReturn(Collections.singletonList(buildHost(1L, 0L, 2)));
        when(hostTopoDAO.listHostIdAndModuleIdByBizId(BIZ_ID))
            .thenReturn(Collections.singletonList(Pair.of(1L, 100L)));

        CcTopologyNodeVO tree = service.listAppTopologyHostCountTree(
            USERNAME, new AppResourceScope("biz", BIZ_ID.toString(), APP_ID)
        );

        assertThat(tree.getCount()).isZero();
        CcTopologyNodeVO set = tree.getChild().get(0);
        assertThat(set.getCount()).isZero();
        assertThat(set.getChild()).extracting(CcTopologyNodeVO::getCount).containsExactly(0, 0);
    }

    private InstanceTopologyDTO buildNode(String objectId, Long instanceId) {
        InstanceTopologyDTO node = new InstanceTopologyDTO();
        node.setObjectId(objectId);
        node.setInstanceId(instanceId);
        return node;
    }

    private ApplicationHostDTO buildHost(Long hostId, Long cloudAreaId, Integer agentStatus) {
        ApplicationHostDTO host = new ApplicationHostDTO();
        host.setHostId(hostId);
        host.setCloudAreaId(cloudAreaId);
        host.setGseAgentStatus(agentStatus);
        return host;
    }
}
