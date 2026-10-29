package com.example.backend.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志：一次写操作一条记录，操作人信息为快照，不随用户删除失效。
 */
@Data
public class SysOperLog {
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
    private String classMethod;
    private String requestParams;
    private String responseBody;
    private Integer status;
    private String errorMsg;
    private Integer costMs;
    private String clientIp;
    private String userAgent;
    private LocalDateTime createTime;
}
