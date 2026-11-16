package com.example.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app.dingtalk")
public class DingTalkProperties {

    /** 是否启用钉钉免登 / JSAPI；false 时由 Service 层拦截调用。 */
    private boolean enabled = false;

    private String corpId = "";

    private String appKey = "";

    private String appSecret = "";

    private String agentId = "";
}
