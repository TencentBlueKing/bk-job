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
import com.tencent.bk.job.common.exception.FailedPreconditionException;
import com.tencent.bk.job.common.model.InternalResponse;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.execute.common.constants.RunStatusEnum;
import com.tencent.bk.job.execute.common.constants.StepExecuteTypeEnum;
import com.tencent.bk.job.execute.constants.StepOperationEnum;
import com.tencent.bk.job.execute.engine.consts.StepActionEnum;
import com.tencent.bk.job.execute.engine.listener.event.TaskExecuteMQEventDispatcher;
import com.tencent.bk.job.execute.model.StepInstanceDTO;
import com.tencent.bk.job.execute.model.StepOperationDTO;
import com.tencent.bk.job.execute.model.TaskInstanceDTO;
import com.tencent.bk.job.execute.service.StepInstanceService;
import com.tencent.bk.job.execute.service.TaskInstanceService;
import com.tencent.bk.job.execute.service.TaskOperationLogService;
import com.tencent.bk.job.manage.api.common.constants.notify.JobRoleEnum;
import com.tencent.bk.job.manage.api.common.constants.notify.ResourceTypeEnum;
import com.tencent.bk.job.manage.api.inner.ServiceUserResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("人工确认步骤的确认人校验")
class TaskExecuteServiceImplConfirmTest {
    private static final long APP_ID = 100L;
    private static final long TASK_ID = 200L;
    private static final long STEP_ID = 300L;
    private static final String TRIGGER_ROLE = JobRoleEnum.JOB_RESOURCE_TRIGGER_USER.name();
    private static final String CMDB_ROLE = "bk_biz_maintainer";

    @Mock
    private TaskInstanceService taskInstanceService;
    @Mock
    private StepInstanceService stepInstanceService;
    @Mock
    private TaskOperationLogService taskOperationLogService;
    @Mock
    private TaskExecuteMQEventDispatcher dispatcher;
    @Mock
    private ServiceUserResource userResource;
    @InjectMocks
    private TaskExecuteServiceImpl service;

    private final User user = new User("tenant", "test", "Test");
    private final TaskInstanceDTO task = new TaskInstanceDTO();
    private final StepInstanceDTO step = new StepInstanceDTO();

    @BeforeEach
    void setUp() {
        task.setAppId(APP_ID);
        task.setId(TASK_ID);
        task.setPlanId(400L);
        task.setOperator("bob");
        step.setAppId(APP_ID);
        step.setTaskInstanceId(TASK_ID);
        step.setId(STEP_ID);
        step.setExecuteType(StepExecuteTypeEnum.MANUAL_CONFIRM);
        step.setStatus(RunStatusEnum.WAITING_USER);
        when(stepInstanceService.getStepInstanceDetail(TASK_ID, STEP_ID)).thenReturn(step);
        when(taskInstanceService.getTaskInstance(user, APP_ID, TASK_ID)).thenReturn(task);
        when(taskInstanceService.getTaskInstance(TASK_ID)).thenReturn(task);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("仅指定个人时，指定人员可确认继续")
    void allowNamedUser(List<String> roles) {
        step.setConfirmUsers(List.of("test"));
        step.setConfirmRoles(roles);
        operate(StepOperationEnum.CONFIRM_CONTINUE);
        verify(taskInstanceService).updateTaskStatus(TASK_ID, RunStatusEnum.RUNNING.getValue());
        verifyEvent(StepActionEnum.CONFIRM_CONTINUE);
        verifyNoInteractions(userResource);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("仅指定其他个人时，任务执行人不能确认继续")
    void rejectUnlistedTrigger(List<String> roles) {
        task.setOperator("test");
        step.setConfirmUsers(List.of("bob"));
        step.setConfirmRoles(roles);
        assertRejected(StepOperationEnum.CONFIRM_CONTINUE);
        verifyNoInteractions(userResource);
    }

    @Test
    @DisplayName("仅指定个人时，非指定人员不能终止流程")
    void rejectUnlistedUser() {
        step.setConfirmUsers(List.of("bob"));
        step.setConfirmRoles(List.of());
        assertRejected(StepOperationEnum.CONFIRM_TERMINATE);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("个人和角色均未配置时拒绝操作")
    void rejectEmptyConfig(List<String> entries) {
        step.setConfirmUsers(entries);
        step.setConfirmRoles(entries);
        assertRejected(StepOperationEnum.CONFIRM_CONTINUE);
        verifyNoInteractions(userResource);
    }

    @Test
    @DisplayName("默认任务执行人可终止流程")
    void allowTrigger() {
        task.setOperator("test");
        step.setConfirmRoles(List.of(TRIGGER_ROLE));
        operate(StepOperationEnum.CONFIRM_TERMINATE);
        verifyEvent(StepActionEnum.CONFIRM_TERMINATE);
        verifyNoInteractions(userResource);
    }

    @Test
    @DisplayName("仅配置任务执行人时，其他人员不能确认继续")
    void rejectNonTrigger() {
        step.setConfirmRoles(List.of(TRIGGER_ROLE));
        assertRejected(StepOperationEnum.CONFIRM_CONTINUE);
        verifyNoInteractions(userResource);
    }

    @Test
    @DisplayName("混选个人和角色时，命中个人无需查询角色成员")
    void allowUserInMixedConfig() {
        step.setConfirmUsers(List.of("test"));
        step.setConfirmRoles(List.of(CMDB_ROLE));
        operate(StepOperationEnum.CONFIRM_CONTINUE);
        verifyEvent(StepActionEnum.CONFIRM_CONTINUE);
        verifyNoInteractions(userResource);
    }

    @Test
    @DisplayName("混选个人、任务执行人和业务角色时，业务角色成员可确认继续")
    void allowRoleMember() {
        step.setConfirmUsers(List.of("bob"));
        step.setConfirmRoles(List.of(TRIGGER_ROLE, CMDB_ROLE));
        mockRoleUsers(Set.of("test"));
        operate(StepOperationEnum.CONFIRM_CONTINUE);
        verifyEvent(StepActionEnum.CONFIRM_CONTINUE);
    }

    @Test
    @DisplayName("仅配置业务角色时，非角色成员不能终止流程")
    void rejectNonMember() {
        step.setConfirmRoles(List.of(CMDB_ROLE));
        mockRoleUsers(Set.of("bob"));
        assertRejected(StepOperationEnum.CONFIRM_TERMINATE);
    }

    @Test
    @DisplayName("业务角色未解析到成员时拒绝操作")
    void rejectUnresolvedRole() {
        step.setConfirmRoles(List.of(CMDB_ROLE));
        mockRoleUsers(null);
        assertRejected(StepOperationEnum.CONFIRM_CONTINUE);
    }

    private void mockRoleUsers(Set<String> members) {
        InternalResponse<Set<String>> response = new InternalResponse<>();
        response.setSuccess(true);
        response.setData(members);
        when(userResource.getUsersByRoles(APP_ID, user.getUsername(), ResourceTypeEnum.JOB.getType(),
            String.valueOf(task.getPlanId()), Set.of(CMDB_ROLE))).thenReturn(response);
    }

    private void operate(StepOperationEnum operation) {
        StepOperationDTO request = new StepOperationDTO();
        request.setTaskInstanceId(TASK_ID);
        request.setStepInstanceId(STEP_ID);
        request.setOperation(operation);
        service.doStepOperation(APP_ID, user, request);
    }

    private void verifyEvent(StepActionEnum action) {
        verify(stepInstanceService).updateStepOperator(TASK_ID, STEP_ID, user.getUsername());
        verify(dispatcher).dispatchStepEvent(argThat(event -> event.getAction() == action.getValue()));
    }

    private void assertRejected(StepOperationEnum operation) {
        FailedPreconditionException error = assertThrows(FailedPreconditionException.class, () -> operate(operation));
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NOT_IN_CONFIRM_USER_LIST);
        verifyNoInteractions(taskOperationLogService, dispatcher);
        verifyNoMoreInteractions(stepInstanceService, taskInstanceService);
    }
}
