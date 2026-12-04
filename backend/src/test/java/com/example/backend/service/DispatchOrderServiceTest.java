package com.example.backend.service;

import com.example.backend.entity.AccidentVehicleType;
import com.example.backend.entity.DispatchFieldRecord;
import com.example.backend.entity.DispatchMedia;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.entity.DispatchOrderEvaluation;
import com.example.backend.entity.RescueVehicle;
import com.example.backend.entity.Role;
import com.example.backend.mapper.DispatchFieldRecordMapper;
import com.example.backend.mapper.DispatchMediaMapper;
import com.example.backend.mapper.DispatchOrderEvaluationMapper;
import com.example.backend.entity.DispatchAccidentVehicle;
import com.example.backend.entity.DispatchVehicleAssignment;
import com.example.backend.mapper.DispatchAccidentVehicleMapper;
import com.example.backend.mapper.DispatchOrderMapper;
import com.example.backend.mapper.DispatchVehicleAssignmentMapper;
import com.example.backend.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DispatchOrderServiceTest {

    @Mock DispatchOrderMapper dispatchOrderMapper;
    @Mock RescueVehicleService rescueVehicleService;
    @Mock AccidentVehicleTypeService accidentVehicleTypeService;
    @Mock UserMapper userMapper;
    @Mock DispatchFieldRecordMapper fieldRecordMapper;
    @Mock DispatchMediaMapper mediaMapper;
    @Mock DispatchOrderEvaluationMapper evaluationMapper;
    @Mock DispatchVehicleAssignmentMapper assignmentMapper;
    @Mock DispatchAccidentVehicleMapper accidentVehicleMapper;
    @Mock AccidentVehicleClaimService claimService;
    @Mock com.example.backend.support.SceneVehicleAssembler sceneVehicleAssembler;
    @InjectMocks DispatchOrderService service;

    /**
     * refreshOrderStatus 新增事故车终态守卫后，Mockito mock 的 allHandled 默认返回 false，
     * 会把所有“工单应完成”的既有用例打回 PENDING。这里默认视为已处理完，
     * 需要新行为的用例再以显式 when(claimService.allHandled(<id>)).thenReturn(false) 覆盖。
     */
    @BeforeEach
    void defaultAccidentVehiclesHandled() {
        lenient().when(claimService.allHandled(anyLong())).thenReturn(true);
        // update 的认领守卫要求先查当前事故车；默认视为全部未认领，既有用例无需逐条 stub
        lenient().when(accidentVehicleMapper.findByOrderId(anyLong())).thenReturn(List.of());
    }

    private DispatchOrder basePendingOrder() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("测试路");
        order.setRescueReason("追尾");
        return order;
    }

    @Test
    void createRejectsMissingAccidentAddress() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("  ");
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.create(order, 7L));
        assertTrue(ex.getMessage().contains("事故地点"));
    }

    @Test
    void createAllowsOrderWithOnlyAccidentAddress() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress(" 测试路 ");
        order.setAccidentVehicles(List.of());
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(101L);
            return 1;
        });

        assertTrue(service.create(order, 7L));
        assertEquals("测试路", order.getAccidentAddress());
        assertNull(order.getPlateNo());
        assertNull(order.getRescueReason());
        verify(accidentVehicleMapper).deleteByOrderId(101L);
        verify(accidentVehicleMapper, never()).insert(any(DispatchAccidentVehicle.class));
    }

    @Test
    void updateLocationWritesCoordinatesWhileOrderIsOpen() {
        DispatchOrder order = new DispatchOrder();
        order.setId(5L);
        order.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(5L)).thenReturn(order);
        when(dispatchOrderMapper.updateCoordinates(eq(5L), eq(new BigDecimal("120.755")), eq(new BigDecimal("30.764"))))
                .thenReturn(1);

        service.updateLocation(5L, new BigDecimal("120.755"), new BigDecimal("30.764"));

        verify(dispatchOrderMapper).updateCoordinates(5L, new BigDecimal("120.755"), new BigDecimal("30.764"));
    }

    @Test
    void updateLocationRejectsFinishedOrder() {
        DispatchOrder order = new DispatchOrder();
        order.setId(5L);
        order.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(5L)).thenReturn(order);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.updateLocation(5L, new BigDecimal("120.755"), new BigDecimal("30.764")));

        assertTrue(ex.getMessage().contains("不可修改"));
        verify(dispatchOrderMapper, never()).updateCoordinates(anyLong(), any(), any());
    }

    @Test
    void createRejectsDuplicatePlates() {
        DispatchOrder order = basePendingOrder();
        DispatchAccidentVehicle a = new DispatchAccidentVehicle();
        a.setPlateNo("粤B1");
        DispatchAccidentVehicle b = new DispatchAccidentVehicle();
        b.setPlateNo(" 粤b1 ");
        order.setAccidentVehicles(List.of(a, b));
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.create(order, 7L));
        assertTrue(ex.getMessage().contains("重复"));
    }

    @Test
    void createPersistsTwoAccidentVehiclesAndSyncsFirstToOrder() {
        DispatchOrder order = basePendingOrder();
        DispatchAccidentVehicle first = new DispatchAccidentVehicle();
        first.setPlateNo("粤B11111");
        first.setPartyName("甲");
        first.setPartyPhone("13800000001");
        first.setVehicleTypeId(6L);
        DispatchAccidentVehicle second = new DispatchAccidentVehicle();
        second.setPlateNo("粤B22222");
        second.setPartyName("乙");
        order.setAccidentVehicles(List.of(first, second));
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        AccidentVehicleType t = new AccidentVehicleType();
        t.setId(6L); t.setName("厢式货车"); t.setStatus("ENABLED");
        when(accidentVehicleTypeService.requireEnabled(6L)).thenReturn(t);
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(100L);
            return 1;
        });

        assertTrue(service.create(order, 7L));
        assertEquals("粤B11111", order.getPlateNo());
        assertEquals(6L, order.getVehicleTypeId());
        assertEquals("厢式货车", order.getVehicleTypeName());
        assertEquals("甲", order.getPartyName());
        assertEquals("13800000001", order.getPartyPhone());
        verify(accidentVehicleMapper).deleteByOrderId(100L);
        verify(accidentVehicleMapper, times(2)).insert(any(DispatchAccidentVehicle.class));
    }

    @Test
    void createWithNoVehiclesStaysPending() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("???");
        order.setRescueReason("??");
        order.setPlateNo("?B00001");
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(1L);
            return 1;
        });

        assertTrue(service.create(order, 7L));
        assertEquals("PENDING", order.getStatus());
        assertNull(order.getVehicleId());
        assertNull(order.getRescuerId());
        verify(assignmentMapper, never()).insert(any());
        verify(rescueVehicleService, never()).markBusy(any());
    }

    @Test
    void createWithVehicleIdsAssignsAll() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("???");
        order.setRescueReason("??");
        order.setPlateNo("?B00001");
        order.setVehicleIds(List.of(1L, 2L));
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        Role t = new Role(); t.setRoleCode("TOW_DRIVER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(userMapper.findRolesByUserId(3L)).thenReturn(List.of(t));
        when(userMapper.findRolesByUserId(4L)).thenReturn(List.of(t));
        RescueVehicle v1 = new RescueVehicle();
        v1.setId(1L); v1.setStatus("IDLE"); v1.setDriverUserId(3L);
        RescueVehicle v2 = new RescueVehicle();
        v2.setId(2L); v2.setStatus("BUSY"); v2.setDriverUserId(4L);
        when(rescueVehicleService.requireAssignable(1L)).thenReturn(v1);
        when(rescueVehicleService.requireAssignable(2L)).thenReturn(v2);
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(10L);
            assertNull(o.getVehicleId());
            return 1;
        });
        when(dispatchOrderMapper.findById(10L)).thenAnswer(inv -> {
            DispatchOrder o = new DispatchOrder();
            o.setId(10L);
            o.setStatus(order.getStatus() != null ? order.getStatus() : "PENDING");
            o.setVehicleId(order.getVehicleId());
            o.setRescuerId(order.getRescuerId());
            o.setDispatchedAt(order.getDispatchedAt());
            return o;
        });
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(eq(10L), anyLong())).thenReturn(0);
        when(assignmentMapper.insert(any())).thenAnswer(inv -> {
            DispatchVehicleAssignment a = inv.getArgument(0);
            a.setId(a.getVehicleId());
            return 1;
        });
        when(assignmentMapper.findByOrderId(10L)).thenAnswer(inv -> {
            List<DispatchVehicleAssignment> list = new ArrayList<>();
            DispatchVehicleAssignment a1 = new DispatchVehicleAssignment();
            a1.setId(1L); a1.setDispatchOrderId(10L); a1.setVehicleId(1L);
            a1.setRescuerId(3L); a1.setStatus("DISPATCHED");
            DispatchVehicleAssignment a2 = new DispatchVehicleAssignment();
            a2.setId(2L); a2.setDispatchOrderId(10L); a2.setVehicleId(2L);
            a2.setRescuerId(4L); a2.setStatus("DISPATCHED");
            list.add(a1);
            list.add(a2);
            return list;
        });
        when(dispatchOrderMapper.update(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            order.setStatus(o.getStatus());
            order.setVehicleId(o.getVehicleId());
            order.setRescuerId(o.getRescuerId());
            order.setDispatchedAt(o.getDispatchedAt());
            return 1;
        });

        assertTrue(service.create(order, 7L));
        verify(assignmentMapper, times(2)).insert(any());
        verify(rescueVehicleService).markBusy(1L);
        verify(rescueVehicleService).markBusy(2L);
        assertEquals("DISPATCHED", order.getStatus());
        // refreshOrderStatus mirrors first active assignment onto order columns
        assertEquals(1L, order.getVehicleId());
        assertEquals(3L, order.getRescuerId());
    }

    @Test
    void createMergesVehicleIdIntoVehicleIds() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("?B00002");
        order.setVehicleId(1L);
        order.setVehicleIds(List.of(1L, 2L));
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        Role t = new Role(); t.setRoleCode("TOW_DRIVER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(userMapper.findRolesByUserId(3L)).thenReturn(List.of(t));
        when(userMapper.findRolesByUserId(4L)).thenReturn(List.of(t));
        RescueVehicle v1 = new RescueVehicle();
        v1.setId(1L); v1.setStatus("IDLE"); v1.setDriverUserId(3L);
        RescueVehicle v2 = new RescueVehicle();
        v2.setId(2L); v2.setStatus("IDLE"); v2.setDriverUserId(4L);
        when(rescueVehicleService.requireAssignable(1L)).thenReturn(v1);
        when(rescueVehicleService.requireAssignable(2L)).thenReturn(v2);
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(11L);
            return 1;
        });
        when(dispatchOrderMapper.findById(11L)).thenAnswer(inv -> {
            DispatchOrder o = new DispatchOrder();
            o.setId(11L);
            o.setStatus(order.getStatus() != null ? order.getStatus() : "PENDING");
            o.setVehicleId(order.getVehicleId());
            o.setRescuerId(order.getRescuerId());
            o.setDispatchedAt(order.getDispatchedAt());
            return o;
        });
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(eq(11L), anyLong())).thenReturn(0);
        when(assignmentMapper.insert(any())).thenAnswer(inv -> {
            DispatchVehicleAssignment a = inv.getArgument(0);
            a.setId(a.getVehicleId());
            return 1;
        });
        when(assignmentMapper.findByOrderId(11L)).thenAnswer(inv -> {
            List<DispatchVehicleAssignment> list = new ArrayList<>();
            for (Long vid : List.of(1L, 2L)) {
                DispatchVehicleAssignment a = new DispatchVehicleAssignment();
                a.setVehicleId(vid);
                a.setStatus("DISPATCHED");
                list.add(a);
            }
            return list;
        });
        when(dispatchOrderMapper.update(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            order.setStatus(o.getStatus());
            order.setVehicleId(o.getVehicleId());
            order.setRescuerId(o.getRescuerId());
            return 1;
        });

        assertTrue(service.create(order, 7L));
        verify(assignmentMapper, times(2)).insert(any());
    }

    @Test
    void createWithBadVehicleDoesNotLeavePartialAssign() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("?B00003");
        order.setVehicleIds(List.of(1L, 99L));
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        Role t = new Role(); t.setRoleCode("TOW_DRIVER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(userMapper.findRolesByUserId(3L)).thenReturn(List.of(t));
        RescueVehicle v1 = new RescueVehicle();
        v1.setId(1L); v1.setStatus("IDLE"); v1.setDriverUserId(3L);
        when(rescueVehicleService.requireAssignable(1L)).thenReturn(v1);
        when(rescueVehicleService.requireAssignable(99L))
                .thenThrow(new RuntimeException("?????"));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(12L);
            return 1;
        });
        when(dispatchOrderMapper.findById(12L)).thenAnswer(inv -> {
            DispatchOrder o = new DispatchOrder();
            o.setId(12L);
            o.setStatus("PENDING");
            return o;
        });
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(eq(12L), anyLong())).thenReturn(0);
        when(assignmentMapper.insert(any())).thenAnswer(inv -> {
            DispatchVehicleAssignment a = inv.getArgument(0);
            a.setId(1L);
            return 1;
        });
        when(assignmentMapper.findByOrderId(12L)).thenReturn(List.of());
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        assertThrows(RuntimeException.class, () -> service.create(order, 7L));
    }

    @Test
    void createWritesVehicleTypeSnapshot() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo(" 粤B12345 ");
        order.setVehicleTypeId(6L);
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        AccidentVehicleType t = new AccidentVehicleType();
        t.setId(6L); t.setName("厢式货车"); t.setStatus("ENABLED");
        when(accidentVehicleTypeService.requireEnabled(6L)).thenReturn(t);
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(1L);
            return 1;
        });

        assertTrue(service.create(order, 7L));
        assertEquals("粤B12345", order.getPlateNo());
        assertEquals(6L, order.getVehicleTypeId());
        assertEquals("厢式货车", order.getVehicleTypeName());
    }

    @Test
    void createNormalizesBlankPartyFieldsToNull() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("粤B00002");
        order.setPartyName("  ");
        order.setPartyPhone("");
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(1L);
            return 1;
        });

        assertTrue(service.create(order, 7L));
        assertNull(order.getPartyName());
        assertNull(order.getPartyPhone());
        verify(dispatchOrderMapper).insert(order);
    }

    @Test
    void createPersistsTrimmedPartyFields() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("粤B00003");
        order.setPartyName(" 张三 ");
        order.setPartyPhone(" 13800138000 ");
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(1L);
            return 1;
        });

        assertTrue(service.create(order, 7L));
        assertEquals("张三", order.getPartyName());
        assertEquals("13800138000", order.getPartyPhone());
        verify(dispatchOrderMapper).insert(order);
    }

    @Test
    void updateCopiesPartyFieldsWhenPending() {
        DispatchOrder existing = new DispatchOrder();
        existing.setId(9L);
        existing.setStatus("PENDING");
        existing.setDispatcherId(1L);
        when(dispatchOrderMapper.findById(9L)).thenReturn(existing);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(1L)).thenReturn(List.of(d));

        DispatchOrder patch = new DispatchOrder();
        patch.setId(9L);
        patch.setAccidentAddress("地址");
        patch.setRescueReason("原因");
        patch.setDispatcherId(1L);
        patch.setPlateNo("粤B00009");
        patch.setPartyName(" 李四 ");
        patch.setPartyPhone(" 13900139000 ");

        assertTrue(service.update(patch));
        assertEquals("李四", existing.getPartyName());
        assertEquals("13900139000", existing.getPartyPhone());
        assertEquals("粤B00009", existing.getPlateNo());
        verify(dispatchOrderMapper).update(existing);
        verify(accidentVehicleMapper).deleteByOrderId(9L);
        verify(accidentVehicleMapper).insert(any(DispatchAccidentVehicle.class));
    }

    @Test
    void createRejectsDisabledVehicleType() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("粤B00099");
        order.setVehicleTypeId(99L);
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(accidentVehicleTypeService.requireEnabled(99L))
                .thenThrow(new RuntimeException("车型不存在或已停用"));
        assertThrows(RuntimeException.class, () -> service.create(order, 7L));
    }

    @Test
    void createClearsTypeWhenIdNull() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("粤B00004");
        order.setVehicleTypeId(null);
        order.setVehicleTypeName("应被清空");
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(1L);
            return 1;
        });
        assertTrue(service.create(order, 7L));
        assertNull(order.getVehicleTypeId());
        assertNull(order.getVehicleTypeName());
    }

    @Test
    void createDefaultsDispatcherToCurrentUser() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("粤B00005");
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(1L);
            return 1;
        });
        assertTrue(service.create(order, 7L));
        assertEquals(7L, order.getDispatcherId());
    }

    @Test
    void createIgnoresClientRescuerWithoutVehicles() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("?B00006");
        order.setRescuerId(3L);
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(1L);
            return 1;
        });
        assertTrue(service.create(order, 7L));
        assertEquals("PENDING", order.getStatus());
        assertNull(order.getRescuerId());
        verify(userMapper, never()).findRolesByUserId(3L);
    }

    @Test
    void createRejectsMissingVehicle() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("?B00007");
        order.setVehicleId(404L);
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(13L);
            return 1;
        });
        when(dispatchOrderMapper.findById(13L)).thenAnswer(inv -> {
            DispatchOrder o = new DispatchOrder();
            o.setId(13L);
            o.setStatus("PENDING");
            return o;
        });
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(13L, 404L)).thenReturn(0);
        when(rescueVehicleService.requireAssignable(404L)).thenThrow(new RuntimeException("?????"));
        assertThrows(RuntimeException.class, () -> service.create(order, 7L));
    }

    @Test
    void createRejectsOfflineVehicle() {
        DispatchOrder order = new DispatchOrder();
        order.setAccidentAddress("A");
        order.setRescueReason("B");
        order.setPlateNo("?B00008");
        order.setVehicleId(1L);
        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(d));
        when(dispatchOrderMapper.insert(any())).thenAnswer(inv -> {
            DispatchOrder o = inv.getArgument(0);
            o.setId(14L);
            return 1;
        });
        when(dispatchOrderMapper.findById(14L)).thenAnswer(inv -> {
            DispatchOrder o = new DispatchOrder();
            o.setId(14L);
            o.setStatus("PENDING");
            return o;
        });
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(14L, 1L)).thenReturn(0);
        when(rescueVehicleService.requireAssignable(1L)).thenThrow(new RuntimeException("??????????"));
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.create(order, 7L));
        assertTrue(ex.getMessage().contains("??"));
    }

    @Test
    void updatePendingAllowsPrefillFields() {
        DispatchOrder existing = new DispatchOrder();
        existing.setId(9L);
        existing.setStatus("PENDING");
        existing.setDispatcherId(1L);
        when(dispatchOrderMapper.findById(9L)).thenReturn(existing);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        Role d = new Role(); d.setRoleCode("ADMIN");
        Role t = new Role(); t.setRoleCode("TOW_DRIVER");
        when(userMapper.findRolesByUserId(2L)).thenReturn(List.of(d));
        when(userMapper.findRolesByUserId(3L)).thenReturn(List.of(t));
        RescueVehicle v = new RescueVehicle();
        v.setId(1L);
        v.setStatus("IDLE");
        v.setDriverUserId(3L);
        when(rescueVehicleService.requireAssignable(1L)).thenReturn(v);

        DispatchOrder patch = new DispatchOrder();
        patch.setId(9L);
        patch.setAccidentAddress("新地址");
        patch.setRescueReason("新原因");
        patch.setLongitude(new BigDecimal("120.1"));
        patch.setLatitude(new BigDecimal("30.2"));
        patch.setPlateNo("粤B00010");
        patch.setDispatcherId(2L);
        patch.setRescuerId(999L);
        patch.setVehicleId(1L);

        assertTrue(service.update(patch));
        assertEquals("新地址", existing.getAccidentAddress());
        assertEquals("新原因", existing.getRescueReason());
        assertEquals(new BigDecimal("120.1"), existing.getLongitude());
        assertEquals(new BigDecimal("30.2"), existing.getLatitude());
        assertEquals(2L, existing.getDispatcherId());
        assertEquals(3L, existing.getRescuerId());
        assertEquals(1L, existing.getVehicleId());
        assertEquals("PENDING", existing.getStatus());
        verify(rescueVehicleService, never()).markBusy(any());
        verify(dispatchOrderMapper).update(existing);
    }

    @Test
    void assignCreatesAssignmentAndMarksBusy() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("PENDING");
        RescueVehicle vehicle = new RescueVehicle();
        vehicle.setId(3L);
        vehicle.setStatus("BUSY");
        vehicle.setDriverUserId(7L);
        Role driver = new Role();
        driver.setRoleCode("TOW_DRIVER");
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(9L, 3L)).thenReturn(0);
        when(rescueVehicleService.requireAssignable(3L)).thenReturn(vehicle);
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(driver));
        when(assignmentMapper.insert(any())).thenAnswer(inv -> {
            DispatchVehicleAssignment a = inv.getArgument(0);
            a.setId(100L);
            return 1;
        });
        DispatchVehicleAssignment created = new DispatchVehicleAssignment();
        created.setId(100L);
        created.setDispatchOrderId(9L);
        created.setVehicleId(3L);
        created.setRescuerId(7L);
        created.setStatus("DISPATCHED");
        when(assignmentMapper.findByOrderId(9L)).thenReturn(List.of(created));

        service.assign(9L, 3L, null);

        verify(assignmentMapper).insert(argThat(a ->
                a.getVehicleId().equals(3L) && "DISPATCHED".equals(a.getStatus())
                        && a.getRescuerId().equals(7L)));
        verify(rescueVehicleService).markBusy(3L);
        assertEquals("DISPATCHED", order.getStatus());
        assertEquals(3L, order.getVehicleId());
        assertEquals(7L, order.getRescuerId());
    }

    @Test
    void assignAllowsSameVehicleAfterEarlierAssignmentFinished() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("PENDING");
        RescueVehicle vehicle = new RescueVehicle();
        vehicle.setId(3L);
        vehicle.setDriverUserId(7L);
        Role driver = new Role();
        driver.setRoleCode("TOW_DRIVER");
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(9L, 3L)).thenReturn(0);
        when(rescueVehicleService.requireAssignable(3L)).thenReturn(vehicle);
        when(userMapper.findRolesByUserId(7L)).thenReturn(List.of(driver));
        when(assignmentMapper.insert(any())).thenReturn(1);
        DispatchVehicleAssignment created = new DispatchVehicleAssignment();
        created.setId(101L);
        created.setDispatchOrderId(9L);
        created.setVehicleId(3L);
        created.setRescuerId(7L);
        created.setStatus("DISPATCHED");
        when(assignmentMapper.findByOrderId(9L)).thenReturn(List.of(created));

        service.assign(9L, 3L, null);

        verify(assignmentMapper).insert(any());
        verify(rescueVehicleService).markBusy(3L);
    }

    @Test
    void assignRejectsVehicleWithInProgressAssignment() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("PENDING");
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(9L, 3L)).thenReturn(1);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.assign(9L, 3L, null));
        assertTrue(ex.getMessage().contains("已派到本工单"));
        verify(assignmentMapper, never()).insert(any());
    }

    @Test
    void assignRejectsCompletedOrder() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);
        assertThrows(RuntimeException.class, () -> service.assign(9L, 3L, null));
        verify(assignmentMapper, never()).insert(any());
    }

    @Test
    void assignRejectsOfflineVehicle() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("PENDING");
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);
        when(assignmentMapper.countActiveByOrderIdAndVehicleId(9L, 3L)).thenReturn(0);
        when(rescueVehicleService.requireAssignable(3L))
                .thenThrow(new RuntimeException("车辆已离线，无法派单"));
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.assign(9L, 3L, null));
        assertTrue(ex.getMessage().contains("离线"));
        verify(rescueVehicleService, never()).markBusy(any());
    }

    @Test
    void completeByRescuerMarksAssignmentAndMayCompleteOrder() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("ACCEPTED");
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(1L);
        a.setDispatchOrderId(9L);
        a.setVehicleId(3L);
        a.setRescuerId(7L);
        a.setStatus("ACCEPTED");
        a.setCheckedInAt(LocalDateTime.now());
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(9L, 7L)).thenReturn(List.of(a));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.findByOrderId(9L)).thenAnswer(inv -> {
            a.setStatus("COMPLETED");
            return List.of(a);
        });
        when(assignmentMapper.countActiveByVehicleId(3L)).thenReturn(0);
        when(accidentVehicleMapper.findByOrderId(9L)).thenReturn(List.of(new DispatchAccidentVehicle()));
        when(claimService.claimedCount(9L, 1L)).thenReturn(1);
        // 本单事故车均已终态，工单才允许 COMPLETED
        when(claimService.allHandled(9L)).thenReturn(true);

        service.complete(9L, 7L);

        assertEquals("COMPLETED", a.getStatus());
        verify(claimService).requireAllHandledBy(9L, 1L);
        verify(rescueVehicleService).markIdle(3L);
        assertEquals("COMPLETED", order.getStatus());
    }

    @Test
    void pcCompleteRejectsWhenActiveAssignmentsRemain() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("DISPATCHED");
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(9L)).thenReturn(List.of(a));
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.complete(9L));
        assertTrue(ex.getMessage().contains("未完成"));
    }

    @Test
    void abortPendingDoesNotReleaseVehicle() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("PENDING");
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);

        service.abort(9L, "取消任务");

        assertEquals("ABORTED", order.getStatus());
        assertEquals("取消任务", order.getAbortReason());
        verify(dispatchOrderMapper).update(order);
        verify(rescueVehicleService, never()).markIdle(any());
    }

    @Test
    void abortDispatchedReleasesVehicle() {
        DispatchOrder order = new DispatchOrder();
        order.setId(9L);
        order.setStatus("DISPATCHED");
        order.setVehicleId(3L);
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(1L);
        a.setVehicleId(3L);
        a.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(9L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(9L)).thenReturn(List.of(a));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.countActiveByVehicleId(3L)).thenReturn(0);

        service.abort(9L, "无法到达");

        assertEquals("ABORTED", order.getStatus());
        assertEquals("无法到达", order.getAbortReason());
        assertEquals("ABORTED", a.getStatus());
        verify(rescueVehicleService).markIdle(3L);
    }

    @Test
    void updateAddressOnlyPreservesPrefillFields() {
        DispatchOrder existing = new DispatchOrder();
        existing.setId(9L);
        existing.setStatus("PENDING");
        existing.setDispatcherId(1L);
        existing.setRescuerId(3L);
        existing.setVehicleId(1L);
        when(dispatchOrderMapper.findById(9L)).thenReturn(existing);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        Role d = new Role(); d.setRoleCode("DISPATCHER");
        Role t = new Role(); t.setRoleCode("TOW_DRIVER");
        when(userMapper.findRolesByUserId(1L)).thenReturn(List.of(d));
        when(userMapper.findRolesByUserId(3L)).thenReturn(List.of(t));
        RescueVehicle v = new RescueVehicle();
        v.setId(1L);
        v.setStatus("IDLE");
        v.setDriverUserId(3L);
        when(rescueVehicleService.requireAssignable(1L)).thenReturn(v);

        DispatchOrder patch = new DispatchOrder();
        patch.setId(9L);
        patch.setAccidentAddress("仅改地址");
        patch.setPlateNo("粤B00011");

        assertTrue(service.update(patch));
        assertEquals("仅改地址", existing.getAccidentAddress());
        assertEquals(1L, existing.getDispatcherId());
        assertEquals(3L, existing.getRescuerId());
        assertEquals(1L, existing.getVehicleId());
        assertEquals("PENDING", existing.getStatus());
        verify(rescueVehicleService, never()).markBusy(any());
        verify(dispatchOrderMapper).update(existing);
    }

    @Test
    void updateRevalidatesVehicleTypeOnReplace() {
        DispatchOrder existing = new DispatchOrder();
        existing.setId(9L);
        existing.setStatus("PENDING");
        existing.setDispatcherId(1L);
        existing.setVehicleTypeId(6L);
        existing.setVehicleTypeName("旧快照");
        when(dispatchOrderMapper.findById(9L)).thenReturn(existing);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(1L)).thenReturn(List.of(d));
        AccidentVehicleType t = new AccidentVehicleType();
        t.setId(6L); t.setName("厢式货车"); t.setStatus("ENABLED");
        when(accidentVehicleTypeService.requireEnabled(6L)).thenReturn(t);

        DispatchOrder patch = new DispatchOrder();
        patch.setId(9L);
        patch.setAccidentAddress("地址");
        patch.setRescueReason("原因");
        patch.setPlateNo("粤B99999");
        patch.setVehicleTypeId(6L);
        patch.setDispatcherId(1L);

        assertTrue(service.update(patch));
        assertEquals("粤B99999", existing.getPlateNo());
        assertEquals(6L, existing.getVehicleTypeId());
        assertEquals("厢式货车", existing.getVehicleTypeName());
        verify(accidentVehicleTypeService).requireEnabled(6L);
        verify(dispatchOrderMapper).update(existing);
    }

    @Test
    void updateChangingVehicleTypeRequiresEnabled() {
        DispatchOrder existing = new DispatchOrder();
        existing.setId(9L);
        existing.setStatus("PENDING");
        existing.setDispatcherId(1L);
        existing.setVehicleTypeId(6L);
        existing.setVehicleTypeName("旧车型");
        when(dispatchOrderMapper.findById(9L)).thenReturn(existing);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        Role d = new Role(); d.setRoleCode("DISPATCHER");
        when(userMapper.findRolesByUserId(1L)).thenReturn(List.of(d));
        AccidentVehicleType t = new AccidentVehicleType();
        t.setId(7L); t.setName("新车型"); t.setStatus("ENABLED");
        when(accidentVehicleTypeService.requireEnabled(7L)).thenReturn(t);

        DispatchOrder patch = new DispatchOrder();
        patch.setId(9L);
        patch.setAccidentAddress("地址");
        patch.setRescueReason("原因");
        patch.setPlateNo("粤B00012");
        patch.setVehicleTypeId(7L);
        patch.setDispatcherId(1L);

        assertTrue(service.update(patch));
        assertEquals(7L, existing.getVehicleTypeId());
        assertEquals("新车型", existing.getVehicleTypeName());
        verify(accidentVehicleTypeService).requireEnabled(7L);
        verify(accidentVehicleTypeService, never()).requireEnabled(6L);
    }

    @Test
    void updateRejectsChangingToDisabledVehicleType() {
        DispatchOrder existing = new DispatchOrder();
        existing.setId(9L);
        existing.setStatus("PENDING");
        existing.setDispatcherId(1L);
        existing.setVehicleTypeId(6L);
        existing.setVehicleTypeName("旧车型");
        when(dispatchOrderMapper.findById(9L)).thenReturn(existing);

        when(accidentVehicleTypeService.requireEnabled(99L))
                .thenThrow(new RuntimeException("车型不存在或已停用"));

        DispatchOrder patch = new DispatchOrder();
        patch.setId(9L);
        patch.setAccidentAddress("地址");
        patch.setRescueReason("原因");
        patch.setPlateNo("粤B00013");
        patch.setVehicleTypeId(99L);
        patch.setDispatcherId(1L);

        assertThrows(RuntimeException.class, () -> service.update(patch));
        verify(accidentVehicleTypeService).requireEnabled(99L);
        verify(dispatchOrderMapper, never()).update(any());
    }

    @Test
    void updateRejectsNonPendingOrder() {
        DispatchOrder existing = new DispatchOrder();
        existing.setId(9L);
        existing.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(9L)).thenReturn(existing);

        DispatchOrder patch = new DispatchOrder();
        patch.setId(9L);
        patch.setAccidentAddress("新地址");

        assertThrows(RuntimeException.class, () -> service.update(patch));
        verify(dispatchOrderMapper, never()).update(any());
    }

    @Test
    void updateRejectsOrderWithClaimedAccidentVehicle() {
        DispatchOrder existing = new DispatchOrder();
        existing.setId(9L);
        existing.setStatus("PENDING");
        existing.setDispatcherId(1L);
        when(dispatchOrderMapper.findById(9L)).thenReturn(existing);
        DispatchAccidentVehicle claimed = new DispatchAccidentVehicle();
        claimed.setId(12L);
        claimed.setDispatchOrderId(9L);
        claimed.setPlateNo("浙F765531");
        claimed.setHandleStatus("HANDLING");
        claimed.setHandleAssignmentId(50L);
        when(accidentVehicleMapper.findByOrderId(9L)).thenReturn(List.of(claimed));

        DispatchOrder patch = new DispatchOrder();
        patch.setId(9L);
        patch.setAccidentAddress("新地址");
        patch.setPlateNo("浙F765532");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.update(patch));
        assertTrue(ex.getMessage().contains("不能修改工单"));
        // 认领守卫必须先于任何删除/写入，否则认领状态已被破坏
        verify(accidentVehicleMapper, never()).deleteByOrderId(anyLong());
        verify(dispatchOrderMapper, never()).update(any());
    }

    @Test
    void acceptUsesInProgressAssignmentWhenEarlierOneIsCompleted() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L);
        o.setStatus("PENDING");
        DispatchVehicleAssignment completed = new DispatchVehicleAssignment();
        completed.setId(10L);
        completed.setStatus("COMPLETED");
        completed.setRescuerId(3L);
        completed.setVehicleId(8L);
        DispatchVehicleAssignment dispatched = new DispatchVehicleAssignment();
        dispatched.setId(20L);
        dispatched.setStatus("DISPATCHED");
        dispatched.setRescuerId(3L);
        dispatched.setVehicleId(8L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 3L)).thenReturn(List.of(completed, dispatched));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.findByOrderId(1L)).thenAnswer(inv -> List.of(completed, dispatched));

        service.accept(1L, 3L);

        assertEquals("COMPLETED", completed.getStatus());
        assertEquals("ACCEPTED", dispatched.getStatus());
        assertNotNull(dispatched.getAcceptedAt());
    }

    @Test
    void acceptMovesDispatchedToAccepted() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L); o.setStatus("DISPATCHED"); o.setRescuerId(3L);
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(10L); a.setStatus("DISPATCHED"); a.setRescuerId(3L); a.setVehicleId(8L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 3L)).thenReturn(List.of(a));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.findByOrderId(1L)).thenAnswer(inv -> {
            a.setStatus("ACCEPTED");
            return List.of(a);
        });
        service.accept(1L, 3L);
        assertEquals("ACCEPTED", a.getStatus());
        assertNotNull(a.getAcceptedAt());
        assertEquals("ACCEPTED", o.getStatus());
        org.mockito.Mockito.verify(dispatchOrderMapper).markAcceptedAt(1L, a.getAcceptedAt());
    }

    @Test
    void acceptRejectsWrongRescuer() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L); o.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 3L)).thenReturn(null);
        assertThrows(RuntimeException.class, () -> service.accept(1L, 3L));
    }

    @Test
    void rejectClearsAssignmentAndReleasesVehicle() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L); o.setStatus("DISPATCHED"); o.setRescuerId(3L); o.setVehicleId(8L);
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(10L); a.setStatus("DISPATCHED"); a.setRescuerId(3L); a.setVehicleId(8L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(claimService.allHandled(1L)).thenReturn(false);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 3L)).thenReturn(List.of(a));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.findByOrderId(1L)).thenAnswer(inv -> {
            a.setStatus("REJECTED");
            return List.of(a);
        });
        when(assignmentMapper.countActiveByVehicleId(8L)).thenReturn(0);
        service.reject(1L, 3L, "无法到达");
        assertEquals("REJECTED", a.getStatus());
        assertEquals("PENDING", o.getStatus());
        verify(rescueVehicleService).markIdle(8L);
    }

    @Test
    void rejectFailsAfterCheckin() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L); o.setStatus("ACCEPTED");
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setStatus("ACCEPTED");
        a.setCheckedInAt(LocalDateTime.now());
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 3L)).thenReturn(List.of(a));
        assertThrows(RuntimeException.class, () -> service.reject(1L, 3L, "x"));
    }

    @Test
    void checkinAutoFailsWhenTooFar() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L); o.setStatus("ACCEPTED");
        o.setLongitude(new BigDecimal("121.0000000"));
        o.setLatitude(new BigDecimal("31.0000000"));
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 3L)).thenReturn(List.of(a));
        assertThrows(RuntimeException.class, () ->
            service.checkin(1L, 3L, new BigDecimal("121.0000000"), new BigDecimal("31.0100000"), "AUTO", null));
    }

    @Test
    void completeAcceptedRequiresCheckin() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L); o.setStatus("ACCEPTED");
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setStatus("ACCEPTED");
        a.setVehicleId(8L);
        a.setRescuerId(3L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 3L)).thenReturn(List.of(a));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(new DispatchAccidentVehicle()));
        when(claimService.claimedCount(1L, a.getId())).thenReturn(1);
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.complete(1L, 3L));
        assertTrue(ex.getMessage().contains("签到"));
    }

    @Test
    void abortAcceptedReleasesVehicle() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L); o.setStatus("ACCEPTED"); o.setVehicleId(8L); o.setRescuerId(3L);
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setStatus("ACCEPTED"); a.setVehicleId(8L); a.setRescuerId(3L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(a));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.countActiveByVehicleId(8L)).thenReturn(0);
        service.abort(1L, "取消");
        assertEquals("ABORTED", o.getStatus());
        assertEquals("ABORTED", a.getStatus());
        verify(rescueVehicleService).markIdle(8L);
    }

    @Test
    void findByIdAttachesSceneCollection() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L);
        o.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of());
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of());
        DispatchFieldRecord record = new DispatchFieldRecord();
        record.setDispatchOrderId(1L);
        record.setPlateNo("浙F12345");
        record.setDamageDesc("左前损伤");
        when(fieldRecordMapper.findByOrderId(1L)).thenReturn(record);
        DispatchMedia photo = new DispatchMedia();
        photo.setId(9L);
        photo.setDispatchOrderId(1L);
        photo.setBizType("DAMAGE");
        photo.setFilePath("dispatch/1/a.jpg");
        when(mediaMapper.findByOrderId(1L)).thenReturn(List.of(photo));
        DispatchAccidentVehicle accidentVehicle = new DispatchAccidentVehicle();
        accidentVehicle.setId(91L);
        accidentVehicle.setDispatchOrderId(1L);
        accidentVehicle.setPlateNo("浙F12345");
        List<DispatchAccidentVehicle> vehicles = List.of(accidentVehicle);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(vehicles);

        DispatchOrder detail = service.findById(1L);

        assertNotNull(detail.getFieldRecord());
        assertEquals("浙F12345", detail.getFieldRecord().getPlateNo());
        assertEquals("左前损伤", detail.getFieldRecord().getDamageDesc());
        assertEquals(1, detail.getMedias().size());
        assertEquals("DAMAGE", detail.getMedias().get(0).getBizType());
        assertSame(vehicles, detail.getAccidentVehicles());
        // 认领信息必须装饰在 mapper 返回的同一份列表上（原地 mutate），否则详情不显示认领人
        verify(claimService).decorate(eq(1L), same(vehicles));
    }

    @Test
    void findByIdAttachesEvaluation() {
        DispatchOrder o = new DispatchOrder();
        o.setId(1L);
        o.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(o);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of());
        DispatchOrderEvaluation evaluation = new DispatchOrderEvaluation();
        evaluation.setDispatchOrderId(1L);
        evaluation.setScorePunctual(5);
        evaluation.setScoreStandard(4);
        evaluation.setScoreSafety(5);
        evaluation.setScoreAttitude(3);
        evaluation.setComment("处置规范");
        when(evaluationMapper.findByOrderId(1L)).thenReturn(evaluation);

        DispatchOrder detail = service.findById(1L);

        assertNotNull(detail.getEvaluation());
        assertEquals(5, detail.getEvaluation().getScorePunctual());
        assertEquals(4, detail.getEvaluation().getScoreStandard());
        assertEquals(5, detail.getEvaluation().getScoreSafety());
        assertEquals(3, detail.getEvaluation().getScoreAttitude());
        assertEquals("处置规范", detail.getEvaluation().getComment());
    }

    @Test
    void overviewCountsTodayAndListsActiveAccidents() {
        when(dispatchOrderMapper.countCreatedBetween(any(), any())).thenReturn(12L);
        when(dispatchOrderMapper.countDispatchedBetween(any(), any())).thenReturn(8L);
        when(dispatchOrderMapper.countCompletedBetween(any(), any())).thenReturn(5L);
        when(dispatchOrderMapper.countActive()).thenReturn(3L);
        DispatchOrder accident = new DispatchOrder();
        accident.setId(9L);
        accident.setOrderNo("RO202609120001");
        accident.setStatus("ACCEPTED");
        accident.setAccidentAddress("南湖大道");
        accident.setLongitude(new BigDecimal("120.75"));
        accident.setLatitude(new BigDecimal("30.75"));
        when(dispatchOrderMapper.findActiveWithCoords()).thenReturn(List.of(accident));

        var overview = service.overview();

        assertEquals(12L, overview.getTodayTotal());
        assertEquals(8L, overview.getTodayDispatched());
        assertEquals(5L, overview.getTodayCompleted());
        assertEquals(3L, overview.getInProgress());
        assertEquals(1, overview.getAccidents().size());
        assertEquals(9L, overview.getAccidents().get(0).getId());
        assertEquals("南湖大道", overview.getAccidents().get(0).getAccidentAddress());
    }

    @Test
    void dispatcherCompleteSettlesActiveAssignmentWhenAccidentVehiclesAreDone() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        DispatchVehicleAssignment active = new DispatchVehicleAssignment();
        active.setId(10L);
        active.setDispatchOrderId(1L);
        active.setVehicleId(5L);
        active.setRescuerId(9L);
        active.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(new DispatchAccidentVehicle()));
        when(claimService.allHandled(1L)).thenReturn(true);
        when(claimService.claimedCount(1L, 10L)).thenReturn(1);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(active));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.countActiveByVehicleId(5L)).thenReturn(0);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        service.complete(1L);

        assertEquals("COMPLETED", active.getStatus());
        assertEquals(DispatchOrderService.END_REASON_AUTO_COMPLETED, active.getEndReason());
        assertEquals("COMPLETED", order.getStatus());
        verify(rescueVehicleService).markIdle(5L);
    }

    @Test
    void dispatcherCompleteClosesNoWorkAssignmentAndCompletesOrder() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        DispatchVehicleAssignment active = new DispatchVehicleAssignment();
        active.setId(11L);
        active.setDispatchOrderId(1L);
        active.setVehicleId(6L);
        active.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(new DispatchAccidentVehicle()));
        when(claimService.allHandled(1L)).thenReturn(true);
        when(claimService.claimedCount(1L, 11L)).thenReturn(0);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(active));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.countActiveByVehicleId(6L)).thenReturn(0);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        service.complete(1L);

        assertEquals(DispatchOrderService.ASSIGNMENT_CLOSED, active.getStatus());
        assertEquals(DispatchOrderService.END_REASON_NO_WORK, active.getEndReason());
        assertEquals("COMPLETED", order.getStatus());
        assertNotNull(order.getCompletedAt());
    }

    @Test
    void completeBlockedWhenAccidentVehicleUnhandled() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        doThrow(new RuntimeException("还有 1 辆事故车未处理：浙F666551"))
                .when(claimService).requireAllHandled(1L);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.complete(1L));
        assertTrue(ex.getMessage().contains("未处理"));
        // 守卫必须先于任何写入，否则旁路可在校验前落库
        verify(assignmentMapper, never()).update(any());
        verify(dispatchOrderMapper, never()).update(any());
    }

    @Test
    void completeAllowedWhenAllAccidentVehiclesHandled() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(50L);
        a.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(a));
        // 事故车均已终态，整单完成前置校验通过后 refresh 才能落 COMPLETED
        when(claimService.allHandled(1L)).thenReturn(true);

        assertDoesNotThrow(() -> service.complete(1L));
        verify(dispatchOrderMapper).update(order);
        assertEquals("COMPLETED", order.getStatus());
    }

    @Test
    void refreshOrderStatusStaysPendingWhenAccidentVehiclesUnhandled() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        order.setVehicleId(5L);
        order.setRescuerId(9L);
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(50L);
        a.setDispatchOrderId(1L);
        a.setVehicleId(5L);
        a.setRescuerId(9L);
        a.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(a));
        when(claimService.allHandled(1L)).thenReturn(false);

        service.refreshOrderStatus(1L);

        assertEquals("PENDING", order.getStatus());
        assertNull(order.getCompletedAt());
        assertNull(order.getVehicleId());
        assertNull(order.getRescuerId());
    }

    @Test
    void rejectKeepsOrderOpenWhenAccidentVehiclesRemainUnhandled() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        DispatchVehicleAssignment done = new DispatchVehicleAssignment();
        done.setId(50L);
        done.setDispatchOrderId(1L);
        done.setVehicleId(5L);
        done.setStatus("COMPLETED");
        DispatchVehicleAssignment rejecting = new DispatchVehicleAssignment();
        rejecting.setId(51L);
        rejecting.setDispatchOrderId(1L);
        rejecting.setVehicleId(6L);
        rejecting.setRescuerId(9L);
        rejecting.setStatus("DISPATCHED");
        // 事故车 A 已随赋值 50 拖离（DONE），事故车 B 仍 PENDING：
        // 判定完全委托给 claimService，故以 allHandled=false 表达 B 未处理。
        when(claimService.allHandled(1L)).thenReturn(false);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(rejecting));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.findByOrderId(1L)).thenAnswer(inv -> List.of(done, rejecting));
        when(assignmentMapper.countActiveByVehicleId(6L)).thenReturn(0);

        service.reject(1L, 9L, "车辆故障");

        assertEquals("REJECTED", rejecting.getStatus());
        // 全部赋值终态且有 COMPLETED，但 B 未处理 → 不能算完成，回 PENDING 可再派
        assertEquals("PENDING", order.getStatus());
        assertNull(order.getCompletedAt());
        verify(claimService).allHandled(1L);
    }

    @Test
    void mobileCompleteRejectsOrderWithoutAccidentVehicles() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        DispatchVehicleAssignment mine = new DispatchVehicleAssignment();
        mine.setId(10L);
        mine.setDispatchOrderId(1L);
        mine.setVehicleId(5L);
        mine.setRescuerId(9L);
        mine.setStatus("ACCEPTED");
        mine.setCheckedInAt(LocalDateTime.now());
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(mine));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of());

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.complete(1L, 9L));
        assertTrue(ex.getMessage().contains("补录"));
        verify(assignmentMapper, never()).update(any());
        assertEquals("ACCEPTED", mine.getStatus());
        assertEquals("ACCEPTED", order.getStatus());
    }

    @Test
    void mobileCompleteDoesNotCompleteOrderWhenOtherAccidentVehiclesUnhandled() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        DispatchVehicleAssignment mine = new DispatchVehicleAssignment();
        mine.setId(10L);
        mine.setDispatchOrderId(1L);
        mine.setVehicleId(5L);
        mine.setRescuerId(9L);
        mine.setStatus("ACCEPTED");
        mine.setCheckedInAt(LocalDateTime.now());
        // 本人认领的事故车已处理（requireAllHandledBy 通过），另一辆事故车仍 PENDING。
        when(claimService.allHandled(1L)).thenReturn(false);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(mine));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(new DispatchAccidentVehicle()));
        when(claimService.claimedCount(1L, 10L)).thenReturn(1);
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(mine));
        when(assignmentMapper.countActiveByVehicleId(5L)).thenReturn(0);

        service.complete(1L, 9L);

        assertEquals("COMPLETED", mine.getStatus());
        verify(claimService).requireAllHandledBy(1L, 10L);
        // 赋值完成，但工单尚有事故车未处理 → 工单不能 COMPLETED
        assertEquals("PENDING", order.getStatus());
        assertNull(order.getCompletedAt());
        verify(claimService).allHandled(1L);
        verify(rescueVehicleService).markIdle(5L);
    }

    @Test
    void abortReleasesClaimsOfEachAssignment() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        DispatchVehicleAssignment a1 = new DispatchVehicleAssignment();
        a1.setId(10L);
        a1.setVehicleId(5L);
        a1.setStatus("DISPATCHED");
        DispatchVehicleAssignment a2 = new DispatchVehicleAssignment();
        a2.setId(11L);
        a2.setVehicleId(6L);
        a2.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(a1, a2));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.countActiveByVehicleId(5L)).thenReturn(0);
        when(assignmentMapper.countActiveByVehicleId(6L)).thenReturn(0);

        service.abort(1L, "现场取消");

        verify(claimService).releaseAllByAssignment(1L, 10L);
        verify(claimService).releaseAllByAssignment(1L, 11L);
    }

    @Test
    void rejectReleasesClaimsOfAssignment() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(50L);
        a.setDispatchOrderId(1L);
        a.setVehicleId(5L);
        a.setRescuerId(9L);
        a.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(a));
        when(assignmentMapper.countActiveByVehicleId(5L)).thenReturn(0);

        service.reject(1L, 9L, "车辆故障");

        verify(claimService).releaseAllByAssignment(1L, 50L);
    }

    @Test
    void settleClosesNoWorkAssignmentAndCompletesOrder() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        DispatchVehicleAssignment worked = new DispatchVehicleAssignment();
        worked.setId(10L);
        worked.setDispatchOrderId(1L);
        worked.setVehicleId(5L);
        worked.setRescuerId(9L);
        worked.setStatus("COMPLETED");
        DispatchVehicleAssignment idle = new DispatchVehicleAssignment();
        idle.setId(11L);
        idle.setDispatchOrderId(1L);
        idle.setVehicleId(6L);
        idle.setRescuerId(8L);
        idle.setStatus("ACCEPTED");
        idle.setCheckedInAt(LocalDateTime.now());

        when(claimService.allHandled(1L)).thenReturn(true);
        when(claimService.claimedCount(1L, 11L)).thenReturn(0);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(accidentVehicle(90L, "DONE", 10L),
                accidentVehicle(91L, "DONE", 10L)));
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(worked, idle));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.countActiveByVehicleId(6L)).thenReturn(0);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        assertTrue(service.settleIdleAssignments(1L));

        assertEquals("CLOSED", idle.getStatus());
        assertEquals(DispatchOrderService.END_REASON_NO_WORK, idle.getEndReason());
        assertNotNull(idle.getClosedAt());
        assertNull(idle.getCompletedAt());
        // 干过活的派车不受影响
        assertEquals("COMPLETED", worked.getStatus());
        assertEquals("COMPLETED", order.getStatus());
        assertNotNull(order.getCompletedAt());
        // 兼容列指向真正干活的派车，而不是被关闭的空跑车
        assertEquals(5L, order.getVehicleId());
        assertEquals(9L, order.getRescuerId());
        verify(rescueVehicleService).markIdle(6L);
    }

    @Test
    void settleCompletesActiveAssignmentThatAlreadyDidWork() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        DispatchVehicleAssignment mine = new DispatchVehicleAssignment();
        mine.setId(10L);
        mine.setDispatchOrderId(1L);
        mine.setVehicleId(5L);
        mine.setRescuerId(9L);
        mine.setStatus("ACCEPTED");
        mine.setCheckedInAt(LocalDateTime.now());

        when(claimService.allHandled(1L)).thenReturn(true);
        when(claimService.claimedCount(1L, 10L)).thenReturn(2);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(accidentVehicle(90L, "DONE", 10L),
                accidentVehicle(91L, "DONE", 10L)));
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(mine));
        when(assignmentMapper.update(any())).thenReturn(1);
        when(assignmentMapper.countActiveByVehicleId(5L)).thenReturn(0);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        assertTrue(service.settleIdleAssignments(1L));

        assertEquals("COMPLETED", mine.getStatus());
        assertEquals(DispatchOrderService.END_REASON_AUTO_COMPLETED, mine.getEndReason());
        assertNotNull(mine.getCompletedAt());
        assertNull(mine.getClosedAt());
        assertEquals("COMPLETED", order.getStatus());
    }

    @Test
    void settleDoesNothingWhileAccidentVehiclesUnhandled() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(accidentVehicle(90L, "HANDLING", 10L)));
        when(claimService.allHandled(1L)).thenReturn(false);

        assertFalse(service.settleIdleAssignments(1L));

        verify(assignmentMapper, never()).update(any());
        verify(dispatchOrderMapper, never()).update(any());
    }

    @Test
    void refreshCompletesOrderWhenNobodyClaimedAndAllAccidentVehiclesAreTerminal() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        order.setVehicleId(6L);
        order.setRescuerId(8L);
        DispatchVehicleAssignment closed = new DispatchVehicleAssignment();
        closed.setId(11L);
        closed.setDispatchOrderId(1L);
        closed.setVehicleId(6L);
        closed.setRescuerId(8L);
        closed.setStatus("CLOSED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(closed));
        when(claimService.allHandled(1L)).thenReturn(true);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        service.refreshOrderStatus(1L);

        assertEquals("COMPLETED", order.getStatus());
        assertNotNull(order.getCompletedAt());
    }

    @Test
    void refreshCompletesUndispatchedOrderWhenAllAccidentVehiclesAreTerminal() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("PENDING");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of());
        when(claimService.allHandled(1L)).thenReturn(true);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        service.refreshOrderStatus(1L);

        assertEquals("COMPLETED", order.getStatus());
        assertNotNull(order.getCompletedAt());
    }

    @Test
    void settleCompletesOrderWhenNoAssignmentAndAllAccidentVehiclesAreTerminal() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("PENDING");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(new DispatchAccidentVehicle()));
        when(claimService.allHandled(1L)).thenReturn(true);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of());
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        service.settleIdleAssignments(1L);

        assertEquals("COMPLETED", order.getStatus());
    }

    @Test
    void settleSkipsLegacyOrdersWithoutAccidentVehicleRows() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of());

        assertFalse(service.settleIdleAssignments(1L));

        verify(claimService, never()).allHandled(anyLong());
        verify(assignmentMapper, never()).update(any());
    }

    @Test
    void mobileCompleteRejectsZeroWorkAssignmentInMultiVehicleOrder() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        DispatchVehicleAssignment mine = new DispatchVehicleAssignment();
        mine.setId(10L);
        mine.setDispatchOrderId(1L);
        mine.setVehicleId(6L);
        mine.setRescuerId(9L);
        mine.setStatus("ACCEPTED");
        mine.setCheckedInAt(LocalDateTime.now());
        DispatchAccidentVehicle av = new DispatchAccidentVehicle();
        av.setId(90L);
        av.setDispatchOrderId(1L);
        av.setPlateNo("浙F10001");
        av.setHandleStatus("DONE");
        av.setHandleAssignmentId(11L);

        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(mine));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(av));
        when(claimService.claimedCount(1L, 10L)).thenReturn(0);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.complete(1L, 9L));
        assertTrue(ex.getMessage().contains("未认领"));
        verify(assignmentMapper, never()).update(any());
        assertEquals("ACCEPTED", mine.getStatus());
    }

    @Test
    void appendAccidentVehicleOnDispatchedOrderKeepsExistingRows() {
        DispatchOrder order = new DispatchOrder();
        order.setId(5L);
        order.setStatus("DISPATCHED");
        order.setPlateNo("浙A1");
        when(dispatchOrderMapper.findById(5L)).thenReturn(order);
        DispatchAccidentVehicle existing = new DispatchAccidentVehicle();
        existing.setId(1L);
        existing.setPlateNo("浙A1");
        existing.setSortOrder(0);
        existing.setHandleStatus("HANDLING");
        existing.setHandleAssignmentId(9L);
        when(accidentVehicleMapper.findByOrderId(5L)).thenReturn(List.of(existing));
        when(accidentVehicleMapper.insert(any())).thenReturn(1);

        DispatchAccidentVehicle incoming = new DispatchAccidentVehicle();
        incoming.setPlateNo(" 浙b2 ");
        DispatchAccidentVehicle saved = service.appendAccidentVehicle(5L, incoming);

        assertEquals("浙b2", saved.getPlateNo());
        assertEquals(1, saved.getSortOrder());
        assertEquals(5L, saved.getDispatchOrderId());
        assertEquals("PENDING", saved.getHandleStatus());
        verify(accidentVehicleMapper, never()).deleteByOrderId(any());
        verify(accidentVehicleMapper).insert(saved);
        verify(dispatchOrderMapper, never()).update(any());
    }

    @Test
    void appendAccidentVehicleSyncsPlateWhenOrderHasNone() {
        DispatchOrder order = new DispatchOrder();
        order.setId(5L);
        order.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(5L)).thenReturn(order);
        when(accidentVehicleMapper.findByOrderId(5L)).thenReturn(List.of());
        when(accidentVehicleMapper.insert(any())).thenReturn(1);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        DispatchAccidentVehicle incoming = new DispatchAccidentVehicle();
        incoming.setPlateNo("浙C3");
        service.appendAccidentVehicle(5L, incoming);

        assertEquals("浙C3", order.getPlateNo());
        verify(dispatchOrderMapper).update(order);
    }

    @Test
    void appendAccidentVehicleRejectsDuplicateAndFinishedOrder() {
        DispatchOrder dispatched = new DispatchOrder();
        dispatched.setId(5L);
        dispatched.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(5L)).thenReturn(dispatched);
        DispatchAccidentVehicle existing = new DispatchAccidentVehicle();
        existing.setPlateNo("浙A1");
        when(accidentVehicleMapper.findByOrderId(5L)).thenReturn(List.of(existing));
        DispatchAccidentVehicle dup = new DispatchAccidentVehicle();
        dup.setPlateNo("浙a1");
        RuntimeException duplicate = assertThrows(RuntimeException.class,
                () -> service.appendAccidentVehicle(5L, dup));
        assertTrue(duplicate.getMessage().contains("重复"));

        DispatchOrder completed = new DispatchOrder();
        completed.setId(6L);
        completed.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(6L)).thenReturn(completed);
        DispatchAccidentVehicle another = new DispatchAccidentVehicle();
        another.setPlateNo("浙D4");
        RuntimeException closed = assertThrows(RuntimeException.class,
                () -> service.appendAccidentVehicle(6L, another));
        assertTrue(closed.getMessage().contains("不可追加"));
        verify(accidentVehicleMapper, never()).insert(any());
    }

    @Test
    void closedAssignmentIsTerminalForOrderRefresh() {        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        DispatchVehicleAssignment done = new DispatchVehicleAssignment();
        done.setId(10L);
        done.setDispatchOrderId(1L);
        done.setVehicleId(5L);
        done.setRescuerId(9L);
        done.setStatus("COMPLETED");
        DispatchVehicleAssignment closed = new DispatchVehicleAssignment();
        closed.setId(11L);
        closed.setDispatchOrderId(1L);
        closed.setVehicleId(6L);
        closed.setRescuerId(8L);
        closed.setStatus("CLOSED");

        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(done, closed));
        when(claimService.allHandled(1L)).thenReturn(true);
        when(dispatchOrderMapper.update(any())).thenReturn(1);

        service.refreshOrderStatus(1L);

        assertEquals("COMPLETED", order.getStatus());
    }

    private DispatchAccidentVehicle accidentVehicle(Long id, String handleStatus, Long assignmentId) {
        DispatchAccidentVehicle av = new DispatchAccidentVehicle();
        av.setId(id);
        av.setDispatchOrderId(1L);
        av.setPlateNo("浙F" + id);
        av.setHandleStatus(handleStatus);
        av.setHandleAssignmentId(assignmentId);
        return av;
    }
}
