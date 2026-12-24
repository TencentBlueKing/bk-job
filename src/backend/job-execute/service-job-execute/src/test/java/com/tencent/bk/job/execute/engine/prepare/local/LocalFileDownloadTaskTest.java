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

package com.tencent.bk.job.execute.engine.prepare.local;

import com.tencent.bk.job.common.artifactory.model.dto.NodeDTO;
import com.tencent.bk.job.common.artifactory.sdk.ArtifactoryClient;
import com.tencent.bk.job.common.model.dto.HostDTO;
import com.tencent.bk.job.execute.engine.model.ExecuteObject;
import com.tencent.bk.job.execute.model.FileDetailDTO;
import com.tencent.bk.job.execute.model.StepInstanceDTO;
import com.tencent.bk.job.execute.service.LogService;
import com.tencent.bk.job.execute.service.TaskInstanceService;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LocalFileDownloadTaskTest {
    @TempDir
    Path root;
    @Mock
    private ArtifactoryClient client;
    @Mock
    private LogService logService;
    @Mock
    private TaskInstanceService taskInstanceService;

    @Test
    void rejectInvalidPathBeforePreparingDownload() {
        assertThat(task("/file.txt").call()).isFalse();
        verifyNoInteractions(client);
    }

    @Test
    void downloadRelativePathToLocalUploadDirectory() throws IOException {
        String path = "user/sub/file.txt";
        byte[] content = {1, 2, 3};
        NodeDTO node = new NodeDTO();
        node.setSize((long) content.length);
        when(client.queryNodeDetailForFileDownload("job", "localupload", path)).thenReturn(node);
        when(client.getFileInputStream("job", "localupload", path))
            .thenReturn(Pair.of(new ByteArrayInputStream(content), null));

        assertThat(task(path).call()).isTrue();
        assertThat(Files.readAllBytes(root.resolve("localupload").resolve(path))).isEqualTo(content);
    }

    private LocalFileDownloadTask task(String path) {
        StepInstanceDTO step = new StepInstanceDTO();
        step.setId(1L);
        step.setTaskInstanceId(2L);
        return new LocalFileDownloadTask(step, client, "job", "localupload", root.toString(),
            new FileDetailDTO(path), new ExecuteObject(new HostDTO(1L)), logService, taskInstanceService);
    }
}
