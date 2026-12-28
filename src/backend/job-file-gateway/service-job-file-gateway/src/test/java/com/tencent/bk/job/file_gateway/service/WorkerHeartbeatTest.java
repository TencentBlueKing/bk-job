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
import com.tencent.bk.job.common.jwt.BasicJwtManager;
import com.tencent.bk.job.common.security.consts.JwtConsts;
import com.tencent.bk.job.common.security.exception.ServiceNoAuthException;
import com.tencent.bk.job.common.service.SpringProfile;
import com.tencent.bk.job.common.util.I18nUtil;
import com.tencent.bk.job.common.web.interceptor.ServiceSecurityInterceptor;
import com.tencent.bk.job.file_gateway.api.remote.RemoteFileWorkerResourceImpl;
import com.tencent.bk.job.file_gateway.model.req.inner.HeartBeatReq;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("File-Worker心跳接入")
class WorkerHeartbeatTest {

    private static final String PATH = "/remote/fileWorker/heartBeat";
    private static final String HOST = "worker-12.job-file-worker-headless.job";
    private static final String POD_IP = "127.0.0.1";
    private static BasicJwtManager jwtManager;

    private final FileWorkerService workers = mock(FileWorkerService.class);
    private final WorkerConnectivityService connectivity = new WorkerConnectivityService();
    private MockMvc mvc;

    @BeforeAll
    static void createServiceJwt() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        jwtManager = new BasicJwtManager(encodeKey(keys.getPrivate().getEncoded()),
            encodeKey(keys.getPublic().getEncoded()));
    }

    private static String encodeKey(byte[] der) {
        // 与服务配置一致，先生成 PEM 正文，再对文本做 Base64 编码。
        return Base64.getEncoder().encodeToString(Base64.getEncoder().encode(der));
    }

    @BeforeEach
    void setUp() {
        WorkerHeartbeatValidator validator = new WorkerHeartbeatValidator(connectivity, new ClusterProperties(),
            new MockEnvironment(), "job", "worker", "corp.local", 19811);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenAnswer(invocation ->
            ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest().getRemoteAddr());
        RemoteFileWorkerResourceImpl resource = new RemoteFileWorkerResourceImpl(workers, null, null,
            connectivity, validator, request);
        mvc = MockMvcBuilders.standaloneSetup(resource)
            .addInterceptors(new ServiceSecurityInterceptor(jwtManager, mock(SpringProfile.class))).build();
        connectivity.setHostResolver(host -> {
            assertThat(host).isEqualTo(HOST + ".svc.corp.local.");
            return new InetAddress[]{InetAddress.getByName(POD_IP), InetAddress.getByName("::1")};
        });
    }

    private MockHttpServletRequestBuilder heartbeat(String host, String peer) {
        String body = """
            {"clusterName":"default","accessHost":"%s","accessPort":19811,"abilityTagList":[],
             "fileWorkerConfig":{"fileSourceMetaDataList":[]}}
            """.formatted(host);
        return post(PATH).servletPath(PATH).contentType(MediaType.APPLICATION_JSON).content(body)
            .with(request -> {
                request.setRemoteAddr(peer);
                return request;
            });
    }

    @Test
    @DisplayName("普通服务即使使用有效 JWT 和真实 Worker 域名也不能代发心跳")
    void rejectOtherService() throws Exception {
        mvc.perform(heartbeat(HOST, "127.0.0.2").header(JwtConsts.HEADER_KEY_SERVICE_JWT_TOKEN, jwtManager.getToken())
            .header("X-Forwarded-For", POD_IP)).andExpect(status().isForbidden());
        verifyNoInteractions(workers);
    }

    @Test
    @DisplayName("合法来源仍需通过服务 JWT 认证")
    void requireServiceJwt() throws Exception {
        mvc.perform(heartbeat(HOST, POD_IP)).andExpect(status().isForbidden());
        verifyNoInteractions(workers);
    }

    @ParameterizedTest
    @ValueSource(strings = {POD_IP, "other-12.job-file-worker-headless.job", "worker-12.job-file-worker-headless.x",
        "worker-12.job-file-worker-headless.job.example", "worker-01.job-file-worker-headless.job"})
    @DisplayName("拒绝自报 IP、其他部署或非法实例名，不查询非受信域名")
    void rejectUntrustedHost(String host) throws Exception {
        connectivity.setHostResolver(name -> {
            throw new AssertionError("Unexpected DNS lookup");
        });
        mvc.perform(heartbeat(host, POD_IP).header(JwtConsts.HEADER_KEY_SERVICE_JWT_TOKEN, jwtManager.getToken()))
            .andExpect(status().isForbidden());
        verifyNoInteractions(workers);
    }

    @Test
    @DisplayName("实例地址无法解析时拒绝注册")
    void rejectUnknownPod() throws Exception {
        connectivity.setHostResolver(host -> {
            throw new UnknownHostException();
        });
        mvc.perform(heartbeat(HOST, POD_IP).header(JwtConsts.HEADER_KEY_SERVICE_JWT_TOKEN, jwtManager.getToken()))
            .andExpect(status().isForbidden());
        verifyNoInteractions(workers);
    }

    @ParameterizedTest
    @ValueSource(strings = {POD_IP, "0:0:0:0:0:0:0:1"})
    @DisplayName("合法双栈实例首次注册成功，保留原域名及自定义端口")
    void acceptHeartbeat(String peer) throws Exception {
        try (var ignored = mockStatic(I18nUtil.class)) {
            mvc.perform(heartbeat(HOST, peer).header(JwtConsts.HEADER_KEY_SERVICE_JWT_TOKEN, jwtManager.getToken()))
                .andExpect(status().isOk());
        }
        verify(workers).heartBeat(argThat(worker -> HOST.equals(worker.getAccessHost())
            && worker.getAccessPort() == 19811));
    }

    @Test
    @DisplayName("错误端口、集群或空来源均拒绝；非 K8s 部署不启用 Pod 校验")
    void checkDeployment() {
        HeartBeatReq req = new HeartBeatReq();
        req.setAccessHost(HOST);
        req.setClusterName("default");
        req.setAccessPort(19810);
        WorkerHeartbeatValidator validator = new WorkerHeartbeatValidator(connectivity, new ClusterProperties(),
            new MockEnvironment(), "job", "worker", "corp.local", 19811);
        assertThatThrownBy(() -> validator.validate(req, POD_IP)).isInstanceOf(ServiceNoAuthException.class);
        req.setAccessPort(19811);
        assertThatThrownBy(() -> validator.validate(req, null)).isInstanceOf(ServiceNoAuthException.class);
        req.setClusterName("other");
        assertThatThrownBy(() -> validator.validate(req, POD_IP)).isInstanceOf(ServiceNoAuthException.class);
        MockEnvironment k8s = new MockEnvironment().withProperty("spring.main.cloud-platform", "kubernetes");
        WorkerHeartbeatValidator missingConfig = new WorkerHeartbeatValidator(connectivity, new ClusterProperties(),
            k8s, "", "", "", 0);
        assertThatThrownBy(() -> missingConfig.validate(req, POD_IP)).isInstanceOf(ServiceNoAuthException.class);
        WorkerHeartbeatValidator binary = new WorkerHeartbeatValidator(connectivity, new ClusterProperties(),
            new MockEnvironment(), "", "", "", 0);
        assertThatCode(() -> binary.validate(req, POD_IP)).doesNotThrowAnyException();
    }
}
