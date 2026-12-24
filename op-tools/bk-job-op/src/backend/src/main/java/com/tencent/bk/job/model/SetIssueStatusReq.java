package com.tencent.bk.job.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 设置Issue状态时使用的请求体
 */
@Schema(description = "设置Issue状态时使用的请求体")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SetIssueStatusReq {

    /**
     * Issue标识
     */
    @Schema(description = "Issue标识")
    private String id;

    /**
     * Issue状态
     */
    @Schema(description = "Issue状态")
    private String status;

    /**
     * Issue状态描述
     */
    @Schema(description = "Issue状态描述")
    private String statusDescription;
}
