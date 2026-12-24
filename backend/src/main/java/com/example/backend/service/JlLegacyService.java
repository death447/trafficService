package com.example.backend.service;

import com.example.backend.dto.LegacyDetainOptions;
import com.example.backend.entity.SysDictItem;
import com.example.backend.mapper.SysDictItemMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class JlLegacyService {

    @Autowired
    private SysDictItemMapper mapper;

    public LegacyDetainOptions detainOptions() {
        LegacyDetainOptions options = new LegacyDetainOptions();
        options.setDepts(enabledNames(SysDictService.TYPE_DETAIN_DEPT));
        options.setMethods(enabledNames(SysDictService.TYPE_RESCUE_METHOD));
        options.setTypes(enabledNames(SysDictService.TYPE_VEHICLE_TYPE));
        options.setColors(enabledNames(SysDictService.TYPE_VEHICLE_COLOR));
        options.setBrands(brands());
        return options;
    }

    private List<String> enabledNames(String dictType) {
        List<String> names = new ArrayList<>();
        for (SysDictItem row : enabledRows(dictType)) {
            if (row.getName() == null || row.getName().isBlank()) {
                continue;
            }
            names.add(row.getName().trim());
        }
        return names;
    }

    private List<LegacyDetainOptions.LegacyBrand> brands() {
        List<LegacyDetainOptions.LegacyBrand> brands = new ArrayList<>();
        for (SysDictItem row : enabledRows(SysDictService.TYPE_VEHICLE_BRAND)) {
            if (row.getName() == null || row.getName().isBlank()) {
                continue;
            }
            LegacyDetainOptions.LegacyBrand brand = new LegacyDetainOptions.LegacyBrand();
            brand.setName(row.getName().trim());
            String letter = row.getRemark() == null ? "" : row.getRemark().trim().toUpperCase();
            brand.setRemark(letter);
            brands.add(brand);
        }
        return brands;
    }

    private List<SysDictItem> enabledRows(String dictType) {
        List<SysDictItem> rows = mapper.findByType(dictType);
        if (rows == null) {
            return List.of();
        }
        return rows.stream()
                .filter(row -> "ENABLED".equals(row.getStatus()))
                .sorted(Comparator
                        .comparing(SysDictItem::getSortOrder,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(SysDictItem::getId,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }
}
