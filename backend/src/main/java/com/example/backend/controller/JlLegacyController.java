package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.dto.LegacyDetainOptions;
import com.example.backend.service.JlLegacyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/legacy")
@CrossOrigin(origins = "*")
public class JlLegacyController {

    @Autowired
    private JlLegacyService jlLegacyService;

    @GetMapping("/detain-options")
    public Result<LegacyDetainOptions> detainOptions() {
        try {
            return Result.success(jlLegacyService.detainOptions());
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
}
