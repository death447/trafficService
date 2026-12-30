package com.example.backend.service;

import com.example.backend.dto.ActiveDispatchSummary;
import com.example.backend.dto.DetainInRequest;
import com.example.backend.dto.DetainUpdateRequest;
import com.example.backend.dto.LegacyDetainOptions;
import com.example.backend.entity.DetainMedia;
import com.example.backend.entity.DetainedVehicle;
import com.example.backend.entity.DispatchAccidentVehicle;
import com.example.backend.entity.DispatchMedia;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.entity.ParkingArea;
import com.example.backend.entity.ParkingLot;
import com.example.backend.common.PageParams;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import com.example.backend.mapper.DetainMediaMapper;
import com.example.backend.mapper.DetainedVehicleMapper;
import com.example.backend.mapper.RoleDetainDeptMapper;
import com.example.backend.security.CustomUserDetails;
import com.example.backend.mapper.DispatchAccidentVehicleMapper;
import com.example.backend.mapper.DispatchMediaMapper;
import com.example.backend.mapper.DispatchOrderMapper;
import com.example.backend.support.EntryNoGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DetainedVehicleServiceTest {
    @Mock DetainedVehicleMapper detainedVehicleMapper;
    @Mock RoleDetainDeptMapper roleDetainDeptMapper;
    @Mock JlLegacyService jlLegacyService;
    @Mock com.example.backend.mapper.ParkingLotMapper parkingLotMapper;
    @Mock ParkingLotService parkingLotService;
    @Mock ParkingAreaService parkingAreaService;
    @Mock DispatchOrderMapper dispatchOrderMapper;
    @Mock DispatchAccidentVehicleMapper accidentVehicleMapper;
    @Mock DetainMediaMapper detainMediaMapper;
    @Mock DispatchMediaMapper dispatchMediaMapper;
    @Mock LocalFileStorageService fileStorageService;
    @Spy EntryNoGenerator entryNoGenerator;
    @InjectMocks DetainedVehicleService service;

    @Test
    void checkInUsesManualDetainNoAndGeneratesEntryNo() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo(" 凭证001 ");
        req.setPlateNo(" 粤B停01 ");
        req.setParkingLotId(1L);
        req.setVehicleType("小型车");
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("凭证001")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B停01")).thenReturn(0);
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(88L);
            return 1;
        });

        DetainedVehicle created = service.checkIn(req, 4L);

        assertEquals(88L, created.getId());
        assertEquals("粤B停01", created.getPlateNo());
        assertEquals("IN_YARD", created.getStatus());
        assertEquals(4L, created.getOperatorInId());
        assertEquals("凭证001", created.getDetainNo());
        assertNotNull(created.getEntryNo());
        assertTrue(created.getEntryNo().length() >= 12);
    }

    @Test
    void checkInRejectsMissingRequiredFields() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-REQ");
        req.setPlateNo("粤B10001");
        req.setParkingLotId(1L);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkIn(req, 4L));
        assertTrue(ex.getMessage().contains("车辆类型")
                || ex.getMessage().contains("扣押部门")
                || ex.getMessage().contains("施救方式")
                || ex.getMessage().contains("施救地点")
                || ex.getMessage().contains("停放区域"));
        verify(detainedVehicleMapper, never()).insert(any());
    }

    @Test
    void checkInAllowsMissingVehicleColor() {
        DetainInRequest req = baseIn();
        req.setVehicleColor(null);
        when(detainedVehicleMapper.findByDetainNo("DV-BASE")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B10001")).thenReturn(0);
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(91L);
            return 1;
        });

        DetainedVehicle created = service.checkIn(req, 4L);

        assertEquals(91L, created.getId());
        assertEquals(null, created.getVehicleColor());
    }

    @Test
    void checkInRejectsDuplicateDetainNo() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV1");
        req.setPlateNo("粤B1");
        req.setParkingLotId(1L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV1")).thenReturn(new DetainedVehicle());
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkIn(req, 1L));
        assertTrue(ex.getMessage().contains("扣押编号"));
        verify(detainedVehicleMapper, never()).insert(any());
    }

    @Test
    void checkInRejectsAreaFromOtherLot() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV2");
        req.setPlateNo("粤B2");
        req.setParkingLotId(1L);
        req.setParkingAreaId(9L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV2")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B2")).thenReturn(0);
        doThrow(new RuntimeException("停放区域不属于所选停车场"))
                .when(parkingAreaService).requireEnabledForLot(9L, 1L);
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkIn(req, 1L));
        assertTrue(ex.getMessage().contains("不属于"));
        verify(detainedVehicleMapper, never()).insert(any());
    }

    @Test
    void checkInRejectsWhenPlateAlreadyInYard() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV3");
        req.setPlateNo(" 粤B12345 ");
        req.setParkingLotId(1L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV3")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(1);
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkIn(req, 9L));
        assertTrue(ex.getMessage().contains("在库") || ex.getMessage().contains("车牌"));
        verify(detainedVehicleMapper, never()).insert(any());
    }

    @Test
    void checkOutRejectsWhenOutPhotoMissing() {
        DetainedVehicle v = inYard(10L, "粤B1");
        when(detainedVehicleMapper.findById(10L)).thenReturn(v);
        when(detainMediaMapper.findByDetainId(10L)).thenReturn(List.of());

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkOut(10L, 3L));
        assertEquals("请上传出场照片", ex.getMessage());
        verify(detainedVehicleMapper, never()).update(any());
        assertEquals("IN_YARD", v.getStatus());
    }

    @Test
    void checkOutAllowsWhenOutPhotoExists() {
        DetainedVehicle v = inYard(10L, "粤B1");
        when(detainedVehicleMapper.findById(10L)).thenReturn(v);
        when(detainMediaMapper.findByDetainId(10L)).thenReturn(List.of(outPhoto(10L)));
        when(detainedVehicleMapper.update(any())).thenReturn(1);

        assertTrue(service.checkOut(10L, 3L));
        assertEquals("OUT", v.getStatus());
    }

    @Test
    void checkOutFromYardDoesNotClear() {
        DetainedVehicle v = inYard(10L, "粤B1");
        when(detainedVehicleMapper.findById(10L)).thenReturn(v);
        when(detainMediaMapper.findByDetainId(10L)).thenReturn(List.of(outPhoto(10L)));
        when(detainedVehicleMapper.update(any())).thenReturn(1);
        assertTrue(service.checkOut(10L, 3L));
        assertEquals("OUT", v.getStatus());
        assertNotNull(v.getOutTime());
        assertEquals(3L, v.getOperatorOutId());
        assertNull(v.getClearedAt());
    }

    @Test
    void clearFromYardRequiresClearPhoto() {
        DetainedVehicle v = inYard(1L, "粤B1");
        when(detainedVehicleMapper.findById(1L)).thenReturn(v);
        when(detainMediaMapper.findByDetainId(1L)).thenReturn(List.of(outPhoto(1L)));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.clear(1L));
        assertEquals("请上传清理照片", ex.getMessage());
        verify(detainedVehicleMapper, never()).update(any());
        assertEquals("IN_YARD", v.getStatus());
        assertNull(v.getClearedAt());
    }

    @Test
    void clearFromYardSetsClearedTime() {
        DetainedVehicle v = inYard(1L, "粤B1");
        when(detainedVehicleMapper.findById(1L)).thenReturn(v);
        when(detainMediaMapper.findByDetainId(1L)).thenReturn(List.of(clearPhoto(1L)));
        when(detainedVehicleMapper.update(any())).thenReturn(1);
        LocalDateTime clearedAt = LocalDateTime.of(2026, 12, 16, 15, 0);
        assertTrue(service.clear(1L, clearedAt));
        assertEquals("CLEARED", v.getStatus());
        assertEquals(clearedAt, v.getClearedAt());
        assertNull(v.getOutTime());
    }

    @Test
    void clearRejectsWhenVehicleAlreadyOut() {
        DetainedVehicle v = inYard(1L, "粤B1");
        v.setStatus("OUT");
        v.setOutTime(LocalDateTime.of(2026, 12, 16, 14, 0));
        when(detainedVehicleMapper.findById(1L)).thenReturn(v);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.clear(1L));
        assertEquals("车辆出库后不能清理", ex.getMessage());
        verify(detainedVehicleMapper, never()).update(any());
        assertEquals("OUT", v.getStatus());
        assertNull(v.getClearedAt());
    }

    @Test
    void checkOutRejectsWhenVehicleAlreadyCleared() {
        DetainedVehicle v = inYard(1L, "粤B1");
        v.setStatus("CLEARED");
        v.setClearedAt(LocalDateTime.of(2026, 12, 16, 15, 0));
        when(detainedVehicleMapper.findById(1L)).thenReturn(v);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkOut(1L, 3L));
        assertEquals("仅在库车辆可出库", ex.getMessage());
        verify(detainedVehicleMapper, never()).update(any());
        assertEquals("CLEARED", v.getStatus());
        assertNull(v.getOutTime());
    }

    @Test
    void checkInAllowsRepeatedPlaceholderPlate() {
        DetainInRequest req = baseIn();
        req.setDetainNo("DV-NONE");
        req.setPlateNo(" 无牌 ");
        when(detainedVehicleMapper.findByDetainNo("DV-NONE")).thenReturn(null);
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenReturn(1);
        DetainedVehicle created = service.checkIn(req, 4L);
        assertEquals("无牌", created.getPlateNo());
        assertEquals("IN_YARD", created.getStatus());
        verify(detainedVehicleMapper, never()).countInYardByPlateNo(any());
    }

    @Test
    void checkInKeepsPlateTextAndStoresYardFields() {
        DetainInRequest req = baseIn();
        req.setPlateNo("浙F3NT86");
        req.setKeyNo("404001");
        req.setSourceArea("三大队");
        LocalDateTime inTime = LocalDateTime.of(2026, 12, 16, 8, 30);
        req.setInTime(inTime);
        when(detainedVehicleMapper.findByDetainNo("DV-BASE")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("浙F3NT86")).thenReturn(0);
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenReturn(1);
        DetainedVehicle created = service.checkIn(req, 4L);
        assertEquals("浙F3NT86", created.getPlateNo());
        assertEquals("404001", created.getKeyNo());
        assertEquals("三大队", created.getSourceArea());
        assertEquals(inTime, created.getInTime());
    }

    @Test
    void checkOutUsesProvidedTime() {
        DetainedVehicle v = inYard(10L, "粤B1");
        when(detainedVehicleMapper.findById(10L)).thenReturn(v);
        when(detainMediaMapper.findByDetainId(10L)).thenReturn(List.of(outPhoto(10L)));
        when(detainedVehicleMapper.update(any())).thenReturn(1);
        LocalDateTime outTime = LocalDateTime.of(2026, 12, 16, 18, 0);
        assertTrue(service.checkOut(10L, 3L, outTime));
        assertEquals("OUT", v.getStatus());
        assertEquals(outTime, v.getOutTime());
    }

    @Test
    void deleteInYardRemovesRowAndRejectsOut() {
        DetainedVehicle v = inYard(6L, "粤B1");
        when(detainedVehicleMapper.findById(6L)).thenReturn(v);
        when(detainMediaMapper.findByDetainId(6L)).thenReturn(List.of());
        when(detainedVehicleMapper.deleteById(6L)).thenReturn(1);
        service.deleteInYard(6L);
        verify(detainedVehicleMapper).deleteById(6L);

        v.setStatus("OUT");
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.deleteInYard(6L));
        assertTrue(ex.getMessage().contains("在库"));
    }

    @Test
    void updateRejectsMissingRequiredFields() {
        DetainedVehicle v = inYard(8L, "浙F00002");
        v.setParkingLotId(4L);
        when(detainedVehicleMapper.findById(8L)).thenReturn(v);

        DetainUpdateRequest req = new DetainUpdateRequest();
        req.setPlateNo("浙F00002");
        req.setParkingLotId(4L);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.update(8L, req));
        assertTrue(ex.getMessage().contains("车辆类型")
                || ex.getMessage().contains("扣押部门")
                || ex.getMessage().contains("施救方式")
                || ex.getMessage().contains("施救地点")
                || ex.getMessage().contains("停放区域"));
        verify(detainedVehicleMapper, never()).update(any());
    }

    @Test
    void updateRejectsPlateConflict() {
        DetainedVehicle v = inYard(5L, "粤B旧");
        when(detainedVehicleMapper.findById(5L)).thenReturn(v);
        DetainUpdateRequest req = new DetainUpdateRequest();
        req.setPlateNo("粤B新");
        req.setParkingLotId(1L);
        fillRequiredUpdateFields(req);
        when(detainedVehicleMapper.countInYardByPlateNoExcludingId("粤B新", 5L)).thenReturn(1);
        assertThrows(RuntimeException.class, () -> service.update(5L, req));
        verify(parkingLotService, never()).requireEnabled(any());
    }

    @Test
    void listActiveOrdersRejectsShortPlate() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.listActiveOrdersByPlate(" ·A. "));
        assertEquals("请输入车牌", ex.getMessage());
        verify(accidentVehicleMapper, never()).findAllOnActiveOrders();
    }

    @Test
    void listActiveOrdersMatchesNormalizedPlateNewestFirst() {
        when(accidentVehicleMapper.findAllOnActiveOrders()).thenReturn(List.of(
                accidentVehicle(3L, "粤B12345", "小型汽车"),
                accidentVehicle(2L, "粤b·12345", "小型汽车"),
                accidentVehicle(1L, "粤A00000", "小型汽车")
        ));
        when(dispatchOrderMapper.findById(3L)).thenReturn(order(3L, "ACCEPTED", "粤B12345"));
        when(dispatchOrderMapper.findById(2L)).thenReturn(order(2L, "PENDING", "粤b·12345"));

        List<ActiveDispatchSummary> list = service.listActiveOrdersByPlate(" 粤B.12345 ");

        assertEquals(2, list.size());
        assertEquals(3L, list.get(0).getId());
        assertEquals(2L, list.get(1).getId());
        assertEquals("粤b·12345", list.get(1).getPlateNo());
    }

    @Test
    void listActiveOrdersMatchesSecondAccidentVehiclePlate() {
        when(accidentVehicleMapper.findAllOnActiveOrders()).thenReturn(List.of(
                accidentVehicle(10L, "粤B11111", "轿车"),
                accidentVehicle(10L, "粤B22222", "货车")
        ));
        DispatchOrder row = order(10L, "DISPATCHED", "粤B11111");
        row.setVehicleTypeName("轿车");
        when(dispatchOrderMapper.findById(10L)).thenReturn(row);

        List<ActiveDispatchSummary> list = service.listActiveOrdersByPlate("粤B22222");

        assertEquals(1, list.size());
        assertEquals(10L, list.get(0).getId());
        assertEquals("粤B22222", list.get(0).getPlateNo());
        assertEquals("货车", list.get(0).getVehicleTypeName());
    }

    @Test
    void listActiveOrdersReturnsEmptyWhenNoMatch() {
        when(accidentVehicleMapper.findAllOnActiveOrders()).thenReturn(List.of(
                accidentVehicle(1L, "粤A1", "小型汽车")
        ));
        assertTrue(service.listActiveOrdersByPlate("粤B99999").isEmpty());
        verify(dispatchOrderMapper, never()).findById(any());
    }

    @Test
    void listActiveOrdersIncludesCheckinAndDamagePathsNotPark() {
        DispatchOrder row = order(3L, "ACCEPTED", "粤B12345");
        row.setCheckedInAt(LocalDateTime.of(2026, 9, 9, 16, 38, 15));
        when(accidentVehicleMapper.findAllOnActiveOrders()).thenReturn(List.of(
                accidentVehicle(3L, "粤B12345", "小型汽车")
        ));
        when(dispatchOrderMapper.findById(3L)).thenReturn(row);
        DispatchMedia dmg = new DispatchMedia();
        dmg.setFilePath("dispatch/3/a.jpg");
        dmg.setBizType("DAMAGE");
        when(dispatchMediaMapper.findByOrderIdAndBizType(3L, "DAMAGE")).thenReturn(List.of(dmg));

        List<ActiveDispatchSummary> list = service.listActiveOrdersByPlate("粤B12345");

        assertEquals(1, list.size());
        assertEquals(LocalDateTime.of(2026, 9, 9, 16, 38, 15), list.get(0).getCheckedInAt());
        assertEquals(List.of("dispatch/3/a.jpg"), list.get(0).getDamagePhotoPaths());
    }

    @Test
    void listActiveOrdersNullCheckinAndEmptyPhotos() {
        when(accidentVehicleMapper.findAllOnActiveOrders()).thenReturn(List.of(
                accidentVehicle(2L, "粤B12345", "小型汽车")
        ));
        when(dispatchOrderMapper.findById(2L)).thenReturn(order(2L, "PENDING", "粤B12345"));
        when(dispatchMediaMapper.findByOrderIdAndBizType(2L, "DAMAGE")).thenReturn(List.of());

        ActiveDispatchSummary s = service.listActiveOrdersByPlate("粤B12345").get(0);
        assertNull(s.getCheckedInAt());
        assertNotNull(s.getDamagePhotoPaths());
        assertTrue(s.getDamagePhotoPaths().isEmpty());
    }

    @Test
    void checkInRejectsFinishedLinkedOrder() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-F");
        req.setPlateNo("粤B12345");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(9L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-F")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(0);
        DispatchOrder finished = order(9L, "COMPLETED", "粤B12345");
        when(dispatchOrderMapper.findById(9L)).thenReturn(finished);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkIn(req, 4L));
        assertTrue(ex.getMessage().contains("已结束"));
        verify(detainedVehicleMapper, never()).insert(any());
    }

    @Test
    void checkInRejectsLinkedOrderPlateMismatch() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-M");
        req.setPlateNo("粤B12345");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(8L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-M")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(0);
        when(dispatchOrderMapper.findById(8L)).thenReturn(order(8L, "ACCEPTED", "粤A00000"));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkIn(req, 4L));
        assertTrue(ex.getMessage().contains("车牌"));
        verify(detainedVehicleMapper, never()).insert(any());
    }

    @Test
    void checkInAcceptsLinkedOrderWhenNormalizedPlateMatches() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-OK");
        req.setPlateNo("粤B12345");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(7L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-OK")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(0);
        when(dispatchOrderMapper.findById(7L)).thenReturn(order(7L, "ACCEPTED", "粤b·12345"));
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(101L);
            return 1;
        });
        when(dispatchMediaMapper.findByOrderIdAndBizType(7L, "DAMAGE")).thenReturn(List.of());

        DetainedVehicle created = service.checkIn(req, 4L);
        assertEquals(7L, created.getDispatchOrderId());
    }

    @Test
    void checkInAcceptsPlateOfSecondAccidentVehicle() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-MULTI");
        req.setPlateNo("粤B22222");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(11L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-MULTI")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B22222")).thenReturn(0);
        when(dispatchOrderMapper.findById(11L)).thenReturn(order(11L, "ACCEPTED", "粤B11111"));
        when(accidentVehicleMapper.findByOrderId(11L)).thenReturn(List.of(
                accidentVehicle(11L, "粤B11111", "小型汽车"),
                accidentVehicle(11L, "粤B22222", "小型汽车")));
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(102L);
            return 1;
        });
        when(dispatchMediaMapper.findByOrderIdAndBizType(11L, "DAMAGE")).thenReturn(List.of());

        DetainedVehicle created = service.checkIn(req, 4L);

        assertEquals("粤B22222", created.getPlateNo());
        assertEquals(11L, created.getDispatchOrderId());
    }

    @Test
    void checkInRejectsPlateMissingFromOrderAccidentVehicles() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-NONE");
        req.setPlateNo("粤B99999");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(12L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-NONE")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B99999")).thenReturn(0);
        when(dispatchOrderMapper.findById(12L)).thenReturn(order(12L, "ACCEPTED", "粤B11111"));
        when(accidentVehicleMapper.findByOrderId(12L)).thenReturn(List.of(
                accidentVehicle(12L, "粤B11111", "小型汽车"),
                accidentVehicle(12L, "粤B22222", "小型汽车")));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkIn(req, 4L));

        assertTrue(ex.getMessage().contains("车牌"));
        verify(detainedVehicleMapper, never()).insert(any());
    }

    @Test
    void checkInCopiesDamagePhotosToSceneAndSkipsMissing() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-CP");
        req.setPlateNo("粤B12345");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(7L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-CP")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(0);
        when(dispatchOrderMapper.findById(7L)).thenReturn(order(7L, "ACCEPTED", "粤B12345"));
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(101L);
            return 1;
        });
        DispatchMedia keep = new DispatchMedia();
        keep.setFilePath("dispatch/7/a.jpg");
        DispatchMedia miss = new DispatchMedia();
        miss.setFilePath("dispatch/7/gone.jpg");
        when(dispatchMediaMapper.findByOrderIdAndBizType(7L, "DAMAGE")).thenReturn(List.of(keep, miss));
        when(fileStorageService.copyToDetainMedia(101L, "dispatch/7/a.jpg")).thenReturn("detain/101/1.jpg");
        when(fileStorageService.copyToDetainMedia(101L, "dispatch/7/gone.jpg")).thenReturn(null);
        when(detainMediaMapper.insert(any())).thenReturn(1);

        service.checkIn(req, 4L);

        org.mockito.ArgumentCaptor<DetainMedia> cap = org.mockito.ArgumentCaptor.forClass(DetainMedia.class);
        verify(detainMediaMapper, times(1)).insert(cap.capture());
        assertEquals("SCENE", cap.getValue().getBizType());
        assertEquals("detain/101/1.jpg", cap.getValue().getFilePath());
        assertEquals(101L, cap.getValue().getDetainId());
        assertEquals(4L, cap.getValue().getUploadedBy());
    }

    @Test
    void checkInPropagatesCopyToDetainMediaFailure() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-IO");
        req.setPlateNo("粤B12345");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(7L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-IO")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(0);
        when(dispatchOrderMapper.findById(7L)).thenReturn(order(7L, "ACCEPTED", "粤B12345"));
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(101L);
            return 1;
        });
        DispatchMedia dmg = new DispatchMedia();
        dmg.setFilePath("dispatch/7/a.jpg");
        when(dispatchMediaMapper.findByOrderIdAndBizType(7L, "DAMAGE")).thenReturn(List.of(dmg));
        when(fileStorageService.copyToDetainMedia(101L, "dispatch/7/a.jpg"))
                .thenThrow(new RuntimeException("文件复制失败"));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.checkIn(req, 4L));
        assertEquals("文件复制失败", ex.getMessage());
        verify(detainMediaMapper, never()).insert(any());
    }

    @Test
    void checkInWithoutOrderDoesNotCopyMedia() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-NO");
        req.setPlateNo("粤B停01");
        req.setParkingLotId(1L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-NO")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B停01")).thenReturn(0);
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(88L);
            return 1;
        });

        service.checkIn(req, 4L);

        verify(dispatchMediaMapper, never()).findByOrderIdAndBizType(any(), any());
        verify(fileStorageService, never()).copyToDetainMedia(any(), any());
    }

    @Test
    void checkInCopiesOnlyOwnVehiclePhotosOnMultiVehicleOrder() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-MULTI-CP");
        req.setPlateNo("粤B22222");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(11L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-MULTI-CP")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B22222")).thenReturn(0);
        when(dispatchOrderMapper.findById(11L)).thenReturn(order(11L, "ACCEPTED", "粤B11111"));
        DispatchAccidentVehicle first = accidentVehicle(11L, "粤B11111", "小型汽车");
        first.setId(901L);
        DispatchAccidentVehicle second = accidentVehicle(11L, "粤B22222", "小型汽车");
        second.setId(902L);
        when(accidentVehicleMapper.findByOrderId(11L)).thenReturn(List.of(first, second));
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(103L);
            return 1;
        });
        DispatchMedia firstCarPhoto = new DispatchMedia();
        firstCarPhoto.setAccidentVehicleId(901L);
        firstCarPhoto.setFilePath("dispatch/11/first.jpg");
        DispatchMedia secondCarPhoto = new DispatchMedia();
        secondCarPhoto.setAccidentVehicleId(902L);
        secondCarPhoto.setFilePath("dispatch/11/second.jpg");
        when(dispatchMediaMapper.findByOrderIdAndBizType(11L, "DAMAGE"))
                .thenReturn(List.of(firstCarPhoto, secondCarPhoto));
        when(fileStorageService.copyToDetainMedia(103L, "dispatch/11/second.jpg"))
                .thenReturn("detain/103/second.jpg");
        when(detainMediaMapper.insert(any())).thenReturn(1);

        service.checkIn(req, 4L);

        verify(fileStorageService, never()).copyToDetainMedia(103L, "dispatch/11/first.jpg");
        verify(fileStorageService, times(1)).copyToDetainMedia(103L, "dispatch/11/second.jpg");
    }

    @Test
    void checkInMapsLegacyChineseReasonAndKey() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-LEGACY");
        req.setPlateNo("浙F00001");
        req.setParkingLotId(1L);
        req.setRescueReason("事故");
        req.setHasKey("有");
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-LEGACY")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("浙F00001")).thenReturn(0);
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle row = inv.getArgument(0);
            row.setId(301L);
            return 1;
        });

        DetainedVehicle created = service.checkIn(req, 4L);

        assertEquals("ACCIDENT", created.getRescueReason());
        assertEquals("YES", created.getHasKey());
    }

    @Test
    void updateKeepsHistoricalKeyTextAndMapsReason() {
        DetainedVehicle v = inYard(8L, "浙F00002");
        v.setParkingLotId(4L);
        v.setHasKey("交警取走");
        v.setRescueReason("事故");
        when(detainedVehicleMapper.findById(8L)).thenReturn(v);
        when(detainedVehicleMapper.countInYardByPlateNoExcludingId("浙F00002", 8L)).thenReturn(0);
        when(detainedVehicleMapper.update(any())).thenReturn(1);

        DetainUpdateRequest req = new DetainUpdateRequest();
        req.setPlateNo("浙F00002");
        req.setParkingLotId(4L);
        req.setHasKey("交警取走");
        req.setRescueReason("违法");
        req.setRescueMethod("吊拖");
        req.setVehicleType("二轮摩托");
        fillRequiredUpdateFields(req);

        assertTrue(service.update(8L, req));
        assertEquals("交警取走", v.getHasKey());
        assertEquals("ILLEGAL", v.getRescueReason());
        assertEquals("吊拖", v.getRescueMethod());
        assertEquals("二轮摩托", v.getVehicleType());
    }

    @Test
    void updateKeepsSameDisabledLotWithoutRequireEnabled() {
        DetainedVehicle v = inYard(7L, "粤B停用场");
        v.setParkingLotId(99L);
        v.setVehicleType("小型车");
        v.setDetainDept("交警一大队");
        v.setRemark("原备注");
        when(detainedVehicleMapper.findById(7L)).thenReturn(v);
        when(detainedVehicleMapper.countInYardByPlateNoExcludingId("粤B停用场", 7L)).thenReturn(0);
        when(detainedVehicleMapper.update(any())).thenReturn(1);

        DetainUpdateRequest req = new DetainUpdateRequest();
        req.setPlateNo("粤B停用场");
        req.setParkingLotId(99L);
        fillRequiredUpdateFields(req);
        req.setRemark("新备注");

        assertTrue(service.update(7L, req));
        verify(parkingLotService, never()).requireEnabled(any());
        assertEquals("轿车", v.getVehicleType());
        assertEquals("一大队", v.getDetainDept());
        assertEquals("新备注", v.getRemark());
        assertEquals(99L, v.getParkingLotId());
    }

    @Test
    void checkInUsesSubmittedEntryNoWhenFormatAndUniquenessPass() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-EN1");
        req.setPlateNo("粤B12345");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(17L);
        req.setEntryNo("202610271418370");
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-EN1")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(0);
        when(detainedVehicleMapper.findByEntryNo("202610271418370")).thenReturn(null);
        when(dispatchOrderMapper.findById(17L)).thenReturn(order(17L, "ACCEPTED", "粤B12345"));
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(201L);
            return 1;
        });
        when(dispatchMediaMapper.findByOrderIdAndBizType(17L, "DAMAGE")).thenReturn(List.of());

        DetainedVehicle created = service.checkIn(req, 4L);

        assertEquals("202610271418370", created.getEntryNo());
    }

    @Test
    void checkInRegeneratesWhenSubmittedEntryNoHasWrongLength() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-EN2");
        req.setPlateNo("粤B12345");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(17L);
        req.setEntryNo("2026102714001848291");
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-EN2")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(0);
        when(dispatchOrderMapper.findById(17L)).thenReturn(order(17L, "ACCEPTED", "粤B12345"));
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(202L);
            return 1;
        });
        when(dispatchMediaMapper.findByOrderIdAndBizType(17L, "DAMAGE")).thenReturn(List.of());

        DetainedVehicle created = service.checkIn(req, 4L);

        assertEquals(15, created.getEntryNo().length());
        assertNotEquals("2026102714001848291", created.getEntryNo());
    }

    @Test
    void checkInRegeneratesWhenSubmittedEntryNoIsTaken() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-EN3");
        req.setPlateNo("粤B12345");
        req.setParkingLotId(1L);
        req.setDispatchOrderId(17L);
        req.setEntryNo("202610271418370");
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        when(detainedVehicleMapper.findByDetainNo("DV-EN3")).thenReturn(null);
        when(detainedVehicleMapper.countInYardByPlateNo("粤B12345")).thenReturn(0);
        when(detainedVehicleMapper.findByEntryNo("202610271418370")).thenReturn(new DetainedVehicle());
        when(dispatchOrderMapper.findById(17L)).thenReturn(order(17L, "ACCEPTED", "粤B12345"));
        when(detainedVehicleMapper.insert(any(DetainedVehicle.class))).thenAnswer(inv -> {
            DetainedVehicle v = inv.getArgument(0);
            v.setId(203L);
            return 1;
        });
        when(dispatchMediaMapper.findByOrderIdAndBizType(17L, "DAMAGE")).thenReturn(List.of());

        DetainedVehicle created = service.checkIn(req, 4L);

        assertNotEquals("202610271418370", created.getEntryNo());
        assertEquals(15, created.getEntryNo().length());
    }

    @Test
    void typeDeptStatsFollowsOfficialTypesAndGroupsOtherDepts() {
        LegacyDetainOptions options = new LegacyDetainOptions();
        options.setTypes(List.of("轿车", "二轮摩托"));
        when(jlLegacyService.detainOptions()).thenReturn(options);
        when(detainedVehicleMapper.countStatus(eq("IN_YARD"), isNull())).thenReturn(3L);
        when(detainedVehicleMapper.countStatus(eq("OUT"), isNull())).thenReturn(1L);
        when(detainedVehicleMapper.countStatus(eq("CLEARED"), isNull())).thenReturn(0L);
        when(detainedVehicleMapper.countByTypeAndDept(isNull(), isNull())).thenReturn(List.of(
                statRow("轿车", "二大队", 2),
                statRow("轿车", "", 1),
                statRow("叉车", "福田交警大队", 1)
        ));

        Map<String, Object> stats = service.typeDeptStats();

        assertEquals(4L, stats.get("total"));
        assertEquals(List.of("一大队", "二大队", "八大队", "四大队", "七大队", "其他"), stats.get("depts"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) stats.get("rows");
        assertEquals(List.of("轿车", "二轮摩托", "叉车"), rows.stream().map(row -> row.get("type")).toList());
        assertEquals(List.of(0L, 2L, 0L, 0L, 0L, 1L), rows.get(0).get("counts"));
        assertEquals(3L, rows.get(0).get("total"));
        assertEquals(0L, rows.get(1).get("total"));
        assertEquals(List.of(0L, 0L, 0L, 0L, 0L, 1L), rows.get(2).get("counts"));
        assertEquals(4L, stats.get("grandTotal"));
    }

    @Test
    void brigadeStatsStayInsideItsDept() {
        CustomUserDetails user = new CustomUserDetails(9L, "yidadui", "x", true, List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        try {
            when(roleDetainDeptMapper.countUnscopedRoles(9L)).thenReturn(0);
            when(roleDetainDeptMapper.findDeptNamesByUserId(9L)).thenReturn(List.of("一大队"));
            when(jlLegacyService.detainOptions()).thenReturn(new LegacyDetainOptions());
            when(detainedVehicleMapper.countStatus(anyString(), eq(List.of("一大队")))).thenReturn(1L);
            when(detainedVehicleMapper.countByTypeAndDept(eq(List.of("一大队")), isNull())).thenReturn(List.of(
                    statRow("轿车", "一大队", 1)
            ));

            Map<String, Object> stats = service.typeDeptStats();

            assertEquals(List.of("一大队"), stats.get("depts"));
            assertEquals(3L, stats.get("total"));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void typeDeptStatsFiltersTheTableButKeepsTheSummary() {
        when(jlLegacyService.detainOptions()).thenReturn(new LegacyDetainOptions());
        when(detainedVehicleMapper.countStatus(eq("IN_YARD"), isNull())).thenReturn(10L);
        when(detainedVehicleMapper.countStatus(eq("OUT"), isNull())).thenReturn(4L);
        when(detainedVehicleMapper.countStatus(eq("CLEARED"), isNull())).thenReturn(1L);
        when(detainedVehicleMapper.countByTypeAndDept(isNull(), eq("OUT"))).thenReturn(List.of(
                statRow("轿车", "二大队", 3)
        ));

        Map<String, Object> stats = service.typeDeptStats("OUT");

        assertEquals(15L, stats.get("total"));
        assertEquals(10L, stats.get("inYard"));
        assertEquals(4L, stats.get("out"));
        assertEquals(1L, stats.get("cleared"));
        assertEquals("OUT", stats.get("status"));
        assertEquals(3L, stats.get("grandTotal"));
    }

    @Test
    void parkingYardsListEnabledLotsAndKeepJinlongOrder() {
        ParkingLot futian = lot(1L, "福田扣留场", "ENABLED");
        ParkingLot spare = lot(3L, "罗湖备用场", "DISABLED");
        ParkingLot first = lot(4L, "一号停车场", "ENABLED");
        ParkingLot second = lot(5L, "二号停车场", "ENABLED");
        when(parkingLotMapper.findAll()).thenReturn(List.of(futian, spare, second, first));
        when(detainedVehicleMapper.countByLotAndStatus(isNull())).thenReturn(List.of(
                lotRow(4L, "IN_YARD", 3),
                lotRow(4L, "OUT", 1),
                lotRow(null, "CLEARED", 2)
        ));

        List<Map<String, Object>> yards = service.parkingYards();

        assertEquals(List.of("一号停车场", "二号停车场", "福田扣留场", "未填场地"),
                yards.stream().map(row -> row.get("name")).toList());
        assertEquals(3L, yards.get(0).get("inYard"));
        assertEquals(1L, yards.get(0).get("out"));
        assertEquals(4L, yards.get(0).get("total"));
        assertEquals(0L, yards.get(1).get("total"));
        assertEquals(Boolean.TRUE, yards.get(3).get("missingLot"));
        assertEquals(2L, yards.get(3).get("cleared"));
    }

    @Test
    void brigadeUserOnlySeesItsDept() {
        CustomUserDetails user = new CustomUserDetails(9L, "yidadui", "x", true, List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        try {
            when(roleDetainDeptMapper.countUnscopedRoles(9L)).thenReturn(0);
            when(roleDetainDeptMapper.findDeptNamesByUserId(9L)).thenReturn(List.of("一大队"));
            when(detainedVehicleMapper.count(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                    isNull(), isNull(), isNull(), isNull(), isNull(), eq(List.of("一大队")))).thenReturn(0L);
            when(detainedVehicleMapper.selectPage(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                    isNull(), isNull(), isNull(), isNull(), isNull(), eq(List.of("一大队")), eq(0), eq(10)))
                    .thenReturn(List.of());
            when(detainedVehicleMapper.countStatus(anyString(), eq(List.of("一大队")))).thenReturn(0L);

            service.list(null, null, null, null, null, null, null, null, null, null, null, PageParams.normalize(1, 10));

            DetainedVehicle other = inYard(5L, "浙F00009");
            other.setDetainDept("二大队");
            when(detainedVehicleMapper.findById(5L)).thenReturn(other);
            assertNull(service.findById(5L));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static Map<String, Object> statRow(String type, String dept, long cnt) {
        Map<String, Object> row = new HashMap<>();
        row.put("typeName", type);
        row.put("deptName", dept);
        row.put("cnt", cnt);
        return row;
    }

    private static Map<String, Object> lotRow(Long lotId, String status, long cnt) {
        Map<String, Object> row = new HashMap<>();
        row.put("lotId", lotId);
        row.put("statusName", status);
        row.put("cnt", cnt);
        return row;
    }

    private static ParkingLot lot(Long id, String name, String status) {
        ParkingLot lot = new ParkingLot();
        lot.setId(id);
        lot.setName(name);
        lot.setStatus(status);
        return lot;
    }

    private static DispatchOrder order(long id, String status, String plate) {
        DispatchOrder o = new DispatchOrder();
        o.setId(id);
        o.setOrderNo("RO" + id);
        o.setStatus(status);
        o.setPlateNo(plate);
        o.setVehicleTypeName("小型汽车");
        o.setAccidentAddress("测试路" + id);
        return o;
    }

    private static DispatchAccidentVehicle accidentVehicle(long orderId, String plate, String typeName) {
        DispatchAccidentVehicle v = new DispatchAccidentVehicle();
        v.setDispatchOrderId(orderId);
        v.setPlateNo(plate);
        v.setVehicleTypeName(typeName);
        return v;
    }

    private DetainInRequest baseIn() {
        DetainInRequest req = new DetainInRequest();
        req.setDetainNo("DV-BASE");
        req.setPlateNo("粤B10001");
        req.setParkingLotId(1L);
        fillRequiredCheckInFields(req);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setStatus("ENABLED");
        when(parkingLotService.requireEnabled(1L)).thenReturn(lot);
        return req;
    }

    @Test
    void exportWritesFilteredDetainRows() throws Exception {
        DetainedVehicle row = inYard(9L, "浙F12345");
        row.setDetainNo("凭证009");
        row.setEntryNo("2026122412000001");
        row.setBrandModel("雅迪");
        row.setVehicleType("二轮电动车");
        row.setVehicleColor("黑色");
        row.setMileage("无");
        row.setImportantEquipment("无");
        row.setHasKey("NO");
        row.setKeyNo("1216020");
        row.setParkingLotId(2L);
        row.setParkingAreaId(5L);
        row.setDetainDept("二大队");
        row.setRescuerName("高铭泉");
        row.setRescueReason("ACCIDENT");
        row.setRescueMethod("清障");
        row.setRescueTime(LocalDateTime.of(2026, 12, 16, 12, 20, 6));
        row.setRescueAddress("禾兴北路");
        row.setStallNo("A01");
        row.setSourceArea("二大队");
        row.setInTime(LocalDateTime.of(2026, 12, 16, 12, 20, 50));
        row.setOperatorInName("系统管理员");
        row.setRemark("JL#32551");
        when(detainedVehicleMapper.selectFiltered(
                eq("浙F12345"), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(List.of(row));
        ParkingLot lot = new ParkingLot();
        lot.setId(2L);
        lot.setName("二号停车场");
        when(parkingLotMapper.findById(2L)).thenReturn(lot);
        ParkingArea area = new ParkingArea();
        area.setId(5L);
        area.setName("二大队");
        when(parkingAreaService.findById(5L)).thenReturn(area);

        byte[] bytes = service.export(
                "浙F12345", null, null, null, null, null,
                null, null, null, null, null);

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            assertEquals("扣留车辆", wb.getSheetName(0));
            assertEquals("ID", wb.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertEquals("车牌号码", wb.getSheetAt(0).getRow(0).getCell(1).getStringCellValue());
            assertEquals("扣押编码", wb.getSheetAt(0).getRow(0).getCell(4).getStringCellValue());
            assertEquals("状态", wb.getSheetAt(0).getRow(0).getCell(23).getStringCellValue());
            assertEquals("入库时间", wb.getSheetAt(0).getRow(0).getCell(25).getStringCellValue());
            assertEquals("备注", wb.getSheetAt(0).getRow(0).getCell(26).getStringCellValue());
            assertEquals("9", wb.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
            assertEquals("浙F12345", wb.getSheetAt(0).getRow(1).getCell(1).getStringCellValue());
            assertEquals("凭证009", wb.getSheetAt(0).getRow(1).getCell(4).getStringCellValue());
            assertEquals("二号停车场", wb.getSheetAt(0).getRow(1).getCell(5).getStringCellValue());
            assertEquals("二大队", wb.getSheetAt(0).getRow(1).getCell(6).getStringCellValue());
            assertEquals("无", wb.getSheetAt(0).getRow(1).getCell(11).getStringCellValue());
            assertEquals("事故", wb.getSheetAt(0).getRow(1).getCell(15).getStringCellValue());
            assertEquals("未出场", wb.getSheetAt(0).getRow(1).getCell(23).getStringCellValue());
            assertEquals("2026-12-16 12:20:50", wb.getSheetAt(0).getRow(1).getCell(25).getStringCellValue());
            assertEquals("JL#32551", wb.getSheetAt(0).getRow(1).getCell(26).getStringCellValue());
        }
        verify(detainedVehicleMapper).selectFiltered(
                eq("浙F12345"), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull());
    }

    private void fillRequiredUpdateFields(DetainUpdateRequest req) {
        if (req.getVehicleType() == null || req.getVehicleType().isBlank()) {
            req.setVehicleType("轿车");
        }
        if (req.getVehicleColor() == null || req.getVehicleColor().isBlank()) {
            req.setVehicleColor("红色");
        }
        if (req.getDetainDept() == null || req.getDetainDept().isBlank()) {
            req.setDetainDept("一大队");
        }
        if (req.getRescueMethod() == null || req.getRescueMethod().isBlank()) {
            req.setRescueMethod("清障");
        }
        if (req.getRescueAddress() == null || req.getRescueAddress().isBlank()) {
            req.setRescueAddress("庆丰路");
        }
        if (req.getParkingAreaId() == null) {
            req.setParkingAreaId(1L);
        }
    }

    private void fillRequiredCheckInFields(DetainInRequest req) {
        if (req.getVehicleType() == null || req.getVehicleType().isBlank()) {
            req.setVehicleType("轿车");
        }
        if (req.getVehicleColor() == null || req.getVehicleColor().isBlank()) {
            req.setVehicleColor("红色");
        }
        if (req.getDetainDept() == null || req.getDetainDept().isBlank()) {
            req.setDetainDept("一大队");
        }
        if (req.getRescueMethod() == null || req.getRescueMethod().isBlank()) {
            req.setRescueMethod("清障");
        }
        if (req.getRescueAddress() == null || req.getRescueAddress().isBlank()) {
            req.setRescueAddress("庆丰路");
        }
        if (req.getParkingAreaId() == null) {
            req.setParkingAreaId(1L);
        }
    }

    private static DetainMedia outPhoto(Long detainId) {
        DetainMedia media = new DetainMedia();
        media.setId(1L);
        media.setDetainId(detainId);
        media.setBizType("OUT");
        media.setFilePath("detain/" + detainId + "/out.jpg");
        return media;
    }

    private static DetainMedia clearPhoto(Long detainId) {
        DetainMedia media = new DetainMedia();
        media.setId(2L);
        media.setDetainId(detainId);
        media.setBizType("CLEAR");
        media.setFilePath("detain/" + detainId + "/clear.jpg");
        return media;
    }

    @Test
    void listHangtagsUsesPagedDetainQuery() {
        DetainedVehicle row = inYard(10L, "浙A00001");
        when(detainedVehicleMapper.count(eq("浙A00001"), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull())).thenReturn(1L);
        when(detainedVehicleMapper.selectPage(eq("浙A00001"), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(0), eq(20)))
                .thenReturn(List.of(row));
        when(detainedVehicleMapper.countStatus(eq("IN_YARD"), isNull())).thenReturn(1L);
        when(detainedVehicleMapper.countStatus(eq("OUT"), isNull())).thenReturn(0L);
        when(detainedVehicleMapper.countStatus(eq("CLEARED"), isNull())).thenReturn(0L);

        Map<String, Object> result = service.listHangtags("浙A00001", null, null, PageParams.normalize(1, 20));

        assertEquals(1L, result.get("total"));
        @SuppressWarnings("unchecked")
        List<DetainedVehicle> list = (List<DetainedVehicle>) result.get("list");
        assertEquals(10L, list.get(0).getId());
    }

    @Test
    void getHangtagReturnsVisibleRecord() {
        DetainedVehicle row = inYard(10L, "浙A00001");
        when(detainedVehicleMapper.findById(10L)).thenReturn(row);

        DetainedVehicle found = service.getHangtag(10L);

        assertEquals("浙A00001", found.getPlateNo());
    }

    @Test
    void listUnprintedHangtagsReturnsOldestInYardBatch() {
        DetainedVehicle older = inYard(10L, "浙A00001");
        older.setHangtagPrinted(false);
        when(detainedVehicleMapper.selectUnprintedHangtags(isNull(), eq(20))).thenReturn(List.of(older));

        List<DetainedVehicle> rows = service.listUnprintedHangtags();

        assertEquals(1, rows.size());
        assertEquals(10L, rows.get(0).getId());
        verify(detainedVehicleMapper).selectUnprintedHangtags(null, 20);
    }

    @Test
    void markHangtagsPrintedUpdatesGivenIds() {
        when(detainedVehicleMapper.markHangtagsPrinted(eq(List.of(10L, 11L)), isNull())).thenReturn(2);

        int updated = service.markHangtagsPrinted(List.of(10L, 11L));

        assertEquals(2, updated);
        verify(detainedVehicleMapper).markHangtagsPrinted(List.of(10L, 11L), null);
    }

    @Test
    void markHangtagsPrintedRejectsEmptyIds() {
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.markHangtagsPrinted(List.of()));
        assertEquals("请选择要标记的吊牌", ex.getMessage());
        verify(detainedVehicleMapper, never()).markHangtagsPrinted(any(), any());
    }

    private static DetainedVehicle inYard(Long id, String plate) {
        DetainedVehicle v = new DetainedVehicle();
        v.setId(id);
        v.setPlateNo(plate);
        v.setStatus("IN_YARD");
        v.setParkingLotId(1L);
        v.setInTime(java.time.LocalDateTime.now());
        return v;
    }
}
