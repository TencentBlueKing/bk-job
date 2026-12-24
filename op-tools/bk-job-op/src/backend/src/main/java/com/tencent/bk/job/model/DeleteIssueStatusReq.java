package com.tencent.bk.job.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 删除Issue状态时使用的请求体
 */
@Schema(description = "删除Issue状态时使用的请求体")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DeleteIssueStatusReq {

    /**
     * Issue标识
     */
    @Schema(description = "Issue标识")
    private String id;
}
