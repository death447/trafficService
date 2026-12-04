package com.example.backend.dto;

import com.example.backend.entity.DetainedVehicle;
import com.example.backend.entity.DispatchFieldRecord;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.entity.DispatchOrderEvaluation;
import lombok.Data;

import java.util.List;

@Data
public class RescuerTaskDetail {
    private DispatchOrder order;
    private DispatchFieldRecord fieldRecord;
    private AssignedVehicleSnapshot assignedVehicle;
    private DispatchOrderEvaluation evaluation;
    private List<SceneVehicleVO> sceneVehicles;
    /** 工单下的入库登记记录（含已出库/已清理），用于任务详情展示入库摘要。 */
    private List<DetainedVehicle> detains;
    /** 当前施救员在该工单上的派车记录 id，用于识别「我认领的事故车」。 */
    private Long assignmentId;
    /** 当前派车状态（DISPATCHED/ACCEPTED/COMPLETED/CLOSED/...），CLOSED 表示无作业结束。 */
    private String assignmentStatus;
    /** 派车结束原因：无作业结束 / 系统自动完成。 */
    private String assignmentEndReason;
    /** 派车结束时是否一件事故车都没认领。 */
    private boolean assignmentNoWork;
}
