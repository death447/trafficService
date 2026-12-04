package com.example.backend.support;

import com.example.backend.entity.DispatchVehicleAssignment;

import java.util.List;

/** 同一工单、同一施救员有多条派车时，进行中的那条才是当前任务。 */
public final class AssignmentSelector {

    private AssignmentSelector() {
    }

    public static DispatchVehicleAssignment current(List<DispatchVehicleAssignment> rows) {
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        DispatchVehicleAssignment active = null;
        DispatchVehicleAssignment latest = null;
        for (DispatchVehicleAssignment row : rows) {
            if (row == null) {
                continue;
            }
            if (latest == null || idOf(row) >= idOf(latest)) {
                latest = row;
            }
            if (isActive(row) && (active == null || idOf(row) >= idOf(active))) {
                active = row;
            }
        }
        return active != null ? active : latest;
    }

    private static boolean isActive(DispatchVehicleAssignment row) {
        String status = row.getStatus();
        return "DISPATCHED".equals(status) || "ACCEPTED".equals(status);
    }

    private static long idOf(DispatchVehicleAssignment row) {
        return row.getId() == null ? Long.MIN_VALUE : row.getId();
    }
}
