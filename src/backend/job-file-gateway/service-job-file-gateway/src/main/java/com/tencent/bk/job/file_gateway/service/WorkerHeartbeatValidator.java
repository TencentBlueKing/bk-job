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

package com.tencent.bk.job.file_gateway.service;

import com.tencent.bk.job.common.config.ClusterProperties;
import com.tencent.bk.job.common.security.exception.ServiceNoAuthException;
import com.tencent.bk.job.common.util.LogUtil;
import com.tencent.bk.job.file_gateway.model.req.inner.HeartBeatReq;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.cloud.CloudPlatform;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * 服务 JWT 只能确认内部调用。K8s 下通过本次部署的 Worker Pod 域名核对心跳来源。
 */
@Slf4j
@Component
public class WorkerHeartbeatValidator {

    private final WorkerConnectivityService connectivityService;
    private final ClusterProperties clusterProperties;
    private final boolean kubernetes;
    private final Pattern workerHost;
    private final String clusterDomain;
    private final Integer port;

    public WorkerHeartbeatValidator(WorkerConnectivityService connectivityService,
                                    ClusterProperties clusterProperties,
                                    Environment environment,
                                    @Value("${job.file-gateway.worker-access.namespace:}")
                                    String namespace,
                                    @Value("${job.file-gateway.worker-access.stateful-set:}")
                                    String statefulSet,
                                    @Value("${job.file-gateway.worker-access.cluster-domain:}")
                                    String clusterDomain,
                                    @Value("${job.file-gateway.worker-access.port:0}")
                                    Integer port) {
        this.connectivityService = connectivityService;
        this.clusterProperties = clusterProperties;
        this.kubernetes = CloudPlatform.KUBERNETES.isActive(environment)
            || StringUtils.isNotBlank(namespace) || StringUtils.isNotBlank(statefulSet);
        // 与 Worker 的 EnvironmentService 保持一致，唯一可变部分是 StatefulSet 副本序号。
        this.workerHost = StringUtils.isAnyBlank(namespace, statefulSet, clusterDomain) ? null
            : Pattern.compile(Pattern.quote(statefulSet) + "-(?:0|[1-9][0-9]{0,9})"
                + Pattern.quote(".job-file-worker-headless." + namespace));
        this.clusterDomain = clusterDomain;
        this.port = port;
        log.info("Worker heartbeat validation initialized, kubernetes={}, namespace={}, statefulSet={}, " +
            "clusterDomain={}, port={}", kubernetes, namespace, statefulSet, clusterDomain, port);
    }

    public void validate(HeartBeatReq heartbeat, String peer) {
        if (!kubernetes) {
            return;
        }
        String host = heartbeat.getAccessHost();
        // 先限定本次部署的实例名，再做 DNS 查询。拒绝日志只记录定位问题所需的字段。
        if (workerHost == null) {
            log.warn("Reject worker heartbeat: incomplete job.file-gateway.worker-access configuration, peer={}", peer);
            throw new ServiceNoAuthException();
        }
        if (StringUtils.isBlank(host) || !workerHost.matcher(host).matches()) {
            log.warn("Reject worker heartbeat: unexpected host, peer={}, host={}", peer,
                LogUtil.sanitizeForLog(host, 253));
            throw new ServiceNoAuthException();
        }
        String cluster = heartbeat.getClusterName();
        if (!clusterProperties.getName().equals(cluster)) {
            log.warn("Reject worker heartbeat: cluster mismatch, peer={}, expected={}, actual={}",
                peer, clusterProperties.getName(), LogUtil.sanitizeForLog(cluster, 64));
            throw new ServiceNoAuthException();
        }
        if (port <= 0 || port > 65535 || !port.equals(heartbeat.getAccessPort())) {
            log.warn("Reject worker heartbeat: invalid port, peer={}, configured={}, reported={}",
                peer, port, heartbeat.getAccessPort());
            throw new ServiceNoAuthException();
        }
        // 只解析本集群内的绝对域名，不允许 DNS 搜索后缀将未就绪的 Pod 解析到其他域。
        String fqdn = host + ".svc." + clusterDomain + ".";
        if (!connectivityService.matchesPeer(fqdn, peer)) {
            log.warn("Reject worker heartbeat: cannot verify peer against pod DNS, peer={}, fqdn={}", peer, fqdn);
            throw new ServiceNoAuthException();
        }
    }
}
