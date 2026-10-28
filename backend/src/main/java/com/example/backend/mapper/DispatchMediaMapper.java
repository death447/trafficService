package com.example.backend.mapper;

import com.example.backend.entity.DispatchMedia;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DispatchMediaMapper {

    @Insert("INSERT INTO dispatch_media (dispatch_order_id, assignment_id, accident_vehicle_id, biz_type, file_path, sort_order, uploaded_by) " +
            "VALUES (#{dispatchOrderId}, #{assignmentId}, #{accidentVehicleId}, #{bizType}, #{filePath}, #{sortOrder}, #{uploadedBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DispatchMedia media);

    @Select("SELECT * FROM dispatch_media WHERE dispatch_order_id = #{dispatchOrderId} ORDER BY sort_order, id")
    List<DispatchMedia> findByOrderId(Long dispatchOrderId);

    @Select("SELECT * FROM dispatch_media WHERE assignment_id = #{assignmentId} ORDER BY sort_order, id")
    List<DispatchMedia> findByAssignmentId(Long assignmentId);

    @Select("SELECT * FROM dispatch_media WHERE dispatch_order_id = #{dispatchOrderId} AND biz_type = #{bizType} ORDER BY sort_order, id")
    List<DispatchMedia> findByOrderIdAndBizType(@Param("dispatchOrderId") Long dispatchOrderId,
                                                 @Param("bizType") String bizType);

    @Select("SELECT * FROM dispatch_media WHERE id = #{id}")
    DispatchMedia findById(Long id);

    @Select("SELECT COUNT(1) FROM dispatch_media WHERE dispatch_order_id = #{orderId} "
            + "AND accident_vehicle_id = #{accidentVehicleId} AND biz_type = 'DAMAGE'")
    int countDamageByOrderAndAccidentVehicle(@Param("orderId") Long orderId,
                                             @Param("accidentVehicleId") Long accidentVehicleId);

    @Delete("DELETE FROM dispatch_media WHERE id = #{id}")
    int deleteById(Long id);
}
