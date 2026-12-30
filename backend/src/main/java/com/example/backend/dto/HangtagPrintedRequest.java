package com.example.backend.dto;

import lombok.Data;

import java.util.List;

@Data
public class HangtagPrintedRequest {
    private List<Long> ids;
}
