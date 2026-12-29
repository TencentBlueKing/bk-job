/*
 * Tencent is pleased to support the open source community by making BK-JOB蓝鲸智云作业平台 available.
 *
 * Copyright (C) 2021 Tencent.  All rights reserved.
 *
 * BK-JOB蓝鲸智云作业平台 is licensed under the MIT License.
 */

package com.tencent.bk.job.controller.web;

import com.tencent.bk.job.model.DeleteIssueStatusReq;
import com.tencent.bk.job.model.DeleteIssueStatusResp;
import com.tencent.bk.job.model.IssueStatusResp;
import com.tencent.bk.job.service.model.PageData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * OP Web页面的Issue状态管理接口。
 */
@Tag(name = "Web-Issue状态管理", description = "OP Web页面使用的Issue状态管理接口，依赖登录态Cookie与用户白名单鉴权")
@ApiResponses({
    @ApiResponse(responseCode = "401", description = "未登录或登录态失效"),
    @ApiResponse(responseCode = "403", description = "当前用户不在白名单中"),
    @ApiResponse(responseCode = "503", description = "登录服务未配置或不可用")
})
@RequestMapping("/web/issueStatus")
public interface WebIssueStatusResource {

    @Operation(summary = "分页查询Issue状态", description = "按Issue标识关键字模糊分页查询Issue状态，每页最多200条。")
    @ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping("/list")
    PageData<IssueStatusResp> listIssueStatus(
        @Parameter(description = "Issue标识关键字，模糊匹配，为空时查询全部")
        @RequestParam(value = "idKeyword", required = false) String idKeyword,
        @Parameter(description = "查询起始位置，从0开始")
        @RequestParam(value = "start", required = false, defaultValue = "0") Integer start,
        @Parameter(description = "每页大小，最大200")
        @RequestParam(value = "pageSize", required = false, defaultValue = "20") Integer pageSize
    );

    @Operation(summary = "删除Issue状态", description = "按Issue标识删除Issue状态，返回实际删除行数。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "删除完成"),
        @ApiResponse(responseCode = "400", description = "id为空")
    })
    @PostMapping("/delete")
    DeleteIssueStatusResp deleteIssueStatus(@RequestBody DeleteIssueStatusReq req);
}
