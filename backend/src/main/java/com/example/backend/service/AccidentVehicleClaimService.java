package com.example.backend.service;

import com.example.backend.entity.DetainedVehicle;
import com.example.backend.entity.DispatchAccidentVehicle;
import com.example.backend.entity.DispatchVehicleAssignment;
import com.example.backend.entity.RescueVehicle;
import com.example.backend.entity.User;
import com.example.backend.mapper.DetainedVehicleMapper;
import com.example.backend.mapper.DispatchAccidentVehicleMapper;
import com.example.backend.mapper.DispatchMediaMapper;
import com.example.backend.mapper.DispatchSceneVehicleMapper;
import com.example.backend.mapper.DispatchVehicleAssignmentMapper;
import com.example.backend.mapper.RescueVehicleMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.util.PlateNos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 事故车现场认领：唯一认领规则来源。
 * 一辆事故车同时只能被一辆救援车（派车记录）认领。
 */
@Service
public class AccidentVehicleClaimService {

    public static final String PENDING = "PENDING";
    public static final String HANDLING = "HANDLING";
    public static final String DONE = "DONE";
    public static final String SELF_LEFT = "SELF_LEFT";

    @Autowired
    private DispatchAccidentVehicleMapper accidentVehicleMapper;

    @Autowired
    private DispatchVehicleAssignmentMapper assignmentMapper;

    @Autowired
    private DispatchSceneVehicleMapper sceneVehicleMapper;

    @Autowired
    private DispatchMediaMapper mediaMapper;

    @Autowired
    private DetainedVehicleMapper detainedVehicleMapper;

    @Autowired
    private RescueVehicleMapper rescueVehicleMapper;

    @Autowired
    private UserMapper userMapper;

    /** 施救员认领：条件更新抢占，失败时回查归属给出可读原因。 */
    @Transactional
    public DispatchAccidentVehicle claim(Long orderId, Long accidentVehicleId, Long assignmentId) {
        requireAssignment(orderId, assignmentId, true);
        DispatchAccidentVehicle before = requireAccidentVehicle(orderId, accidentVehicleId);
        if (assignmentId.equals(before.getHandleAssignmentId())) {
            return before;
        }
        if (accidentVehicleMapper.claimIfFree(orderId, accidentVehicleId, assignmentId) > 0) {
            return requireAccidentVehicle(orderId, accidentVehicleId);
        }
        DispatchAccidentVehicle latest = requireAccidentVehicle(orderId, accidentVehicleId);
        if (DONE.equals(latest.getHandleStatus())) {
            throw new RuntimeException("该事故车已拖离：" + latest.getPlateNo());
        }
        if (SELF_LEFT.equals(latest.getHandleStatus())) {
            throw new RuntimeException("该事故车已标记自行驶离：" + latest.getPlateNo());
        }
        if (PENDING.equals(latest.getHandleStatus()) && latest.getHandleAssignmentId() == null) {
            throw new RuntimeException("认领失败，请重试");
        }
        throw new RuntimeException("该事故车已被 " + describeAssignment(latest.getHandleAssignmentId())
                + " 认领：" + latest.getPlateNo());
    }

    /** 施救员主动释放：仅处理中且无业务数据时允许。 */
    @Transactional
    public void release(Long orderId, Long accidentVehicleId, Long assignmentId) {
        requireAssignment(orderId, assignmentId, false);
        DispatchAccidentVehicle av = requireClaimedBy(orderId, accidentVehicleId, assignmentId);
        if (!HANDLING.equals(av.getHandleStatus())) {
            throw new RuntimeException("该事故车已处理，不能释放：" + av.getPlateNo());
        }
        if (hasBusinessData(orderId, av)) {
            throw new RuntimeException("该事故车已有现场或入库记录，不能释放：" + av.getPlateNo());
        }
        // 条件更新兜住「读后被拖离 / 被改派」的竞态，不能只依赖上面的状态读取
        if (accidentVehicleMapper.release(accidentVehicleId, assignmentId) == 0) {
            throw new RuntimeException("仅处理中的事故车可释放：" + av.getPlateNo());
        }
    }

    /** 调度员强制释放：无视业务数据限制。 */
    @Transactional
    public void forceRelease(Long orderId, Long accidentVehicleId, String remark) {
        DispatchAccidentVehicle av = requireAccidentVehicle(orderId, accidentVehicleId);
        if (!HANDLING.equals(av.getHandleStatus())) {
            throw new RuntimeException("仅处理中的事故车可释放：" + av.getPlateNo());
        }
        if (accidentVehicleMapper.forceRelease(orderId, accidentVehicleId,
                remark == null || remark.isBlank() ? "调度员释放" : remark.trim()) == 0) {
            throw new RuntimeException("仅处理中的事故车可释放：" + av.getPlateNo());
        }
    }

    /** 调度员强制指派 / 改派：待认领（无人认领）或处理中的车辆。 */
    @Transactional
    public void reassign(Long orderId, Long accidentVehicleId, Long toAssignmentId) {
        requireAssignment(orderId, toAssignmentId, false);
        DispatchAccidentVehicle av = requireAccidentVehicle(orderId, accidentVehicleId);
        if (DONE.equals(av.getHandleStatus()) || SELF_LEFT.equals(av.getHandleStatus())) {
            throw new RuntimeException("事故车已完成，不能改派：" + av.getPlateNo());
        }
        if (accidentVehicleMapper.forceAssign(orderId, accidentVehicleId, toAssignmentId) == 0) {
            throw new RuntimeException("改派失败，仅待认领或处理中的事故车可改派：" + av.getPlateNo());
        }
    }

    /** 入库成功或手动标记已拖离。 */
    @Transactional
    public void markDone(Long orderId, Long accidentVehicleId, Long assignmentId) {
        DispatchAccidentVehicle av = requireClaimedBy(orderId, accidentVehicleId, assignmentId);
        // 终态静默幂等：重复入库 / 再次 detain 不能把 SELF_LEFT 覆盖成 DONE
        if (DONE.equals(av.getHandleStatus()) || SELF_LEFT.equals(av.getHandleStatus())) {
            return;
        }
        if (!parkedPlates(orderId).contains(PlateNos.normalize(av.getPlateNo()))) {
            throw new RuntimeException("请先把事故车入库到停车场：" + av.getPlateNo());
        }
        if (accidentVehicleMapper.updateHandleStatusByAssignment(orderId, accidentVehicleId, assignmentId,
                DONE, null) == 0) {
            throw new RuntimeException("该事故车状态已变化，请刷新后重试：" + av.getPlateNo());
        }
    }

    /** 标记自行驶离免拖。assignmentId 为 null 表示调度员操作。 */
    @Transactional
    public void markSelfLeft(Long orderId, Long accidentVehicleId, Long assignmentId, String remark) {
        if (remark == null || remark.isBlank()) {
            throw new RuntimeException("请填写免拖原因");
        }
        DispatchAccidentVehicle av = assignmentId == null
                ? requireAccidentVehicle(orderId, accidentVehicleId)
                : requireClaimedBy(orderId, accidentVehicleId, assignmentId);
        if (DONE.equals(av.getHandleStatus())) {
            throw new RuntimeException("该事故车已拖离，不能标记免拖：" + av.getPlateNo());
        }
        if (assignmentId == null) {
            // 调度员只能把待认领 / 处理中的车标为免拖
            if (accidentVehicleMapper.updateHandleStatus(accidentVehicleId, SELF_LEFT, remark.trim()) == 0) {
                throw new RuntimeException("仅待认领或处理中的事故车可免拖：" + av.getPlateNo());
            }
            return;
        }
        if (accidentVehicleMapper.updateHandleStatusByAssignment(orderId, accidentVehicleId, assignmentId,
                SELF_LEFT, remark.trim()) == 0) {
            throw new RuntimeException("该事故车状态已变化，请刷新后重试：" + av.getPlateNo());
        }
    }

    @Transactional
    public int releaseAllByAssignment(Long orderId, Long assignmentId) {
        if (orderId == null || assignmentId == null) {
            return 0;
        }
        return accidentVehicleMapper.releaseAllByAssignment(orderId, assignmentId);
    }

    /** 写操作前置校验：该车必须由当前派车认领。 */
    public DispatchAccidentVehicle requireClaimedBy(Long orderId, Long accidentVehicleId, Long assignmentId) {
        DispatchAccidentVehicle av = requireAccidentVehicle(orderId, accidentVehicleId);
        if (assignmentId == null || !assignmentId.equals(av.getHandleAssignmentId())) {
            throw new RuntimeException("请先认领该事故车：" + av.getPlateNo());
        }
        return av;
    }

    /** 事故车都已免拖，或已拖到停车场。没有事故车时不能当成已处理完。 */
    public boolean allHandled(Long orderId) {
        List<DispatchAccidentVehicle> rows = accidentVehicleMapper.findByOrderId(orderId);
        if (rows == null || rows.isEmpty()) {
            return false;
        }
        return unhandledPlates(orderId, null).isEmpty();
    }

    /** 该派车在本单认领了多少辆事故车（含已终态的）。 */
    public int claimedCount(Long orderId, Long assignmentId) {
        if (orderId == null || assignmentId == null) {
            return 0;
        }
        List<DispatchAccidentVehicle> rows = accidentVehicleMapper.findByOrderId(orderId);
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (DispatchAccidentVehicle row : rows) {
            if (row != null && assignmentId.equals(row.getHandleAssignmentId())) {
                count++;
            }
        }
        return count;
    }

    /** 整单完成前置：必须已有事故车，且全部进入终态。 */
    public void requireAllHandled(Long orderId) {
        List<DispatchAccidentVehicle> rows = accidentVehicleMapper.findByOrderId(orderId);
        if (rows == null || rows.isEmpty()) {
            throw new RuntimeException("请先补录事故车牌，处理完成后再结束任务");
        }
        List<String> unfinished = unhandledPlates(orderId, null);
        if (!unfinished.isEmpty()) {
            throw new RuntimeException("还有 " + unfinished.size() + " 辆事故车未拖到停车场："
                    + String.join("、", unfinished));
        }
    }

    /** 移动端完成前置：我认领的事故车必须已免拖或已入库。一辆未认领则跳过。 */
    public void requireAllHandledBy(Long orderId, Long assignmentId) {
        if (assignmentId == null) {
            return;
        }
        List<String> unfinished = unhandledPlates(orderId, assignmentId);
        if (!unfinished.isEmpty()) {
            throw new RuntimeException("我负责的事故车还有 " + unfinished.size() + " 辆未拖到停车场："
                    + String.join("、", unfinished));
        }
    }

    /** 收集未进入终态的事故车车牌；assignmentId 非空时只统计该派车认领的车。 */
    private List<String> unhandledPlates(Long orderId, Long assignmentId) {
        List<DispatchAccidentVehicle> rows = accidentVehicleMapper.findByOrderId(orderId);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        boolean anyDone = false;
        for (DispatchAccidentVehicle row : rows) {
            if (row == null) {
                continue;
            }
            if (assignmentId != null && !assignmentId.equals(row.getHandleAssignmentId())) {
                continue;
            }
            if (DONE.equals(row.getHandleStatus())) {
                anyDone = true;
                break;
            }
        }
        Set<String> parked = anyDone ? parkedPlates(orderId) : Set.of();
        List<String> unfinished = new ArrayList<>();
        for (DispatchAccidentVehicle row : rows) {
            if (row == null) {
                continue;
            }
            if (assignmentId != null && !assignmentId.equals(row.getHandleAssignmentId())) {
                continue;
            }
            if (SELF_LEFT.equals(row.getHandleStatus())) {
                continue;
            }
            if (DONE.equals(row.getHandleStatus())
                    && parked.contains(PlateNos.normalize(row.getPlateNo()))) {
                continue;
            }
            unfinished.add(row.getPlateNo());
        }
        return unfinished;
    }

    /** 本单已经入库的车牌。车辆以后离场也不影响「曾经拖到停车场」。 */
    private Set<String> parkedPlates(Long orderId) {
        Set<String> plates = new HashSet<>();
        if (orderId == null) {
            return plates;
        }
        List<DetainedVehicle> rows = detainedVehicleMapper.findAllByDispatchOrderId(orderId);
        if (rows == null) {
            return plates;
        }
        for (DetainedVehicle row : rows) {
            if (row == null) {
                continue;
            }
            String plate = PlateNos.normalize(row.getPlateNo());
            if (!plate.isEmpty()) {
                plates.add(plate);
            }
        }
        return plates;
    }

    /** 填充认领人车牌与姓名，供 PC 与移动端共用。 */
    public void decorate(Long orderId, List<DispatchAccidentVehicle> rows) {
        if (rows == null || rows.isEmpty() || orderId == null) {
            return;
        }
        List<DispatchVehicleAssignment> assignments = assignmentMapper.findByOrderId(orderId);
        Map<Long, DispatchVehicleAssignment> byId = new LinkedHashMap<>();
        if (assignments != null) {
            for (DispatchVehicleAssignment a : assignments) {
                if (a != null && a.getId() != null) {
                    byId.put(a.getId(), a);
                }
            }
        }
        Map<Long, String> plates = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        for (DispatchAccidentVehicle row : rows) {
            if (row == null || row.getHandleAssignmentId() == null) {
                continue;
            }
            DispatchVehicleAssignment a = byId.get(row.getHandleAssignmentId());
            if (a == null) {
                continue;
            }
            if (a.getVehicleId() != null) {
                String plate = plates.computeIfAbsent(a.getVehicleId(), id -> {
                    RescueVehicle v = rescueVehicleMapper.findById(id);
                    return v == null ? null : v.getPlateNo();
                });
                row.setHandleVehiclePlate(plate);
            }
            if (a.getRescuerId() != null) {
                String name = names.computeIfAbsent(a.getRescuerId(), id -> {
                    User u = userMapper.findById(id);
                    if (u == null) {
                        return null;
                    }
                    return u.getRealName() != null && !u.getRealName().isBlank()
                            ? u.getRealName() : u.getUsername();
                });
                row.setHandleRescuerName(name);
            }
        }
    }

    private DispatchAccidentVehicle requireAccidentVehicle(Long orderId, Long accidentVehicleId) {
        if (accidentVehicleId == null) {
            throw new RuntimeException("事故车辆无效");
        }
        DispatchAccidentVehicle av = accidentVehicleMapper.findById(accidentVehicleId);
        if (av == null || !orderId.equals(av.getDispatchOrderId())) {
            throw new RuntimeException("事故车辆不属于该工单");
        }
        return av;
    }

    private DispatchVehicleAssignment requireAssignment(Long orderId, Long assignmentId, boolean needCheckedIn) {
        if (assignmentId == null) {
            throw new RuntimeException("无权操作该工单");
        }
        DispatchVehicleAssignment a = assignmentMapper.findById(assignmentId);
        if (a == null || !orderId.equals(a.getDispatchOrderId())) {
            throw new RuntimeException("无权操作该工单");
        }
        if ("REJECTED".equals(a.getStatus()) || "ABORTED".equals(a.getStatus())
                || "COMPLETED".equals(a.getStatus())) {
            throw new RuntimeException("当前派车状态不可操作");
        }
        if (needCheckedIn && a.getCheckedInAt() == null) {
            throw new RuntimeException("请先签到");
        }
        return a;
    }

    private String describeAssignment(Long assignmentId) {
        if (assignmentId == null) {
            return "其他救援车";
        }
        DispatchVehicleAssignment a = assignmentMapper.findById(assignmentId);
        if (a == null) {
            return "其他救援车";
        }
        if (a.getVehicleId() != null) {
            RescueVehicle v = rescueVehicleMapper.findById(a.getVehicleId());
            if (v != null && v.getPlateNo() != null) {
                return v.getPlateNo();
            }
        }
        return "其他救援车";
    }

    private boolean hasBusinessData(Long orderId, DispatchAccidentVehicle av) {
        if (sceneVehicleMapper.countByOrderAndAccidentVehicle(orderId, av.getId()) > 0) {
            return true;
        }
        if (mediaMapper.countDamageByOrderAndAccidentVehicle(orderId, av.getId()) > 0) {
            return true;
        }
        String plate = PlateNos.normalize(av.getPlateNo());
        if (plate.isEmpty()) {
            return false;
        }
        List<DetainedVehicle> inYard = detainedVehicleMapper.findAllInYardByDispatchOrderId(orderId);
        if (inYard == null) {
            return false;
        }
        for (DetainedVehicle dv : inYard) {
            if (dv != null && plate.equals(PlateNos.normalize(dv.getPlateNo()))) {
                return true;
            }
        }
        return false;
    }
}
