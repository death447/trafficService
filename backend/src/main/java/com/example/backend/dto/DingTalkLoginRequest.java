package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DingTalkLoginRequest {
    @NotBlank
    private String authCode;
}
