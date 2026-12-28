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

package com.tencent.bk.job.common.cc.sdk;

import com.tencent.bk.job.common.cc.config.CmdbConfig;
import com.tencent.bk.job.common.cc.model.BusinessInfoDTO;
import com.tencent.bk.job.common.cc.model.CcHostInfoDTO;
import com.tencent.bk.job.common.cc.model.DynamicGroupHostPropDTO;
import com.tencent.bk.job.common.cc.model.bizset.SearchBizSetReq;
import com.tencent.bk.job.common.cc.model.bizset.SearchBizSetResp;
import com.tencent.bk.job.common.cc.model.req.ExecuteDynamicGroupReq;
import com.tencent.bk.job.common.cc.model.req.GetAppReq;
import com.tencent.bk.job.common.cc.model.req.ListKubeContainerByTopoReq;
import com.tencent.bk.job.common.cc.model.req.Page;
import com.tencent.bk.job.common.cc.model.req.ResourceWatchReq;
import com.tencent.bk.job.common.cc.model.response.CountInfo;
import com.tencent.bk.job.common.cc.model.result.BaseCcSearchResult;
import com.tencent.bk.job.common.cc.model.result.BizEventDetail;
import com.tencent.bk.job.common.cc.model.result.BizSetEventDetail;
import com.tencent.bk.job.common.cc.model.result.ExecuteDynamicGroupHostResult;
import com.tencent.bk.job.common.cc.model.result.GetBizInternalModuleResult;
import com.tencent.bk.job.common.cc.model.result.HostBizRelationDTO;
import com.tencent.bk.job.common.cc.model.result.SearchAppResult;
import com.tencent.bk.job.common.cc.model.tenantset.ListTenantSetReq;
import com.tencent.bk.job.common.constant.TenantIdConstants;
import com.tencent.bk.job.common.esb.model.EsbResp;
import com.tencent.bk.job.common.model.dto.ApplicationDTO;
import com.tencent.bk.job.common.util.json.JsonUtils;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class BizCmdbClientTest {
    private final BizCmdbClient client = mock(BizCmdbClient.class, CALLS_REAL_METHODS);
    private final BizSetCmdbClient bizSetClient = mock(BizSetCmdbClient.class, CALLS_REAL_METHODS);

    @Test
    void keepDynamicGroupHostsWithUnassignedCloudArea() {
        ExecuteDynamicGroupHostResult result = new ExecuteDynamicGroupHostResult();
        result.setInfo(List.of(host(1L, -1L), host(2L, 90000001L), host(3L, 0L), host(4L, null), host(null, 0L)));
        EsbResp<ExecuteDynamicGroupHostResult> response = new EsbResp<>();
        response.setResult(true);
        response.setData(result);
        doReturn(response).when(client).requestCmdbApi(
            eq("tenant"), any(), eq(BaseCmdbClient.EXECUTE_DYNAMIC_GROUP), any(), isNull(),
            any(ExecuteDynamicGroupReq.class), any());

        List<DynamicGroupHostPropDTO> hosts = client.getDynamicGroupIp("tenant", 2L, "group");

        assertEquals(List.of(1L, 2L, 3L), hosts.stream().map(DynamicGroupHostPropDTO::getId).toList());
        assertEquals(-1L, hosts.get(0).getCloudIdList().get(0).getInstanceId());
        assertEquals(90000001L, hosts.get(1).getCloudIdList().get(0).getInstanceId());
    }

    private CcHostInfoDTO host(Long hostId, Long cloudId) {
        CcHostInfoDTO host = new CcHostInfoDTO();
        host.setHostId(hostId);
        host.setCloudId(cloudId);
        return host;
    }

    @Test
    void useConfiguredAccountForBusinessPathAndLocalAppOnly() {
        ReflectionTestUtils.setField(client, "cmdbSupplierAccount", "42");
        BusinessInfoDTO biz = new BusinessInfoDTO();
        biz.setBizId(2L);
        SearchAppResult result = new SearchAppResult();
        result.setInfo(List.of(biz));
        EsbResp<SearchAppResult> response = new EsbResp<>();
        response.setData(result);
        doReturn(response).when(client).requestCmdbApi(
            eq("tenant"), any(), eq(BaseCmdbClient.SEARCH_BUSINESS), eq("/api/v3/biz/search/42"),
            isNull(), any(GetAppReq.class), any());

        ApplicationDTO app = client.getAllBizApps("tenant").get(0);
        assertEquals("tenant", app.getTenantId());
        assertEquals("42", app.getBkSupplierAccount());
        assertEquals("42", client.listBizAppByIds("tenant", List.of(2L)).get(0).getBkSupplierAccount());
        ArgumentCaptor<GetAppReq> requests = ArgumentCaptor.forClass(GetAppReq.class);
        verify(client, times(2)).requestCmdbApi(
            any(), any(), eq(BaseCmdbClient.SEARCH_BUSINESS), any(), isNull(), requests.capture(), any());
        requests.getAllValues().forEach(req -> assertFalse(JsonUtils.toJson(req).contains("bk_supplier_account")));
    }

    @Test
    void keepInternalModulePathButOmitAccountFromQuery() {
        ReflectionTestUtils.setField(client, "cmdbSupplierAccount", "42");
        EsbResp<GetBizInternalModuleResult> response = new EsbResp<>();
        response.setData(new GetBizInternalModuleResult());
        doReturn(response).when(client).requestCmdbApi(
            eq("tenant"), any(), eq(BaseCmdbClient.GET_BIZ_INTERNAL_MODULE), any(), any(), isNull(), any());

        client.getBizInternalModuleFromCMDB("tenant", 2L);

        verify(client).requestCmdbApi(eq("tenant"), any(), eq(BaseCmdbClient.GET_BIZ_INTERNAL_MODULE),
            eq("/api/v3/topo/internal/42/2"), eq("?bk_biz_id=2"), isNull(), any());
    }

    @Test
    void defaultToZeroWhenSupplierAccountIsEmpty() {
        CmdbConfig config = new CmdbConfig();
        assertEquals("0", config.getDefaultSupplierAccount());
        config.setDefaultSupplierAccount("");
        assertEquals("0", config.getDefaultSupplierAccount());
    }

    @Test
    void doNotRequestSupplierAccountAsBizRole() {
        assertTrue(client.listUsersByRole("tenant", 2L, "bk_supplier_account").isEmpty());
        verify(client, never()).requestCmdbApi(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void omitSupplierAccountFromBizSetCountAndFields() {
        EsbResp<SearchBizSetResp> response = new EsbResp<>();
        response.setResult(true);
        response.setData(new SearchBizSetResp());
        doReturn(response).when(bizSetClient).requestCmdbApi(
            eq("tenant"), any(), eq(BaseCmdbClient.SEARCH_BUSINESS_SET), any(), isNull(), any(), any());

        bizSetClient.searchBizSetCount("tenant");

        ArgumentCaptor<SearchBizSetReq> request = ArgumentCaptor.forClass(SearchBizSetReq.class);
        verify(bizSetClient).requestCmdbApi(any(), any(), any(), any(), isNull(), request.capture(), any());
        assertTrue(request.getValue().getFields().contains("bk_biz_set_id"));
        assertFalse(JsonUtils.toJson(request.getValue()).contains("bk_supplier_account"));
    }

    @Test
    void omitSupplierAccountFromTenantSetCountAndPages() {
        TenantSetCmdbClient api = mock(TenantSetCmdbClient.class, CALLS_REAL_METHODS);
        EsbResp<CountInfo<?>> response = new EsbResp<>();
        response.setResult(true);
        response.setData(new CountInfo<>(501, List.of()));
        doReturn(response).when(api).requestCmdbApi(eq(TenantIdConstants.SYSTEM_TENANT_ID), any(),
            eq(BaseCmdbClient.LIST_TENANT_SET), any(), isNull(), any(ListTenantSetReq.class), any());

        api.listAllTenantSet();

        ArgumentCaptor<ListTenantSetReq> requests = ArgumentCaptor.forClass(ListTenantSetReq.class);
        verify(api, times(3)).requestCmdbApi(any(), any(), any(), any(), isNull(), requests.capture(), any());
        requests.getAllValues().forEach(req -> assertFalse(JsonUtils.toJson(req).contains("bk_supplier_account")));
    }

    @Test
    void ignoreSupplierAccountInLegacyCmdbResponses() {
        HostBizRelationDTO relation = JsonUtils.fromJson(
            "{\"bk_host_id\":1,\"bk_biz_id\":2,\"bk_supplier_account\":\"legacy\"}", HostBizRelationDTO.class);
        BizEventDetail biz = JsonUtils.fromJson(
            "{\"bk_biz_id\":2,\"bk_supplier_account\":\"legacy\"}", BizEventDetail.class);
        BizSetEventDetail bizSet = JsonUtils.fromJson(
            "{\"bk_biz_set_id\":3,\"bk_supplier_account\":\"legacy\"}", BizSetEventDetail.class);

        assertEquals(1L, relation.getHostId());
        assertEquals(2L, relation.getBizId());
        assertEquals(2L, biz.getBizId());
        assertEquals(3L, bizSet.getBizSetId());
        for (Object detail : List.of(relation, biz, bizSet)) {
            assertFalse(JsonUtils.toJson(detail).contains("bk_supplier_account"));
        }
    }

    @Test
    void omitSupplierAccountFromWatchRequestsAndFields() {
        EsbResp<?> response = new EsbResp<>();
        response.setResult(true);
        for (BaseCmdbClient api : List.of(client, bizSetClient)) {
            doReturn(null).when(api).longRetryableHttpHelper();
            doReturn(response).when(api).requestCmdbApi(eq("tenant"), any(), eq(BaseCmdbClient.RESOURCE_WATCH),
                any(), isNull(), any(ResourceWatchReq.class), any(), any());
        }

        client.getBizEvents("tenant", 1L, null);
        bizSetClient.getBizSetEvents("tenant", null, "cursor");

        assertWatchRequest(client, "bk_biz_id");
        assertWatchRequest(bizSetClient, "bk_biz_set_id");
    }

    private void assertWatchRequest(BaseCmdbClient api, String idField) {
        ArgumentCaptor<ResourceWatchReq> request = ArgumentCaptor.forClass(ResourceWatchReq.class);
        verify(api).requestCmdbApi(any(), any(), any(), any(), isNull(), request.capture(), any(), any());
        assertTrue(request.getValue().getFields().contains(idField));
        assertFalse(JsonUtils.toJson(request.getValue()).contains("bk_supplier_account"));
    }

    @Test
    void omitCallerSuppliedAccountFromContainerCountAndPage() {
        ListKubeContainerByTopoReq req = new ListKubeContainerByTopoReq();
        req.setBkSupplierAccount("42");
        req.setPage(new Page(0, 10));
        EsbResp<BaseCcSearchResult<?>> response = new EsbResp<>();
        response.setData(new BaseCcSearchResult<>());
        // 计数和数据查询复用同一个请求对象，在每次发送时检查报文。
        doAnswer(invocation -> {
            ListKubeContainerByTopoReq page = invocation.getArgument(4);
            assertFalse(JsonUtils.toJson(page).contains("bk_supplier_account"));
            return response;
        }).when(client).requestCmdbApiUseContextTenantId(
            any(), eq(BaseCmdbClient.LIST_KUBE_CONTAINER_BY_TOPO), any(), isNull(), any(), any());

        client.listPageKubeContainerByTopo(req);

        verify(client, times(2)).requestCmdbApiUseContextTenantId(
            any(), eq(BaseCmdbClient.LIST_KUBE_CONTAINER_BY_TOPO), any(), isNull(), any(), any());
    }
}
