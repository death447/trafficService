package com.example.backend.controller;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.PageParams;
import com.example.backend.common.Result;
import com.example.backend.dto.ScheduleRequest;
import com.example.backend.entity.DutySchedule;
import com.example.backend.service.DutyScheduleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/schedule")
@CrossOrigin(origins = "*")
public class ScheduleController {

    @Autowired
    private DutyScheduleService dutyScheduleService;

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('schedule:query')")
    public Result<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String roleType,
            @RequestParam(required = false) Long districtId,
            @RequestParam(required = false) Long userId) {
        PageParams pp = PageParams.normalize(page, size);
        return Result.success(dutyScheduleService.list(from, to, roleType, districtId, userId, pp));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('schedule:query')")
    public Result<DutySchedule> getById(@PathVariable Long id) {
        DutySchedule schedule = dutyScheduleService.findById(id);
        if (schedule == null) {
            return Result.error("排班不存在");
        }
        return Result.success(schedule);
    }

    @PostMapping
    @OperationLog(module = "排班管理", action = "新增排班", bizType = "duty_schedule")
    @PreAuthorize("hasAuthority('schedule:add')")
    public Result<Void> create(@RequestBody ScheduleRequest request) {
        try {
            boolean success = dutyScheduleService.create(request);
            if (success) {
                return Result.success(null);
            }
            return Result.error("创建排班失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    @OperationLog(module = "排班管理", action = "编辑排班", bizType = "duty_schedule", bizNo = "#id")
    @PreAuthorize("hasAuthority('schedule:edit')")
    public Result<Void> update(@PathVariable Long id, @RequestBody ScheduleRequest request) {
        try {
            boolean success = dutyScheduleService.update(id, request);
            if (success) {
                return Result.success(null);
            }
            return Result.error("更新排班失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @OperationLog(module = "排班管理", action = "删除排班", bizType = "duty_schedule", bizNo = "#id")
    @PreAuthorize("hasAuthority('schedule:delete')")
    public Result<Void> delete(@PathVariable Long id) {
        try {
            boolean success = dutyScheduleService.delete(id);
            if (success) {
                return Result.success(null);
            }
            return Result.error("删除排班失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
}
