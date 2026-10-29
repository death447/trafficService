package com.example.backend.service;

import com.example.backend.common.PageParams;
import com.example.backend.entity.OperLogSummary;
import com.example.backend.entity.SysOperLog;
import com.example.backend.mapper.SysOperLogMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OperationLogServiceTest {

    @Mock SysOperLogMapper mapper;
    @InjectMocks OperationLogService service;

    @Test
    void listPassesTrimmedFiltersAndReturnsPageShape() {
        LocalDateTime from = LocalDateTime.of(2026, 10, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 10, 29, 0, 0);
        PageParams pp = PageParams.normalize(2, 20);

        OperLogSummary row = new OperLogSummary();
        row.setId(7L);
        row.setModule("派单管理");
        when(mapper.count("派单管理", "派单", "admin", "RO2026", 1, from, to)).thenReturn(3L);
        when(mapper.selectPage("派单管理", "派单", "admin", "RO2026", 1, from, to, 20, 20))
                .thenReturn(List.of(row));

        Map<String, Object> result = service.list(" 派单管理 ", " 派单 ", " admin ", " RO2026 ", 1, from, to, pp);

        assertEquals(3L, result.get("total"));
        assertEquals(2, result.get("page"));
        assertEquals(20, result.get("size"));
        assertEquals(1, ((List<?>) result.get("list")).size());
        verify(mapper).count("派单管理", "派单", "admin", "RO2026", 1, from, to);
        verify(mapper).selectPage("派单管理", "派单", "admin", "RO2026", 1, from, to, 20, 20);
    }

    @Test
    void blankFiltersBecomeNull() {
        PageParams pp = PageParams.normalize(1, 10);
        when(mapper.count(null, null, null, null, null, null, null)).thenReturn(0L);
        when(mapper.selectPage(null, null, null, null, null, null, null, 0, 10)).thenReturn(List.of());

        service.list("", "  ", null, "", null, null, null, pp);

        verify(mapper).count(null, null, null, null, null, null, null);
    }

    @Test
    void detailReturnsRow() {
        SysOperLog row = new SysOperLog();
        row.setId(9L);
        when(mapper.findById(9L)).thenReturn(row);

        assertSame(row, service.detail(9L));
    }

    @Test
    void detailThrowsWhenMissing() {
        when(mapper.findById(404L)).thenReturn(null);

        RuntimeException e = assertThrows(RuntimeException.class, () -> service.detail(404L));
        assertEquals("日志不存在", e.getMessage());
    }

    @Test
    void detailThrowsWhenIdIsNull() {
        RuntimeException e = assertThrows(RuntimeException.class, () -> service.detail(null));
        assertEquals("日志不存在", e.getMessage());
        verify(mapper, never()).findById(any());
    }

    @Test
    void optionsReturnsModulesAndActions() {
        when(mapper.distinctModules()).thenReturn(List.of("派单管理", "救援执行"));
        when(mapper.distinctActions(null)).thenReturn(List.of("派单", "接单"));

        Map<String, Object> result = service.options();

        assertEquals(List.of("派单管理", "救援执行"), result.get("modules"));
        assertEquals(List.of("派单", "接单"), result.get("actions"));
    }
}
