package com.example.backend.controller;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.PageParams;
import com.example.backend.common.Result;
import com.example.backend.dto.AbortDispatchRequest;
import com.example.backend.dto.LocationUpdateRequest;
import com.example.backend.dto.AssignDispatchRequest;
import com.example.backend.dto.DispatchOverview;
import com.example.backend.dto.ReassignAccidentVehicleRequest;
import com.example.backend.dto.SelfLeftRequest;
import com.example.backend.entity.DispatchAccidentVehicle;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.security.CustomUserDetails;
import com.example.backend.service.AccidentVehicleClaimService;
import com.example.backend.service.DispatchOrderService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

import java.util.Map;

@RestController
@RequestMapping("/api/dispatch")
@CrossOrigin(origins = "*")
public class DispatchController {

    @Autowired
    private DispatchOrderService dispatchOrderService;

    @Autowired
    private AccidentVehicleClaimService claimService;

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('dispatch:query')")
    public Result<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String orderNo,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String address,
            @RequestParam(required = false) Long dispatcherId) {

        PageParams pp = PageParams.normalize(page, size);
        return Result.success(dispatchOrderService.list(orderNo, status, address, dispatcherId, pp));
    }

    @GetMapping("/overview")
    @PreAuthorize("hasAuthority('dispatch:query')")
    public Result<DispatchOverview> overview() {
        return Result.success(dispatchOrderService.overview());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('dispatch:query')")
    public Result<DispatchOrder> getById(@PathVariable Long id) {
        DispatchOrder order = dispatchOrderService.findById(id);
        if (order == null) {
            return Result.error("工单不存在");
        }
        return Result.success(order);
    }

    @PostMapping
    @OperationLog(module = "派单管理", action = "创建工单", bizType = "dispatch_order")
    @PreAuthorize("hasAuthority('dispatch:add')")
    public Result<DispatchOrder> create(@RequestBody DispatchOrder order) {
        try {
            Long dispatcherId = currentUserId();
            boolean success = dispatchOrderService.create(order, dispatcherId);
            if (success) {
                // 返回 enrich 后的详情（含事故车子表、车辆车牌等）
                return Result.success(dispatchOrderService.findById(order.getId()));
            }
            return Result.error("创建工单失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    @OperationLog(module = "派单管理", action = "编辑工单", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('dispatch:edit')")
    public Result<DispatchOrder> update(@PathVariable Long id, @RequestBody DispatchOrder order) {
        order.setId(id);
        try {
            boolean success = dispatchOrderService.update(order);
            if (success) {
                return Result.success(dispatchOrderService.findById(id));
            }
            return Result.error("更新工单失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{orderId}/accident-vehicles")
    @OperationLog(module = "派单管理", action = "补录事故车", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('dispatch:edit')")
    public Result<DispatchOrder> appendAccidentVehicle(
            @PathVariable Long orderId, @RequestBody DispatchAccidentVehicle vehicle) {
        try {
            dispatchOrderService.appendAccidentVehicle(orderId, vehicle);
            return Result.success(dispatchOrderService.findById(orderId));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/location")
    @OperationLog(module = "派单管理", action = "补事故坐标", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('dispatch:edit')")
    public Result<DispatchOrder> updateLocation(@PathVariable Long id, @RequestBody LocationUpdateRequest request) {
        try {
            BigDecimal longitude = request == null ? null : request.getLongitude();
            BigDecimal latitude = request == null ? null : request.getLatitude();
            dispatchOrderService.updateLocation(id, longitude, latitude);
            return Result.success(dispatchOrderService.findById(id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/assign")
    @OperationLog(module = "派单管理", action = "派单", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('dispatch:dispatch')")
    public Result<DispatchOrder> assign(@PathVariable Long id, @Valid @RequestBody AssignDispatchRequest request) {
        try {
            java.util.LinkedHashSet<Long> ids = new java.util.LinkedHashSet<>();
            if (request.getVehicleIds() != null) {
                ids.addAll(request.getVehicleIds());
            }
            if (request.getVehicleId() != null) {
                ids.add(request.getVehicleId());
            }
            dispatchOrderService.assign(id, new java.util.ArrayList<>(ids));
            return Result.success(dispatchOrderService.findById(id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/complete")
    @OperationLog(module = "派单管理", action = "完成工单", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('dispatch:complete')")
    public Result<DispatchOrder> complete(@PathVariable Long id) {
        try {
            dispatchOrderService.complete(id);
            return Result.success(dispatchOrderService.findById(id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/abort")
    @OperationLog(module = "派单管理", action = "中止工单", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('dispatch:abort')")
    public Result<DispatchOrder> abort(@PathVariable Long id, @Valid @RequestBody AbortDispatchRequest request) {
        try {
            dispatchOrderService.abort(id, request.getAbortReason());
            return Result.success(dispatchOrderService.findById(id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{orderId}/accident-vehicles/{avId}/reassign")
    @OperationLog(module = "派单管理", action = "改派事故车", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('dispatch:dispatch')")
    public Result<Void> reassignAccidentVehicle(
            @PathVariable Long orderId,
            @PathVariable Long avId,
            @RequestBody ReassignAccidentVehicleRequest request) {
        try {
            if (request == null || request.getAssignmentId() == null) {
                return Result.error("请选择救援车辆");
            }
            claimService.reassign(orderId, avId, request.getAssignmentId());
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{orderId}/accident-vehicles/{avId}/release")
    @OperationLog(module = "派单管理", action = "释放认领", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('dispatch:dispatch')")
    public Result<Void> releaseAccidentVehicle(
            @PathVariable Long orderId, @PathVariable Long avId) {
        try {
            claimService.forceRelease(orderId, avId, "调度员释放");
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{orderId}/accident-vehicles/{avId}/self-left")
    @OperationLog(module = "派单管理", action = "标记事故车自离", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('dispatch:edit')")
    public Result<Void> markAccidentVehicleSelfLeft(
            @PathVariable Long orderId, @PathVariable Long avId,
            @RequestBody SelfLeftRequest request) {
        try {
            String remark = request == null ? null : request.getRemark();
            claimService.markSelfLeft(orderId, avId, null, remark);
            dispatchOrderService.settleIdleAssignments(orderId);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    private Long currentUserId() {
        CustomUserDetails principal =
                (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal.getId();
    }
}
