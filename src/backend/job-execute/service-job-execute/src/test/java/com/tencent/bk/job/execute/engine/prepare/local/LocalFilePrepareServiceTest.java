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

import com.tencent.bk.job.common.constant.JobConstants;
import com.tencent.bk.job.common.model.dto.HostDTO;
import com.tencent.bk.job.execute.config.FileDistributeConfig;
import com.tencent.bk.job.execute.config.LocalFileConfigForExecute;
import com.tencent.bk.job.execute.engine.prepare.FilePrepareServiceImpl;
import com.tencent.bk.job.execute.model.FileDetailDTO;
import com.tencent.bk.job.execute.model.FileSourceDTO;
import com.tencent.bk.job.execute.model.StepInstanceDTO;
import com.tencent.bk.job.execute.service.LocalFileDistributeSourceHostProvisioner;
import com.tencent.bk.job.execute.service.StepInstanceService;
import com.tencent.bk.job.manage.api.common.constants.task.TaskFileTypeEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LocalFilePrepareServiceTest {
    @Mock
    private FileDistributeConfig fileDistributeConfig;
    @Mock
    private LocalFileConfigForExecute localFileConfig;
    @Mock
    private LocalFileDistributeSourceHostProvisioner hostProvisioner;
    @Mock
    private StepInstanceService stepInstanceService;
    @Mock
    private LocalFilePrepareTaskResultHandler resultHandler;
    @InjectMocks
    private LocalFilePrepareService localFilePrepareService;
    @InjectMocks
    private FilePrepareServiceImpl filePrepareService;

    @Test
    void skipPreparationForLegacyServerSourceWithoutFileType() {
        FileSourceDTO server = new FileSourceDTO();
        server.setLocalUpload(false);
        StepInstanceDTO step = new StepInstanceDTO();
        step.setFileSourceList(List.of(server));

        assertThat(filePrepareService.needToPrepareSourceFilesForGseTask(step)).isFalse();
    }

    @Test
    void prepareLocalFileAlongsideLegacyServerSource(@TempDir Path root) throws IOException {
        Path uploadDir = Files.createDirectory(root.resolve("localupload"));
        Files.createFile(uploadDir.resolve("file.txt"));
        when(fileDistributeConfig.getJobDistributeRootPath()).thenReturn(root.toString());
        when(localFileConfig.getStorageBackend()).thenReturn(JobConstants.FILE_STORAGE_BACKEND_LOCAL);
        when(hostProvisioner.getLocalFileDistributeSourceHost()).thenReturn(new HostDTO(1L));
        FileSourceDTO server = new FileSourceDTO();
        server.setLocalUpload(false);
        FileSourceDTO local = new FileSourceDTO();
        local.setFileType(TaskFileTypeEnum.LOCAL.getType());
        local.setFiles(List.of(new FileDetailDTO("file.txt")));
        StepInstanceDTO step = new StepInstanceDTO();
        step.setId(1L);
        step.setSupportExecuteObject(true);
        step.setFileSourceList(List.of(server, local));

        assertThat(filePrepareService.needToPrepareSourceFilesForGseTask(step)).isTrue();
        localFilePrepareService.prepareLocalFilesAsync(step, step.getFileSourceList(), resultHandler);

        assertThat(server.getServers()).isNull();
        assertThat(local.getServers()).isNotNull();
        verify(resultHandler).onSuccess(any());
        verify(resultHandler, never()).onFailed(any());
    }

    @Test
    void rejectUnavailableLocalSourceEvenWithoutLocalUploadFlag(@TempDir Path root) throws IOException {
        Files.createDirectory(root.resolve("localupload"));
        when(fileDistributeConfig.getJobDistributeRootPath()).thenReturn(root.toString());
        when(localFileConfig.getStorageBackend()).thenReturn(JobConstants.FILE_STORAGE_BACKEND_LOCAL);
        when(hostProvisioner.getLocalFileDistributeSourceHost()).thenReturn(new HostDTO(1L));
        FileSourceDTO source = new FileSourceDTO();
        source.setFileType(TaskFileTypeEnum.LOCAL.getType());
        source.setFiles(List.of(new FileDetailDTO("missing.txt")));
        StepInstanceDTO step = new StepInstanceDTO();
        step.setId(1L);
        step.setSupportExecuteObject(true);
        step.setFileSourceList(List.of(source));

        assertThat(filePrepareService.needToPrepareSourceFilesForGseTask(step)).isTrue();
        localFilePrepareService.prepareLocalFilesAsync(step, step.getFileSourceList(), resultHandler);

        verify(resultHandler).onFailed(any());
        verify(resultHandler, never()).onSuccess(any());
    }
}
