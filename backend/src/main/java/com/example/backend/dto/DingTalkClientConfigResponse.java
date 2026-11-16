package com.example.backend.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DingTalkClientConfigResponse {
    private boolean enabled;
    private String corpId;
    /** 对应钉钉 appKey，不下发 secret。 */
    private String clientId;
    private String agentId;
}
