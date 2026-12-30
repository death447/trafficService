package com.example.backend.controller;

import com.example.backend.security.CustomUserDetailsService;
import com.example.backend.security.JwtTokenProvider;
import com.example.backend.service.DetainedVehicleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = DetainedVehicleController.class)
@AutoConfigureMockMvc(addFilters = false)
class DetainedVehicleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DetainedVehicleService detainedVehicleService;
    @MockBean
    private JwtTokenProvider tokenProvider;
    @MockBean
    private CustomUserDetailsService userDetailsService;

    @Test
    void listHangtagsReturnsPagedRows() throws Exception {
        when(detainedVehicleService.listHangtags(isNull(), isNull(), isNull(), any()))
                .thenReturn(java.util.Map.of("list", List.of(), "total", 0, "page", 1, "size", 20));

        mockMvc.perform(get("/api/detain/hangtags").param("page", "1").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void markHangtagsPrintedAcceptsNumericJsonIds() throws Exception {
        when(detainedVehicleService.markHangtagsPrinted(any())).thenReturn(1);

        mockMvc.perform(post("/api/detain/hangtags/printed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[32548]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.updated").value(1));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> captor = ArgumentCaptor.forClass(List.class);
        verify(detainedVehicleService).markHangtagsPrinted(captor.capture());
        List<?> ids = captor.getValue();
        assertEquals(1, ids.size());
        assertEquals(Long.class, ids.get(0).getClass());
        assertEquals(32548L, ((Number) ids.get(0)).longValue());
    }
}
