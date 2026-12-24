package com.example.backend.service;

import com.example.backend.common.PageParams;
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
import com.example.backend.entity.User;
import com.example.backend.mapper.DetainMediaMapper;
import com.example.backend.mapper.DetainedVehicleMapper;
import com.example.backend.mapper.DispatchAccidentVehicleMapper;
import com.example.backend.mapper.DispatchMediaMapper;
import com.example.backend.mapper.DispatchOrderMapper;
import com.example.backend.mapper.ParkingLotMapper;
import com.example.backend.mapper.RoleDetainDeptMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.CustomUserDetails;
import com.example.backend.support.EntryNoGenerator;
import com.example.backend.util.PlateNos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.text.Collator;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class DetainedVehicleService {

    private static final Set<String> MEDIA_BIZ_TYPES = Set.of("SCENE", "PARK", "OUT");
    private static final Set<String> RESCUE_REASONS = Set.of("ACCIDENT", "ILLEGAL", "RESCUE");
    private static final Set<String> PLACEHOLDER_PLATES = Set.of("无", "无牌", "无牌照");

    @Autowired
    private DetainedVehicleMapper detainedVehicleMapper;

    @Autowired
    private ParkingLotService parkingLotService;

    @Autowired
    private ParkingLotMapper parkingLotMapper;

    @Autowired
    private ParkingAreaService parkingAreaService;

    @Autowired
    private DispatchOrderMapper dispatchOrderMapper;

    @Autowired
    private DispatchAccidentVehicleMapper accidentVehicleMapper;

    @Autowired
    private DetainMediaMapper detainMediaMapper;

    @Autowired
    private DispatchMediaMapper dispatchMediaMapper;

    @Autowired
    private LocalFileStorageService fileStorageService;

    @Autowired
    private EntryNoGenerator entryNoGenerator;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private RoleDetainDeptMapper roleDetainDeptMapper;

    @Autowired
    private JlLegacyService jlLegacyService;

    private static final List<String> REPORT_DEPTS = List.of("一大队", "二大队", "八大队", "四大队", "七大队");

    public Map<String, Object> list(String plateNo, String detainNo, String status,
                                  Long parkingLotId, String detainDept, String rescuerName,
                                  LocalDateTime inFrom, LocalDateTime inTo,
                                  LocalDateTime outFrom, LocalDateTime outTo, String keyword, PageParams pp) {
        List<String> deptScope = currentDeptScope();
        long total = detainedVehicleMapper.count(plateNo, detainNo, status, parkingLotId, detainDept,
                rescuerName, keyword, inFrom, inTo, outFrom, outTo, deptScope);
        List<DetainedVehicle> vehicles = detainedVehicleMapper.selectPage(
                plateNo, detainNo, status, parkingLotId, detainDept, rescuerName, keyword,
                inFrom, inTo, outFrom, outTo, deptScope, pp.getOffset(), pp.getSize());
        vehicles.forEach(this::enrich);
        Map<String, Object> result = pp.toResult(vehicles, total);
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("IN_YARD", detainedVehicleMapper.countStatus("IN_YARD", deptScope));
        counts.put("OUT", detainedVehicleMapper.countStatus("OUT", deptScope));
        counts.put("CLEARED", detainedVehicleMapper.countStatus("CLEARED", deptScope));
        result.put("counts", counts);
        return result;
    }

    /** 旧小程序「车辆统计」：总车辆数、未出场、已出场、已清理，以及车型 × 扣押部门。 */
    public Map<String, Object> typeDeptStats() {
        return typeDeptStats(null);
    }

    /** status 只筛选下面的车型表。顶部四个数始终是全部车辆。 */
    public Map<String, Object> typeDeptStats(String status) {
        List<String> scope = currentDeptScope();
        String filter = statsStatus(status);
        long inYard = detainedVehicleMapper.countStatus("IN_YARD", scope);
        long out = detainedVehicleMapper.countStatus("OUT", scope);
        long cleared = detainedVehicleMapper.countStatus("CLEARED", scope);
        List<Map<String, Object>> raw = detainedVehicleMapper.countByTypeAndDept(scope, filter);
        if (raw == null) {
            raw = List.of();
        }

        LinkedHashMap<String, LinkedHashMap<String, Long>> table = new LinkedHashMap<>();
        for (Map<String, Object> row : raw) {
            String type = cellText(row, "typeName");
            if (type.isEmpty()) {
                type = "未填";
            }
            String dept = cellText(row, "deptName");
            long cnt = cellNumber(row, "cnt");
            table.computeIfAbsent(type, key -> new LinkedHashMap<>()).merge(dept, cnt, Long::sum);
        }

        List<String> columns = new ArrayList<>();
        if (scope != null) {
            columns.addAll(scope);
        } else {
            columns.addAll(REPORT_DEPTS);
            if (hasOtherDept(table)) {
                columns.add("其他");
            }
        }

        List<String> typeOrder = new ArrayList<>();
        for (String type : officialTypes()) {
            if (type != null && !type.isBlank() && !typeOrder.contains(type.trim())) {
                typeOrder.add(type.trim());
            }
        }
        List<String> extras = new ArrayList<>();
        for (String type : table.keySet()) {
            if (!typeOrder.contains(type) && !"未填".equals(type)) {
                extras.add(type);
            }
        }
        extras.sort(Collator.getInstance(Locale.CHINA));
        typeOrder.addAll(extras);
        if (table.containsKey("未填")) {
            typeOrder.add("未填");
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        List<Long> columnTotals = new ArrayList<>();
        for (int i = 0; i < columns.size(); i++) {
            columnTotals.add(0L);
        }
        long grand = 0;
        for (String type : typeOrder) {
            Map<String, Long> cells = table.getOrDefault(type, new LinkedHashMap<>());
            List<Long> counts = new ArrayList<>();
            long rowTotal = 0;
            for (int i = 0; i < columns.size(); i++) {
                long n = countForColumn(cells, columns.get(i));
                counts.add(n);
                columnTotals.set(i, columnTotals.get(i) + n);
                rowTotal += n;
            }
            grand += rowTotal;
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("type", type);
            line.put("counts", counts);
            line.put("total", rowTotal);
            rows.add(line);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", inYard + out + cleared);
        result.put("inYard", inYard);
        result.put("out", out);
        result.put("cleared", cleared);
        result.put("status", filter == null ? "" : filter);
        result.put("depts", columns);
        result.put("rows", rows);
        result.put("columnTotals", columnTotals);
        result.put("grandTotal", grand);
        return result;
    }

    /** 旧小程序按停车场看车。启用的场都列出；停用场只在还有车时出现。 */
    public List<Map<String, Object>> parkingYards() {
        List<String> scope = currentDeptScope();
        List<Map<String, Object>> raw = detainedVehicleMapper.countByLotAndStatus(scope);
        if (raw == null) {
            raw = List.of();
        }
        Map<Long, long[]> byLot = new LinkedHashMap<>();
        long[] missing = new long[3];
        for (Map<String, Object> row : raw) {
            Long lotId = cellLong(row, "lotId");
            String status = cellText(row, "statusName");
            long cnt = cellNumber(row, "cnt");
            long[] bucket = lotId == null ? missing : byLot.computeIfAbsent(lotId, key -> new long[3]);
            addStatusCount(bucket, status, cnt);
        }

        List<ParkingLot> lots = parkingLotMapper == null ? List.of() : parkingLotMapper.findAll();
        if (lots == null) {
            lots = List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (ParkingLot lot : lots) {
            if (lot.getId() == null) {
                continue;
            }
            long[] counts = byLot.remove(lot.getId());
            boolean enabled = "ENABLED".equals(lot.getStatus());
            if (counts == null && !enabled) {
                continue;
            }
            if (counts == null) {
                counts = new long[3];
            }
            result.add(yardRow(lot.getId(), lot.getName(), false, counts));
        }
        for (Map.Entry<Long, long[]> entry : byLot.entrySet()) {
            result.add(yardRow(entry.getKey(), "停车场#" + entry.getKey(), false, entry.getValue()));
        }
        result.sort(Comparator
                .comparingInt((Map<String, Object> row) -> yardRank(String.valueOf(row.get("name"))))
                .thenComparing(row -> String.valueOf(row.get("name")), Collator.getInstance(Locale.CHINA)));
        long missingTotal = missing[0] + missing[1] + missing[2];
        if (missingTotal > 0) {
            result.add(yardRow(null, "未填场地", true, missing));
        }
        return result;
    }

    public Map<String, Object> listUnassigned(String status, PageParams pp) {
        List<String> scope = currentDeptScope();
        long total = detainedVehicleMapper.countMissingLot(status, scope);
        List<DetainedVehicle> vehicles = detainedVehicleMapper.selectMissingLot(status, scope, pp.getOffset(), pp.getSize());
        if (vehicles == null) {
            vehicles = List.of();
        }
        vehicles.forEach(this::enrich);
        return pp.toResult(vehicles, total);
    }

    private String statsStatus(String status) {
        if (status == null) {
            return null;
        }
        String text = status.trim();
        if ("IN_YARD".equals(text) || "OUT".equals(text) || "CLEARED".equals(text)) {
            return text;
        }
        return null;
    }

    private List<String> officialTypes() {
        if (jlLegacyService == null) {
            return List.of();
        }
        try {
            LegacyDetainOptions options = jlLegacyService.detainOptions();
            if (options == null || options.getTypes() == null) {
                return List.of();
            }
            return options.getTypes();
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    private static boolean hasOtherDept(Map<String, LinkedHashMap<String, Long>> table) {
        for (Map<String, Long> cells : table.values()) {
            for (Map.Entry<String, Long> entry : cells.entrySet()) {
                if (entry.getValue() != null && entry.getValue() > 0 && !REPORT_DEPTS.contains(entry.getKey())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static long countForColumn(Map<String, Long> cells, String column) {
        if ("其他".equals(column)) {
            long sum = 0;
            for (Map.Entry<String, Long> entry : cells.entrySet()) {
                if (!REPORT_DEPTS.contains(entry.getKey()) && entry.getValue() != null) {
                    sum += entry.getValue();
                }
            }
            return sum;
        }
        Long value = cells.get(column);
        return value == null ? 0L : value;
    }

    private static void addStatusCount(long[] bucket, String status, long cnt) {
        if ("IN_YARD".equals(status)) {
            bucket[0] += cnt;
        } else if ("OUT".equals(status)) {
            bucket[1] += cnt;
        } else if ("CLEARED".equals(status)) {
            bucket[2] += cnt;
        }
    }

    private static Map<String, Object> yardRow(Long id, String name, boolean missingLot, long[] counts) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("name", name == null || name.isBlank() ? "未命名停车场" : name);
        row.put("missingLot", missingLot);
        row.put("inYard", counts[0]);
        row.put("out", counts[1]);
        row.put("cleared", counts[2]);
        row.put("total", counts[0] + counts[1] + counts[2]);
        return row;
    }

    private static int yardRank(String name) {
        if (name.contains("一号")) {
            return 0;
        }
        if (name.contains("二号")) {
            return 1;
        }
        if (name.contains("三号")) {
            return 2;
        }
        return 9;
    }

    private static String cellText(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value == null) {
            value = row.get(key.toUpperCase());
        }
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static long cellNumber(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value == null) {
            value = row.get(key.toUpperCase());
        }
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private static Long cellLong(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value == null) {
            value = row.get(key.toUpperCase());
        }
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        return value instanceof Number number ? number.longValue() : null;
    }

    public List<ActiveDispatchSummary> listActiveOrdersByPlate(String plateNo) {
        String needle = PlateNos.normalize(plateNo);
        if (needle.length() < 2) {
            throw new RuntimeException("请输入车牌");
        }
        List<DispatchAccidentVehicle> vehicles = accidentVehicleMapper.findAllOnActiveOrders();
        List<ActiveDispatchSummary> out = new ArrayList<>();
        for (DispatchAccidentVehicle av : vehicles) {
            if (!needle.equals(PlateNos.normalize(av.getPlateNo()))) {
                continue;
            }
            DispatchOrder row = dispatchOrderMapper.findById(av.getDispatchOrderId());
            if (row == null) {
                continue;
            }
            ActiveDispatchSummary s = new ActiveDispatchSummary();
            s.setId(row.getId());
            s.setOrderNo(row.getOrderNo());
            s.setStatus(row.getStatus());
            s.setPlateNo(av.getPlateNo());
            s.setVehicleTypeName(av.getVehicleTypeName());
            s.setAccidentAddress(row.getAccidentAddress());
            s.setCheckedInAt(row.getCheckedInAt());
            List<String> paths = new ArrayList<>();
            List<DispatchMedia> medias = dispatchMediaMapper.findByOrderIdAndBizType(row.getId(), "DAMAGE");
            if (medias != null) {
                for (DispatchMedia m : medias) {
                    if (m != null && m.getFilePath() != null && !m.getFilePath().isBlank()) {
                        paths.add(m.getFilePath());
                    }
                }
            }
            s.setDamagePhotoPaths(paths);
            out.add(s);
        }
        return out;
    }

    public DetainedVehicle findById(Long id) {
        DetainedVehicle v = detainedVehicleMapper.findById(id);
        if (v == null || !visible(v)) {
            return null;
        }
        enrich(v);
        return v;
    }

    /** 工单下的全部入库登记记录（含已出库/已清理），按入库先后倒序。 */
    public List<DetainedVehicle> listByOrderId(Long orderId) {
        if (orderId == null) {
            return List.of();
        }
        List<DetainedVehicle> rows = detainedVehicleMapper.findAllByDispatchOrderId(orderId);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        rows.forEach(this::enrich);
        return rows;
    }

    @Transactional
    public DetainedVehicle checkIn(DetainInRequest req, Long operatorUserId) {
        String plate = requireTrimmedPlate(req.getPlateNo());
        String detainNo = requireDetainNo(req.getDetainNo());
        if (req.getParkingLotId() == null) {
            throw new RuntimeException("停车场不能为空");
        }
        parkingLotService.requireEnabled(req.getParkingLotId());
        if (detainedVehicleMapper.findByDetainNo(detainNo) != null) {
            throw new RuntimeException("扣押编号已存在");
        }
        if (!PLACEHOLDER_PLATES.contains(plate) && detainedVehicleMapper.countInYardByPlateNo(plate) > 0) {
            throw new RuntimeException("该车牌已有在库扣留车辆");
        }
        Long linkedAccidentVehicleId = null;
        if (req.getDispatchOrderId() != null) {
            linkedAccidentVehicleId = validateOrderLink(req.getDispatchOrderId(), plate);
        }
        validateArea(req.getParkingAreaId(), req.getParkingLotId());
        String hasKey = normalizeHasKey(req.getHasKey());
        String rescueReason = normalizeRescueReason(req.getRescueReason());
        validateEnums(rescueReason);
        req.setHasKey(hasKey);
        req.setRescueReason(rescueReason);

        DetainedVehicle v = new DetainedVehicle();
        v.setDetainNo(detainNo);
        v.setEntryNo(resolveEntryNo(req.getEntryNo()));
        v.setPlateNo(plate);
        v.setParkingLotId(req.getParkingLotId());
        v.setDispatchOrderId(req.getDispatchOrderId());
        applyExtended(v, req.getVehicleType(), req.getBrandModel(), req.getVehicleColor(), req.getMileage(),
                req.getImportantEquipment(), req.getHasKey(), req.getKeyNo(), req.getParkingAreaId(), req.getStallNo(),
                req.getSourceArea(), req.getDetainDept(), req.getRescuerName(), req.getRescueReason(), req.getRescueMethod(),
                req.getRescueTime(), req.getRescueAddress(), req.getRemark());
        v.setRescuerName(operatorName(operatorUserId));
        v.setStatus("IN_YARD");
        v.setInTime(req.getInTime() != null ? req.getInTime() : LocalDateTime.now());
        v.setOperatorInId(operatorUserId);
        v.setOperatorInName(operatorName(operatorUserId));
        if (detainedVehicleMapper.insert(v) <= 0) {
            throw new RuntimeException("入库失败");
        }
        if (req.getDispatchOrderId() != null) {
            copyDamageToScene(req.getDispatchOrderId(), v.getId(), operatorUserId, linkedAccidentVehicleId);
        }
        return v;
    }

    @Transactional
    public boolean update(Long id, DetainUpdateRequest req) {
        DetainedVehicle existing = requireExisting(id);
        if (!"IN_YARD".equals(existing.getStatus())) {
            throw new RuntimeException("仅在库状态可编辑");
        }
        String plate = requireTrimmedPlate(req.getPlateNo());
        if (req.getParkingLotId() == null) {
            throw new RuntimeException("停车场不能为空");
        }
        if (!req.getParkingLotId().equals(existing.getParkingLotId())) {
            parkingLotService.requireEnabled(req.getParkingLotId());
        }
        if (!PLACEHOLDER_PLATES.contains(plate) && detainedVehicleMapper.countInYardByPlateNoExcludingId(plate, id) > 0) {
            throw new RuntimeException("该车牌已有在库扣留车辆");
        }
        if (req.getDispatchOrderId() != null) {
            DispatchOrder order = dispatchOrderMapper.findById(req.getDispatchOrderId());
            if (order == null) {
                throw new RuntimeException("关联救援工单不存在");
            }
        }
        validateArea(req.getParkingAreaId(), req.getParkingLotId());
        String hasKey = normalizeHasKey(req.getHasKey());
        String rescueReason = normalizeRescueReason(req.getRescueReason());
        validateEnums(rescueReason);
        req.setHasKey(hasKey);
        req.setRescueReason(rescueReason);

        existing.setPlateNo(plate);
        existing.setParkingLotId(req.getParkingLotId());
        existing.setDispatchOrderId(req.getDispatchOrderId());
        applyExtended(existing, req.getVehicleType(), req.getBrandModel(), req.getVehicleColor(), req.getMileage(),
                req.getImportantEquipment(), req.getHasKey(), req.getKeyNo(), req.getParkingAreaId(), req.getStallNo(),
                req.getSourceArea(), req.getDetainDept(), req.getRescuerName(), req.getRescueReason(), req.getRescueMethod(),
                req.getRescueTime(), req.getRescueAddress(), req.getRemark());
        if (req.getInTime() != null) {
            existing.setInTime(req.getInTime());
        }
        return detainedVehicleMapper.update(existing) > 0;
    }

    @Transactional
    public boolean checkOut(Long id, Long operatorUserId) {
        return checkOut(id, operatorUserId, null);
    }

    @Transactional
    public boolean checkOut(Long id, Long operatorUserId, LocalDateTime outTime) {
        DetainedVehicle existing = requireExisting(id);
        if (!"IN_YARD".equals(existing.getStatus())) {
            throw new RuntimeException("仅在库车辆可出库");
        }
        existing.setStatus("OUT");
        existing.setOutTime(outTime != null ? outTime : LocalDateTime.now());
        existing.setOperatorOutId(operatorUserId);
        existing.setOperatorOutName(operatorName(operatorUserId));
        return detainedVehicleMapper.update(existing) > 0;
    }

    @Transactional
    public boolean clear(Long id) {
        return clear(id, null);
    }

    @Transactional
    public boolean clear(Long id, LocalDateTime clearedAt) {
        DetainedVehicle existing = requireExisting(id);
        if (!"IN_YARD".equals(existing.getStatus()) && !"OUT".equals(existing.getStatus())) {
            throw new RuntimeException("仅在库或已出库车辆可清理");
        }
        existing.setStatus("CLEARED");
        existing.setClearedAt(clearedAt != null ? clearedAt : LocalDateTime.now());
        return detainedVehicleMapper.update(existing) > 0;
    }

    @Transactional
    public void deleteInYard(Long id) {
        DetainedVehicle existing = requireExisting(id);
        if (!"IN_YARD".equals(existing.getStatus())) {
            throw new RuntimeException("仅在库车辆可删除");
        }
        List<DetainMedia> medias = detainMediaMapper.findByDetainId(id);
        if (medias != null) {
            for (DetainMedia media : medias) {
                if (media != null && media.getFilePath() != null) {
                    fileStorageService.deleteDispatchMedia(media.getFilePath());
                }
                if (media != null && media.getId() != null) {
                    detainMediaMapper.deleteById(media.getId());
                }
            }
        }
        detainedVehicleMapper.deleteById(id);
    }

    public List<DetainMedia> listMedia(Long detainId) {
        requireExisting(detainId);
        return detainMediaMapper.findByDetainId(detainId);
    }

    @Transactional
    public DetainMedia addMedia(Long detainId, String bizType, MultipartFile file, Long userId) {
        requireExisting(detainId);
        if (bizType == null || !MEDIA_BIZ_TYPES.contains(bizType)) {
            throw new RuntimeException("媒体类型无效，仅支持 SCENE/PARK/OUT");
        }
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("请上传文件");
        }
        String relativePath;
        try {
            relativePath = fileStorageService.storeDetainMedia(detainId, file);
        } catch (IOException e) {
            throw new RuntimeException("文件保存失败");
        }
        DetainMedia media = new DetainMedia();
        media.setDetainId(detainId);
        media.setBizType(bizType);
        media.setFilePath(relativePath);
        media.setSortOrder(0);
        media.setUploadedBy(userId);
        detainMediaMapper.insert(media);
        return media;
    }

    @Transactional
    public void deleteMedia(Long detainId, Long mediaId) {
        requireExisting(detainId);
        DetainMedia media = detainMediaMapper.findById(mediaId);
        if (media == null || !detainId.equals(media.getDetainId())) {
            throw new RuntimeException("照片不存在");
        }
        if (media.getFilePath() != null) {
            fileStorageService.deleteDispatchMedia(media.getFilePath());
        }
        detainMediaMapper.deleteById(mediaId);
    }

    /**
     * 把工单现场照片复制成扣车现场照片。
     * 多事故车工单只复制本车的照片，避免第二辆车入库时把第一辆车的照片当成自己的。
     */
    private void copyDamageToScene(Long orderId, Long detainId, Long operatorUserId, Long accidentVehicleId) {
        List<DispatchMedia> medias = dispatchMediaMapper.findByOrderIdAndBizType(orderId, "DAMAGE");
        if (medias == null) {
            return;
        }
        for (DispatchMedia m : medias) {
            if (m == null) {
                continue;
            }
            if (accidentVehicleId != null && !accidentVehicleId.equals(m.getAccidentVehicleId())) {
                continue;
            }
            String dest = fileStorageService.copyToDetainMedia(detainId, m.getFilePath());
            if (dest == null) {
                continue;
            }
            DetainMedia row = new DetainMedia();
            row.setDetainId(detainId);
            row.setBizType("SCENE");
            row.setFilePath(dest);
            row.setSortOrder(0);
            row.setUploadedBy(operatorUserId);
            detainMediaMapper.insert(row);
        }
    }

    private DetainedVehicle requireExisting(Long id) {
        DetainedVehicle v = detainedVehicleMapper.findById(id);
        if (v == null || !visible(v)) {
            throw new RuntimeException("扣留车辆不存在");
        }
        return v;
    }

    /** null 表示不限部门。大队、支队角色只看 role_detain_dept 里的部门。 */
    private List<String> currentDeptScope() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CustomUserDetails user) || user.getId() == null) {
            return null;
        }
        if (roleDetainDeptMapper == null || roleDetainDeptMapper.countUnscopedRoles(user.getId()) > 0) {
            return null;
        }
        List<String> depts = roleDetainDeptMapper.findDeptNamesByUserId(user.getId());
        if (depts == null || depts.isEmpty()) {
            return null;
        }
        return depts;
    }

    private boolean visible(DetainedVehicle vehicle) {
        List<String> scope = currentDeptScope();
        if (scope == null) {
            return true;
        }
        return vehicle.getDetainDept() != null && scope.contains(vehicle.getDetainDept());
    }

    public String allocateEntryNo() {
        for (int i = 0; i < 5; i++) {
            String code = entryNoGenerator.generate();
            if (detainedVehicleMapper.findByEntryNo(code) == null) {
                return code;
            }
        }
        throw new RuntimeException("入场编号生成失败");
    }

    private String resolveEntryNo(String candidate) {
        if (candidate != null) {
            String trimmed = candidate.trim();
            if (entryNoGenerator.matches(trimmed) && detainedVehicleMapper.findByEntryNo(trimmed) == null) {
                return trimmed;
            }
        }
        for (int i = 0; i < 5; i++) {
            String generated = entryNoGenerator.generate();
            if (detainedVehicleMapper.findByEntryNo(generated) == null) {
                return generated;
            }
        }
        throw new RuntimeException("入场编号生成失败，请重试");
    }

    private String requireTrimmedPlate(String plateNo) {
        if (plateNo == null || plateNo.trim().isEmpty()) {
            throw new RuntimeException("车牌不能为空");
        }
        return plateNo.trim();
    }

    private String requireDetainNo(String detainNo) {
        if (detainNo == null || detainNo.trim().isEmpty()) {
            throw new RuntimeException("扣押编号不能为空");
        }
        return detainNo.trim();
    }

    private void validateArea(Long parkingAreaId, Long parkingLotId) {
        if (parkingAreaId == null) {
            return;
        }
        parkingAreaService.requireEnabledForLot(parkingAreaId, parkingLotId);
    }

    /** 校验工单车牌关联；返回匹配到的事故车 id（无事故车记录的历史工单返回 null）。 */
    private Long validateOrderLink(Long dispatchOrderId, String plate) {
        DispatchOrder order = dispatchOrderMapper.findById(dispatchOrderId);
        if (order == null) {
            throw new RuntimeException("关联救援工单不存在");
        }
        String st = order.getStatus();
        if (!"PENDING".equals(st) && !"DISPATCHED".equals(st) && !"ACCEPTED".equals(st)) {
            throw new RuntimeException("工单已结束，无法关联");
        }
        String needle = PlateNos.normalize(plate);
        List<DispatchAccidentVehicle> vehicles = accidentVehicleMapper.findByOrderId(dispatchOrderId);
        if (vehicles != null && !vehicles.isEmpty()) {
            for (DispatchAccidentVehicle av : vehicles) {
                if (av != null && needle.equals(PlateNos.normalize(av.getPlateNo()))) {
                    return av.getId();
                }
            }
            throw new RuntimeException("工单车牌与入库车牌不一致");
        }
        if (!needle.equals(PlateNos.normalize(order.getPlateNo()))) {
            throw new RuntimeException("工单车牌与入库车牌不一致");
        }
        return null;
    }

    /** 旧系统存中文原因和「有/无」。写入时收成现用编码，历史脏值（如钥匙被取走）原样保留。 */
    private String normalizeHasKey(String hasKey) {
        if (hasKey == null || hasKey.isBlank()) {
            return hasKey;
        }
        String text = hasKey.trim();
        if ("有".equals(text) || "YES".equalsIgnoreCase(text)) {
            return "YES";
        }
        if ("无".equals(text) || "NO".equalsIgnoreCase(text)) {
            return "NO";
        }
        return text;
    }

    private String normalizeRescueReason(String rescueReason) {
        if (rescueReason == null || rescueReason.isBlank()) {
            return rescueReason;
        }
        String text = rescueReason.trim();
        return switch (text) {
            case "事故", "ACCIDENT" -> "ACCIDENT";
            case "违法", "ILLEGAL" -> "ILLEGAL";
            case "救援", "RESCUE" -> "RESCUE";
            default -> text;
        };
    }

    private void validateEnums(String rescueReason) {
        if (rescueReason != null && !rescueReason.isBlank() && !RESCUE_REASONS.contains(rescueReason)) {
            throw new RuntimeException("施救原因无效");
        }
    }

    private void applyExtended(DetainedVehicle v, String vehicleType, String brandModel, String vehicleColor,
                               String mileage, String importantEquipment, String hasKey, String keyNo, Long parkingAreaId,
                               String stallNo, String sourceArea, String detainDept, String rescuerName, String rescueReason,
                               String rescueMethod, LocalDateTime rescueTime, String rescueAddress, String remark) {
        v.setVehicleType(emptyToNull(vehicleType));
        v.setBrandModel(emptyToNull(brandModel));
        v.setVehicleColor(emptyToNull(vehicleColor));
        v.setMileage(emptyToNull(mileage));
        v.setImportantEquipment(emptyToNull(importantEquipment));
        v.setHasKey(emptyToNull(hasKey));
        v.setKeyNo(emptyToNull(keyNo));
        v.setParkingAreaId(parkingAreaId);
        v.setStallNo(emptyToNull(stallNo));
        v.setSourceArea(emptyToNull(sourceArea));
        v.setDetainDept(emptyToNull(detainDept));
        v.setRescuerName(emptyToNull(rescuerName));
        v.setRescueReason(emptyToNull(rescueReason));
        v.setRescueMethod(emptyToNull(rescueMethod));
        v.setRescueTime(rescueTime);
        v.setRescueAddress(emptyToNull(rescueAddress));
        v.setRemark(emptyToNull(remark));
    }

    private String operatorName(Long userId) {
        if (userId == null || userMapper == null) {
            return null;
        }
        User user = userMapper.findById(userId);
        if (user == null) {
            return null;
        }
        if (user.getRealName() != null && !user.getRealName().isBlank()) {
            return user.getRealName().trim();
        }
        return emptyToNull(user.getUsername());
    }

    private String emptyToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private void enrich(DetainedVehicle v) {
        if (v.getParkingLotId() != null) {
            ParkingLot lot = parkingLotMapper.findById(v.getParkingLotId());
            if (lot != null) {
                v.setParkingLotName(lot.getName());
            }
        }
        if (v.getParkingAreaId() != null) {
            ParkingArea area = parkingAreaService.findById(v.getParkingAreaId());
            if (area != null) {
                v.setParkingAreaName(area.getName());
            }
        }
        if (v.getDispatchOrderId() != null) {
            DispatchOrder order = dispatchOrderMapper.findById(v.getDispatchOrderId());
            if (order != null) {
                v.setOrderNo(order.getOrderNo());
            }
        }
    }
}
