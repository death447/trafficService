package com.example.backend.service;

import com.example.backend.dto.LegacyDetainOptions;
import com.example.backend.entity.SysDictItem;
import com.example.backend.mapper.SysDictItemMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JlLegacyServiceTest {

    @Mock SysDictItemMapper mapper;
    @InjectMocks JlLegacyService service;

    @Test
    void detainOptionsReadsEnabledDictRowsOnly() {
        when(mapper.findByType("DETAIN_DEPT")).thenReturn(List.of(
                item(2L, "二大队", 2, "ENABLED", null),
                item(1L, "一大队", 1, "ENABLED", null),
                item(3L, "三大队", 6, "DISABLED", null)));
        when(mapper.findByType("RESCUE_METHOD")).thenReturn(List.of(
                item(4L, "清障", 1, "ENABLED", null),
                item(5L, "其他", 4, "ENABLED", null)));
        when(mapper.findByType("VEHICLE_TYPE")).thenReturn(List.of(
                item(6L, "轿车", 1, "ENABLED", null)));
        when(mapper.findByType("VEHICLE_COLOR")).thenReturn(List.of(
                item(7L, "红色", 1, "ENABLED", null)));
        when(mapper.findByType("VEHICLE_BRAND")).thenReturn(List.of(
                item(9L, "宝马", 2, "ENABLED", "b"),
                item(8L, "奥迪", 1, "ENABLED", "a"),
                item(10L, "旧厂牌", 3, "DISABLED", "x")));

        LegacyDetainOptions options = service.detainOptions();

        assertEquals(List.of("一大队", "二大队"), options.getDepts());
        assertEquals(List.of("清障", "其他"), options.getMethods());
        assertEquals(List.of("轿车"), options.getTypes());
        assertEquals(List.of("红色"), options.getColors());
        assertEquals(2, options.getBrands().size());
        assertEquals("奥迪", options.getBrands().get(0).getName());
        assertEquals("A", options.getBrands().get(0).getRemark());
        assertEquals("宝马", options.getBrands().get(1).getName());
        assertEquals("B", options.getBrands().get(1).getRemark());
    }

    private SysDictItem item(Long id, String name, int sortOrder, String status, String remark) {
        SysDictItem row = new SysDictItem();
        row.setId(id);
        row.setName(name);
        row.setSortOrder(sortOrder);
        row.setStatus(status);
        row.setRemark(remark);
        return row;
    }
}
