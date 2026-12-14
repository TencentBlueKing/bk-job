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

package com.tencent.bk.job.common.cc.model.container;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.tencent.bk.job.common.esb.model.EsbResp;
import com.tencent.bk.job.common.util.json.JsonUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("KubeTopologyDTO容器拓扑反序列化")
class KubeTopologyDTOTest {

    private final ObjectNode response = JsonNodeFactory.instance.objectNode()
        .put("result", true)
        .put("code", 0);
    private final ObjectNode data = response.putObject("data");
    private final ObjectNode biz = data.putObject("biz")
        .put("id", 2)
        .put("nm", "示例业务");
    private final ArrayNode nodes = data.putArray("nds");

    @Test
    @DisplayName("空集群缺少cnt时保留集群节点，容器数量为0")
    void emptyClusterWithoutCount() {
        biz.put("cnt", 0);
        nodes.addObject()
            .put("kind", "cluster")
            .put("id", 2)
            .put("nm", "示例空集群");

        KubeTopologyDTO topology = readTopology();

        assertThat(topology.getBiz().getCount()).isZero();
        assertThat(topology.getNodes()).singleElement().satisfies(cluster -> {
            assertThat(cluster.getCount()).isZero();
            assertThat(cluster.getNodes()).isNull();
        });
    }

    @Test
    @DisplayName("多层拓扑中缺失或为null的cnt按0处理，保留已有计数")
    void nestedNodesWithMixedCounts() {
        biz.putNull("cnt");
        ObjectNode clusterNode = nodes.addObject()
            .put("kind", "cluster")
            .put("id", 22)
            .putNull("cnt");
        ObjectNode namespaceNode = clusterNode.putArray("nds").addObject()
            .put("kind", "namespace")
            .put("id", 16);
        ArrayNode workloads = namespaceNode.putArray("nds");
        workloads.addObject()
            .put("kind", "deployment")
            .put("id", 48)
            .put("cnt", 11)
            .putNull("nds");
        workloads.addObject()
            .put("kind", "daemonSet")
            .put("id", 49)
            .putNull("cnt");

        KubeTopologyDTO topology = readTopology();

        assertThat(topology.getBiz().getCount()).isZero();
        KubeNodeDTO cluster = topology.getNodes().get(0);
        assertThat(cluster.getCount()).isZero();
        KubeNodeDTO namespace = cluster.getNodes().get(0);
        assertThat(namespace.getCount()).isZero();
        assertThat(namespace.getNodes()).extracting(KubeNodeDTO::getCount).containsExactly(11, 0);
    }

    @Test
    @DisplayName("业务缺少cnt时容器数量为0，子节点列表保留为空列表")
    void bizWithoutCount() {
        KubeTopologyDTO topology = readTopology();

        assertThat(topology.getBiz().getCount()).isZero();
        assertThat(topology.getNodes()).isEmpty();
    }

    @Test
    @DisplayName("业务和集群均返回cnt时保留原始计数")
    void bizWithCount() {
        biz.put("cnt", 100);
        nodes.addObject()
            .put("kind", "cluster")
            .put("id", 22)
            .put("cnt", 100);

        KubeTopologyDTO topology = readTopology();

        assertThat(topology.getBiz().getCount()).isEqualTo(100);
        assertThat(topology.getNodes()).extracting(KubeNodeDTO::getCount).containsExactly(100);
    }

    private KubeTopologyDTO readTopology() {
        EsbResp<KubeTopologyDTO> result = JsonUtils.fromJson(response.toString(), new TypeReference<>() {});
        return result.getData();
    }
}
