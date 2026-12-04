package com.example.backend.controller;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.Result;
import com.example.backend.dto.BindVehicleRequest;
import com.example.backend.dto.CheckinRequest;
import com.example.backend.dto.DetainInRequest;
import com.example.backend.dto.DetainUpdateRequest;
import com.example.backend.dto.LocationReportRequest;
import com.example.backend.dto.LocationReportResponse;
import com.example.backend.dto.ParkRequest;
import com.example.backend.dto.RejectRequest;
import com.example.backend.dto.RescuerProfileUpdateRequest;
import com.example.backend.dto.RescuerTaskDetail;
import com.example.backend.dto.SceneRequest;
import com.example.backend.dto.SelfLeftRequest;
import com.example.backend.entity.DetainMedia;
import com.example.backend.entity.DetainedVehicle;
import com.example.backend.entity.DispatchAccidentVehicle;
import com.example.backend.entity.DispatchMedia;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.entity.ParkingArea;
import com.example.backend.entity.ParkingLot;
import com.example.backend.entity.RescueVehicle;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.CustomUserDetails;
import com.example.backend.service.AccidentVehicleClaimService;
import com.example.backend.service.DispatchOrderService;
import com.example.backend.service.RescuerMobileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/mobile/rescuer")
@CrossOrigin(origins = "*")
public class RescuerMobileController {

    @Autowired
    private RescuerMobileService rescuerMobileService;

    @Autowired
    private DispatchOrderService dispatchOrderService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private AccidentVehicleClaimService claimService;

    @GetMapping("/profile")
    @PreAuthorize("hasAuthority('rescuer:profile')")
    public Result<User> getProfile() {
        User user = userMapper.findById(currentUserId());
        if (user == null) {
            return Result.error("用户不存在");
        }
        return Result.success(user);
    }

    @PutMapping("/profile")
    @OperationLog(module = "救援执行", action = "修改个人资料")
    @PreAuthorize("hasAuthority('rescuer:profile')")
    public Result<User> updateProfile(@RequestBody RescuerProfileUpdateRequest request) {
        try {
            rescuerMobileService.updateProfile(currentUserId(), request);
            return Result.success(userMapper.findById(currentUserId()));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/bind-vehicle")
    @OperationLog(module = "救援执行", action = "绑定救援车辆", bizType = "rescue_vehicle")
    @PreAuthorize("hasAuthority('rescuer:bind-vehicle')")
    public Result<RescueVehicle> bindVehicle(@RequestBody BindVehicleRequest request) {
        try {
            return Result.success(rescuerMobileService.bindVehicle(currentUserId(), request));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/vehicle")
    @PreAuthorize("hasAuthority('rescuer:bind-vehicle')")
    public Result<RescueVehicle> getBoundVehicle() {
        return Result.success(rescuerMobileService.getBoundVehicle(currentUserId()));
    }

    @PostMapping("/location")
    @OperationLog(module = "救援执行", action = "上报位置")
    @PreAuthorize("hasAuthority('rescuer:location')")
    public Result<LocationReportResponse> reportLocation(@RequestBody LocationReportRequest request) {
        try {
            return Result.success(rescuerMobileService.reportLocation(currentUserId(), request));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/tasks")
    @PreAuthorize("hasAuthority('rescuer:task')")
    public Result<List<DispatchOrder>> listTasks(@RequestParam(defaultValue = "todo") String tab) {
        try {
            return Result.success(rescuerMobileService.listTasks(currentUserId(), tab));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/tasks/{id}")
    @PreAuthorize("hasAuthority('rescuer:task')")
    public Result<RescuerTaskDetail> getTask(@PathVariable Long id) {
        try {
            return Result.success(rescuerMobileService.getTask(currentUserId(), id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{id}/accept")
    @OperationLog(module = "救援执行", action = "接单", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:accept')")
    public Result<DispatchOrder> accept(@PathVariable Long id) {
        try {
            Long userId = currentUserId();
            dispatchOrderService.accept(id, userId);
            return Result.success(rescuerMobileService.getTask(userId, id).getOrder());
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{id}/reject")
    @OperationLog(module = "救援执行", action = "退单", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:reject')")
    public Result<DispatchOrder> reject(@PathVariable Long id, @RequestBody RejectRequest request) {
        try {
            String reason = request != null ? request.getReason() : null;
            dispatchOrderService.reject(id, currentUserId(), reason);
            return Result.success(dispatchOrderService.findById(id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{id}/checkin")
    @OperationLog(module = "救援执行", action = "现场签到", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:checkin')")
    public Result<DispatchOrder> checkin(@PathVariable Long id, @RequestBody CheckinRequest request) {
        try {
            Long userId = currentUserId();
            if (request == null) {
                return Result.error("签到参数无效");
            }
            dispatchOrderService.checkin(id, userId, request.getLng(), request.getLat(),
                    request.getMode(), request.getRemark());
            return Result.success(rescuerMobileService.getTask(userId, id).getOrder());
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{id}/scene")
    @OperationLog(module = "救援执行", action = "保存现场信息", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:scene')")
    public Result<Void> saveScene(@PathVariable Long id, @RequestBody SceneRequest request) {
        try {
            rescuerMobileService.saveScene(currentUserId(), id, request);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{id}/park")
    @OperationLog(module = "救援执行", action = "保存停车信息", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<Void> savePark(@PathVariable Long id, @RequestBody ParkRequest request) {
        try {
            rescuerMobileService.savePark(currentUserId(), id, request);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/parking-lots")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<List<ParkingLot>> listParkingLots() {
        try {
            return Result.success(rescuerMobileService.listEnabledParkingLots());
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/parking-lots/{lotId}/areas")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<List<ParkingArea>> listParkingAreas(@PathVariable Long lotId) {
        try {
            return Result.success(rescuerMobileService.listParkingAreas(lotId));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{id}/detain-in")
    @OperationLog(module = "救援执行", action = "入库登记", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<DetainedVehicle> detainIn(@PathVariable Long id, @RequestBody DetainInRequest request) {
        try {
            return Result.success(rescuerMobileService.detainIn(currentUserId(), id, request));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/tasks/{id}/detain")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<DetainedVehicle> getTaskDetain(@PathVariable Long id) {
        try {
            return Result.success(rescuerMobileService.getTaskDetain(currentUserId(), id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/tasks/{id}/entry-no")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<String> previewEntryNo(@PathVariable Long id) {
        try {
            return Result.success(rescuerMobileService.previewEntryNo(currentUserId(), id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/detain/{detainId}")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<DetainedVehicle> getDetain(@PathVariable Long detainId) {
        try {
            return Result.success(rescuerMobileService.getDetain(currentUserId(), detainId));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/detain/{detainId}/media")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<List<DetainMedia>> listDetainMedia(@PathVariable Long detainId) {
        try {
            return Result.success(rescuerMobileService.listDetainMedia(currentUserId(), detainId));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/detain/{detainId}")
    @OperationLog(module = "救援执行", action = "修改入库登记", bizType = "detained_vehicle", bizNo = "#detainId")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<DetainedVehicle> updateDetain(@PathVariable Long detainId,
                                                @RequestBody DetainUpdateRequest request) {
        try {
            return Result.success(rescuerMobileService.updateDetain(currentUserId(), detainId, request));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/detain/{detainId}/media")
    @OperationLog(module = "救援执行", action = "上传扣留材料", bizType = "detained_vehicle", bizNo = "#detainId")
    @PreAuthorize("hasAuthority('rescuer:park')")
    public Result<DetainMedia> addDetainMedia(@PathVariable Long detainId,
                                              @RequestParam MultipartFile file,
                                              @RequestParam String bizType) {
        try {
            return Result.success(rescuerMobileService.addDetainMedia(currentUserId(), detainId, bizType, file));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{id}/media")
    @OperationLog(module = "救援执行", action = "上传现场材料", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:scene') or hasAuthority('rescuer:park')")
    public Result<DispatchMedia> addMedia(
            @PathVariable Long id,
            @RequestParam MultipartFile file,
            @RequestParam String bizType,
            @RequestParam(required = false) Long accidentVehicleId) {
        try {
            requireMediaAuthority(bizType);
            return Result.success(rescuerMobileService.addMedia(currentUserId(), id, bizType, accidentVehicleId, file));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/tasks/{id}/media")
    @PreAuthorize("hasAuthority('rescuer:task')")
    public Result<List<DispatchMedia>> listMedia(@PathVariable Long id) {
        try {
            return Result.success(rescuerMobileService.listMedia(currentUserId(), id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/tasks/{id}/media/{mediaId}")
    @OperationLog(module = "救援执行", action = "删除现场材料", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:scene') or hasAuthority('rescuer:park')")
    public Result<Void> deleteMedia(@PathVariable Long id, @PathVariable Long mediaId) {
        try {
            DispatchMedia media = rescuerMobileService.getOwnedMedia(currentUserId(), id, mediaId);
            requireMediaAuthority(media.getBizType());
            rescuerMobileService.deleteMedia(currentUserId(), id, mediaId);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{id}/complete")
    @OperationLog(module = "救援执行", action = "完成任务", bizType = "dispatch_order", bizNo = "#id")
    @PreAuthorize("hasAuthority('rescuer:complete')")
    public Result<DispatchOrder> complete(@PathVariable Long id) {
        try {
            Long userId = currentUserId();
            rescuerMobileService.getTask(userId, id);
            dispatchOrderService.complete(id, userId);
            return Result.success(rescuerMobileService.getTask(userId, id).getOrder());
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    private Long currentAssignmentId(Long orderId) {
        return rescuerMobileService.currentAssignmentId(currentUserId(), orderId);
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles")
    @OperationLog(module = "救援执行", action = "补录事故车", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('rescuer:task')")
    public Result<DispatchAccidentVehicle> appendAccidentVehicle(
            @PathVariable Long orderId, @RequestBody DispatchAccidentVehicle vehicle) {
        try {
            return Result.success(rescuerMobileService.appendAccidentVehicle(currentUserId(), orderId, vehicle));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles/{avId}/claim")
    @OperationLog(module = "救援执行", action = "认领事故车", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('rescuer:claim')")
    public Result<DispatchAccidentVehicle> claimAccidentVehicle(
            @PathVariable Long orderId, @PathVariable Long avId) {
        try {
            Long assignmentId = currentAssignmentId(orderId);
            return Result.success(claimService.claim(orderId, avId, assignmentId));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles/{avId}/release")
    @OperationLog(module = "救援执行", action = "释放事故车", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('rescuer:claim')")
    public Result<Void> releaseAccidentVehicle(
            @PathVariable Long orderId, @PathVariable Long avId) {
        try {
            claimService.release(orderId, avId, currentAssignmentId(orderId));
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles/{avId}/done")
    @OperationLog(module = "救援执行", action = "标记事故车已处理", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('rescuer:scene')")
    public Result<Void> markAccidentVehicleDone(
            @PathVariable Long orderId, @PathVariable Long avId) {
        try {
            claimService.markDone(orderId, avId, currentAssignmentId(orderId));
            dispatchOrderService.settleIdleAssignments(orderId);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles/{avId}/self-left")
    @OperationLog(module = "救援执行", action = "标记事故车自离", bizType = "dispatch_order", bizNo = "#orderId")
    @PreAuthorize("hasAuthority('rescuer:scene')")
    public Result<Void> markAccidentVehicleSelfLeft(
            @PathVariable Long orderId, @PathVariable Long avId,
            @RequestBody SelfLeftRequest request) {
        try {
            String remark = request == null ? null : request.getRemark();
            claimService.markSelfLeft(orderId, avId, currentAssignmentId(orderId), remark);
            dispatchOrderService.settleIdleAssignments(orderId);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    private void requireMediaAuthority(String bizType) {
        String required = "DAMAGE".equals(bizType) ? "rescuer:scene"
                : "PARK".equals(bizType) ? "rescuer:park" : null;
        if (required == null) {
            throw new RuntimeException("媒体类型无效，仅支持 DAMAGE/PARK");
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean allowed = auth.getAuthorities().stream()
                .anyMatch(a -> required.equals(a.getAuthority()));
        if (!allowed) {
            throw new RuntimeException("无权上传该类型媒体");
        }
    }

    private Long currentUserId() {
        CustomUserDetails principal =
                (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal.getId();
    }
}
