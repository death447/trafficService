package com.example.backend.mapper;

import com.example.backend.entity.DispatchAccidentVehicle;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DispatchAccidentVehicleMapper {

    @Select("SELECT * FROM dispatch_accident_vehicle WHERE dispatch_order_id = #{orderId} ORDER BY sort_order, id")
    List<DispatchAccidentVehicle> findByOrderId(Long orderId);

    @Select("SELECT * FROM dispatch_accident_vehicle WHERE id = #{id}")
    DispatchAccidentVehicle findById(Long id);

    @Delete("DELETE FROM dispatch_accident_vehicle WHERE dispatch_order_id = #{orderId}")
    int deleteByOrderId(Long orderId);

    @Insert("INSERT INTO dispatch_accident_vehicle (dispatch_order_id, sort_order, plate_no, vehicle_type_id, " +
            "vehicle_type_name, party_name, party_phone) VALUES (#{dispatchOrderId}, #{sortOrder}, #{plateNo}, " +
            "#{vehicleTypeId}, #{vehicleTypeName}, #{partyName}, #{partyPhone})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DispatchAccidentVehicle vehicle);

    @Select("SELECT a.* FROM dispatch_accident_vehicle a "
            + "INNER JOIN dispatch_order o ON o.id = a.dispatch_order_id "
            + "WHERE o.status IN ('PENDING','DISPATCHED','ACCEPTED') "
            + "ORDER BY o.id DESC, a.sort_order ASC, a.id ASC")
    List<DispatchAccidentVehicle> findAllOnActiveOrders();

    /** 原子抢占：仅当该车仍未被认领时才成功（返回受影响行数）。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = #{assignmentId}, handle_status = 'HANDLING', claimed_at = NOW() "
            + "WHERE id = #{accidentVehicleId} AND dispatch_order_id = #{orderId} "
            + "AND handle_status = 'PENDING' AND handle_assignment_id IS NULL")
    int claimIfFree(@Param("orderId") Long orderId,
                    @Param("accidentVehicleId") Long accidentVehicleId,
                    @Param("assignmentId") Long assignmentId);

    /** 施救员主动释放：仅当仍归属该派车且仍在处理中时成功。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = NULL, handle_status = 'PENDING', claimed_at = NULL "
            + "WHERE id = #{id} AND handle_assignment_id = #{assignmentId} "
            + "AND handle_status = 'HANDLING'")
    int release(@Param("id") Long id, @Param("assignmentId") Long assignmentId);

    /** 退单 / 派车失效：释放该派车名下全部认领。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = NULL, handle_status = 'PENDING', claimed_at = NULL "
            + "WHERE dispatch_order_id = #{orderId} AND handle_assignment_id = #{assignmentId} "
            + "AND handle_status = 'HANDLING'")
    int releaseAllByAssignment(@Param("orderId") Long orderId, @Param("assignmentId") Long assignmentId);

    /**
     * 调度员强制指派 / 改派（无视当前归属，仅用于未终态车辆）。
     * PENDING（无人认领）也可由调度员直接指定，指定后即变为 HANDLING。
     */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = #{assignmentId}, handle_status = 'HANDLING', claimed_at = NOW() "
            + "WHERE id = #{id} AND dispatch_order_id = #{orderId} "
            + "AND handle_status IN ('PENDING', 'HANDLING')")
    int forceAssign(@Param("orderId") Long orderId,
                    @Param("id") Long id,
                    @Param("assignmentId") Long assignmentId);

    /** 调度员强制释放。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = NULL, handle_status = 'PENDING', claimed_at = NULL, "
            + "handle_remark = #{remark} "
            + "WHERE id = #{id} AND dispatch_order_id = #{orderId} AND handle_status = 'HANDLING'")
    int forceRelease(@Param("orderId") Long orderId, @Param("id") Long id, @Param("remark") String remark);

    /** 调度员写终态：只能从待认领 / 处理中前进，防止覆盖刚被拖离的车。 */
    @Update("UPDATE dispatch_accident_vehicle SET handle_status = #{status}, handle_remark = #{remark} "
            + "WHERE id = #{id} AND handle_status IN ('PENDING', 'HANDLING')")
    int updateHandleStatus(@Param("id") Long id,
                           @Param("status") String status,
                           @Param("remark") String remark);

    /** 施救员写终态：同时校验归属与当前状态，避免把新认领人的车标记完成。 */
    @Update("UPDATE dispatch_accident_vehicle SET handle_status = #{status}, handle_remark = #{remark} "
            + "WHERE id = #{id} AND dispatch_order_id = #{orderId} "
            + "AND handle_assignment_id = #{assignmentId} AND handle_status = 'HANDLING'")
    int updateHandleStatusByAssignment(@Param("orderId") Long orderId,
                                       @Param("id") Long id,
                                       @Param("assignmentId") Long assignmentId,
                                       @Param("status") String status,
                                       @Param("remark") String remark);
}
