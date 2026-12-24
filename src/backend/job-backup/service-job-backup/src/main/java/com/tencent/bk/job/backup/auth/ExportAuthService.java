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
import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.iam.model.PermissionResource;
import com.tencent.bk.job.common.iam.model.PermissionResourceGroup;
import com.tencent.bk.job.common.iam.service.AppAuthService;
import com.tencent.bk.job.common.iam.util.IamUtil;
import com.tencent.bk.job.common.model.InternalResponse;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.model.dto.AppResourceScope;
import com.tencent.bk.job.manage.api.common.constants.task.TaskScriptSourceEnum;
import com.tencent.bk.job.manage.api.inner.ServiceBackupResource;
import com.tencent.bk.job.manage.model.inner.ServiceReferencedScriptDTO;
import com.tencent.bk.sdk.iam.dto.PathInfoDTO;
import com.tencent.bk.sdk.iam.util.PathBuilder;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ExportAuthService {

    private final AppAuthService appAuthService;
    private final ServiceBackupResource backupResource;

    public ExportAuthService(AppAuthService appAuthService, ServiceBackupResource backupResource) {
        this.appAuthService = appAuthService;
        this.backupResource = backupResource;
    }

    /**
     * 在创建导出任务前，校验所选模板、执行方案及其引用脚本的访问权限。
     */
    public void authExport(User user, AppResourceScope scope, List<BackupTemplateInfoDTO> templates) {
        PathInfoDTO scopePath = IamUtil.buildScopePathInfo(scope);
        List<Long> templateIds = templates.stream().map(BackupTemplateInfoDTO::getId).distinct()
            .collect(Collectors.toList());
        List<PermissionResource> templateResources = templateIds.stream()
            .map(id -> buildResource(ResourceTypeEnum.TEMPLATE, id.toString(), scopePath))
            .collect(Collectors.toList());
        //作业查看权限
        batchAuth(user, scope, ActionId.VIEW_JOB_TEMPLATE, templateResources);

        Map<Long, List<Long>> allPlanIdsByTemplate = loadAllPlanIdsForAuth(scope.getAppId(), templates);
        Map<Long, PermissionResource> plans = new LinkedHashMap<>();
        for (BackupTemplateInfoDTO template : templates) {
            List<Long> planIds = allPlanIdsByTemplate.getOrDefault(template.getId(), template.getPlanId());
            if (CollectionUtils.isEmpty(planIds)) {
                continue;
            }
            PathInfoDTO path = PathBuilder.newBuilder(scopePath.getType(), scopePath.getId())
                .child(ResourceTypeEnum.TEMPLATE.getId(), template.getId().toString()).build();
            for (Long planId : planIds) {
                plans.put(planId, buildResource(ResourceTypeEnum.PLAN, planId.toString(), path));
            }
        }
        //执行方案查看权限
        batchAuth(user, scope, ActionId.VIEW_JOB_PLAN, new ArrayList<>(plans.values()));

        ServiceReferencedScriptDTO query = new ServiceReferencedScriptDTO();
        query.setTemplateIds(templateIds);
        query.setPlanIds(new ArrayList<>(plans.keySet()));
        InternalResponse<Map<TaskScriptSourceEnum, Set<String>>> response =
            backupResource.listReferencedScriptIds(query);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            log.error("Failed to query referenced scripts for export, appId={}, templateCount={}, planCount={}",
                scope.getAppId(), templateIds.size(), plans.size());
            throw new InternalException(ErrorCode.INTERNAL_ERROR);
        }

        Map<TaskScriptSourceEnum, Set<String>> scriptIds = response.getData();
        Set<String> appScriptIds = scriptIds.get(TaskScriptSourceEnum.CITING);
        if (CollectionUtils.isNotEmpty(appScriptIds)) {
            List<PermissionResource> scripts = appScriptIds.stream()
                .map(id -> buildResource(ResourceTypeEnum.SCRIPT, id, scopePath))
                .collect(Collectors.toList());
            //引用业务脚本查看权限
            batchAuth(user, scope, ActionId.VIEW_SCRIPT, scripts);
        }
        Set<String> publicScriptIds = scriptIds.get(TaskScriptSourceEnum.PUBLIC);

        //引用公共脚本归属校验
        if (CollectionUtils.isNotEmpty(publicScriptIds)) {
            checkPublicScriptTenant(user.getTenantId(), publicScriptIds);
        }
    }

    /**
     * 全选的模板可能尚未在页面加载方案列表，批量补齐方案 ID 供方案和引用脚本鉴权使用。
     * 不回写导出参数，后台仍按原有逻辑处理全选。
     */
    private Map<Long, List<Long>> loadAllPlanIdsForAuth(Long appId, List<BackupTemplateInfoDTO> templates) {
        List<Long> templateIds = templates.stream()
            .filter(template -> Boolean.TRUE.equals(template.getExportAll()))
            .map(BackupTemplateInfoDTO::getId)
            .distinct()
            .collect(Collectors.toList());
        if (templateIds.isEmpty()) {
            return Collections.emptyMap();
        }
        InternalResponse<Map<Long, List<Long>>> response = backupResource.listPlanIdsByTemplateIds(appId, templateIds);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            log.error("Failed to query plan IDs for export, appId={}, templateCount={}", appId, templateIds.size());
            throw new InternalException(ErrorCode.INTERNAL_ERROR);
        }
        return response.getData();
    }

    /**
     * 公共脚本查看按租户隔离，无需申请业务脚本查看权限。
     */
    private void checkPublicScriptTenant(String tenantId, Set<String> scriptIds) {
        InternalResponse<Integer> response = backupResource.countPublicScriptsByIds(tenantId, scriptIds);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            log.error("Failed to query public scripts for export, tenantId={}, count={}", tenantId, scriptIds.size());
            throw new InternalException(ErrorCode.INTERNAL_ERROR);
        }
        if (response.getData() != scriptIds.size()) {
            log.warn("Unavailable public scripts for export, tenantId={}, requested={}, matched={}",
                tenantId, scriptIds.size(), response.getData());
            throw new NotFoundException(ErrorCode.SCRIPT_NOT_EXIST);
        }
    }

    private PermissionResource buildResource(ResourceTypeEnum type, String id, PathInfoDTO path) {
        PermissionResource resource = new PermissionResource(type, id, id);
        resource.setPathInfo(path);
        return resource;
    }

    private void batchAuth(User user, AppResourceScope scope, String actionId, List<PermissionResource> resources) {
        if (resources.isEmpty()) {
            return;
        }
        AuthResult result = appAuthService.batchAuthResources(user, actionId, scope, resources);
        if (!result.isPass()) {
            result.getRequiredActionResources().forEach(action -> action.getResourceGroups()
                .forEach(group -> fillResourceNames(scope.getAppId(), group)));
            result.denyIfNoPermission();
        }
    }

    // 仅为申请权限的资源批量补全名称，查询失败时仍以 ID 展示并返回原鉴权结果。
    private void fillResourceNames(Long appId, PermissionResourceGroup group) {
        List<String> ids = group.getPermissionResources().stream().map(PermissionResource::getResourceId)
            .collect(Collectors.toList());
        String type = group.getResourceType().getId();
        try {
            InternalResponse<Map<String, String>> response = backupResource.getExportResourceNames(appId, type, ids);
            if (response.isSuccess() && response.getData() != null) {
                group.getPermissionResources().forEach(resource -> resource.setResourceName(
                    response.getData().getOrDefault(resource.getResourceId(), resource.getResourceId())));
            }
        } catch (Exception e) {
            log.warn("Failed to get export resource names, appId={}, type={}", appId, type, e);
        }
    }
}
