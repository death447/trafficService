package com.example.backend.service;

import com.example.backend.dto.BindVehicleRequest;
import com.example.backend.dto.DetainInRequest;
import com.example.backend.dto.LocationReportRequest;
import com.example.backend.dto.LocationReportResponse;
import com.example.backend.dto.SceneRequest;
import com.example.backend.dto.SceneVehicleItem;
import com.example.backend.dto.SceneVehicleVO;
import com.example.backend.entity.DetainMedia;
import com.example.backend.entity.DetainedVehicle;
import com.example.backend.entity.DispatchAccidentVehicle;
import com.example.backend.entity.DispatchFieldRecord;
import com.example.backend.entity.DispatchMedia;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.entity.DispatchOrderEvaluation;
import com.example.backend.entity.DispatchSceneVehicle;
import com.example.backend.entity.DispatchVehicleAssignment;
import com.example.backend.entity.ParkingArea;
import com.example.backend.entity.ParkingLot;
import com.example.backend.entity.RescueVehicle;
import com.example.backend.entity.User;
import com.example.backend.mapper.DetainMediaMapper;
import com.example.backend.mapper.DetainedVehicleMapper;
import com.example.backend.mapper.DispatchFieldRecordMapper;
import com.example.backend.mapper.DispatchMediaMapper;
import com.example.backend.mapper.DispatchOrderEvaluationMapper;
import com.example.backend.mapper.DispatchOrderMapper;
import com.example.backend.mapper.DispatchVehicleAssignmentMapper;
import com.example.backend.mapper.RescueVehicleMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.support.EntryNoGenerator;
import com.example.backend.common.PageParams;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RescuerMobileServiceTest {

    @Mock DispatchOrderMapper dispatchOrderMapper;
    @Mock DispatchVehicleAssignmentMapper assignmentMapper;
    @Mock com.example.backend.mapper.DispatchAccidentVehicleMapper accidentVehicleMapper;
    @Mock DispatchFieldRecordMapper fieldRecordMapper;
    @Mock DispatchMediaMapper mediaMapper;
    @Mock DispatchOrderEvaluationMapper evaluationMapper;
    @Mock RescueVehicleMapper rescueVehicleMapper;
    @Mock UserMapper userMapper;
    @Mock LocalFileStorageService fileStorageService;
    @Mock DetainedVehicleMapper detainedVehicleMapper;
    @Mock DetainMediaMapper detainMediaMapper;
    @Mock DetainedVehicleService detainedVehicleService;
    @Mock ParkingLotService parkingLotService;
    @Mock ParkingAreaService parkingAreaService;
    @Mock EntryNoGenerator entryNoGenerator;
    @Mock com.example.backend.mapper.DispatchSceneVehicleMapper sceneVehicleMapper;
    @Mock com.example.backend.support.SceneVehicleAssembler sceneVehicleAssembler;
    @Mock AccidentVehicleClaimService claimService;
    @Mock DispatchOrderService dispatchOrderService;
    @InjectMocks RescuerMobileService service;

    private DispatchVehicleAssignment assignment(String status) {
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(50L);
        a.setDispatchOrderId(1L);
        a.setVehicleId(5L);
        a.setRescuerId(9L);
        a.setStatus(status);
        return a;
    }

    @Test
    void bindVehicleParsesRvPayloadAndClearsOldBind() {
        RescueVehicle vehicle = new RescueVehicle();
        vehicle.setId(1L);
        vehicle.setPlateNo("粤B救援1");
        when(rescueVehicleMapper.findById(1L)).thenReturn(vehicle);
        when(rescueVehicleMapper.update(any())).thenReturn(1);

        BindVehicleRequest req = new BindVehicleRequest();
        req.setQrPayload("RV:1");
        RescueVehicle bound = service.bindVehicle(9L, req);

        verify(rescueVehicleMapper).clearDriverByUserId(9L);
        ArgumentCaptor<RescueVehicle> captor = ArgumentCaptor.forClass(RescueVehicle.class);
        verify(rescueVehicleMapper).update(captor.capture());
        assertEquals(9L, captor.getValue().getDriverUserId());
        assertEquals("IDLE", captor.getValue().getStatus());
        assertEquals(1L, bound.getId());
    }

    @Test
    void saveSceneFailsWhenNotAccepted() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setRescuerId(9L);
        order.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("DISPATCHED")));

        SceneRequest req = new SceneRequest();
        req.setPlateNo("粤B12345");
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.saveScene(9L, 1L, req));
        assertTrue(ex.getMessage().contains("接单") || ex.getMessage().contains("状态"));
        verify(fieldRecordMapper, never()).insert(any());
        verify(fieldRecordMapper, never()).update(any());
    }

    @Test
    void addMediaFailsOnIllegalBizType() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setRescuerId(9L);
        order.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));

        MockMultipartFile file = new MockMultipartFile(
                "file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.addMedia(9L, 1L, "OTHER", file));
        assertTrue(ex.getMessage().contains("bizType") || ex.getMessage().contains("类型"));
        verifyNoInteractions(fileStorageService);
        verify(mediaMapper, never()).insert(any());
    }

    @Test
    void deleteMediaRemovesRecordAndFile() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setRescuerId(9L);
        order.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        DispatchMedia media = new DispatchMedia();
        media.setId(5L);
        media.setDispatchOrderId(1L);
        media.setBizType("DAMAGE");
        media.setFilePath("dispatch/1/a.jpg");
        when(mediaMapper.findById(5L)).thenReturn(media);

        service.deleteMedia(9L, 1L, 5L);

        verify(fileStorageService).deleteDispatchMedia("dispatch/1/a.jpg");
        verify(mediaMapper).deleteById(5L);
    }

    @Test
    void deleteMediaFailsWhenNotAccepted() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setRescuerId(9L);
        order.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("DISPATCHED")));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.deleteMedia(9L, 1L, 5L));
        assertTrue(ex.getMessage().contains("接单") || ex.getMessage().contains("状态"));
        verify(mediaMapper, never()).deleteById(any());
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void reportLocationFailsWhenNotBound() {
        when(rescueVehicleMapper.findByDriverUserId(9L)).thenReturn(null);
        LocationReportRequest req = new LocationReportRequest();
        req.setLng(new BigDecimal("114.05"));
        req.setLat(new BigDecimal("22.54"));
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.reportLocation(9L, req));
        assertTrue(ex.getMessage().contains("绑定"));
        verify(rescueVehicleMapper, never()).updateLocation(any(), any(), any(), any());
    }

    @Test
    void getTaskFillsAssignedVehicleWhenOrderHasVehicleId() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setRescuerId(9L);
        order.setStatus("DISPATCHED");
        order.setVehicleId(7L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        DispatchVehicleAssignment a = assignment("DISPATCHED");
        a.setVehicleId(7L);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.findByOrderId(1L)).thenReturn(null);

        RescueVehicle vehicle = new RescueVehicle();
        vehicle.setId(7L);
        vehicle.setPlateNo("粤B救援1");
        vehicle.setLongitude(new BigDecimal("114.05"));
        vehicle.setLatitude(new BigDecimal("22.54"));
        vehicle.setLocationUpdatedAt(java.time.LocalDateTime.of(2026, 9, 9, 10, 0));
        when(rescueVehicleMapper.findById(7L)).thenReturn(vehicle);

        var detail = service.getTask(9L, 1L);

        assertNotNull(detail.getAssignedVehicle());
        assertEquals(7L, detail.getAssignedVehicle().getId());
        assertEquals("粤B救援1", detail.getAssignedVehicle().getPlateNo());
        assertEquals(0, new BigDecimal("114.05").compareTo(detail.getAssignedVehicle().getLongitude()));
        assertEquals(0, new BigDecimal("22.54").compareTo(detail.getAssignedVehicle().getLatitude()));
        assertNotNull(detail.getAssignedVehicle().getLocationUpdatedAt());
    }

    @Test
    void getTaskAssignedVehicleNullWhenVehicleMissing() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setRescuerId(9L);
        order.setStatus("ACCEPTED");
        order.setVehicleId(99L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        a.setVehicleId(99L);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.findByOrderId(1L)).thenReturn(null);
        when(rescueVehicleMapper.findById(99L)).thenReturn(null);

        var detail = service.getTask(9L, 1L);

        assertNull(detail.getAssignedVehicle());
    }

    @Test
    void getTaskAttachesEvaluation() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setRescuerId(9L);
        order.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("COMPLETED")));
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.findByOrderId(1L)).thenReturn(null);
        when(rescueVehicleMapper.findById(5L)).thenReturn(null);
        DispatchOrderEvaluation evaluation = new DispatchOrderEvaluation();
        evaluation.setDispatchOrderId(1L);
        evaluation.setScorePunctual(5);
        evaluation.setScoreStandard(4);
        evaluation.setScoreSafety(5);
        evaluation.setScoreAttitude(3);
        evaluation.setComment("处置规范");
        when(evaluationMapper.findByOrderId(1L)).thenReturn(evaluation);

        var detail = service.getTask(9L, 1L);

        assertNotNull(detail.getEvaluation());
        assertEquals(5, detail.getEvaluation().getScorePunctual());
        assertEquals(4, detail.getEvaluation().getScoreStandard());
        assertEquals(5, detail.getEvaluation().getScoreSafety());
        assertEquals(3, detail.getEvaluation().getScoreAttitude());
        assertEquals("处置规范", detail.getEvaluation().getComment());
    }

    @Test
    void reportLocationUpdatesBoundVehicle() {
        RescueVehicle bound = new RescueVehicle();
        bound.setId(7L);
        when(rescueVehicleMapper.findByDriverUserId(9L)).thenReturn(bound);
        when(rescueVehicleMapper.updateLocation(eq(7L), any(), any(), any())).thenReturn(1);

        LocationReportRequest req = new LocationReportRequest();
        req.setLng(new BigDecimal("114.057868"));
        req.setLat(new BigDecimal("22.543099"));
        LocationReportResponse resp = service.reportLocation(9L, req);

        assertEquals(7L, resp.getVehicleId());
        assertNotNull(resp.getLocationUpdatedAt());
        verify(rescueVehicleMapper).updateLocation(eq(7L),
                eq(req.getLng()), eq(req.getLat()), any());
    }

    @Test
    void detainInForcesOrderAndRescuerNameAndWritesParkAddress() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        DispatchAccidentVehicle first = new DispatchAccidentVehicle();
        first.setDispatchOrderId(1L);
        first.setPlateNo("粤B11111");
        DispatchAccidentVehicle second = new DispatchAccidentVehicle();
        second.setDispatchOrderId(1L);
        second.setPlateNo("粤B22222");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(first, second));

        User user = new User();
        user.setId(9L);
        user.setUsername("towdriver");
        user.setRealName("施救员演示");
        when(userMapper.findById(9L)).thenReturn(user);

        DetainedVehicle created = new DetainedVehicle();
        created.setId(33L);
        when(detainedVehicleService.checkIn(any(DetainInRequest.class), eq(9L))).thenReturn(created);
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.insert(any(DispatchFieldRecord.class))).thenReturn(1);

        ParkingLot lot = new ParkingLot();
        lot.setId(2L);
        lot.setName("福田停车场");
        when(parkingLotService.findById(2L)).thenReturn(lot);
        ParkingArea area = new ParkingArea();
        area.setId(3L);
        area.setName("A区");
        when(parkingAreaService.findById(3L)).thenReturn(area);

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("粤B22222");
        req.setParkingLotId(2L);
        req.setParkingAreaId(3L);
        req.setStallNo("A-01");
        req.setRemark("入库备注");
        req.setRescuerName("伪造姓名");

        DetainedVehicle result = service.detainIn(9L, 1L, req);

        assertEquals(33L, result.getId());
        ArgumentCaptor<DetainInRequest> reqCaptor = ArgumentCaptor.forClass(DetainInRequest.class);
        verify(detainedVehicleService).checkIn(reqCaptor.capture(), eq(9L));
        assertEquals(1L, reqCaptor.getValue().getDispatchOrderId());
        assertEquals("施救员演示", reqCaptor.getValue().getRescuerName());

        ArgumentCaptor<DispatchFieldRecord> frCaptor = ArgumentCaptor.forClass(DispatchFieldRecord.class);
        verify(fieldRecordMapper).insert(frCaptor.capture());
        assertEquals("福田停车场/A区 车位A-01", frCaptor.getValue().getParkAddress());
        assertEquals("入库备注", frCaptor.getValue().getParkRemark());
        assertEquals(1L, frCaptor.getValue().getDispatchOrderId());
        assertEquals(50L, frCaptor.getValue().getAssignmentId());
        assertNotNull(frCaptor.getValue().getParkSubmittedAt());
    }

    @Test
    void detainInPassesThroughSubmittedEntryNo() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        DispatchAccidentVehicle only = new DispatchAccidentVehicle();
        only.setDispatchOrderId(1L);
        only.setPlateNo("粤B11111");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(only));
        when(userMapper.findById(9L)).thenReturn(null);

        DetainedVehicle created = new DetainedVehicle();
        created.setId(34L);
        when(detainedVehicleService.checkIn(any(DetainInRequest.class), eq(9L))).thenReturn(created);
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.insert(any(DispatchFieldRecord.class))).thenReturn(1);

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("粤B11111");
        req.setParkingLotId(2L);
        req.setEntryNo("202610271418370");

        service.detainIn(9L, 1L, req);

        ArgumentCaptor<DetainInRequest> reqCaptor = ArgumentCaptor.forClass(DetainInRequest.class);
        verify(detainedVehicleService).checkIn(reqCaptor.capture(), eq(9L));
        assertEquals("202610271418370", reqCaptor.getValue().getEntryNo());
    }

    @Test
    void previewEntryNoReturnsGeneratedCodeForOwnTask() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(entryNoGenerator.generate()).thenReturn("202610271418370");

        assertEquals("202610271418370", service.previewEntryNo(9L, 1L));
    }

    @Test
    void previewEntryNoRejectsForeignTask() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(null);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.previewEntryNo(9L, 1L));

        assertEquals("无权操作该工单", ex.getMessage());
        verifyNoInteractions(entryNoGenerator);
    }

    @Test
    void detainInRejectsPlateNotInOrderAccidentVehicles() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        DispatchAccidentVehicle only = new DispatchAccidentVehicle();
        only.setDispatchOrderId(1L);
        only.setPlateNo("粤B11111");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(only));

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("粤B99999");
        req.setParkingLotId(2L);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.detainIn(9L, 1L, req));

        assertTrue(ex.getMessage().contains("事故车"));
        verifyNoInteractions(detainedVehicleService);
    }

    @Test
    void detainInFailsWhenAssignmentNotAccepted() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("DISPATCHED")));

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("粤B11111");
        req.setParkingLotId(2L);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.detainIn(9L, 1L, req));

        assertTrue(ex.getMessage().contains("接单"));
        verifyNoInteractions(detainedVehicleService);
    }

    @Test
    void getTaskDetainReturnsInYardRecord() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        DetainedVehicle dv = new DetainedVehicle();
        dv.setId(33L);
        dv.setDispatchOrderId(1L);
        dv.setStatus("IN_YARD");
        when(detainedVehicleMapper.findInYardByDispatchOrderId(1L)).thenReturn(dv);

        DetainedVehicle found = service.getTaskDetain(9L, 1L);

        assertNotNull(found);
        assertEquals(33L, found.getId());
    }

    @Test
    void getTaskDetainReturnsNullWhenMissing() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("COMPLETED")));
        when(detainedVehicleMapper.findInYardByDispatchOrderId(1L)).thenReturn(null);

        assertNull(service.getTaskDetain(9L, 1L));
    }

    @Test
    void addDetainMediaRejectsDetainOfOtherRescuer() {
        DetainedVehicle dv = new DetainedVehicle();
        dv.setId(33L);
        dv.setDispatchOrderId(1L);
        when(detainedVehicleMapper.findById(33L)).thenReturn(dv);
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(null);

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.addDetainMedia(9L, 33L, "PARK", file));

        assertTrue(ex.getMessage().contains("无权"));
        verifyNoInteractions(fileStorageService);
        verify(detainMediaMapper, never()).insert(any());
    }

    @Test
    void addDetainMediaRejectsSceneBizType() {
        DetainedVehicle dv = new DetainedVehicle();
        dv.setId(33L);
        dv.setDispatchOrderId(1L);
        when(detainedVehicleMapper.findById(33L)).thenReturn(dv);
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.addDetainMedia(9L, 33L, "SCENE", file));

        assertTrue(ex.getMessage().contains("PARK"));
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void addDetainMediaStoresParkPhoto() throws Exception {
        DetainedVehicle dv = new DetainedVehicle();
        dv.setId(33L);
        dv.setDispatchOrderId(1L);
        when(detainedVehicleMapper.findById(33L)).thenReturn(dv);
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(fileStorageService.storeDetainMedia(eq(33L), any())).thenReturn("detain/33/a.jpg");
        when(detainMediaMapper.insert(any(DetainMedia.class))).thenReturn(1);

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        DetainMedia media = service.addDetainMedia(9L, 33L, "PARK", file);

        assertEquals("PARK", media.getBizType());
        assertEquals("detain/33/a.jpg", media.getFilePath());
        assertEquals(33L, media.getDetainId());
        assertEquals(9L, media.getUploadedBy());
        verify(detainMediaMapper).insert(any(DetainMedia.class));
    }

    @Test
    void listEnabledParkingLotsReadsFromServiceResult() {
        ParkingLot lot = new ParkingLot();
        lot.setId(2L);
        lot.setName("福田停车场");
        when(parkingLotService.list(isNull(), eq("ENABLED"), any(PageParams.class)))
                .thenReturn(Map.of("list", List.of(lot)));

        List<ParkingLot> lots = service.listEnabledParkingLots();

        assertEquals(1, lots.size());
        assertEquals(2L, lots.get(0).getId());
    }

    @Test
    void saveSceneWritesOneRowPerAccidentVehicleAndSummarizesFirst() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                accidentVehicle(91L, "浙F00091"), accidentVehicle(92L, "浙F00092")));
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.insert(any(DispatchFieldRecord.class))).thenReturn(1);

        SceneRequest req = new SceneRequest();
        req.setSceneRemark("现场备注A");
        req.setVehicles(List.of(
                sceneItem(91L, "浙F00091", "轿车", "前保险杠破损"),
                sceneItem(92L, "浙F00092", "货车", "左后视镜碎裂")));

        service.saveScene(9L, 1L, req);

        verify(claimService).requireClaimedBy(1L, 91L, 50L);
        verify(claimService).requireClaimedBy(1L, 92L, 50L);
        verify(sceneVehicleMapper).deleteByOrderAndAccidentVehicleIds(eq(1L), argThat(ids ->
                ids.size() == 2 && ids.containsAll(List.of(91L, 92L))));
        ArgumentCaptor<DispatchSceneVehicle> captor = ArgumentCaptor.forClass(DispatchSceneVehicle.class);
        verify(sceneVehicleMapper, times(2)).insert(captor.capture());
        List<DispatchSceneVehicle> rows = captor.getAllValues();
        assertEquals(91L, rows.get(0).getAccidentVehicleId());
        assertEquals("浙F00091", rows.get(0).getPlateNo());
        assertEquals("前保险杠破损", rows.get(0).getDamageDesc());
        assertEquals(0, rows.get(0).getSortOrder());
        assertEquals(92L, rows.get(1).getAccidentVehicleId());
        assertEquals(1, rows.get(1).getSortOrder());
        assertEquals(50L, rows.get(0).getAssignmentId());

        ArgumentCaptor<DispatchFieldRecord> frCaptor = ArgumentCaptor.forClass(DispatchFieldRecord.class);
        verify(fieldRecordMapper).insert(frCaptor.capture());
        assertEquals("浙F00091", frCaptor.getValue().getPlateNo());
        assertEquals("轿车", frCaptor.getValue().getVehicleType());
        assertEquals("前保险杠破损", frCaptor.getValue().getDamageDesc());
        assertEquals("现场备注A", frCaptor.getValue().getSceneRemark());
        assertNotNull(frCaptor.getValue().getSceneSubmittedAt());
    }

    @Test
    void saveSceneRejectsItemWithoutAccidentVehicleId() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(accidentVehicle(91L, "浙F00091")));

        SceneRequest req = new SceneRequest();
        req.setVehicles(List.of(sceneItem(null, "浙F99999", "轿车", "破损")));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.saveScene(9L, 1L, req));

        assertEquals("请选择事故车辆", ex.getMessage());
        verify(sceneVehicleMapper, never()).deleteByOrderAndAccidentVehicleIds(any(), any());
        verify(sceneVehicleMapper, never()).insert(any());
    }

    @Test
    void saveSceneFallsBackToSingleFieldWhenVehiclesAbsent() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.insert(any(DispatchFieldRecord.class))).thenReturn(1);

        SceneRequest req = new SceneRequest();
        req.setPlateNo("浙F00091");
        req.setVehicleType("轿车");
        req.setDamageDesc("旧客户端提交");

        service.saveScene(9L, 1L, req);

        verify(sceneVehicleMapper, never()).insert(any());
        ArgumentCaptor<DispatchFieldRecord> frCaptor = ArgumentCaptor.forClass(DispatchFieldRecord.class);
        verify(fieldRecordMapper).insert(frCaptor.capture());
        assertEquals("浙F00091", frCaptor.getValue().getPlateNo());
        assertEquals("旧客户端提交", frCaptor.getValue().getDamageDesc());
    }

    @Test
    void addMediaStoresAccidentVehicleForDamage() throws Exception {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(claimService.requireClaimedBy(1L, 91L, 50L)).thenReturn(accidentVehicle(91L, "浙F00091"));
        when(fileStorageService.storeDispatchMedia(eq(1L), any())).thenReturn("dispatch/1/a.jpg");
        when(mediaMapper.insert(any(DispatchMedia.class))).thenReturn(1);

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        DispatchMedia media = service.addMedia(9L, 1L, "DAMAGE", 91L, file);

        assertEquals(91L, media.getAccidentVehicleId());
        assertEquals("DAMAGE", media.getBizType());
        verify(claimService).requireClaimedBy(1L, 91L, 50L);
    }

    @Test
    void addMediaRejectsForeignAccidentVehicle() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        // 认领规则由 AccidentVehicleClaimService 统一给出，这里钉住真实文案与顺序：
        // requireClaimedBy 必须在落盘之前抛出，文件与媒体记录都不应产生。
        when(claimService.requireClaimedBy(1L, 999L, 50L))
                .thenThrow(new RuntimeException("请先认领该事故车：浙F765531"));

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.addMedia(9L, 1L, "DAMAGE", 999L, file));

        assertEquals("请先认领该事故车：浙F765531", ex.getMessage());
        verifyNoInteractions(fileStorageService);
        verify(mediaMapper, never()).insert(any());
    }

    @Test
    void addMediaRejectsAccidentVehicleForParkPhotos() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.addMedia(9L, 1L, "PARK", 91L, file));

        assertTrue(ex.getMessage().contains("仅受损照片"));
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void getTaskReturnsSceneVehiclesFromAssembler() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(accidentVehicle(91L, "浙F00091")));
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.findByOrderId(1L)).thenReturn(null);
        when(evaluationMapper.findByOrderId(1L)).thenReturn(null);
        SceneVehicleVO vo = new SceneVehicleVO();
        vo.setAssignmentId(50L);
        vo.setAccidentVehicleId(91L);
        vo.setPlateNo("浙F00091");
        when(sceneVehicleAssembler.assemble(1L)).thenReturn(List.of(vo));

        var detail = service.getTask(9L, 1L);

        assertEquals(1, detail.getSceneVehicles().size());
        assertEquals("浙F00091", detail.getSceneVehicles().get(0).getPlateNo());
    }

    @Test
    void taskDetailExposesAssignmentIdAndDecoratedClaims() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));

        DispatchAccidentVehicle claimed = new DispatchAccidentVehicle();
        claimed.setId(12L);
        claimed.setDispatchOrderId(1L);
        claimed.setPlateNo("浙F765531");
        claimed.setHandleStatus(AccidentVehicleClaimService.PENDING);
        List<DispatchAccidentVehicle> vehicles = List.of(claimed);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(vehicles);
        // decorate 是 void 且原地填充：handleStatus/handleAssignmentId 来自事故车行，
        // 车牌与施救员姓名由已认领的派车记录补齐。
        doAnswer(inv -> {
            List<DispatchAccidentVehicle> rows = inv.getArgument(1);
            for (DispatchAccidentVehicle row : rows) {
                row.setHandleStatus(AccidentVehicleClaimService.HANDLING);
                row.setHandleAssignmentId(50L);
                row.setHandleVehiclePlate("浙F765531");
                row.setHandleRescuerName("张师傅");
            }
            return null;
        }).when(claimService).decorate(eq(1L), same(vehicles));

        var detail = service.getTask(9L, 1L);

        assertEquals(50L, detail.getAssignmentId());
        assertNotNull(detail.getOrder());
        List<DispatchAccidentVehicle> exposed = detail.getOrder().getAccidentVehicles();
        assertEquals(1, exposed.size());
        DispatchAccidentVehicle entry = exposed.get(0);
        assertEquals(12L, entry.getId());
        assertEquals(AccidentVehicleClaimService.HANDLING, entry.getHandleStatus());
        assertEquals(50L, entry.getHandleAssignmentId());
        assertEquals("浙F765531", entry.getHandleVehiclePlate());
        assertEquals("张师傅", entry.getHandleRescuerName());
        // 装饰必须作用在 mapper 取回的同一份列表上，否则详情里看不到认领人信息。
        verify(claimService).decorate(eq(1L), same(vehicles));
    }

    @Test
    void saveSceneRejectsUnclaimedAccidentVehicle() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);

        DispatchAccidentVehicle av = new DispatchAccidentVehicle();
        av.setId(12L);
        av.setDispatchOrderId(1L);
        av.setPlateNo("浙F765531");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(java.util.List.of(av));

        SceneVehicleItem item = new SceneVehicleItem();
        item.setAccidentVehicleId(12L);
        item.setPlateNo("浙F765531");
        SceneRequest req = new SceneRequest();
        req.setVehicles(java.util.List.of(item));

        doThrow(new RuntimeException("请先认领该事故车：浙F765531"))
                .when(claimService).requireClaimedBy(1L, 12L, 50L);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.saveScene(9L, 1L, req));
        assertTrue(ex.getMessage().contains("认领"));
        verify(sceneVehicleMapper, never()).deleteByOrderAndAccidentVehicleIds(any(), any());
        verify(sceneVehicleMapper, never()).insert(any());
    }

    @Test
    void saveSceneDeletesOnlySubmittedAccidentVehicles() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        DispatchFieldRecord record = new DispatchFieldRecord();
        record.setId(70L);
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(record);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(accidentVehicle(12L, "浙F765531")));

        SceneVehicleItem item = new SceneVehicleItem();
        item.setAccidentVehicleId(12L);
        item.setPlateNo("浙F765531");
        SceneRequest req = new SceneRequest();
        req.setVehicles(java.util.List.of(item));

        service.saveScene(9L, 1L, req);

        verify(sceneVehicleMapper).deleteByOrderAndAccidentVehicleIds(eq(1L), argThat(ids ->
                ids.size() == 1 && ids.contains(12L)));
    }

    @Test
    void saveSceneRejectsOrderWithNoAccidentVehicles() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of());

        SceneRequest req = new SceneRequest();
        req.setVehicles(List.of(sceneItem(null, "浙F765531", "轿车", "前部凹陷")));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.saveScene(9L, 1L, req));
        assertTrue(ex.getMessage().contains("补录"));
        verify(sceneVehicleMapper, never()).insert(any());
    }

    @Test
    void appendAccidentVehicleRequiresActiveAssignment() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(null);
        DispatchAccidentVehicle incoming = new DispatchAccidentVehicle();
        incoming.setPlateNo("浙E5");
        RuntimeException missing = assertThrows(RuntimeException.class,
                () -> service.appendAccidentVehicle(9L, 1L, incoming));
        assertTrue(missing.getMessage().contains("无权"));

        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("DISPATCHED")));
        DispatchAccidentVehicle saved = new DispatchAccidentVehicle();
        saved.setPlateNo("浙E5");
        when(dispatchOrderService.appendAccidentVehicle(eq(1L), any())).thenReturn(saved);

        DispatchAccidentVehicle result = service.appendAccidentVehicle(9L, 1L, incoming);
        assertEquals("浙E5", result.getPlateNo());
        verify(dispatchOrderService).appendAccidentVehicle(eq(1L), any());
    }

    @Test
    void detainInRejectsVehicleClaimedByAnother() {
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);

        DispatchAccidentVehicle av = new DispatchAccidentVehicle();
        av.setId(12L);
        av.setDispatchOrderId(1L);
        av.setPlateNo("浙F765531");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(java.util.List.of(av));
        doThrow(new RuntimeException("请先认领该事故车：浙F765531"))
                .when(claimService).requireClaimedBy(1L, 12L, 50L);

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("浙F765531");
        req.setParkingLotId(1L);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.detainIn(9L, 1L, req));
        assertTrue(ex.getMessage().contains("认领"));
        verify(detainedVehicleService, never()).checkIn(any(), anyLong());
    }

    @Test
    void detainInMarksAccidentVehicleDone() {
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);

        DispatchAccidentVehicle av = new DispatchAccidentVehicle();
        av.setId(12L);
        av.setDispatchOrderId(1L);
        av.setPlateNo("浙F765531");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(java.util.List.of(av));

        User user = new User();
        user.setId(9L);
        user.setRealName("施救员演示");
        when(userMapper.findById(9L)).thenReturn(user);
        when(detainedVehicleService.checkIn(any(), eq(9L))).thenReturn(new DetainedVehicle());
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setName("城北停车场");
        when(parkingLotService.findById(1L)).thenReturn(lot);

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("浙F765531");
        req.setParkingLotId(1L);

        service.detainIn(9L, 1L, req);

        verify(claimService).markDone(1L, 12L, 50L);
        // 入库可能让整单事故车全部终态，必须触发同单其他救援车收尾
        verify(dispatchOrderService).settleIdleAssignments(1L);
    }

    @Test
    void detainInRejectsTerminalAccidentVehicle() {
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);

        DispatchAccidentVehicle done = new DispatchAccidentVehicle();
        done.setId(12L);
        done.setDispatchOrderId(1L);
        done.setPlateNo("浙F765531");
        done.setHandleStatus(AccidentVehicleClaimService.DONE);
        done.setHandleAssignmentId(50L);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(java.util.List.of(done));

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("浙F765531");
        req.setParkingLotId(1L);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.detainIn(9L, 1L, req));

        assertTrue(ex.getMessage().contains("不能重复入库"));
        // 终态车辆不能再产生第二条在库记录
        verify(detainedVehicleService, never()).checkIn(any(), anyLong());
        verify(fieldRecordMapper, never()).insert(any());
    }

    @Test
    void addDamageMediaRejectsAccidentVehicleOfAnother() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        doThrow(new RuntimeException("请先认领该事故车：浙F765531"))
                .when(claimService).requireClaimedBy(1L, 12L, 50L);

        org.springframework.mock.web.MockMultipartFile file =
                new org.springframework.mock.web.MockMultipartFile(
                        "file", "damage.jpg", "image/jpeg", new byte[]{1});

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.addMedia(9L, 1L, "DAMAGE", 12L, file));
        assertTrue(ex.getMessage().contains("认领"));
        // 真正的“没有上传文件”证据：存储层零交互，而不只是没有落库记录。
        verifyNoInteractions(fileStorageService);
        verify(mediaMapper, never()).insert(any());
    }

    @Test
    void addMediaAutoLinksSingleAccidentVehicleForDamage() throws Exception {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        DispatchAccidentVehicle only = accidentVehicle(91L, "浙F00091");
        only.setHandleAssignmentId(50L);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(only));
        when(fileStorageService.storeDispatchMedia(eq(1L), any())).thenReturn("dispatch/1/a.jpg");
        when(mediaMapper.insert(any(DispatchMedia.class))).thenReturn(1);

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        DispatchMedia media = service.addMedia(9L, 1L, "DAMAGE", null, file);

        assertEquals(91L, media.getAccidentVehicleId());
    }

    @Test
    void addMediaKeepsUnlinkedWhenOrderHasMultipleAccidentVehicles() throws Exception {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        DispatchAccidentVehicle first = accidentVehicle(91L, "浙F00091");
        first.setHandleAssignmentId(50L);
        DispatchAccidentVehicle second = accidentVehicle(92L, "浙F00092");
        second.setHandleAssignmentId(50L);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(first, second));
        when(fileStorageService.storeDispatchMedia(eq(1L), any())).thenReturn("dispatch/1/a.jpg");
        when(mediaMapper.insert(any(DispatchMedia.class))).thenReturn(1);

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        DispatchMedia media = service.addMedia(9L, 1L, "DAMAGE", null, file);

        assertNull(media.getAccidentVehicleId());
    }

    @Test
    void addMediaKeepsUnlinkedWhenSingleVehicleBelongsToOtherAssignment() throws Exception {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        DispatchAccidentVehicle only = accidentVehicle(91L, "浙F00091");
        only.setHandleAssignmentId(99L);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(only));
        when(fileStorageService.storeDispatchMedia(eq(1L), any())).thenReturn("dispatch/1/a.jpg");
        when(mediaMapper.insert(any(DispatchMedia.class))).thenReturn(1);

        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

        DispatchMedia media = service.addMedia(9L, 1L, "DAMAGE", null, file);

        assertNull(media.getAccidentVehicleId());
    }

    @Test
    void getDetainRejectsDetainOfOtherOrder() {
        DetainedVehicle dv = new DetainedVehicle();
        dv.setId(33L);
        dv.setDispatchOrderId(1L);
        when(detainedVehicleMapper.findById(33L)).thenReturn(dv);
        when(dispatchOrderMapper.findById(1L)).thenReturn(new DispatchOrder());
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(null);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.getDetain(9L, 33L));

        assertEquals("无权操作该工单", ex.getMessage());
        verify(detainedVehicleService, never()).findById(anyLong());
    }

    @Test
    void getDetainReturnsEnrichedRecordForOwnOrder() {
        DetainedVehicle dv = new DetainedVehicle();
        dv.setId(33L);
        dv.setDispatchOrderId(1L);
        DetainedVehicle enriched = new DetainedVehicle();
        enriched.setId(33L);
        enriched.setParkingLotName("福田扣留场");
        when(detainedVehicleMapper.findById(33L)).thenReturn(dv);
        when(dispatchOrderMapper.findById(1L)).thenReturn(new DispatchOrder());
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("COMPLETED")));
        when(detainedVehicleService.findById(33L)).thenReturn(enriched);

        DetainedVehicle found = service.getDetain(9L, 33L);

        assertEquals("福田扣留场", found.getParkingLotName());
    }

    @Test
    void listDetainMediaRejectsDetainOfOtherOrder() {
        DetainedVehicle dv = new DetainedVehicle();
        dv.setId(33L);
        dv.setDispatchOrderId(1L);
        when(detainedVehicleMapper.findById(33L)).thenReturn(dv);
        when(dispatchOrderMapper.findById(1L)).thenReturn(new DispatchOrder());
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(null);

        assertThrows(RuntimeException.class, () -> service.listDetainMedia(9L, 33L));
        verify(detainedVehicleService, never()).listMedia(anyLong());
    }

    @Test
    void updateDetainKeepsOrderAndRescuerNameWhenBlank() {
        DetainedVehicle exist = new DetainedVehicle();
        exist.setId(33L);
        exist.setDispatchOrderId(1L);
        exist.setStatus("IN_YARD");
        exist.setPlateNo("浙F765531");
        exist.setRescuerName("施救员演示");
        when(detainedVehicleMapper.findById(33L)).thenReturn(exist);
        when(dispatchOrderMapper.findById(1L)).thenReturn(new DispatchOrder());
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(a));
        DispatchAccidentVehicle av = accidentVehicle(12L, "浙F765531");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(av));
        // 多车工单：现场摘要以入库记录为准，不回写工单停放信息
        when(detainedVehicleMapper.findAllByDispatchOrderId(1L))
                .thenReturn(List.of(exist, new DetainedVehicle()));

        com.example.backend.dto.DetainUpdateRequest req = new com.example.backend.dto.DetainUpdateRequest();
        req.setPlateNo("浙F765531");
        req.setParkingLotId(2L);
        req.setStallNo("A-02");
        req.setRescuerName("  ");

        service.updateDetain(9L, 33L, req);

        ArgumentCaptor<com.example.backend.dto.DetainUpdateRequest> captor =
                ArgumentCaptor.forClass(com.example.backend.dto.DetainUpdateRequest.class);
        verify(detainedVehicleService).update(eq(33L), captor.capture());
        assertEquals(1L, captor.getValue().getDispatchOrderId());
        assertEquals("施救员演示", captor.getValue().getRescuerName());
        verify(fieldRecordMapper, never()).update(any());
        verify(fieldRecordMapper, never()).insert(any());
    }

    @Test
    void updateDetainRejectsRecordNotInYard() {
        DetainedVehicle exist = new DetainedVehicle();
        exist.setId(33L);
        exist.setDispatchOrderId(1L);
        exist.setStatus("OUT");
        when(detainedVehicleMapper.findById(33L)).thenReturn(exist);
        when(dispatchOrderMapper.findById(1L)).thenReturn(new DispatchOrder());
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));

        com.example.backend.dto.DetainUpdateRequest req = new com.example.backend.dto.DetainUpdateRequest();
        req.setPlateNo("浙F765531");
        req.setParkingLotId(2L);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.updateDetain(9L, 33L, req));

        assertTrue(ex.getMessage().contains("在库"));
        verify(detainedVehicleService, never()).update(anyLong(), any());
    }

    @Test
    void updateDetainRejectsPlateNotInOrder() {
        DetainedVehicle exist = new DetainedVehicle();
        exist.setId(33L);
        exist.setDispatchOrderId(1L);
        exist.setStatus("IN_YARD");
        when(detainedVehicleMapper.findById(33L)).thenReturn(exist);
        when(dispatchOrderMapper.findById(1L)).thenReturn(new DispatchOrder());
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(accidentVehicle(12L, "浙F765531")));

        com.example.backend.dto.DetainUpdateRequest req = new com.example.backend.dto.DetainUpdateRequest();
        req.setPlateNo("浙F99999");
        req.setParkingLotId(2L);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.updateDetain(9L, 33L, req));

        assertTrue(ex.getMessage().contains("事故车"));
        verify(detainedVehicleService, never()).update(anyLong(), any());
    }

    @Test
    void listTasksKeepsRedispatchOnlyInTodo() {
        DispatchVehicleAssignment completed = assignment("COMPLETED");
        completed.setId(10L);
        DispatchVehicleAssignment dispatched = assignment("DISPATCHED");
        dispatched.setId(20L);
        when(assignmentMapper.findByRescuerId(9L)).thenReturn(List.of(dispatched, completed));
        when(dispatchOrderMapper.findById(1L)).thenAnswer(inv -> {
            DispatchOrder order = new DispatchOrder();
            order.setId(1L);
            order.setStatus("PENDING");
            return order;
        });

        List<DispatchOrder> todo = service.listTasks(9L, "todo");
        List<DispatchOrder> done = service.listTasks(9L, "done");

        assertEquals(1, todo.size());
        assertEquals("DISPATCHED", todo.get(0).getStatus());
        assertTrue(done.isEmpty());
    }

    @Test
    void listTasksShowsLatestFinishedAssignmentOnce() {
        DispatchVehicleAssignment completed = assignment("COMPLETED");
        completed.setId(10L);
        completed.setVehicleId(5L);
        DispatchVehicleAssignment rejected = assignment("REJECTED");
        rejected.setId(20L);
        rejected.setVehicleId(6L);
        when(assignmentMapper.findByRescuerId(9L)).thenReturn(List.of(rejected, completed));
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(rescueVehicleMapper.findById(6L)).thenReturn(null);

        List<DispatchOrder> done = service.listTasks(9L, "done");
        List<DispatchOrder> aborted = service.listTasks(9L, "aborted");

        assertTrue(done.isEmpty());
        assertEquals(1, aborted.size());
        assertEquals("REJECTED", aborted.get(0).getStatus());
        assertEquals(6L, aborted.get(0).getVehicleId());
    }

    @Test
    void getTaskOpensTheInProgressAssignmentAfterRedispatch() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        DispatchVehicleAssignment completed = assignment("COMPLETED");
        completed.setId(10L);
        DispatchVehicleAssignment dispatched = assignment("DISPATCHED");
        dispatched.setId(20L);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(completed, dispatched));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of());
        when(sceneVehicleAssembler.assemble(1L)).thenReturn(List.of());
        when(detainedVehicleService.listByOrderId(1L)).thenReturn(List.of());

        var detail = service.getTask(9L, 1L);

        assertEquals(20L, detail.getAssignmentId());
        assertEquals("DISPATCHED", detail.getAssignmentStatus());
    }

    @Test
    void getTaskDoesNotReuseAnotherAssignmentsSceneParkOrPhotos() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        DispatchVehicleAssignment earlier = assignment("COMPLETED");
        earlier.setId(10L);
        DispatchVehicleAssignment current = assignment("DISPATCHED");
        current.setId(50L);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(earlier, current));

        DispatchAccidentVehicle mine = accidentVehicle(21L, "浙A00001");
        mine.setHandleAssignmentId(50L);
        DispatchAccidentVehicle other = accidentVehicle(22L, "浙B00002");
        other.setHandleAssignmentId(10L);
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(mine, other));

        DispatchFieldRecord previous = new DispatchFieldRecord();
        previous.setId(7L);
        previous.setAssignmentId(10L);
        previous.setSceneRemark("上一趟");
        previous.setDamageDesc("旧受损");
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.findByOrderId(1L)).thenReturn(previous);

        SceneVehicleVO ownScene = new SceneVehicleVO();
        ownScene.setAssignmentId(50L);
        ownScene.setPlateNo("浙A00001");
        SceneVehicleVO otherScene = new SceneVehicleVO();
        otherScene.setAssignmentId(10L);
        otherScene.setPlateNo("浙B00002");
        SceneVehicleVO legacyScene = new SceneVehicleVO();
        legacyScene.setPlateNo("无编号");
        when(sceneVehicleAssembler.assemble(1L)).thenReturn(List.of(ownScene, otherScene, legacyScene));

        DetainedVehicle ownDetain = new DetainedVehicle();
        ownDetain.setPlateNo("浙A00001");
        DetainedVehicle otherDetain = new DetainedVehicle();
        otherDetain.setPlateNo("浙B00002");
        when(detainedVehicleService.listByOrderId(1L)).thenReturn(List.of(ownDetain, otherDetain));

        var detail = service.getTask(9L, 1L);

        assertNull(detail.getFieldRecord());
        assertEquals(List.of("浙A00001"), detail.getSceneVehicles().stream().map(SceneVehicleVO::getPlateNo).toList());
        assertEquals(List.of("浙A00001"), detail.getDetains().stream().map(DetainedVehicle::getPlateNo).toList());
    }

    @Test
    void getTaskKeepsUnassignedRecordsWhenThisIsTheOnlyTrip() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(accidentVehicle(21L, "浙A00001")));

        DispatchFieldRecord legacy = new DispatchFieldRecord();
        legacy.setSceneRemark("旧单");
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        when(fieldRecordMapper.findByOrderId(1L)).thenReturn(legacy);

        SceneVehicleVO legacyScene = new SceneVehicleVO();
        legacyScene.setPlateNo("浙A00001");
        when(sceneVehicleAssembler.assemble(1L)).thenReturn(List.of(legacyScene));
        DetainedVehicle detain = new DetainedVehicle();
        detain.setPlateNo("浙A00001");
        when(detainedVehicleService.listByOrderId(1L)).thenReturn(List.of(detain));

        var detail = service.getTask(9L, 1L);

        assertEquals("旧单", detail.getFieldRecord().getSceneRemark());
        assertEquals(1, detail.getSceneVehicles().size());
        assertEquals(1, detail.getDetains().size());
    }

    @Test
    void listMediaDoesNotReturnAnotherAssignmentsPhotos() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        DispatchVehicleAssignment earlier = assignment("COMPLETED");
        earlier.setId(10L);
        DispatchVehicleAssignment current = assignment("ACCEPTED");
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(earlier, current));
        DispatchMedia other = new DispatchMedia();
        other.setId(3L);
        other.setAssignmentId(10L);
        when(mediaMapper.findByAssignmentId(50L)).thenReturn(List.of());
        when(mediaMapper.findByOrderId(1L)).thenReturn(List.of(other));

        List<DispatchMedia> medias = service.listMedia(9L, 1L);

        assertTrue(medias.isEmpty());
    }

    @Test
    void listMediaKeepsUnassignedPhotosWhenThisIsTheOnlyTrip() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findAllByOrderIdAndRescuerId(1L, 9L)).thenReturn(List.of(assignment("ACCEPTED")));
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(assignment("ACCEPTED")));
        DispatchMedia legacy = new DispatchMedia();
        legacy.setId(4L);
        when(mediaMapper.findByAssignmentId(50L)).thenReturn(List.of());
        when(mediaMapper.findByOrderId(1L)).thenReturn(List.of(legacy));

        List<DispatchMedia> medias = service.listMedia(9L, 1L);

        assertEquals(1, medias.size());
        assertEquals(4L, medias.get(0).getId());
    }

    private static DispatchAccidentVehicle accidentVehicle(Long accidentVehicleId, String plate) {
        DispatchAccidentVehicle v = new DispatchAccidentVehicle();
        v.setId(accidentVehicleId);
        v.setPlateNo(plate);
        return v;
    }

    private static SceneVehicleItem sceneItem(Long accidentVehicleId, String plate, String type, String damage) {
        SceneVehicleItem item = new SceneVehicleItem();
        item.setAccidentVehicleId(accidentVehicleId);
        item.setPlateNo(plate);
        item.setVehicleType(type);
        item.setDamageDesc(damage);
        return item;
    }
}

