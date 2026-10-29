package com.example.backend.controller;

import com.example.backend.common.PageParams;
import com.example.backend.entity.SysOperLog;
import com.example.backend.security.CustomUserDetailsService;
import com.example.backend.security.JwtTokenProvider;
import com.example.backend.service.OperationLogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OperationLogController.class)
@AutoConfigureMockMvc(addFilters = false)
class OperationLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OperationLogService operationLogService;
    @MockBean
    private JwtTokenProvider tokenProvider;
    @MockBean
    private CustomUserDetailsService userDetailsService;

    @Test
    void listReturnsPage() throws Exception {
        when(operationLogService.list(any(), any(), any(), any(), any(), any(), any(), any(PageParams.class)))
                .thenReturn(Map.of("list", List.of(), "total", 0, "page", 1, "size", 10));

        mockMvc.perform(get("/api/operation-logs")
                        .param("module", "派单管理")
                        .param("status", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void listParsesDateTimeRange() throws Exception {
        when(operationLogService.list(eq("派单管理"), eq("派单"), eq("admin"), eq("RO2026"),
                eq(1), eq(LocalDateTime.of(2026, 10, 1, 0, 0)),
                eq(LocalDateTime.of(2026, 10, 29, 23, 59, 59)), any(PageParams.class)))
                .thenReturn(Map.of("list", List.of(), "total", 0, "page", 1, "size", 10));

        mockMvc.perform(get("/api/operation-logs")
                        .param("module", "派单管理")
                        .param("action", "派单")
                        .param("operator", "admin")
                        .param("bizNo", "RO2026")
                        .param("status", "1")
                        .param("from", "2026-10-01 00:00:00")
                        .param("to", "2026-10-29 23:59:59"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(operationLogService).list(eq("派单管理"), eq("派单"), eq("admin"), eq("RO2026"),
                eq(1), eq(LocalDateTime.of(2026, 10, 1, 0, 0)),
                eq(LocalDateTime.of(2026, 10, 29, 23, 59, 59)), any(PageParams.class));
    }

    @Test
    void detailReturnsLog() throws Exception {
        SysOperLog row = new SysOperLog();
        row.setId(9L);
        row.setModule("派单管理");
        when(operationLogService.detail(9L)).thenReturn(row);

        mockMvc.perform(get("/api/operation-logs/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(9))
                .andExpect(jsonPath("$.data.module").value("派单管理"));
    }

    @Test
    void detailReturnsErrorWhenMissing() throws Exception {
        when(operationLogService.detail(404L)).thenThrow(new RuntimeException("日志不存在"));

        mockMvc.perform(get("/api/operation-logs/404"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message").value("日志不存在"));
    }

    @Test
    void optionsReturnsFilterValues() throws Exception {
        when(operationLogService.options())
                .thenReturn(Map.of("modules", List.of("派单管理"), "actions", List.of("派单")));

        mockMvc.perform(get("/api/operation-logs/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.modules[0]").value("派单管理"))
                .andExpect(jsonPath("$.data.actions[0]").value("派单"));
    }
}
