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

package com.tencent.bk.job.execute.engine.util;

import com.tencent.bk.job.common.exception.InvalidParamException;
import com.tencent.bk.job.common.model.dto.HostDTO;
import com.tencent.bk.job.execute.engine.model.ExecuteObject;
import com.tencent.bk.job.execute.engine.model.JobFile;
import com.tencent.bk.job.execute.model.ExecuteTargetDTO;
import com.tencent.bk.job.execute.model.FileDetailDTO;
import com.tencent.bk.job.execute.model.FileSourceDTO;
import com.tencent.bk.job.execute.model.StepInstanceDTO;
import com.tencent.bk.job.manage.api.common.constants.task.TaskFileTypeEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobSrcFileUtilsTest {
    @TempDir
    Path storageRoot;

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", ".", "dir/", "dir/.", "../a", "dir/../a", "dir\\..\\a", "a\0b",
        "/a", "\\share\\a", "C:/a", "D:\\a"})
    void rejectInvalidLocalFileDuringParsing(String path) {
        assertThatThrownBy(() -> parseLocalFile(path)).isInstanceOf(InvalidParamException.class);
    }

    @Test
    void resolveRelativeFileAndKeepDisplayName() throws IOException {
        Path dir = Files.createDirectories(storageRoot.resolve("localupload/user/sub"));
        Path file = Files.createFile(dir.resolve("app..conf"));
        JobFile source = parseLocalFile("user/./sub/app..conf");

        assertThat(source.getStandardFilePath()).isEqualTo(file.toRealPath().toString());
        assertThat(source.getDisplayFilePath()).isEqualTo("app..conf");
        assertThat(source.getAccount()).isEqualTo("root");
        assertThat(prepareLocalFile("user/./sub/app..conf")).isTrue();
    }

    @Test
    void rejectLinksOutsideUploadDirectory() throws IOException {
        Path upload = Files.createDirectory(storageRoot.resolve("localupload"));
        Path sibling = Files.createDirectory(storageRoot.resolve("localupload-other"));
        Path file = Files.createFile(sibling.resolve("file"));
        Files.createSymbolicLink(upload.resolve("link"), file);
        Files.createSymbolicLink(upload.resolve("dir"), sibling);

        assertThat(prepareLocalFile("link")).isFalse();
        assertThat(prepareLocalFile("dir/file")).isFalse();
    }

    @Test
    void checkEveryFileDuringPreparation() throws IOException {
        Path upload = Files.createDirectory(storageRoot.resolve("localupload"));
        Files.createFile(upload.resolve("ok"));
        Files.createDirectory(upload.resolve("dir"));
        assertThat(prepareLocalFile("dir")).isFalse();
        assertThat(JobSrcFileUtils.areLocalFilesInUploadDir(storageRoot.toString(),
            List.of(new FileDetailDTO("ok"), new FileDetailDTO("missing")))).isFalse();
    }

    @Test
    void parseForResultRecoveryWithoutRequiringFileToExist() {
        JobFile source = parseLocalFile("file.txt");
        assertThat(source.getFileName()).isEqualTo("file.txt");
        assertThat(prepareLocalFile("file.txt")).isFalse();
    }

    private boolean prepareLocalFile(String path) {
        return JobSrcFileUtils.areLocalFilesInUploadDir(storageRoot.toString(), List.of(new FileDetailDTO(path)));
    }

    private JobFile parseLocalFile(String path) {
        FileSourceDTO source = new FileSourceDTO();
        source.setFileType(TaskFileTypeEnum.LOCAL.getType());
        source.setFiles(List.of(new FileDetailDTO(path)));
        ExecuteTargetDTO servers = new ExecuteTargetDTO();
        servers.setExecuteObjects(List.of(new ExecuteObject(new HostDTO(1L))));
        source.setServers(servers);
        Set<JobFile> files = JobSrcFileUtils.parseSrcFilesFromFileSource(
            new StepInstanceDTO(), List.of(source), storageRoot.toString());
        assertThat(files).hasSize(1);
        return files.iterator().next();
    }
}
