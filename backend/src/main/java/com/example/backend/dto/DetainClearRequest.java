package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DetainClearRequest {
    /** 清理时间。空则用提交当时。 */
    private LocalDateTime clearedAt;
}
