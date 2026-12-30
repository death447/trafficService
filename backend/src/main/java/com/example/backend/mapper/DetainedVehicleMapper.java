package com.example.backend.mapper;

import com.example.backend.entity.DetainedVehicle;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DetainedVehicleMapper {

    @Select("SELECT COUNT(*) FROM detained_vehicle WHERE parking_lot_id = #{parkingLotId} AND status = 'IN_YARD'")
    int countInYardByParkingLotId(Long parkingLotId);

    @Select("SELECT * FROM detained_vehicle")
    List<DetainedVehicle> findAll();

    @Select("<script>" +
            "SELECT COUNT(*) FROM detained_vehicle WHERE 1=1" +
            "<if test='plateNo != null and plateNo != \"\"'> AND plate_no LIKE CONCAT('%', #{plateNo}, '%')</if>" +
            "<if test='detainNo != null and detainNo != \"\"'> AND detain_no LIKE CONCAT('%', #{detainNo}, '%')</if>" +
            "<if test='status != null and status != \"\"'> AND status = #{status}</if>" +
            "<if test='parkingLotId != null'> AND parking_lot_id = #{parkingLotId}</if>" +
            "<if test='detainDept != null and detainDept != \"\"'> AND detain_dept LIKE CONCAT('%', #{detainDept}, '%')</if>" +
            "<if test='rescuerName != null and rescuerName != \"\"'> AND rescuer_name LIKE CONCAT('%', #{rescuerName}, '%')</if>" +
            "<if test='keyword != null and keyword != \"\"'> AND (plate_no LIKE CONCAT('%', #{keyword}, '%') OR detain_no LIKE CONCAT('%', #{keyword}, '%') OR entry_no LIKE CONCAT('%', #{keyword}, '%'))</if>" +
            "<if test='inFrom != null'> AND in_time &gt;= #{inFrom}</if>" +
            "<if test='inTo != null'> AND in_time &lt;= #{inTo}</if>" +
            "<if test='outFrom != null'> AND out_time &gt;= #{outFrom}</if>" +
            "<if test='outTo != null'> AND out_time &lt;= #{outTo}</if>" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            "</script>")
    long count(@Param("plateNo") String plateNo,
               @Param("detainNo") String detainNo,
               @Param("status") String status,
               @Param("parkingLotId") Long parkingLotId,
               @Param("detainDept") String detainDept,
               @Param("rescuerName") String rescuerName,
               @Param("keyword") String keyword,
               @Param("inFrom") LocalDateTime inFrom,
               @Param("inTo") LocalDateTime inTo,
               @Param("outFrom") LocalDateTime outFrom,
               @Param("outTo") LocalDateTime outTo,
               @Param("deptScope") List<String> deptScope);

    @Select("<script>" +
            "SELECT * FROM detained_vehicle WHERE 1=1" +
            "<if test='plateNo != null and plateNo != \"\"'> AND plate_no LIKE CONCAT('%', #{plateNo}, '%')</if>" +
            "<if test='detainNo != null and detainNo != \"\"'> AND detain_no LIKE CONCAT('%', #{detainNo}, '%')</if>" +
            "<if test='status != null and status != \"\"'> AND status = #{status}</if>" +
            "<if test='parkingLotId != null'> AND parking_lot_id = #{parkingLotId}</if>" +
            "<if test='detainDept != null and detainDept != \"\"'> AND detain_dept LIKE CONCAT('%', #{detainDept}, '%')</if>" +
            "<if test='rescuerName != null and rescuerName != \"\"'> AND rescuer_name LIKE CONCAT('%', #{rescuerName}, '%')</if>" +
            "<if test='keyword != null and keyword != \"\"'> AND (plate_no LIKE CONCAT('%', #{keyword}, '%') OR detain_no LIKE CONCAT('%', #{keyword}, '%') OR entry_no LIKE CONCAT('%', #{keyword}, '%'))</if>" +
            "<if test='inFrom != null'> AND in_time &gt;= #{inFrom}</if>" +
            "<if test='inTo != null'> AND in_time &lt;= #{inTo}</if>" +
            "<if test='outFrom != null'> AND out_time &gt;= #{outFrom}</if>" +
            "<if test='outTo != null'> AND out_time &lt;= #{outTo}</if>" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            " ORDER BY id DESC LIMIT #{offset}, #{size}" +
            "</script>")
    List<DetainedVehicle> selectPage(@Param("plateNo") String plateNo,
                                     @Param("detainNo") String detainNo,
                                     @Param("status") String status,
                                     @Param("parkingLotId") Long parkingLotId,
                                     @Param("detainDept") String detainDept,
                                     @Param("rescuerName") String rescuerName,
                                     @Param("keyword") String keyword,
                                     @Param("inFrom") LocalDateTime inFrom,
                                     @Param("inTo") LocalDateTime inTo,
                                     @Param("outFrom") LocalDateTime outFrom,
                                     @Param("outTo") LocalDateTime outTo,
                                     @Param("deptScope") List<String> deptScope,
                                     @Param("offset") int offset,
                                     @Param("size") int size);

    @Select("<script>" +
            "SELECT * FROM detained_vehicle WHERE 1=1" +
            "<if test='plateNo != null and plateNo != \"\"'> AND plate_no LIKE CONCAT('%', #{plateNo}, '%')</if>" +
            "<if test='detainNo != null and detainNo != \"\"'> AND detain_no LIKE CONCAT('%', #{detainNo}, '%')</if>" +
            "<if test='status != null and status != \"\"'> AND status = #{status}</if>" +
            "<if test='parkingLotId != null'> AND parking_lot_id = #{parkingLotId}</if>" +
            "<if test='detainDept != null and detainDept != \"\"'> AND detain_dept LIKE CONCAT('%', #{detainDept}, '%')</if>" +
            "<if test='rescuerName != null and rescuerName != \"\"'> AND rescuer_name LIKE CONCAT('%', #{rescuerName}, '%')</if>" +
            "<if test='keyword != null and keyword != \"\"'> AND (plate_no LIKE CONCAT('%', #{keyword}, '%') OR detain_no LIKE CONCAT('%', #{keyword}, '%') OR entry_no LIKE CONCAT('%', #{keyword}, '%'))</if>" +
            "<if test='inFrom != null'> AND in_time &gt;= #{inFrom}</if>" +
            "<if test='inTo != null'> AND in_time &lt;= #{inTo}</if>" +
            "<if test='outFrom != null'> AND out_time &gt;= #{outFrom}</if>" +
            "<if test='outTo != null'> AND out_time &lt;= #{outTo}</if>" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            " ORDER BY id DESC" +
            "</script>")
    List<DetainedVehicle> selectFiltered(@Param("plateNo") String plateNo,
                                         @Param("detainNo") String detainNo,
                                         @Param("status") String status,
                                         @Param("parkingLotId") Long parkingLotId,
                                         @Param("detainDept") String detainDept,
                                         @Param("rescuerName") String rescuerName,
                                         @Param("keyword") String keyword,
                                         @Param("inFrom") LocalDateTime inFrom,
                                         @Param("inTo") LocalDateTime inTo,
                                         @Param("outFrom") LocalDateTime outFrom,
                                         @Param("outTo") LocalDateTime outTo,
                                         @Param("deptScope") List<String> deptScope);

    @Select("<script>" +
            "SELECT COUNT(*) FROM detained_vehicle WHERE status = #{status}" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            "</script>")
    long countStatus(@Param("status") String status, @Param("deptScope") List<String> deptScope);

    @Select("<script>" +
            "SELECT COALESCE(NULLIF(TRIM(vehicle_type), ''), '') AS typeName," +
            " COALESCE(NULLIF(TRIM(detain_dept), ''), '') AS deptName," +
            " COUNT(*) AS cnt FROM detained_vehicle WHERE 1=1" +
            "<if test='status != null and status != \"\"'> AND status = #{status}</if>" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            " GROUP BY COALESCE(NULLIF(TRIM(vehicle_type), ''), ''), COALESCE(NULLIF(TRIM(detain_dept), ''), '')" +
            "</script>")
    List<java.util.Map<String, Object>> countByTypeAndDept(@Param("deptScope") List<String> deptScope,
                                                           @Param("status") String status);

    @Select("<script>" +
            "SELECT parking_lot_id AS lotId, status AS statusName, COUNT(*) AS cnt FROM detained_vehicle WHERE 1=1" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            " GROUP BY parking_lot_id, status" +
            "</script>")
    List<java.util.Map<String, Object>> countByLotAndStatus(@Param("deptScope") List<String> deptScope);

    @Select("<script>" +
            "SELECT COUNT(*) FROM detained_vehicle WHERE parking_lot_id IS NULL" +
            "<if test='status != null and status != \"\"'> AND status = #{status}</if>" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            "</script>")
    long countMissingLot(@Param("status") String status, @Param("deptScope") List<String> deptScope);

    @Select("<script>" +
            "SELECT * FROM detained_vehicle WHERE parking_lot_id IS NULL" +
            "<if test='status != null and status != \"\"'> AND status = #{status}</if>" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            " ORDER BY id DESC LIMIT #{offset}, #{size}" +
            "</script>")
    List<DetainedVehicle> selectMissingLot(@Param("status") String status,
                                           @Param("deptScope") List<String> deptScope,
                                           @Param("offset") int offset,
                                           @Param("size") int size);

    @Select("SELECT * FROM detained_vehicle WHERE id = #{id}")
    DetainedVehicle findById(Long id);

    @Select("SELECT COUNT(*) FROM detained_vehicle WHERE plate_no = #{plateNo} AND status = 'IN_YARD'")
    int countInYardByPlateNo(String plateNo);

    @Select("SELECT COUNT(*) FROM detained_vehicle WHERE plate_no = #{plateNo} AND status = 'IN_YARD' AND id <> #{excludeId}")
    int countInYardByPlateNoExcludingId(@Param("plateNo") String plateNo, @Param("excludeId") Long excludeId);

    @Select("SELECT COUNT(*) FROM detained_vehicle WHERE parking_area_id = #{parkingAreaId}")
    int countByParkingAreaId(Long parkingAreaId);

    @Select("SELECT * FROM detained_vehicle WHERE detain_no = #{detainNo}")
    DetainedVehicle findByDetainNo(String detainNo);

    @Select("SELECT * FROM detained_vehicle WHERE entry_no = #{entryNo}")
    DetainedVehicle findByEntryNo(String entryNo);

    @Insert("INSERT INTO detained_vehicle (detain_no, entry_no, plate_no, vehicle_type, brand_model, vehicle_color, " +
            "mileage, important_equipment, has_key, key_no, parking_lot_id, parking_area_id, stall_no, source_area, dispatch_order_id, " +
            "detain_dept, rescuer_name, rescue_reason, rescue_method, rescue_time, rescue_address, status, in_time, " +
            "operator_in_id, operator_in_name, remark) VALUES (#{detainNo}, #{entryNo}, #{plateNo}, #{vehicleType}, #{brandModel}, " +
            "#{vehicleColor}, #{mileage}, #{importantEquipment}, #{hasKey}, #{keyNo}, #{parkingLotId}, #{parkingAreaId}, " +
            "#{stallNo}, #{sourceArea}, #{dispatchOrderId}, #{detainDept}, #{rescuerName}, #{rescueReason}, #{rescueMethod}, " +
            "#{rescueTime}, #{rescueAddress}, #{status}, #{inTime}, #{operatorInId}, #{operatorInName}, #{remark})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DetainedVehicle v);

    @Select("SELECT * FROM detained_vehicle WHERE dispatch_order_id = #{orderId} AND status = 'IN_YARD' ORDER BY id DESC LIMIT 1")
    DetainedVehicle findInYardByDispatchOrderId(Long orderId);

    @Select("SELECT * FROM detained_vehicle WHERE dispatch_order_id = #{orderId} AND status = 'IN_YARD'")
    List<DetainedVehicle> findAllInYardByDispatchOrderId(@Param("orderId") Long orderId);

    @Select("SELECT * FROM detained_vehicle WHERE dispatch_order_id = #{orderId} ORDER BY id DESC")
    List<DetainedVehicle> findAllByDispatchOrderId(@Param("orderId") Long orderId);

    @Update("UPDATE detained_vehicle SET plate_no=#{plateNo}, vehicle_type=#{vehicleType}, brand_model=#{brandModel}, " +
            "vehicle_color=#{vehicleColor}, mileage=#{mileage}, important_equipment=#{importantEquipment}, " +
            "has_key=#{hasKey}, key_no=#{keyNo}, parking_lot_id=#{parkingLotId}, parking_area_id=#{parkingAreaId}, stall_no=#{stallNo}, " +
            "source_area=#{sourceArea}, dispatch_order_id=#{dispatchOrderId}, detain_dept=#{detainDept}, rescuer_name=#{rescuerName}, " +
            "rescue_reason=#{rescueReason}, rescue_method=#{rescueMethod}, rescue_time=#{rescueTime}, " +
            "rescue_address=#{rescueAddress}, status=#{status}, in_time=#{inTime}, out_time=#{outTime}, " +
            "cleared_at=#{clearedAt}, operator_in_id=#{operatorInId}, operator_in_name=#{operatorInName}, " +
            "operator_out_id=#{operatorOutId}, operator_out_name=#{operatorOutName}, " +
            "remark=#{remark} WHERE id=#{id}")
    int update(DetainedVehicle v);

    @Delete("DELETE FROM detained_vehicle WHERE id = #{id}")
    int deleteById(Long id);

    @Select("<script>" +
            "SELECT * FROM detained_vehicle WHERE hangtag_printed = 0 AND status = 'IN_YARD'" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            " ORDER BY id ASC LIMIT #{limit}" +
            "</script>")
    List<DetainedVehicle> selectUnprintedHangtags(@Param("deptScope") List<String> deptScope,
                                                  @Param("limit") int limit);

    @Update("<script>" +
            "UPDATE detained_vehicle SET hangtag_printed = 1 WHERE hangtag_printed = 0 AND id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            "<if test='deptScope != null and deptScope.size() &gt; 0'> AND detain_dept IN " +
            "<foreach collection='deptScope' item='dept' open='(' separator=',' close=')'>#{dept}</foreach></if>" +
            "</script>")
    int markHangtagsPrinted(@Param("ids") List<Long> ids, @Param("deptScope") List<String> deptScope);
}
