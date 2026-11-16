package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DingTalkBindRequest {
    @NotBlank
    private String authCode;
    @NotBlank
    private String username;
    @NotBlank
    private String password;
}
