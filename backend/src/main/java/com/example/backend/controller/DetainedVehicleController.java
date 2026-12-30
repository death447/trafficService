package com.example.backend.controller;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.PageParams;
import com.example.backend.common.Result;
import com.example.backend.dto.DetainClearRequest;
import com.example.backend.dto.DetainInRequest;
import com.example.backend.dto.DetainOutRequest;
import com.example.backend.dto.DetainUpdateRequest;
import com.example.backend.dto.HangtagPrintedRequest;
import com.example.backend.entity.DetainMedia;
import com.example.backend.entity.DetainedVehicle;
import com.example.backend.security.CustomUserDetails;
import com.example.backend.service.DetainedVehicleService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/detain")
@CrossOrigin(origins = "*")
public class DetainedVehicleController {

    @Autowired
    private DetainedVehicleService detainedVehicleService;

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('detain:query')")
    public Result<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String plateNo,
            @RequestParam(required = false) String detainNo,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long parkingLotId,
            @RequestParam(required = false) String detainDept,
            @RequestParam(required = false) String rescuerName,
            @RequestParam(required = false) String inTimeFrom,
            @RequestParam(required = false) String inTimeTo,
            @RequestParam(required = false) String outTimeFrom,
            @RequestParam(required = false) String outTimeTo,
            @RequestParam(required = false) String keyword) {
        PageParams pp = PageParams.normalize(page, size);
        return Result.success(detainedVehicleService.list(
                plateNo, detainNo, status, parkingLotId, detainDept, rescuerName,
                parseTime(inTimeFrom), parseTime(inTimeTo), parseTime(outTimeFrom), parseTime(outTimeTo),
                keyword, pp));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAuthority('detain:query')")
    public void export(
            @RequestParam(required = false) String plateNo,
            @RequestParam(required = false) String detainNo,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long parkingLotId,
            @RequestParam(required = false) String detainDept,
            @RequestParam(required = false) String rescuerName,
            @RequestParam(required = false) String inTimeFrom,
            @RequestParam(required = false) String inTimeTo,
            @RequestParam(required = false) String outTimeFrom,
            @RequestParam(required = false) String outTimeTo,
            @RequestParam(required = false) String keyword,
            HttpServletResponse response) throws Exception {
        try {
            byte[] bytes = detainedVehicleService.export(
                    plateNo, detainNo, status, parkingLotId, detainDept, rescuerName,
                    parseTime(inTimeFrom), parseTime(inTimeTo), parseTime(outTimeFrom), parseTime(outTimeTo),
                    keyword);
            String filename = "detain_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
            response.setContentLength(bytes.length);
            response.getOutputStream().write(bytes);
        } catch (RuntimeException e) {
            response.setStatus(200);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            String message = e.getMessage() != null ? e.getMessage() : "导出失败";
            response.getWriter().write("{\"code\":400,\"message\":\"" +
                    message.replace("\"", "'") + "\",\"data\":null}");
        }
    }

    @GetMapping("/entry-no")
    @PreAuthorize("hasAuthority('detain:add')")
    public Result<Map<String, String>> entryNo() {
        return Result.success(Map.of("entryNo", detainedVehicleService.allocateEntryNo()));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('detain:query')")
    public Result<Map<String, Object>> stats(@RequestParam(required = false) String status) {
        return Result.success(detainedVehicleService.typeDeptStats(status));
    }

    @GetMapping("/yards")
    @PreAuthorize("hasAuthority('detain:query')")
    public Result<List<Map<String, Object>>> yards() {
        return Result.success(detainedVehicleService.parkingYards());
    }

    @GetMapping("/yards/unassigned")
    @PreAuthorize("hasAuthority('detain:query')")
    public Result<Map<String, Object>> unassigned(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status) {
        return Result.success(detainedVehicleService.listUnassigned(status, PageParams.normalize(page, size)));
    }

    @GetMapping("/active-orders")
    @PreAuthorize("hasAuthority('detain:query')")
    public Result<Map<String, Object>> listActiveOrders(@RequestParam(required = false) String plateNo) {
        try {
            return Result.success(Map.of("list", detainedVehicleService.listActiveOrdersByPlate(plateNo)));
        } catch (RuntimeException e) {
            if ("请输入车牌".equals(e.getMessage())) {
                return Result.error(400, e.getMessage());
            }
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/hangtags")
    @PreAuthorize("hasAuthority('hangtag:manage')")
    public Result<Map<String, Object>> listHangtags(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String plateNo,
            @RequestParam(required = false) String detainNo,
            @RequestParam(required = false) String status) {
        PageParams pp = PageParams.normalize(page, size);
        return Result.success(detainedVehicleService.listHangtags(plateNo, detainNo, status, pp));
    }

    @GetMapping("/hangtags/unprinted")
    @PreAuthorize("hasAuthority('hangtag:manage')")
    public Result<Map<String, Object>> unprintedHangtags() {
        return Result.success(Map.of("list", detainedVehicleService.listUnprintedHangtags()));
    }

    @PostMapping("/hangtags/printed")
    @OperationLog(module = "入库吊牌", action = "标记吊牌已打印", bizType = "detained_vehicle")
    @PreAuthorize("hasAuthority('hangtag:manage')")
    public Result<Map<String, Integer>> markHangtagsPrinted(@RequestBody HangtagPrintedRequest body) {
        try {
            List<Long> ids = body == null ? null : body.getIds();
            int updated = detainedVehicleService.markHangtagsPrinted(ids);
            return Result.success(Map.of("updated", updated));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/hangtags/{id}")
    @PreAuthorize("hasAuthority('hangtag:manage')")
    public Result<DetainedVehicle> getHangtag(@PathVariable Long id) {
        DetainedVehicle vehicle = detainedVehicleService.getHangtag(id);
        if (vehicle == null) {
            return Result.error("扣留车辆不存在");
        }
        return Result.success(vehicle);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('detain:query')")
    public Result<DetainedVehicle> getById(@PathVariable Long id) {
        DetainedVehicle vehicle = detainedVehicleService.findById(id);
        if (vehicle == null) {
            return Result.error("扣留车辆不存在");
        }
        return Result.success(vehicle);
    }

    @PostMapping
    @OperationLog(module = "扣留车辆", action = "入库登记", bizType = "detained_vehicle", bizNo = "#request.plateNo")
    @PreAuthorize("hasAuthority('detain:add')")
    public Result<DetainedVehicle> checkIn(@RequestBody DetainInRequest request) {
        try {
            return Result.success(detainedVehicleService.checkIn(request, currentUserId()));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    @OperationLog(module = "扣留车辆", action = "编辑", bizType = "detained_vehicle", bizNo = "#id")
    @PreAuthorize("hasAuthority('detain:edit')")
    public Result<Void> update(@PathVariable Long id, @RequestBody DetainUpdateRequest request) {
        try {
            boolean success = detainedVehicleService.update(id, request);
            if (success) {
                return Result.success(null);
            }
            return Result.error("更新失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/out")
    @OperationLog(module = "扣留车辆", action = "出库", bizType = "detained_vehicle", bizNo = "#id")
    @PreAuthorize("hasAuthority('detain:out')")
    public Result<Void> checkOut(@PathVariable Long id, @RequestBody(required = false) DetainOutRequest request) {
        try {
            LocalDateTime outTime = request == null ? null : request.getOutTime();
            boolean success = detainedVehicleService.checkOut(id, currentUserId(), outTime);
            if (success) {
                return Result.success(null);
            }
            return Result.error("出库失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/clear")
    @OperationLog(module = "扣留车辆", action = "清理", bizType = "detained_vehicle", bizNo = "#id")
    @PreAuthorize("hasAuthority('detain:clear')")
    public Result<Void> clear(@PathVariable Long id, @RequestBody(required = false) DetainClearRequest request) {
        try {
            LocalDateTime clearedAt = request == null ? null : request.getClearedAt();
            boolean success = detainedVehicleService.clear(id, clearedAt);
            if (success) {
                return Result.success(null);
            }
            return Result.error("清理失败");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @OperationLog(module = "扣留车辆", action = "删除误入库", bizType = "detained_vehicle", bizNo = "#id")
    @PreAuthorize("hasAuthority('detain:delete')")
    public Result<Void> deleteInYard(@PathVariable Long id) {
        try {
            detainedVehicleService.deleteInYard(id);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/{id}/media")
    @PreAuthorize("hasAuthority('detain:query')")
    public Result<List<DetainMedia>> listMedia(@PathVariable Long id) {
        try {
            return Result.success(detainedVehicleService.listMedia(id));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/media")
    @OperationLog(module = "扣留车辆", action = "上传取证材料", bizType = "detained_vehicle", bizNo = "#id")
    @PreAuthorize("hasAuthority('detain:add') or hasAuthority('detain:out')")
    public Result<DetainMedia> addMedia(
            @PathVariable Long id,
            @RequestParam MultipartFile file,
            @RequestParam String bizType) {
        try {
            return Result.success(detainedVehicleService.addMedia(id, bizType, file, currentUserId()));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}/media/{mediaId}")
    @OperationLog(module = "扣留车辆", action = "删除取证材料", bizType = "detained_vehicle", bizNo = "#id")
    @PreAuthorize("hasAuthority('detain:edit')")
    public Result<Void> deleteMedia(@PathVariable Long id, @PathVariable Long mediaId) {
        try {
            detainedVehicleService.deleteMedia(id, mediaId);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    private LocalDateTime parseTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim().replace(' ', 'T');
        if (text.length() == 16) {
            text = text + ":00";
        }
        return LocalDateTime.parse(text);
    }

    private Long currentUserId() {
        CustomUserDetails principal =
                (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal.getId();
    }
}
