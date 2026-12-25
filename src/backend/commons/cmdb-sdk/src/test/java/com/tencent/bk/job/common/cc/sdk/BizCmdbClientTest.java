package com.tencent.bk.job.common.cc.sdk;

import com.tencent.bk.job.common.cc.model.BusinessInfoDTO;
import com.tencent.bk.job.common.cc.model.CcHostInfoDTO;
import com.tencent.bk.job.common.cc.model.DynamicGroupHostPropDTO;
import com.tencent.bk.job.common.cc.model.req.ExecuteDynamicGroupReq;
import com.tencent.bk.job.common.cc.model.req.GetAppReq;
import com.tencent.bk.job.common.cc.model.result.ExecuteDynamicGroupHostResult;
import com.tencent.bk.job.common.cc.model.result.SearchAppResult;
import com.tencent.bk.job.common.esb.model.EsbReq;
import com.tencent.bk.job.common.esb.model.EsbResp;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class BizCmdbClientTest {

    private final BizCmdbClient client = mock(BizCmdbClient.class, CALLS_REAL_METHODS);

    @Test
    void useRequestSupplierAccountWhenBusinessResponseOmitsIt() {
        BusinessInfoDTO biz = new BusinessInfoDTO();
        biz.setBizId(2L);
        biz.setDefaultApp(0);
        SearchAppResult result = new SearchAppResult();
        result.setInfo(Collections.singletonList(biz));
        EsbResp<SearchAppResult> response = new EsbResp<>();
        response.setData(result);
        doReturn(EsbReq.buildRequest(GetAppReq.class, "42")).when(client).makeCmdbBaseReq(GetAppReq.class);
        doReturn(response).when(client).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.SEARCH_BUSINESS), isNull(), any(GetAppReq.class), any());

        assertEquals("42", client.getAllBizApps().get(0).getBkSupplierAccount());
        assertEquals("42", client.getBizAppById(2L).getBkSupplierAccount());
        assertEquals("42", client.ListBizAppByIds(Collections.singletonList(2L)).get(0).getBkSupplierAccount());
    }

    @Test
    void keepDynamicGroupHostsWithUnassignedCloudArea() {
        ExecuteDynamicGroupHostResult result = new ExecuteDynamicGroupHostResult();
        result.setInfo(List.of(host(1L, -1L), host(2L, 90000001L), host(3L, 0L), host(4L, null), host(null, 0L)));
        EsbResp<ExecuteDynamicGroupHostResult> response = new EsbResp<>();
        response.setResult(true);
        response.setData(result);
        doReturn(new ExecuteDynamicGroupReq()).when(client).makeCmdbBaseReq(ExecuteDynamicGroupReq.class);
        doReturn(response).when(client).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.EXECUTE_DYNAMIC_GROUP), isNull(), any(ExecuteDynamicGroupReq.class), any());

        List<DynamicGroupHostPropDTO> hosts = client.getDynamicGroupIp(2L, "group");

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
}
