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

package com.tencent.bk.job.backup.auth;

import com.tencent.bk.job.backup.model.dto.BackupTemplateInfoDTO;
import com.tencent.bk.job.common.constant.ErrorCode;
import com.tencent.bk.job.common.exception.InternalException;
import com.tencent.bk.job.common.exception.NotFoundException;
import com.tencent.bk.job.common.iam.constant.ActionId;
import com.tencent.bk.job.common.iam.constant.ResourceTypeEnum;
import com.tencent.bk.job.common.iam.exception.PermissionDeniedException;
import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.iam.model.PermissionResource;
import com.tencent.bk.job.common.iam.service.AppAuthService;
import com.tencent.bk.job.common.model.InternalResponse;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.model.dto.AppResourceScope;
import com.tencent.bk.job.manage.api.common.constants.task.TaskScriptSourceEnum;
import com.tencent.bk.job.manage.api.inner.ServiceBackupResource;
import com.tencent.bk.job.manage.model.inner.ServiceReferencedScriptDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("作业导出鉴权")
class ExportAuthServiceTest {

    private static final User USER = new User("tenant-a", "tester", "测试用户");
    private static final AppResourceScope SCOPE = new AppResourceScope("biz", "10", 20L);

    @Mock
    private AppAuthService appAuthService;
    @Mock
    private ServiceBackupResource backupResource;

    @InjectMocks
    private ExportAuthService exportAuthService;

    @Test
    @DisplayName("混合导出时批量补齐全选模板的方案，方案鉴权和脚本查询使用同一范围")
    void testAuthExportWithMultipleTemplates() {
        BackupTemplateInfoDTO first = template(1L, List.of(11L));
        BackupTemplateInfoDTO second = template(2L, List.of(22L));
        second.setExportAll(true);
        BackupTemplateInfoDTO unloaded = template(3L, List.of());
        unloaded.setExportAll(true);
        when(backupResource.listPlanIdsByTemplateIds(20L, List.of(2L, 3L)))
            .thenReturn(success(Map.of(2L, List.of(21L, 22L), 3L, List.of(31L))));
        allow(ActionId.VIEW_JOB_TEMPLATE);
        allow(ActionId.VIEW_JOB_PLAN);
        when(backupResource.listReferencedScriptIds(any())).thenReturn(success(Map.of()));

        exportAuthService.authExport(USER, SCOPE, List.of(first, second, unloaded));

        ArgumentCaptor<List<PermissionResource>> resources = ArgumentCaptor.captor();
        verify(appAuthService).batchAuthResources(eq(USER), eq(ActionId.VIEW_JOB_TEMPLATE), eq(SCOPE),
            resources.capture());
        assertThat(resources.getValue()).extracting(PermissionResource::getResourceId)
            .containsExactlyInAnyOrder("1", "2", "3");
        verify(appAuthService).batchAuthResources(eq(USER), eq(ActionId.VIEW_JOB_PLAN), eq(SCOPE),
            resources.capture());
        assertThat(resources.getValue())
            .extracting(PermissionResource::getResourceId, plan -> plan.getPathInfo().getId(),
                plan -> plan.getPathInfo().getChild().getId())
            .containsExactlyInAnyOrder(tuple("11", "10", "1"), tuple("21", "10", "2"),
                tuple("22", "10", "2"), tuple("31", "10", "3"));

        ArgumentCaptor<ServiceReferencedScriptDTO> query = ArgumentCaptor.captor();
        verify(backupResource).listReferencedScriptIds(query.capture());
        assertThat(query.getValue().getTemplateIds()).containsExactlyInAnyOrder(1L, 2L, 3L);
        assertThat(query.getValue().getPlanIds()).containsExactlyInAnyOrder(11L, 21L, 22L, 31L);
        assertThat(second.getExportAll()).isTrue();
        assertThat(second.getPlanId()).containsExactly(22L);
        assertThat(unloaded.getExportAll()).isTrue();
        assertThat(unloaded.getPlanId()).isEmpty();
    }

    @Test
    @DisplayName("全选方案查询失败时不能按前端空列表放行")
    void testAuthExportWhenPlanQueryFails() {
        BackupTemplateInfoDTO template = template(1L, List.of());
        template.setExportAll(true);
        allow(ActionId.VIEW_JOB_TEMPLATE);
        when(backupResource.listPlanIdsByTemplateIds(20L, List.of(1L))).thenReturn(new InternalResponse<>());

        assertThatThrownBy(() -> exportAuthService.authExport(USER, SCOPE, List.of(template)))
            .isInstanceOf(InternalException.class);
    }

    @Test
    @DisplayName("模板查看权限不足时停止导出鉴权，不查询引用脚本")
    void testAuthExportWithoutTemplatePermission() {
        when(appAuthService.batchAuthResources(eq(USER), eq(ActionId.VIEW_JOB_TEMPLATE), eq(SCOPE), anyList()))
            .thenReturn(AuthResult.fail(USER));

        assertThatThrownBy(() -> exportAuthService.authExport(USER, SCOPE, List.of(template(1L, List.of(11L)))))
            .isInstanceOf(PermissionDeniedException.class);
        verifyNoInteractions(backupResource);
    }

    @Test
    @DisplayName("仅部分方案无权查看时，权限申请信息只补全被拒绝方案的名称")
    void testAuthExportWithDeniedPlan() {
        allow(ActionId.VIEW_JOB_TEMPLATE);
        AuthResult denied = AuthResult.fail(USER);
        denied.addRequiredPermission(ActionId.VIEW_JOB_PLAN,
            new PermissionResource(ResourceTypeEnum.PLAN, "12", "12"));
        when(appAuthService.batchAuthResources(eq(USER), eq(ActionId.VIEW_JOB_PLAN), eq(SCOPE), anyList()))
            .thenReturn(denied);
        when(backupResource.getExportResourceNames(20L, ResourceTypeEnum.PLAN.getId(), List.of("12")))
            .thenReturn(success(Map.of("12", "发布方案")));

        BackupTemplateInfoDTO template = template(1L, List.of(11L, 12L));
        assertThatThrownBy(() -> exportAuthService.authExport(USER, SCOPE, List.of(template)))
            .isInstanceOfSatisfying(PermissionDeniedException.class, e -> {
                var group = e.getAuthResult().getRequiredActionResources().get(0).getResourceGroups().get(0);
                assertThat(group.getPermissionResources()).extracting(PermissionResource::getResourceName)
                    .containsExactly("发布方案");
            });
    }

    @Test
    @DisplayName("混合引用时仅业务脚本校验 IAM 查看权限，公共脚本按当前租户批量校验")
    void testAuthExportWithAppAndPublicScripts() {
        allow(ActionId.VIEW_JOB_TEMPLATE);
        allow(ActionId.VIEW_SCRIPT);
        Set<String> publicIds = Set.of("check", "monitor");
        when(backupResource.listReferencedScriptIds(any())).thenReturn(success(Map.of(
            TaskScriptSourceEnum.CITING, Set.of("deploy", "rollback"),
            TaskScriptSourceEnum.PUBLIC, publicIds
        )));
        when(backupResource.countPublicScriptsByIds(USER.getTenantId(), publicIds)).thenReturn(success(2));

        exportAuthService.authExport(USER, SCOPE, List.of(template(1L, List.of())));

        ArgumentCaptor<List<PermissionResource>> scripts = ArgumentCaptor.captor();
        verify(appAuthService).batchAuthResources(eq(USER), eq(ActionId.VIEW_SCRIPT), eq(SCOPE), scripts.capture());
        assertThat(scripts.getValue()).extracting(PermissionResource::getResourceId)
            .containsExactlyInAnyOrder("deploy", "rollback");
        verify(backupResource).countPublicScriptsByIds(USER.getTenantId(), publicIds);
    }

    @Test
    @DisplayName("只有模板查看权限但无引用脚本查看权限时拒绝导出")
    void testAuthExportWithoutScriptPermission() {
        allow(ActionId.VIEW_JOB_TEMPLATE);
        when(backupResource.listReferencedScriptIds(any()))
            .thenReturn(success(Map.of(TaskScriptSourceEnum.CITING, Set.of("deploy"))));
        when(appAuthService.batchAuthResources(eq(USER), eq(ActionId.VIEW_SCRIPT), eq(SCOPE), anyList()))
            .thenReturn(AuthResult.fail(USER));

        assertThatThrownBy(() -> exportAuthService.authExport(USER, SCOPE, List.of(template(1L, List.of()))))
            .isInstanceOf(PermissionDeniedException.class);
    }

    @Test
    @DisplayName("当前租户只能访问部分公共脚本时拒绝整个导出")
    void testAuthExportWithUnavailablePublicScript() {
        allow(ActionId.VIEW_JOB_TEMPLATE);
        Set<String> ids = Set.of("check", "monitor");
        when(backupResource.listReferencedScriptIds(any()))
            .thenReturn(success(Map.of(TaskScriptSourceEnum.PUBLIC, ids)));
        when(backupResource.countPublicScriptsByIds(USER.getTenantId(), ids)).thenReturn(success(1));

        assertThatThrownBy(() -> exportAuthService.authExport(USER, SCOPE, List.of(template(1L, List.of()))))
            .isInstanceOfSatisfying(NotFoundException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SCRIPT_NOT_EXIST));
    }

    @Test
    @DisplayName("引用查询失败时不能按无脚本引用放行")
    void testAuthExportWhenScriptQueryFails() {
        allow(ActionId.VIEW_JOB_TEMPLATE);
        when(backupResource.listReferencedScriptIds(any())).thenReturn(new InternalResponse<>());

        assertThatThrownBy(() -> exportAuthService.authExport(USER, SCOPE, List.of(template(1L, List.of()))))
            .isInstanceOf(InternalException.class);
    }

    private void allow(String actionId) {
        when(appAuthService.batchAuthResources(eq(USER), eq(actionId), eq(SCOPE), anyList()))
            .thenReturn(AuthResult.pass(USER));
    }

    private BackupTemplateInfoDTO template(long id, List<Long> planIds) {
        BackupTemplateInfoDTO template = new BackupTemplateInfoDTO();
        template.setId(id);
        template.setPlanId(planIds);
        template.setExportAll(false);
        return template;
    }

    private <T> InternalResponse<T> success(T data) {
        InternalResponse<T> response = new InternalResponse<>();
        response.setSuccess(true);
        response.setData(data);
        return response;
    }
}
