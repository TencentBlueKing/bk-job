package com.tencent.bk.job.controller.api;

import com.tencent.bk.job.config.OpenApiConfig;
import com.tencent.bk.job.model.IssueStatusResp;
import com.tencent.bk.job.model.SetIssueStatusReq;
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
 * Issue状态管理接口
 */
@Tag(name = "Issue状态管理", description = "查询与设置Issue的状态，需携带请求头 X-Job-Op-Api-Key")
@SecurityRequirement(name = OpenApiConfig.API_KEY_SECURITY_SCHEME)
@RequestMapping("/api/issueStatus")
public interface IssueStatusResource {

    /**
     * 查询指定Issue的状态
     *
     * @param id Issue标识
     * @return Issue状态响应
     */
    @Operation(summary = "查询Issue状态",
        description = "查询指定Issue的状态。Issue不存在时返回的status、statusDescription与updateTime均为null。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "400", description = "缺少参数id"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key")
    })
    @GetMapping
    IssueStatusResp getIssueStatus(
        @Parameter(description = "Issue标识", required = true)
        @RequestParam(value = "id") String id
    );

    /**
     * 设置指定Issue的状态
     *
     * @param req Issue状态设置请求体
     * @return 更新后的Issue状态响应
     */
    @Operation(summary = "设置Issue状态", description = "设置指定Issue的状态，已存在则覆盖，返回更新后的Issue状态。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "设置成功"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key")
    })
    @PostMapping
    IssueStatusResp setIssueStatus(
        @RequestBody SetIssueStatusReq req
    );
}
