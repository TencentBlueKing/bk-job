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

package com.tencent.bk.job.manage.api.inner;

import com.tencent.bk.job.common.annotation.InternalAPI;
import com.tencent.bk.job.common.constant.JobCommonHeaders;
import com.tencent.bk.job.common.model.InternalResponse;
import com.tencent.bk.job.common.model.Response;
import com.tencent.bk.job.manage.api.common.constants.task.TaskScriptSourceEnum;
import com.tencent.bk.job.manage.model.inner.ServiceReferencedScriptDTO;
import com.tencent.bk.job.manage.model.web.vo.task.TaskPlanVO;
import com.tencent.bk.job.manage.model.web.vo.task.TaskTemplateVO;
import com.tentent.bk.job.common.api.feign.annotation.SmartFeignClient;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 提供给job-backup的API
 */
@Tag(name = "job-manage:service:Backup")
@SmartFeignClient(value = "job-manage", contextId = "backupResource")
@InternalAPI
public interface ServiceBackupResource {

    @Operation(summary = "批量查询导出权限申请所需的资源名称")
    @PostMapping("/service/app/{appId}/backup/resourceNames/{resourceType}")
    InternalResponse<Map<String, String>> getExportResourceNames(
        @PathVariable("appId") Long appId,
        @PathVariable("resourceType") String resourceType,
        @RequestBody List<String> resourceIds
    );

    @Operation(summary = "按模板批量查询执行方案 ID")
    @PostMapping("/service/app/{appId}/backup/planIds")
    InternalResponse<Map<Long, List<Long>>> listPlanIdsByTemplateIds(
        @PathVariable("appId") Long appId,
        @RequestBody List<Long> templateIds
    );

    @Operation(summary = "按来源分组查询模板和执行方案引用的脚本 ID")
    @PostMapping("/service/backup/referencedScriptIds")
    InternalResponse<Map<TaskScriptSourceEnum, Set<String>>> listReferencedScriptIds(
        @RequestBody ServiceReferencedScriptDTO query
    );

    @Operation(summary = "统计指定脚本 ID 中属于当前租户的公共脚本数量")
    @PostMapping("/service/backup/publicScripts/count")
    InternalResponse<Integer> countPublicScriptsByIds(
        @RequestHeader(JobCommonHeaders.BK_TENANT_ID) String tenantId,
        @RequestBody Set<String> scriptIds
    );

    @Operation(summary = "根据模版 ID 获取模版信息")
    @GetMapping("/service/app/{appId}/template/{templateId}")
    Response<TaskTemplateVO> getTemplateById(
        @PathVariable(value = "appId")
        Long appId,
        @PathVariable("templateId")
        Long templateId
    );

    @Operation(summary = "根据执行方案 ID 获取执行方案信息")
    @GetMapping("/service/app/{appId}/task/plan/{templateId}/{planId}")
    Response<TaskPlanVO> getPlanById(
        @PathVariable(value = "appId")
        Long appId,
        @Parameter(description = "模版 ID", required = true)
        @PathVariable("templateId")
        Long templateId,
        @Parameter(description = "执行方案 ID", required = true)
        @PathVariable("planId")
        Long planId
    );

    @Operation(summary = "获取执行方案基本信息列表")
    @GetMapping("/service/app/{appId}/task/plan/{templateId}")
    Response<List<TaskPlanVO>> listPlans(
        @PathVariable(value = "appId")
        Long appId,
        @Parameter(description = "模版 ID", required = true)
        @PathVariable(value = "templateId")
        Long templateId
    );

}
