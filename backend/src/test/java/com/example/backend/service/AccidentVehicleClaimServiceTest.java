package com.example.backend.service;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccidentVehicleClaimServiceTest {

    @Mock DispatchAccidentVehicleMapper accidentVehicleMapper;
    @Mock DispatchVehicleAssignmentMapper assignmentMapper;
    @Mock DispatchSceneVehicleMapper sceneVehicleMapper;
    @Mock DispatchMediaMapper mediaMapper;
    @Mock DetainedVehicleMapper detainedVehicleMapper;
    @Mock RescueVehicleMapper rescueVehicleMapper;
    @Mock UserMapper userMapper;
    @InjectMocks AccidentVehicleClaimService service;

    private DispatchVehicleAssignment assignment(Long id, String status, boolean checkedIn) {
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(id);
        a.setDispatchOrderId(1L);
        a.setVehicleId(5L);
        a.setRescuerId(9L);
        a.setStatus(status);
        if (checkedIn) {
            a.setCheckedInAt(LocalDateTime.now());
        }
        return a;
    }

    private DispatchAccidentVehicle vehicle(Long id, String plateNo, String status, Long assignmentId) {
        DispatchAccidentVehicle v = new DispatchAccidentVehicle();
        v.setId(id);
        v.setDispatchOrderId(1L);
        v.setPlateNo(plateNo);
        v.setHandleStatus(status);
        v.setHandleAssignmentId(assignmentId);
        return v;
    }

    @Test
    void claimSucceedsWhenVehicleIsFree() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L))
                .thenReturn(vehicle(12L, "浙F765531", "PENDING", null))
                .thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(accidentVehicleMapper.claimIfFree(1L, 12L, 50L)).thenReturn(1);

        DispatchAccidentVehicle result = service.claim(1L, 12L, 50L);

        assertEquals("HANDLING", result.getHandleStatus());
        assertEquals(50L, result.getHandleAssignmentId());
    }

    @Test
    void claimFailsWhenAlreadyClaimedByAnother() {
        DispatchVehicleAssignment other = assignment(60L, "ACCEPTED", true);
        other.setVehicleId(6L);
        RescueVehicle v = new RescueVehicle();
        v.setId(6L);
        v.setPlateNo("粤B·救援02");
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L))
                .thenReturn(vehicle(12L, "浙F765531", "PENDING", null))
                .thenReturn(vehicle(12L, "浙F765531", "HANDLING", 60L));
        when(accidentVehicleMapper.claimIfFree(1L, 12L, 50L)).thenReturn(0);
        when(assignmentMapper.findById(60L)).thenReturn(other);
        when(rescueVehicleMapper.findById(6L)).thenReturn(v);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.claim(1L, 12L, 50L));
        assertTrue(ex.getMessage().contains("已被"));
        assertTrue(ex.getMessage().contains("粤B·救援02"));
    }

    @Test
    void claimRequiresCheckin() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", false));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.claim(1L, 12L, 50L));
        assertEquals("请先签到", ex.getMessage());
    }

    @Test
    void claimRejectsRejectedAssignment() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "REJECTED", true));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.claim(1L, 12L, 50L));
        assertTrue(ex.getMessage().contains("不可操作"));
    }

    @Test
    void claimIsIdempotentForSameAssignment() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));

        DispatchAccidentVehicle result = service.claim(1L, 12L, 50L);

        assertEquals(50L, result.getHandleAssignmentId());
        verify(accidentVehicleMapper, never()).claimIfFree(anyLong(), anyLong(), anyLong());
    }

    @Test
    void claimRejectsDoneVehicle() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L))
                .thenReturn(vehicle(12L, "浙F765531", "PENDING", null))
                .thenReturn(vehicle(12L, "浙F765531", "DONE", 60L));
        when(accidentVehicleMapper.claimIfFree(1L, 12L, 50L)).thenReturn(0);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.claim(1L, 12L, 50L));
        assertTrue(ex.getMessage().contains("已拖离"));
    }

    @Test
    void releaseRejectsWhenBusinessDataExists() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(sceneVehicleMapper.countByOrderAndAccidentVehicle(1L, 12L)).thenReturn(1);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.release(1L, 12L, 50L));
        assertTrue(ex.getMessage().contains("不能释放"));
    }

    @Test
    void releaseClearsClaimWhenNoBusinessData() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(sceneVehicleMapper.countByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);
        when(mediaMapper.countDamageByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);

        service.release(1L, 12L, 50L);

        verify(accidentVehicleMapper).release(12L, 50L);
    }

    @Test
    void requireAllHandledListsUnfinishedPlates() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "PENDING", null)));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.requireAllHandled(1L));
        assertTrue(ex.getMessage().contains("1 辆"));
        assertTrue(ex.getMessage().contains("浙F666551"));
    }

    @Test
    void requireAllHandledPassesWhenAllTerminal() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "SELF_LEFT", null)));

        assertDoesNotThrow(() -> service.requireAllHandled(1L));
    }

    @Test
    void requireAllHandledSkipsOrdersWithoutAccidentVehicles() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of());

        assertDoesNotThrow(() -> service.requireAllHandled(1L));
    }

    @Test
    void markSelfLeftRequiresRemark() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.markSelfLeft(1L, 12L, 50L, "  "));
        assertEquals("请填写免拖原因", ex.getMessage());
    }
}
