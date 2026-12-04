package com.example.backend.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class LocationUpdateRequest {
    private BigDecimal longitude;
    private BigDecimal latitude;
}
