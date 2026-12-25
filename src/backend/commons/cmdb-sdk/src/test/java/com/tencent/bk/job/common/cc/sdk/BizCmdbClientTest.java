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

import com.tencent.bk.job.common.cc.model.CcHostInfoDTO;
import com.tencent.bk.job.common.cc.model.DynamicGroupHostPropDTO;
import com.tencent.bk.job.common.cc.model.req.ExecuteDynamicGroupReq;
import com.tencent.bk.job.common.cc.model.result.ExecuteDynamicGroupHostResult;
import com.tencent.bk.job.common.esb.model.EsbResp;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class BizCmdbClientTest {

    @Test
    void keepDynamicGroupHostsWithUnassignedCloudArea() {
        BizCmdbClient client = mock(BizCmdbClient.class, CALLS_REAL_METHODS);
        ExecuteDynamicGroupHostResult result = new ExecuteDynamicGroupHostResult();
        result.setInfo(List.of(host(1L, -1L), host(2L, 90000001L), host(3L, 0L), host(4L, null), host(null, 0L)));
        EsbResp<ExecuteDynamicGroupHostResult> response = new EsbResp<>();
        response.setResult(true);
        response.setData(result);
        doReturn(new ExecuteDynamicGroupReq()).when(client).makeCmdbBaseReq(ExecuteDynamicGroupReq.class);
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
}
