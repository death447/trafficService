package com.example.backend.mapper;

import com.example.backend.entity.DispatchSceneVehicle;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DispatchSceneVehicleMapper {

    @Select("SELECT * FROM dispatch_scene_vehicle WHERE dispatch_order_id = #{dispatchOrderId} ORDER BY sort_order, id")
    List<DispatchSceneVehicle> findByOrderId(Long dispatchOrderId);

    @Delete("DELETE FROM dispatch_scene_vehicle WHERE dispatch_order_id = #{dispatchOrderId}")
    int deleteByOrderId(Long dispatchOrderId);

    /** 只删除本次提交涉及的事故车记录，避免覆盖其他施救员的数据。 */
    @Delete("<script>DELETE FROM dispatch_scene_vehicle "
            + "WHERE dispatch_order_id = #{orderId} AND accident_vehicle_id IN "
            + "<foreach collection='accidentVehicleIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    int deleteByOrderAndAccidentVehicleIds(@Param("orderId") Long orderId,
                                           @Param("accidentVehicleIds") List<Long> accidentVehicleIds);

    /** 历史工单无事故车记录时，只清理本救援车提交的现场行（accident_vehicle_id 为空）。 */
    @Delete("DELETE FROM dispatch_scene_vehicle WHERE dispatch_order_id = #{orderId} " +
            "AND assignment_id = #{assignmentId} AND accident_vehicle_id IS NULL")
    int deleteLegacyByOrderAndAssignment(@Param("orderId") Long orderId,
                                         @Param("assignmentId") Long assignmentId);

    @Select("SELECT COUNT(1) FROM dispatch_scene_vehicle "
            + "WHERE dispatch_order_id = #{orderId} AND accident_vehicle_id = #{accidentVehicleId}")
    int countByOrderAndAccidentVehicle(@Param("orderId") Long orderId,
                                       @Param("accidentVehicleId") Long accidentVehicleId);

    @Insert("INSERT INTO dispatch_scene_vehicle (dispatch_order_id, assignment_id, accident_vehicle_id, plate_no, " +
            "vehicle_type, damage_desc, sort_order) VALUES (#{dispatchOrderId}, #{assignmentId}, #{accidentVehicleId}, " +
            "#{plateNo}, #{vehicleType}, #{damageDesc}, #{sortOrder})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DispatchSceneVehicle row);
}
