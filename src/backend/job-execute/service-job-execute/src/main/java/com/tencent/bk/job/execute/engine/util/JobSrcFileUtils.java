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

import com.google.common.collect.Sets;
import com.tencent.bk.job.common.constant.ErrorCode;
import com.tencent.bk.job.common.exception.InvalidParamException;
import com.tencent.bk.job.common.util.FilePathUtils;
import com.tencent.bk.job.common.util.file.PathUtil;
import com.tencent.bk.job.execute.engine.consts.FileDirTypeConf;
import com.tencent.bk.job.execute.engine.model.ExecuteObject;
import com.tencent.bk.job.execute.engine.model.FileDest;
import com.tencent.bk.job.execute.engine.model.JobFile;
import com.tencent.bk.job.execute.model.ExecuteTargetDTO;
import com.tencent.bk.job.execute.model.FileDetailDTO;
import com.tencent.bk.job.execute.model.FileSourceDTO;
import com.tencent.bk.job.execute.model.StepInstanceDTO;
import com.tencent.bk.job.manage.api.common.constants.task.TaskFileTypeEnum;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 源文件工具类
 */
public class JobSrcFileUtils {
    private static final Pattern WINDOWS_ABSOLUTE_PATH = Pattern.compile("^[a-zA-Z]:/");

    /**
     * 构造源文件路径与目标文件路径的映射关系
     *
     * @param srcFiles       源文件
     * @param targetDir      目标目录
     * @param targetFileName 文件分发到目标主机的对应名称
     * @return 源文件路径与目标文件路径的映射关系
     */
    public static Map<JobFile, FileDest> buildSourceDestPathMapping(Set<JobFile> srcFiles,
                                                                    String targetDir,
                                                                    String targetFileName) {
        Map<JobFile, FileDest> sourceDestPathMap = new HashMap<>();
        String standardTargetDir = FilePathUtils.standardizedDirPath(targetDir);
        long currentTime = System.currentTimeMillis();
        for (JobFile srcFile : srcFiles) {
            String destDirPath = resolveFileSrcIp(standardTargetDir, srcFile);
            destDirPath = MacroUtil.resolveDate(destDirPath, currentTime);
            addSourceDestPathMapping(sourceDestPathMap, srcFile, destDirPath, targetFileName);
        }
        return sourceDestPathMap;
    }


    private static String resolveFileSrcIp(String targetFilePath, JobFile srcFile) {
        // 本地文件的源ip是本机ip，展开源文件IP地址宏采用"0.0.0.0"
        String resolvedTargetPath = targetFilePath;
        if (srcFile.getExecuteObject().isHostExecuteObject()) {
            resolvedTargetPath = MacroUtil.resolveFileSrcIpMacro(targetFilePath,
                srcFile.getFileType() == TaskFileTypeEnum.LOCAL ? "0_0.0.0.0" :
                    srcFile.getExecuteObject().getHost().getBkCloudId() + "_"
                        + srcFile.getExecuteObject().getHost().getPrimaryIp());
        }
        return resolvedTargetPath;
    }

    private static void addSourceDestPathMapping(Map<JobFile, FileDest> sourceDestPathMap,
                                                 JobFile sourceFile,
                                                 String destDirPath,
                                                 String destName) {
        sourceDestPathMap.put(sourceFile, buildFileDest(sourceFile, destDirPath, destName));
    }

    private static FileDest buildFileDest(JobFile sourceFile, String destDirPath, String destName) {
        if (sourceFile.isDir()) {
            String destPath = FilePathUtils.appendDirName(destDirPath, FilePathUtils.parseDirName(sourceFile.getDir()));
            return new FileDest(destPath, destDirPath, "");
        } else {
            String destFileName = StringUtils.isNotBlank(destName) ? destName : sourceFile.getFileName();
            String destPath = FilePathUtils.appendFileName(destDirPath, destFileName);
            return new FileDest(destPath, destDirPath, destFileName);
        }
    }

    private static boolean isServerOrThirdFileSource(FileSourceDTO fileSource) {
        // 兼容没有fileType字段的数据
        if (fileSource.getFileType() == null) {
            return !fileSource.isLocalUpload();
        }
        return fileSource.getFileType() == TaskFileTypeEnum.SERVER.getType()
            || fileSource.getFileType() == TaskFileTypeEnum.FILE_SOURCE.getType();
    }

    /**
     * 提交任务时文件可能尚未准备到分发节点，只校验上传文件的相对路径。
     */
    public static void validateLocalFiles(List<FileDetailDTO> files) {
        if (CollectionUtils.isEmpty(files)) {
            throw new InvalidParamException(ErrorCode.ILLEGAL_FILE);
        }
        for (FileDetailDTO file : files) {
            validateLocalFilePath(file == null ? null : file.getFilePath());
        }
    }

    public static void validateLocalFilePath(String path) {
        if (StringUtils.isBlank(path) || path.indexOf('\0') >= 0) {
            throw new InvalidParamException(ErrorCode.ILLEGAL_FILE);
        }
        String relativePath = path.replace('\\', '/');
        if (relativePath.startsWith("/") || WINDOWS_ABSOLUTE_PATH.matcher(relativePath).lookingAt()) {
            throw new InvalidParamException(ErrorCode.ILLEGAL_FILE);
        }
        String[] parts = relativePath.split("/", -1);
        String fileName = parts[parts.length - 1];
        if (StringUtils.isBlank(fileName) || ".".equals(fileName) || Arrays.asList(parts).contains("..")) {
            throw new InvalidParamException(ErrorCode.ILLEGAL_FILE);
        }
    }

    /**
     * 在本地存储的文件准备节点检查实际文件，解析已下发任务的结果时不要求文件仍然存在。
     */
    public static boolean areLocalFilesInUploadDir(String jobStorageRootDir, List<FileDetailDTO> files) {
        String uploadDir = NFSUtils.getFileDir(jobStorageRootDir, FileDirTypeConf.UPLOAD_FILE_DIR);
        try {
            validateLocalFiles(files);
            Path root = Path.of(uploadDir).toRealPath();
            for (FileDetailDTO file : files) {
                Path source = PathUtil.resolveSafely(uploadDir, file.getFilePath()).toPath().toRealPath();
                if (!source.startsWith(root) || !Files.isRegularFile(source)) {
                    return false;
                }
            }
            return true;
        } catch (IOException | InvalidParamException e) {
            return false;
        }
    }

    /**
     * 从步骤解析源文件，处理服务器文件、本地文件、第三方源文件的差异，统一为IP+Path信息
     *
     * @param stepInstance      步骤
     * @param fileSourceList    源文件列表
     * @param jobStorageRootDir job共享存储根目录
     * @return 多个要分发的源文件信息集合
     */
    public static Set<JobFile> parseSrcFilesFromFileSource(StepInstanceDTO stepInstance,
                                                           List<FileSourceDTO> fileSourceList,
                                                           String jobStorageRootDir) {
        Set<JobFile> sendFiles = Sets.newHashSet();
        for (FileSourceDTO fileSource : fileSourceList) {
            List<FileDetailDTO> files = fileSource.getFiles();
            if (isServerOrThirdFileSource(fileSource)) {
                boolean isThirdFile = false;
                Integer fileSourceId = fileSource.getFileSourceId();
                if (fileSourceId != null && fileSourceId > 0) {
                    // 第三方文件源文件
                    isThirdFile = true;
                }
                // 远程服务器文件分发
                Long accountId = fileSource.getAccountId();
                String accountAlias = fileSource.getAccountAlias();
                // 远程文件
                for (FileDetailDTO file : files) {
                    String filePath = StringUtils.isNotEmpty(file.getResolvedFilePath()) ? file.getResolvedFilePath()
                        : file.getFilePath();
                    Pair<String, String> fileNameAndPath = FilePathUtils.parseDirAndFileName(filePath);
                    String dir = fileNameAndPath.getLeft();
                    String fileName = fileNameAndPath.getRight();
                    List<ExecuteObject> sourceExecuteObjects = fileSource.getServers().getExecuteObjectsCompatibly();
                    for (ExecuteObject sourceExecuteObject : sourceExecuteObjects) {
                        // 第三方源文件的displayName不同
                        if (isThirdFile) {
                            sendFiles.add(
                                new JobFile(
                                    TaskFileTypeEnum.FILE_SOURCE,
                                    sourceExecuteObject,
                                    file.getThirdFilePathWithFileSourceName(),
                                    file.getThirdFilePathWithFileSourceName(),
                                    dir,
                                    fileName,
                                    stepInstance.getAppId(),
                                    accountId,
                                    accountAlias
                                )
                            );
                        } else {
                            sendFiles.add(
                                new JobFile(
                                    TaskFileTypeEnum.SERVER,
                                    sourceExecuteObject,
                                    filePath,
                                    filePath,
                                    dir,
                                    fileName,
                                    stepInstance.getAppId(),
                                    accountId,
                                    accountAlias
                                )
                            );
                        }
                    }
                }
            } else if (fileSource.getFileType() == TaskFileTypeEnum.LOCAL.getType()) {
                // 本地文件
                validateLocalFiles(files);
                String uploadDir = NFSUtils.getFileDir(jobStorageRootDir, FileDirTypeConf.UPLOAD_FILE_DIR);
                for (FileDetailDTO file : files) {
                    File source = PathUtil.resolveSafely(uploadDir, file.getFilePath());
                    String dir = source.getParent();
                    String fileName = source.getName();
                    ExecuteTargetDTO executeTarget = fileSource.getServers();
                    if (executeTarget != null
                        && CollectionUtils.isNotEmpty(executeTarget.getExecuteObjectsCompatibly())) {
                        List<ExecuteObject> executeObjects = executeTarget.getExecuteObjectsCompatibly();
                        for (ExecuteObject executeObject : executeObjects) {
                            sendFiles.add(
                                new JobFile(
                                    TaskFileTypeEnum.LOCAL,
                                    executeObject,
                                    file.getFilePath(),
                                    dir,
                                    fileName,
                                    "root",
                                    null,
                                    fileName
                                )
                            );
                        }
                    }
                }
            } else if (fileSource.getFileType() == TaskFileTypeEnum.BASE64_FILE.getType()) {
                // 配置文件
                for (FileDetailDTO file : files) {
                    Pair<String, String> fileNameAndPath = FilePathUtils.parseDirAndFileName(file.getFilePath());
                    String dir = NFSUtils.getFileDir(jobStorageRootDir, FileDirTypeConf.UPLOAD_FILE_DIR)
                        + fileNameAndPath.getLeft();
                    String fileName = fileNameAndPath.getRight();
                    List<ExecuteObject> executeObjects = fileSource.getServers().getExecuteObjectsCompatibly();
                    for (ExecuteObject executeObject : executeObjects) {
                        sendFiles.add(
                            new JobFile(
                                TaskFileTypeEnum.BASE64_FILE,
                                executeObject,
                                file.getFilePath(),
                                dir,
                                fileName,
                                "root",
                                null,
                                FilePathUtils.parseDirAndFileName(file.getFilePath()).getRight()
                            )
                        );
                    }
                }
            }
        }
        return sendFiles;
    }

}
