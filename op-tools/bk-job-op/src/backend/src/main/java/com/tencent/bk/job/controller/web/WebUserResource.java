package com.tencent.bk.job.controller.web;

import com.tencent.bk.job.model.WebUserInfoResp;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * OP Web页面用户信息接口
 */
@Tag(name = "Web-用户信息", description = "OP Web页面使用的用户信息接口，依赖登录态Cookie与用户白名单鉴权")
@RequestMapping("/web")
public interface WebUserResource {

    /**
     * 查询当前登录用户信息，供OP Web页面展示
     *
     * @param request 当前请求，用户名由Web登录拦截器写入其attribute
     * @return 当前登录用户信息
     */
    @Operation(summary = "查询当前登录用户信息", description = "查询当前登录用户信息，供OP Web页面展示。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "401", description = "未登录或登录态失效"),
        @ApiResponse(responseCode = "403", description = "当前用户不在白名单中"),
        @ApiResponse(responseCode = "503", description = "登录服务未配置或不可用")
    })
    @GetMapping("/userInfo")
    WebUserInfoResp getCurrentUserInfo(@Parameter(hidden = true) HttpServletRequest request);
}
