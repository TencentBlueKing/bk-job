package com.tencent.bk.job.common.cc.sdk;

import com.tencent.bk.job.common.cc.config.CmdbConfig;
import com.tencent.bk.job.common.cc.model.BusinessInfoDTO;
import com.tencent.bk.job.common.cc.model.bizset.SearchBizSetReq;
import com.tencent.bk.job.common.cc.model.bizset.SearchBizSetResp;
import com.tencent.bk.job.common.cc.model.req.GetAppReq;
import com.tencent.bk.job.common.cc.model.req.ListKubeContainerByTopoReq;
import com.tencent.bk.job.common.cc.model.req.Page;
import com.tencent.bk.job.common.cc.model.req.ResourceWatchReq;
import com.tencent.bk.job.common.cc.model.result.BaseCcSearchResult;
import com.tencent.bk.job.common.cc.model.result.SearchAppResult;
import com.tencent.bk.job.common.esb.model.EsbResp;
import com.tencent.bk.job.common.util.json.JsonUtils;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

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
    void useConfiguredSupplierAccountLocallyOnly() {
        CmdbConfig config = new CmdbConfig();
        config.setDefaultSupplierAccount("42");
        ReflectionTestUtils.setField(client, "cmdbConfig", config);
        BusinessInfoDTO biz = new BusinessInfoDTO();
        biz.setBizId(2L);
        biz.setDefaultApp(0);
        SearchAppResult result = new SearchAppResult();
        result.setInfo(Collections.singletonList(biz));
        EsbResp<SearchAppResult> response = new EsbResp<>();
        response.setData(result);
        doReturn(response).when(client).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.SEARCH_BUSINESS), isNull(), any(GetAppReq.class), any());

        assertEquals("42", client.getAllBizApps().get(0).getBkSupplierAccount());
        assertEquals("42", client.getBizAppById(2L).getBkSupplierAccount());
        assertEquals("42", client.ListBizAppByIds(Collections.singletonList(2L)).get(0).getBkSupplierAccount());
        ArgumentCaptor<GetAppReq> requests = ArgumentCaptor.forClass(GetAppReq.class);
        verify(client, times(3)).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.SEARCH_BUSINESS), isNull(), requests.capture(), any());
        requests.getAllValues().forEach(req -> assertFalse(JsonUtils.toJson(req).contains("bk_supplier_account")));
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
        assertTrue(client.listUsersByRole(2L, "bk_supplier_account").isEmpty());
        verify(client, never()).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.SEARCH_BUSINESS), isNull(), any(), any());
    }

    @Test
    void omitSupplierAccountFromBizSetCountAndFields() {
        EsbResp<SearchBizSetResp> response = new EsbResp<>();
        response.setResult(true);
        response.setData(new SearchBizSetResp());
        doReturn(response).when(bizSetClient).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.SEARCH_BUSINESS_SET), isNull(), any(SearchBizSetReq.class), any());

        bizSetClient.searchBizSetCount();

        ArgumentCaptor<SearchBizSetReq> request = ArgumentCaptor.forClass(SearchBizSetReq.class);
        verify(bizSetClient).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.SEARCH_BUSINESS_SET), isNull(), request.capture(), any());
        assertTrue(request.getValue().getFields().contains("bk_biz_set_id"));
        assertFalse(JsonUtils.toJson(request.getValue()).contains("bk_supplier_account"));
    }

    @Test
    void omitSupplierAccountFromWatchRequestsAndFields() {
        EsbResp<?> response = new EsbResp<>();
        response.setResult(true);
        for (BaseCmdbApiClient api : new BaseCmdbApiClient[]{client, bizSetClient}) {
            doReturn(null).when(api).longRetryableHttpHelper();
            doReturn(response).when(api).requestCmdbApi(
                any(), any(), eq(BaseCmdbApiClient.RESOURCE_WATCH), isNull(), any(ResourceWatchReq.class), any(), any());
        }

        client.getAppEvents(1L, null);
        bizSetClient.getBizSetEvents(null, "cursor");

        assertWatchRequest(client, "bk_biz_id");
        assertWatchRequest(bizSetClient, "bk_biz_set_id");
    }

    private void assertWatchRequest(BaseCmdbApiClient api, String idField) {
        ArgumentCaptor<ResourceWatchReq> request = ArgumentCaptor.forClass(ResourceWatchReq.class);
        verify(api).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.RESOURCE_WATCH), isNull(), request.capture(), any(), any());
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
        }).when(client).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.LIST_KUBE_CONTAINER_BY_TOPO), isNull(), any(), any());

        client.listPageKubeContainerByTopo(req);

        verify(client, times(2)).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.LIST_KUBE_CONTAINER_BY_TOPO), isNull(), any(), any());
    }
}
