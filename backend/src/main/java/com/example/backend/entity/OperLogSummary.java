package com.example.backend.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志列表视图：不包含入参与响应体两个大字段，避免翻页时拉取全量内容。
 */
@Data
public class OperLogSummary {
    private Long id;
    private String module;
    private String action;
    private String bizType;
    private Long bizId;
    private String bizNo;
    private Long operatorId;
    private String operatorName;
    private String operatorRealName;
    private String operatorType;
    private String requestMethod;
    private String requestUrl;
    private Integer status;
    private String errorMsg;
    private Integer costMs;
    private String clientIp;
    private LocalDateTime createTime;
}
