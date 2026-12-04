package com.example.backend.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class DispatchVehicleAssignment {
    private Long id;
    private Long dispatchOrderId;
    private Long vehicleId;
    private Long rescuerId;
    private String status;
    private LocalDateTime dispatchedAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime checkedInAt;
    private BigDecimal checkinLng;
    private BigDecimal checkinLat;
    private String checkinMode;
    private String checkinRemark;
    private String rejectReason;
    private LocalDateTime completedAt;
    /** 无作业结束时间；与 completed_at 区分，CLOSED 的派车不计完成量 */
    private LocalDateTime closedAt;
    /** 结束原因：无作业结束 / 系统自动完成 */
    private String endReason;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** Non-table display fields */
    private String vehiclePlate;
    private String rescuerName;
}
