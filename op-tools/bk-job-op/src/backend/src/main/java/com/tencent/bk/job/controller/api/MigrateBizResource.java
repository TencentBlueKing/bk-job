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

package com.tencent.bk.job.controller.api;

import com.tencent.bk.job.config.OpenApiConfig;
import com.tencent.bk.job.model.MigrateReq;
import com.tencent.bk.job.model.MigrateResp;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 按业务分批迁移环境时使用的相关接口
 */
@Tag(name = "业务环境迁移", description = "按业务分批迁移环境时使用的相关接口，需携带请求头 X-Job-Op-Api-Key")
@SecurityRequirement(name = OpenApiConfig.API_KEY_SECURITY_SCHEME)
@RequestMapping("/api/migrate")
public interface MigrateBizResource {

    /**
     * 批量标记业务已完成环境迁移
     */
    @Operation(summary = "批量标记业务已迁移", description = "批量标记业务已完成环境迁移，业务ID列表为空时直接返回成功。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "操作完成，result表示操作结果"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key")
    })
    @PostMapping("/add_migrate_biz")
    MigrateResp addMigrateBiz(@RequestBody MigrateReq req);

    /**
     * 批量取消业务的环境迁移标记
     */
    @Operation(summary = "批量取消业务迁移标记", description = "批量取消业务的环境迁移标记，业务ID列表为空时直接返回成功。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "操作完成，result表示操作结果"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key")
    })
    @PostMapping("/delete_migrate_biz")
    MigrateResp deleteMigrateBiz(@RequestBody MigrateReq req);

    /**
     * 查询某个业务是否已完成环境迁移
     *
     * @param bizId 业务ID
     * @return 是否已完成环境迁移
     */
    @Operation(summary = "查询业务是否已迁移", description = "查询某个业务是否已完成环境迁移，result=true表示已迁移。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "400", description = "缺少参数bizId"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key")
    })
    @GetMapping("/is_migrated")
    MigrateResp isMigrated(@Parameter(description = "业务ID", required = true) @RequestParam("bizId") String bizId);
}
