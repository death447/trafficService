package com.example.backend.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DingTalkJsapiConfigResponse {
    private String agentId;
    private String corpId;
    private String timeStamp;
    private String nonceStr;
    private String signature;
    /** 钉钉 dd.config type，企业内应用为 0。 */
    private int type;
}
