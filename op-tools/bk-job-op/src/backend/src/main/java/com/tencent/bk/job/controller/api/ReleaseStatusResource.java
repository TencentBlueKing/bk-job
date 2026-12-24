package com.tencent.bk.job.controller.api;

import com.tencent.bk.job.config.OpenApiConfig;
import com.tencent.bk.job.model.ReleaseStatusResp;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 环境发布状态管理接口
 */
@Tag(name = "环境发布状态管理", description = "查询与设置环境的发布状态，需携带请求头 X-Job-Op-Api-Key")
@SecurityRequirement(name = OpenApiConfig.API_KEY_SECURITY_SCHEME)
@RequestMapping("/api/releaseStatus")
public interface ReleaseStatusResource {

    /**
     * 查询指定环境的发布状态
     *
     * @param env 环境标识
     * @return 发布状态响应
     */
    @Operation(summary = "查询环境发布状态", description = "查询指定环境是否正在发布，未设置或已过期时返回releasing=false。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "400", description = "缺少参数env"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key")
    })
    @GetMapping
    ReleaseStatusResp getReleaseStatus(
        @Parameter(description = "环境标识", required = true)
        @RequestParam(value = "env") String env
    );

    /**
     * 设置指定环境的发布状态
     *
     * @param env       环境标识
     * @param releasing 是否正在发布
     * @return 更新后的发布状态响应
     */
    @Operation(summary = "设置环境发布状态", description = "设置指定环境是否正在发布，状态保留1天后自动过期。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "设置成功"),
        @ApiResponse(responseCode = "400", description = "缺少参数env或releasing"),
        @ApiResponse(responseCode = "401", description = "缺少或错误的API Key")
    })
    @PostMapping
    ReleaseStatusResp setReleaseStatus(
        @Parameter(description = "环境标识", required = true)
        @RequestParam(value = "env") String env,
        @Parameter(description = "是否正在发布", required = true)
        @RequestParam(value = "releasing") boolean releasing
    );
}
