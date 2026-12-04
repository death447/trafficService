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

    private DetainedVehicle detained(String plateNo) {
        DetainedVehicle dv = new DetainedVehicle();
        dv.setDispatchOrderId(1L);
        dv.setPlateNo(plateNo);
        dv.setStatus("IN_YARD");
        return dv;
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
        verify(accidentVehicleMapper).claimIfFree(1L, 12L, 50L);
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
        assertTrue(ex.getMessage().contains("已有现场或入库记录"));
    }

    @Test
    void releaseClearsClaimWhenNoBusinessData() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(sceneVehicleMapper.countByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);
        when(mediaMapper.countDamageByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);
        when(accidentVehicleMapper.release(12L, 50L)).thenReturn(1);

        service.release(1L, 12L, 50L);

        verify(accidentVehicleMapper).release(12L, 50L);
    }

    @Test
    void releaseFailsWhenVehicleNotHandling() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(sceneVehicleMapper.countByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);
        when(mediaMapper.countDamageByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);
        // 读到 HANDLING，但写之前被拖离 / 改派：条件更新影响 0 行
        when(accidentVehicleMapper.release(12L, 50L)).thenReturn(0);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.release(1L, 12L, 50L));

        assertTrue(ex.getMessage().contains("仅处理中的事故车可释放"));
    }

    @Test
    void forceReleaseFailsWhenVehicleNotHandling() {
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(accidentVehicleMapper.forceRelease(1L, 12L, "调度员释放")).thenReturn(0);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.forceRelease(1L, 12L, "调度员释放"));

        assertTrue(ex.getMessage().contains("仅处理中的事故车可释放"));
    }

    @Test
    void requireAllHandledListsUnfinishedPlates() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "PENDING", null)));
        when(detainedVehicleMapper.findAllByDispatchOrderId(1L)).thenReturn(List.of(detained("浙F765531")));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.requireAllHandled(1L));
        assertTrue(ex.getMessage().contains("1 辆"));
        assertTrue(ex.getMessage().contains("浙F666551"));
    }

    @Test
    void requireAllHandledPassesWhenAllTerminal() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "SELF_LEFT", null)));
        when(detainedVehicleMapper.findAllByDispatchOrderId(1L)).thenReturn(List.of(detained("浙F765531")));

        assertDoesNotThrow(() -> service.requireAllHandled(1L));
    }

    @Test
    void requireAllHandledRejectsOrdersWithoutAccidentVehicles() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of());

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.requireAllHandled(1L));
        assertTrue(ex.getMessage().contains("补录"));
    }

    @Test
    void allHandledIsFalseWhenOrderHasNoAccidentVehicles() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of());

        assertFalse(service.allHandled(1L));
    }

    @Test
    void allHandledIsTrueWhenAllTerminal() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "SELF_LEFT", null)));
        when(detainedVehicleMapper.findAllByDispatchOrderId(1L)).thenReturn(List.of(detained("浙F765531")));

        assertTrue(service.allHandled(1L));
    }

    @Test
    void allHandledIsFalseWhenTowedCarHasNotReachedParkingLot() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L)));

        assertFalse(service.allHandled(1L));
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.requireAllHandled(1L));
        assertTrue(ex.getMessage().contains("停车场"));
        assertTrue(ex.getMessage().contains("浙F765531"));
    }

    @Test
    void allHandledIsTrueWhenEveryCarSelfLeftWithoutParking() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "SELF_LEFT", null)));

        assertTrue(service.allHandled(1L));
        verifyNoInteractions(detainedVehicleMapper);
    }

    @Test
    void markDoneRejectsUntilCarIsInParkingLot() {
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.markDone(1L, 12L, 50L));

        assertTrue(ex.getMessage().contains("停车场"));
        verify(accidentVehicleMapper, never()).updateHandleStatusByAssignment(anyLong(), anyLong(), anyLong(), anyString(), any());
    }

    @Test
    void allHandledIsFalseWhenAnyPending() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "HANDLING", 50L)));

        assertFalse(service.allHandled(1L));
    }

    @Test
    void claimedCountCountsOnlyMyAccidentVehicles() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "HANDLING", 51L),
                vehicle(14L, "浙F777771", "PENDING", null)));

        assertEquals(1, service.claimedCount(1L, 50L));
        assertEquals(1, service.claimedCount(1L, 51L));
        assertEquals(0, service.claimedCount(1L, 52L));
        assertEquals(0, service.claimedCount(1L, null));
    }

    @Test
    void markSelfLeftRequiresRemark() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.markSelfLeft(1L, 12L, 50L, "  "));
        assertEquals("请填写免拖原因", ex.getMessage());
    }

    @Test
    void releaseRefusesWhenAnyInYardRecordMatchesPlate() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(sceneVehicleMapper.countByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);
        when(mediaMapper.countDamageByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);
        DetainedVehicle otherVehicle = new DetainedVehicle();
        otherVehicle.setId(31L);
        otherVehicle.setPlateNo("浙F666551");
        DetainedVehicle mine = new DetainedVehicle();
        mine.setId(30L);
        mine.setPlateNo("浙 F765 531");
        when(detainedVehicleMapper.findAllInYardByDispatchOrderId(1L))
                .thenReturn(List.of(otherVehicle, mine));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.release(1L, 12L, 50L));

        assertTrue(ex.getMessage().contains("已有现场或入库记录"));
        verify(accidentVehicleMapper, never()).release(12L, 50L);
    }

    @Test
    void requireClaimedByRejectsAnotherAssignment() {
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 60L));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.requireClaimedBy(1L, 12L, 50L));

        assertTrue(ex.getMessage().contains("请先认领该事故车"));

        DispatchAccidentVehicle held = assertDoesNotThrow(() -> service.requireClaimedBy(1L, 12L, 60L));
        assertEquals(60L, held.getHandleAssignmentId());
    }

    @Test
    void decorateFillsResolverNameAndVehiclePlate() {
        DispatchAccidentVehicle held = vehicle(12L, "浙F765531", "HANDLING", 50L);
        DispatchAccidentVehicle unheld = vehicle(13L, "浙F666551", "PENDING", null);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(assignment(50L, "ACCEPTED", true)));
        RescueVehicle rescueVehicle = new RescueVehicle();
        rescueVehicle.setId(5L);
        rescueVehicle.setPlateNo("浙F12345");
        when(rescueVehicleMapper.findById(5L)).thenReturn(rescueVehicle);
        User driver = new User();
        driver.setId(9L);
        driver.setRealName("张师傅");
        when(userMapper.findById(9L)).thenReturn(driver);

        service.decorate(1L, List.of(held, unheld));

        assertEquals("浙F12345", held.getHandleVehiclePlate());
        assertEquals("张师傅", held.getHandleRescuerName());
        assertNull(unheld.getHandleVehiclePlate());
        assertNull(unheld.getHandleRescuerName());
    }

    @Test
    void decorateToleratesVehicleWithoutClaimant() {
        DispatchAccidentVehicle backfilled = vehicle(12L, "浙F765531", "DONE", null);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of());

        assertDoesNotThrow(() -> service.decorate(1L, List.of(backfilled)));

        assertNull(backfilled.getHandleVehiclePlate());
        assertNull(backfilled.getHandleRescuerName());
        verifyNoInteractions(rescueVehicleMapper, userMapper);
    }

    @Test
    void markDoneIsNoOpForSelfLeft() {
        DispatchAccidentVehicle selfLeft = vehicle(12L, "浙F765531", "SELF_LEFT", 50L);
        selfLeft.setHandleRemark("车主自行驶离");
        when(accidentVehicleMapper.findById(12L)).thenReturn(selfLeft);

        service.markDone(1L, 12L, 50L);

        verify(accidentVehicleMapper, never()).updateHandleStatus(anyLong(), anyString(), any());
        assertEquals("车主自行驶离", selfLeft.getHandleRemark());
    }

    @Test
    void markDoneFailsWhenClaimMovedToAnotherAssignment() {
        // 读时仍归属 50，写时已被改派 / 拖离：条件更新影响 0 行
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(detainedVehicleMapper.findAllByDispatchOrderId(1L)).thenReturn(List.of(detained("浙F765531")));
        when(accidentVehicleMapper.updateHandleStatusByAssignment(1L, 12L, 50L, "DONE", null)).thenReturn(0);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.markDone(1L, 12L, 50L));

        assertTrue(ex.getMessage().contains("状态已变化"));
        assertTrue(ex.getMessage().contains("浙F765531"));
    }

    @Test
    void markDoneRejectsUnclaimedVehicle() {
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 60L));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.markDone(1L, 12L, 50L));

        assertTrue(ex.getMessage().contains("请先认领该事故车"));
        verify(accidentVehicleMapper, never()).updateHandleStatus(anyLong(), anyString(), any());
    }

    @Test
    void reassignAssignsPendingVehicle() {
        when(assignmentMapper.findById(60L)).thenReturn(assignment(60L, "ACCEPTED", false));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "PENDING", null));
        when(accidentVehicleMapper.forceAssign(1L, 12L, 60L)).thenReturn(1);

        assertDoesNotThrow(() -> service.reassign(1L, 12L, 60L));

        verify(accidentVehicleMapper).forceAssign(1L, 12L, 60L);
    }

    @Test
    void reassignRejectsTerminalVehicle() {
        when(assignmentMapper.findById(60L)).thenReturn(assignment(60L, "ACCEPTED", false));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "DONE", 50L));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.reassign(1L, 12L, 60L));

        assertTrue(ex.getMessage().contains("不能改派"));
        verify(accidentVehicleMapper, never()).forceAssign(anyLong(), anyLong(), anyLong());
    }

    @Test
    void reassignRejectsAssignmentFromAnotherOrder() {
        DispatchVehicleAssignment foreign = assignment(60L, "ACCEPTED", false);
        foreign.setDispatchOrderId(2L);
        when(assignmentMapper.findById(60L)).thenReturn(foreign);

        assertThrows(RuntimeException.class, () -> service.reassign(1L, 12L, 60L));

        verify(accidentVehicleMapper, never()).forceAssign(anyLong(), anyLong(), anyLong());
    }
}
