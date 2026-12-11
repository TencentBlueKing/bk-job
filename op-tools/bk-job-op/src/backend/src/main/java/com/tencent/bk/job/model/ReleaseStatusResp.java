package com.tencent.bk.job.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Schema(description = "环境发布状态信息")
@AllArgsConstructor
@Data
public class ReleaseStatusResp {
    /**
     * 是否正在发布
     */
    @Schema(description = "是否正在发布")
    private boolean releasing;
}
