package com.example.backend.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DispatchAccidentVehicle {
    private Long id;
    private Long dispatchOrderId;
    private Integer sortOrder;
    private Long handleAssignmentId;
    private String handleStatus;
    private LocalDateTime claimedAt;
    private String handleRemark;
    private String plateNo;
    private Long vehicleTypeId;
    private String vehicleTypeName;
    private String partyName;
    private String partyPhone;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** Non-table display fields */
    private String handleRescuerName;
    private String handleVehiclePlate;
}
