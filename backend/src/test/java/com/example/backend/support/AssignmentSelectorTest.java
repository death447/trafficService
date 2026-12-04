package com.example.backend.support;

import com.example.backend.entity.DispatchVehicleAssignment;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AssignmentSelectorTest {

    @Test
    void currentPrefersInProgressAssignmentOverEarlierCompletedOne() {
        DispatchVehicleAssignment completed = row(10L, "COMPLETED");
        DispatchVehicleAssignment dispatched = row(20L, "DISPATCHED");

        DispatchVehicleAssignment chosen = AssignmentSelector.current(List.of(completed, dispatched));

        assertEquals(20L, chosen.getId());
        assertEquals("DISPATCHED", chosen.getStatus());
    }

    @Test
    void currentUsesLatestAssignmentWhenNoneIsInProgress() {
        DispatchVehicleAssignment completed = row(10L, "COMPLETED");
        DispatchVehicleAssignment rejected = row(20L, "REJECTED");

        DispatchVehicleAssignment chosen = AssignmentSelector.current(List.of(rejected, completed));

        assertEquals(20L, chosen.getId());
    }

    @Test
    void currentReturnsNullWhenThereIsNoAssignment() {
        assertNull(AssignmentSelector.current(null));
        assertNull(AssignmentSelector.current(List.of()));
    }

    private static DispatchVehicleAssignment row(Long id, String status) {
        DispatchVehicleAssignment row = new DispatchVehicleAssignment();
        row.setId(id);
        row.setStatus(status);
        return row;
    }
}
