package com.example.backend.service;

import com.example.backend.common.PageParams;
import com.example.backend.entity.OperLogSummary;
import com.example.backend.entity.SysOperLog;
import com.example.backend.mapper.SysOperLogMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OperationLogService {

    @Autowired
    private SysOperLogMapper mapper;

    public Map<String, Object> list(String module, String action, String operator, String bizNo,
                                    Integer status, LocalDateTime from, LocalDateTime to, PageParams pp) {
        String m = trimToNull(module);
        String a = trimToNull(action);
        String op = trimToNull(operator);
        String bn = trimToNull(bizNo);
        long total = mapper.count(m, a, op, bn, status, from, to);
        List<OperLogSummary> rows = mapper.selectPage(m, a, op, bn, status, from, to,
                pp.getOffset(), pp.getSize());
        return pp.toResult(rows, total);
    }

    public SysOperLog detail(Long id) {
        SysOperLog row = id == null ? null : mapper.findById(id);
        if (row == null) {
            throw new RuntimeException("日志不存在");
        }
        return row;
    }

    public Map<String, Object> options() {
        Map<String, Object> result = new HashMap<>();
        result.put("modules", mapper.distinctModules());
        result.put("actions", mapper.distinctActions(null));
        return result;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
