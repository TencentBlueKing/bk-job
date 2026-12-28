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

package com.tencent.bk.job.file_gateway.api.remote;

import com.tencent.bk.job.common.model.Response;
import com.tencent.bk.job.common.security.exception.ServiceNoAuthException;
import com.tencent.bk.job.file_gateway.model.dto.FileTaskProgressDTO;
import com.tencent.bk.job.file_gateway.model.dto.FileWorkerDTO;
import com.tencent.bk.job.file_gateway.model.req.inner.ConnectivityCheckReq;
import com.tencent.bk.job.file_gateway.model.req.inner.HeartBeatReq;
import com.tencent.bk.job.file_gateway.model.req.inner.OffLineAndReDispatchReq;
import com.tencent.bk.job.file_gateway.model.req.inner.UpdateFileSourceTaskReq;
import com.tencent.bk.job.file_gateway.model.resp.inner.ConnectivityCheckResult;
import com.tencent.bk.job.file_gateway.service.FileSourceTaskService;
import com.tencent.bk.job.file_gateway.service.FileWorkerService;
import com.tencent.bk.job.file_gateway.service.WorkerConnectivityService;
import com.tencent.bk.job.file_gateway.service.WorkerHeartbeatValidator;
import com.tencent.bk.job.file_gateway.service.dispatch.ReDispatchService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;


@RestController
@Slf4j
public class RemoteFileWorkerResourceImpl implements RemoteFileWorkerResource {

    private final FileWorkerService fileWorkerService;
    private final FileSourceTaskService fileSourceTaskService;
    private final ReDispatchService reDispatchService;
    private final WorkerConnectivityService workerConnectivityService;
    private final WorkerHeartbeatValidator heartbeatValidator;
    private final HttpServletRequest request;

    @Autowired
    public RemoteFileWorkerResourceImpl(FileWorkerService fileWorkerService,
                                        FileSourceTaskService fileSourceTaskService,
                                        ReDispatchService reDispatchService,
                                        WorkerConnectivityService workerConnectivityService,
                                        WorkerHeartbeatValidator heartbeatValidator,
                                        HttpServletRequest request) {
        this.fileWorkerService = fileWorkerService;
        this.fileSourceTaskService = fileSourceTaskService;
        this.reDispatchService = reDispatchService;
        this.workerConnectivityService = workerConnectivityService;
        this.heartbeatValidator = heartbeatValidator;
        this.request = request;
    }

    @ExceptionHandler(ServiceNoAuthException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public void rejectWorker() {
        log.debug("Worker access denied, peer={}", request.getRemoteAddr());
    }

    @Override
    public Response<Long> heartBeat(HeartBeatReq heartBeatReq) {
        heartbeatValidator.validate(heartBeatReq, request.getRemoteAddr());
        return Response.buildSuccessResp(fileWorkerService.heartBeat(FileWorkerDTO.fromReq(heartBeatReq)));
    }

    @Override
    public Response<String> updateFileSourceTask(UpdateFileSourceTaskReq updateFileSourceTaskReq) {
        log.info("updateFileSourceTaskReq=({})", updateFileSourceTaskReq);
        FileTaskProgressDTO fileTaskProgressDTO =
            FileTaskProgressDTO.fromUpdateFileSourceTaskReq(updateFileSourceTaskReq);
        return Response.buildSuccessResp(fileSourceTaskService.updateFileSourceTask(fileTaskProgressDTO));
    }

    @Override
    public Response<List<String>> offLineAndReDispatch(OffLineAndReDispatchReq offLineAndReDispatchReq) {
        return Response.buildSuccessResp(
            reDispatchService.reDispatchByWorker(
                offLineAndReDispatchReq.getClusterName(),
                offLineAndReDispatchReq.getAccessHost(),
                offLineAndReDispatchReq.getAccessPort(),
                offLineAndReDispatchReq.getTaskIdList(),
                offLineAndReDispatchReq.getInitDelayMills(),
                offLineAndReDispatchReq.getIntervalMills())
        );
    }

    @Override
    public Response<ConnectivityCheckResult> connectivityCheck(ConnectivityCheckReq req) {
        // 由 Gateway 主动回探请求方 Worker 的健康端点，结果交由 Worker 侧累计判定 access-ready
        return Response.buildSuccessResp(workerConnectivityService.check(req));
    }
}
