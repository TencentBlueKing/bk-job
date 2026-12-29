package com.tencent.bk.job.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 删除Issue状态响应
 */
@Schema(description = "删除Issue状态响应")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DeleteIssueStatusResp {

    /**
     * 实际删除行数
     */
    @Schema(description = "实际删除行数")
    private int deleted;
}
