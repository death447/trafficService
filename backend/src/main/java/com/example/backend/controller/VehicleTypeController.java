package com.example.backend.controller;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.PageParams;
import com.example.backend.common.Result;
import com.example.backend.dto.VehicleTypeRequest;
import com.example.backend.entity.AccidentVehicleType;
import com.example.backend.service.AccidentVehicleTypeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/vehicle-type")
@CrossOrigin(origins = "*")
public class VehicleTypeController {

    @Autowired
    private AccidentVehicleTypeService vehicleTypeService;

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('vehicle-type:query')")
    public Result<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status) {
        PageParams pp = PageParams.normalize(page, size);
        return Result.success(vehicleTypeService.list(status, pp));
    }

    @GetMapping("/enabled")
    public Result<List<AccidentVehicleType>> listEnabled() {
        return Result.success(vehicleTypeService.listEnabled());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('vehicle-type:query')")
    public Result<AccidentVehicleType> getById(@PathVariable Long id) {
        AccidentVehicleType type = vehicleTypeService.findById(id);
        if (type == null) {
            return Result.error("车型不存在");
        }
        return Result.success(type);
    }

    @PostMapping
    @OperationLog(module = "车型管理", action = "新增车型", bizType = "accident_vehicle_type")
    @PreAuthorize("hasAuthority('vehicle-type:add')")
    public Result<Void> create(@RequestBody VehicleTypeRequest request) {
        try {
            boolean success = vehicleTypeService.create(request);
            if (success) {
                return Result.success(null);
            }
            return Result.error("创建车型失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    @OperationLog(module = "车型管理", action = "编辑车型", bizType = "accident_vehicle_type", bizNo = "#id")
    @PreAuthorize("hasAuthority('vehicle-type:edit')")
    public Result<Void> update(@PathVariable Long id, @RequestBody VehicleTypeRequest request) {
        try {
            boolean success = vehicleTypeService.update(id, request);
            if (success) {
                return Result.success(null);
            }
            return Result.error("更新车型失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
}
