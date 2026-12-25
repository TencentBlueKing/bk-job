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

package com.tencent.bk.job.execute.service.impl;

import com.tencent.bk.job.common.constant.ErrorCode;
import com.tencent.bk.job.common.exception.AbortedException;
import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.model.dto.HostDTO;
import com.tencent.bk.job.common.model.dto.ResourceScope;
import com.tencent.bk.job.common.service.AppScopeMappingService;
import com.tencent.bk.job.common.service.quota.ResourceQuotaCheckResultEnum;
import com.tencent.bk.job.execute.auth.ExecuteAuthService;
import com.tencent.bk.job.execute.common.constants.StepExecuteTypeEnum;
import com.tencent.bk.job.execute.common.constants.TaskStartupModeEnum;
import com.tencent.bk.job.execute.config.JobExecuteConfig;
import com.tencent.bk.job.execute.engine.evict.TaskEvictPolicyExecutor;
import com.tencent.bk.job.execute.engine.listener.event.TaskExecuteMQEventDispatcher;
import com.tencent.bk.job.execute.engine.model.ExecuteObject;
import com.tencent.bk.job.execute.engine.quota.limit.RunningJobResourceQuotaManager;
import com.tencent.bk.job.execute.model.AccountDTO;
import com.tencent.bk.job.execute.model.ExecuteTargetDTO;
import com.tencent.bk.job.execute.model.FastTaskDTO;
import com.tencent.bk.job.execute.model.FileDetailDTO;
import com.tencent.bk.job.execute.model.FileSourceDTO;
import com.tencent.bk.job.execute.model.StepInstanceDTO;
import com.tencent.bk.job.execute.model.TaskExecuteParam;
import com.tencent.bk.job.execute.model.TaskInstanceDTO;
import com.tencent.bk.job.execute.model.TaskInstanceExecuteObjects;
import com.tencent.bk.job.execute.service.AccountService;
import com.tencent.bk.job.execute.service.FileSourceReferenceService;
import com.tencent.bk.job.execute.service.StepInstanceService;
import com.tencent.bk.job.execute.service.TaskInstanceService;
import com.tencent.bk.job.execute.service.TaskOperationLogService;
import com.tencent.bk.job.execute.service.TaskPlanService;
import com.tencent.bk.job.execute.service.rolling.RollingConfigService;
import com.tencent.bk.job.manage.GlobalAppScopeMappingService;
import com.tencent.bk.job.manage.api.common.constants.task.TaskFileTypeEnum;
import com.tencent.bk.job.manage.api.common.constants.task.TaskStepTypeEnum;
import com.tencent.bk.job.manage.model.inner.ServiceAccountDTO;
import com.tencent.bk.job.manage.model.inner.ServiceTaskFileInfoDTO;
import com.tencent.bk.job.manage.model.inner.ServiceTaskFileStepDTO;
import com.tencent.bk.job.manage.model.inner.ServiceTaskHostNodeDTO;
import com.tencent.bk.job.manage.model.inner.ServiceTaskPlanDTO;
import com.tencent.bk.job.manage.model.inner.ServiceTaskStepDTO;
import com.tencent.bk.job.manage.model.inner.ServiceTaskTargetDTO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TaskExecuteServiceImplFileTaskLimitTest {
    private static final long APP_ID = 100L;
    private static final long ACCOUNT_ID = 9001L;
    private final User operator = new User("tenant-1", "admin", "admin");

    @InjectMocks
    private TaskExecuteServiceImpl service;
    @Mock
    private JobExecuteConfig jobExecuteConfig;
    @Mock
    private TaskInstanceService taskInstanceService;
    @Mock
    private StepInstanceService stepInstanceService;
    @Mock
    private TaskOperationLogService taskOperationLogService;
    @Mock
    private TaskExecuteMQEventDispatcher taskExecuteMQEventDispatcher;
    @Mock
    private AccountService accountService;
    @Mock
    private TaskPlanService taskPlanService;
    @Mock
    private RunningJobResourceQuotaManager runningJobResourceQuotaManager;
    @Mock
    private TaskInstanceExecuteObjectProcessor processor;
    @Mock
    private TaskEvictPolicyExecutor taskEvictPolicyExecutor;
    @Mock
    private RollingConfigService rollingConfigService;
    @Mock
    private FileSourceReferenceService fileSourceReferenceService;
    @Mock
    private ExecuteAuthService executeAuthService;

    @BeforeAll
    static void registerScope() {
        AppScopeMappingService mapping = mock(AppScopeMappingService.class);
        when(mapping.getScopeByAppId(anyLong())).thenReturn(new ResourceScope("biz", "2"));
        GlobalAppScopeMappingService.register(mapping);
    }

    @BeforeEach
    void setUp() {
        when(jobExecuteConfig.getFileTaskMaxSourceFileEntriesPerTarget()).thenReturn(200);
        when(jobExecuteConfig.getFileTasksMax()).thenReturn(100000);
        when(runningJobResourceQuotaManager.checkResourceQuotaLimit(any(), any()))
            .thenReturn(ResourceQuotaCheckResultEnum.NO_LIMIT);
        AccountDTO account = new AccountDTO();
        account.setId(ACCOUNT_ID);
        account.setAppId(APP_ID);
        account.setAccount("root");
        when(accountService.getAccountPreferCache(anyLong(), any(), any(), any())).thenReturn(account);
        TaskInstanceExecuteObjects resolved = new TaskInstanceExecuteObjects();
        resolved.setWhiteHostAllowActions(Collections.emptyMap());
        when(processor.processExecuteObjects(any(), any(), any())).thenReturn(resolved);
        when(executeAuthService.batchAuthAccountExecutable(any(), any(), any())).thenReturn(AuthResult.pass(operator));
        when(executeAuthService.authFastPushFile(any(), any(), any())).thenReturn(AuthResult.pass(operator));
    }

    @Test
    void acceptsUpToLimit() {
        assertThat(service.executeFastTask(fastTask(true, 1, local(199)))).isNotNull();
        assertThat(service.executeFastTask(fastTask(true, 1, local(200)))).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejectsFastTaskBeforeWrites(boolean dryRun) {
        assertEntryLimit(() -> service.executeFastTask(fastTask(dryRun, 1, local(201))), 201);
        verifyNoInteractions(taskInstanceService, stepInstanceService, taskOperationLogService,
            taskExecuteMQEventDispatcher);
    }

    @Test
    void accumulatesPathsAcrossAllSources() {
        FastTaskDTO task = fastTask(true, 1, local(1), source(TaskFileTypeEnum.FILE_SOURCE, 20),
            server(30, 2), server(40, 3));
        assertEntryLimit(() -> service.executeFastTask(task), 201);
    }

    @Test
    void rejectsIncidentSizeEvenWithOneTarget() {
        assertEntryLimit(() -> service.executeFastTask(fastTask(true, 1, server(7700, 1))), 7700);
    }

    @Test
    void enforcesTotalAtPerTargetBoundary() {
        assertTotalLimit(fastTask(true, 1000, local(200)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void disablingEntryLimitLeavesTotalLimitActive(int limit) {
        when(jobExecuteConfig.getFileTaskMaxSourceFileEntriesPerTarget()).thenReturn(limit);
        service.executeFastTask(fastTask(true, 1, local(300)));
        assertTotalLimit(fastTask(true, 50000, local(50000)));
    }

    @Test
    void sourceProductCannotOverflowOrBypassEitherLimit() {
        FastTaskDTO task = fastTask(true, 1, server(50000, 50000));
        assertEntryLimit(() -> service.executeFastTask(task), 2500000000L);
        when(jobExecuteConfig.getFileTaskMaxSourceFileEntriesPerTarget()).thenReturn(0);
        assertTotalLimit(fastTask(true, 1, server(50000, 50000)));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejectsPlanBeforeWrites(boolean dryRun) {
        ServiceTaskFileInfoDTO origin = new ServiceTaskFileInfoDTO();
        origin.setFileType(TaskFileTypeEnum.FILE_SOURCE.getType());
        origin.setFileSourceId(1);
        origin.setFileLocation(Collections.nCopies(201, "bucket/file"));
        ServiceTaskTargetDTO target = new ServiceTaskTargetDTO();
        target.setTargetServer(new ServiceTaskHostNodeDTO());
        ServiceAccountDTO account = new ServiceAccountDTO();
        account.setId(ACCOUNT_ID);
        ServiceTaskFileStepDTO file = new ServiceTaskFileStepDTO();
        file.setOriginFileList(Collections.singletonList(origin));
        file.setExecuteTarget(target);
        file.setAccount(account);
        file.setIgnoreError(false);
        ServiceTaskStepDTO step = new ServiceTaskStepDTO();
        step.setId(1L);
        step.setType(TaskStepTypeEnum.FILE.getValue());
        step.setFileStepInfo(file);
        ServiceTaskPlanDTO plan = new ServiceTaskPlanDTO();
        plan.setId(1L);
        plan.setStepList(Collections.singletonList(step));
        when(taskPlanService.getPlanById(APP_ID, 1L)).thenReturn(plan);
        when(processor.processExecuteObjects(any(), any(), any())).thenAnswer(invocation -> {
            List<StepInstanceDTO> steps = invocation.getArgument(1);
            steps.get(0).setTargetExecuteObjects(hosts(1));
            return new TaskInstanceExecuteObjects();
        });
        TaskExecuteParam param = TaskExecuteParam.builder().appId(APP_ID).planId(1L).operator(operator)
            .startupMode(TaskStartupModeEnum.WEB).dryRun(dryRun).build();
        assertEntryLimit(() -> service.executeJobPlan(param), 201);
        verifyNoInteractions(taskInstanceService, stepInstanceService, taskOperationLogService,
            taskExecuteMQEventDispatcher);
    }

    @Test
    void redoOnlyReadsOriginalTask() {
        FastTaskDTO original = fastTask(false, 1, local(201));
        TaskInstanceDTO task = original.getTaskInstance();
        task.setStepInstances(Collections.singletonList(original.getStepInstance()));
        when(taskInstanceService.getTaskInstanceDetail(operator, APP_ID, 1L)).thenReturn(task);
        assertEntryLimit(() -> service.redoJob(APP_ID, 1L, operator, Collections.emptyList()), 201);
        verify(taskInstanceService).getTaskInstanceDetail(operator, APP_ID, 1L);
        verifyNoMoreInteractions(taskInstanceService);
        verifyNoInteractions(stepInstanceService, taskOperationLogService, taskExecuteMQEventDispatcher);
    }

    private void assertEntryLimit(Executable action, long count) {
        AbortedException error = assertThrows(AbortedException.class, action);
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.FILE_TASK_SOURCE_FILES_EXCEEDS_LIMIT);
        assertThat(error.getErrorParams()).containsExactly(count, 200);
    }

    private void assertTotalLimit(FastTaskDTO task) {
        AbortedException error = assertThrows(AbortedException.class, () -> service.executeFastTask(task));
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.FILE_TASKS_EXCEEDS_LIMIT);
        assertThat(error.getErrorParams()).containsExactly(100000);
    }

    private FastTaskDTO fastTask(boolean dryRun, int targets, FileSourceDTO... sources) {
        TaskInstanceDTO task = new TaskInstanceDTO();
        task.setAppId(APP_ID);
        task.setName("file-task");
        task.setOperator(operator.getUsername());
        StepInstanceDTO step = new StepInstanceDTO();
        step.setStepId(1L);
        step.setAppId(APP_ID);
        step.setName("transfer");
        step.setOperator(operator.getUsername());
        step.setExecuteType(StepExecuteTypeEnum.SEND_FILE);
        step.setAccountId(ACCOUNT_ID);
        step.setTargetExecuteObjects(hosts(targets));
        step.setFileSourceList(Arrays.asList(sources));
        // The service logs the whole DTO. Keep the 50,000-entry overflow fixtures out of the Gradle log.
        FastTaskDTO request = spy(FastTaskDTO.builder().operator(operator).taskInstance(task).stepInstance(step)
            .startTask(true).dryRun(dryRun).build());
        doReturn("file-task, targets=" + targets).when(request).toString();
        return request;
    }

    private ExecuteTargetDTO hosts(int count) {
        ExecuteTargetDTO target = new ExecuteTargetDTO();
        HostDTO host = new HostDTO(1001L);
        target.setStaticIpList(Collections.nCopies(count, host));
        target.setExecuteObjects(Collections.nCopies(count, new ExecuteObject(host)));
        return target;
    }

    private FileSourceDTO local(int paths) {
        return source(TaskFileTypeEnum.LOCAL, paths);
    }

    private FileSourceDTO server(int paths, int servers) {
        FileSourceDTO source = source(TaskFileTypeEnum.SERVER, paths);
        source.setServers(hosts(servers));
        return source;
    }

    private FileSourceDTO source(TaskFileTypeEnum type, int paths) {
        FileSourceDTO source = new FileSourceDTO();
        source.setFileType(type.getType());
        source.setLocalUpload(type == TaskFileTypeEnum.LOCAL);
        String path = type == TaskFileTypeEnum.LOCAL ? "uploads/file" : "/data/file";
        source.setFiles(Collections.nCopies(paths, new FileDetailDTO(path)));
        return source;
    }
}
