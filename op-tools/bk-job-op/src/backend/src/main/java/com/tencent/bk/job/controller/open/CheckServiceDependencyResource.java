package com.tencent.bk.job.controller.open;

import com.tencent.bk.job.model.CheckStatusResp;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 检查服务外部依赖相关接口
 */
@Tag(name = "服务依赖检查", description = "检查服务外部依赖相关的公开接口，无需鉴权")
@RequestMapping("/public")
public interface CheckServiceDependencyResource {

    /**
     * 检查服务外部依赖是否就绪
     *
     * @param namespace   服务所在命名空间
     * @param serviceName 服务名称
     * @return 外部依赖状态响应
     */
    @Operation(summary = "检查服务外部依赖是否就绪", description = "检查指定服务的外部依赖是否准备就绪，ready=true表示就绪。")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "检查完成")
    })
    @GetMapping("/checkServiceDependency")
    CheckStatusResp checkServiceDependency(
        @Parameter(description = "服务所在命名空间")
        @RequestParam(value = "namespace", required = false)
        String namespace,
        @Parameter(description = "服务名称")
        @RequestParam(value = "serviceName", required = false)
        String serviceName
    );

}
