package com.tencent.bk.job.common.cc.sdk;

import com.fasterxml.jackson.databind.JsonNode;
import com.tencent.bk.job.common.cc.model.req.GetObjAttributeReq;
import com.tencent.bk.job.common.esb.model.EsbResp;
import com.tencent.bk.job.common.util.json.JsonUtils;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CmdbObjectAttributeTest {

    private final BizCmdbClient client = mock(BizCmdbClient.class, CALLS_REAL_METHODS);

    @ParameterizedTest
    @ValueSource(strings = {"biz", "host"})
    void omitSupplierAccountFromObjectAttributeRequest(String objId) {
        doReturn(new EsbResp<>()).when(client).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.GET_OBJ_ATTRIBUTES), isNull(), any(GetObjAttributeReq.class), any());

        client.getObjAttributeList(objId);

        ArgumentCaptor<GetObjAttributeReq> request = ArgumentCaptor.forClass(GetObjAttributeReq.class);
        verify(client).requestCmdbApi(
            any(), any(), eq(BaseCmdbApiClient.GET_OBJ_ATTRIBUTES), isNull(), request.capture(), any());
        JsonNode body = JsonUtils.toJsonNode(JsonUtils.toJson(request.getValue()));
        assertEquals(objId, body.get("bk_obj_id").asText());
        assertFalse(body.has("bk_supplier_account"));
    }
}
