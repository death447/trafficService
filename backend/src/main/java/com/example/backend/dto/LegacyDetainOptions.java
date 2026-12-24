package com.example.backend.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class LegacyDetainOptions {
    private List<String> depts = new ArrayList<>();
    private List<String> methods = new ArrayList<>();
    private List<String> types = new ArrayList<>();
    private List<String> colors = new ArrayList<>();
    private List<LegacyBrand> brands = new ArrayList<>();

    @Data
    public static class LegacyBrand {
        private String name;
        private String remark;
    }
}
