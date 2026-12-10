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
import com.tencent.bk.job.model.DeleteVersionBranchResp;
import com.tencent.bk.job.model.VersionBranchDTO;
import com.tencent.bk.job.model.VersionBranchReq;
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

import java.util.List;

/**
 * 版本分支信息管理接口，鉴权沿用 /api/** 的 X-Job-Op-Api-Key
 */
@Tag(name = "版本分支管理", description = """
    版本分支信息的增删改查，需携带请求头 `X-Job-Op-Api-Key`（缺失或错误返回HTTP 401，服务端未配置返回503）。

    错误约定：参数错误返回HTTP 400、记录不存在返回404、重复新增返回409，\
    响应体为 `{"error", "message", "status"}` 结构。
    """)
@SecurityRequirement(name = OpenApiConfig.API_KEY_SECURITY_SCHEME)
@RequestMapping("/api/versionBranch")
public interface VersionBranchResource {

    /**
     * 新增版本分支。同一 versionBranch 重复新增返回 409，不执行 upsert。
     */
    @Operation(summary = "新增版本分支", description = "新增版本分支。同一versionBranch重复新增返回409，不执行upsert。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "新增成功，返回新增后的版本分支信息"),
        @ApiResponse(responseCode = "400", description = "请求体缺失、versionBranch为空或字段超长"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key"),
        @ApiResponse(responseCode = "409", description = "versionBranch已存在")
    })
    @PostMapping
    VersionBranchDTO create(@RequestBody VersionBranchReq req);

    /**
     * 按版本分支查询
     */
    @Operation(summary = "查询版本分支", description = "按versionBranch查询单个版本分支信息。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "400", description = "缺少参数versionBranch或参数非法"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key"),
        @ApiResponse(responseCode = "404", description = "版本分支不存在")
    })
    @GetMapping
    VersionBranchDTO get(@Parameter(description = "版本分支，如 3.10.x / master", required = true, example = "3.10.x")
                         @RequestParam("versionBranch") String versionBranch);

    /**
     * 全量列表，不分页，按 versionBranch 升序
     */
    @Operation(summary = "查询版本分支列表", description = "返回全量版本分支列表，不分页，按versionBranch升序。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key")
    })
    @GetMapping("/list")
    List<VersionBranchDTO> list();

    /**
     * 修改版本分支内容字段。versionBranch 仅作定位键，不可改名。
     * 对 description / devBranch / 两条流水线字段全量覆盖：未传或 null 会写成 NULL。
     * 请先 GET 再提交完整 5 个业务字段。
     */
    @Operation(summary = "修改版本分支", description = """
        修改版本分支内容字段。versionBranch仅作定位键，不可改名。

        对description / devBranch / devBranchDeployPipelineCmd / devBranchDeployPipelineCmdDesc **全量覆盖**：\
        未传或null会写成NULL。请先GET再提交完整5个业务字段。
        """)
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "修改成功，返回修改后的版本分支信息"),
        @ApiResponse(responseCode = "400", description = "请求体缺失、versionBranch为空或字段超长"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key"),
        @ApiResponse(responseCode = "404", description = "版本分支不存在")
    })
    @PostMapping("/update")
    VersionBranchDTO update(@RequestBody VersionBranchReq req);

    /**
     * 按版本分支物理删除
     */
    @Operation(summary = "删除版本分支", description = "按versionBranch物理删除版本分支。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除成功"),
        @ApiResponse(responseCode = "400", description = "缺少参数versionBranch或参数非法"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key"),
        @ApiResponse(responseCode = "404", description = "版本分支不存在")
    })
    @PostMapping("/delete")
    DeleteVersionBranchResp delete(@Parameter(description = "版本分支，如 3.10.x / master", required = true,
                                       example = "3.10.x")
                                   @RequestParam("versionBranch") String versionBranch);
}
