package com.tencent.bk.job.common.cc.sdk;

import com.tencent.bk.job.common.cc.model.BusinessInfoDTO;
import com.tencent.bk.job.common.cc.model.req.GetAppReq;
import com.tencent.bk.job.common.cc.model.result.SearchAppResult;
import com.tencent.bk.job.common.esb.model.EsbReq;
import com.tencent.bk.job.common.esb.model.EsbResp;
import org.junit.jupiter.api.Test;

import java.util.Collections;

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
}
