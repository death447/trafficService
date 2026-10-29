package com.example.backend.mapper;

import com.example.backend.entity.OperLogSummary;
import com.example.backend.entity.SysOperLog;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysOperLogMapper {

    @Insert("INSERT INTO sys_oper_log (module, action, biz_type, biz_id, biz_no, operator_id, operator_name, "
            + "operator_real_name, operator_type, request_method, request_url, class_method, request_params, "
            + "response_body, status, error_msg, cost_ms, client_ip, user_agent) VALUES (#{module}, #{action}, "
            + "#{bizType}, #{bizId}, #{bizNo}, #{operatorId}, #{operatorName}, #{operatorRealName}, #{operatorType}, "
            + "#{requestMethod}, #{requestUrl}, #{classMethod}, #{requestParams}, #{responseBody}, #{status}, "
            + "#{errorMsg}, #{costMs}, #{clientIp}, #{userAgent})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SysOperLog row);

    @Select("<script>" +
            "SELECT COUNT(*) FROM sys_oper_log WHERE 1 = 1" +
            "<if test='module != null and module != \"\"'> AND module = #{module}</if>" +
            "<if test='action != null and action != \"\"'> AND action LIKE CONCAT('%', #{action}, '%')</if>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            " AND (operator_name LIKE CONCAT('%', #{keyword}, '%')" +
            " OR operator_real_name LIKE CONCAT('%', #{keyword}, '%'))</if>" +
            "<if test='bizNo != null and bizNo != \"\"'> AND biz_no LIKE CONCAT('%', #{bizNo}, '%')</if>" +
            "<if test='status != null'> AND status = #{status}</if>" +
            "<if test='from != null'> AND create_time &gt;= #{from}</if>" +
            "<if test='to != null'> AND create_time &lt; #{to}</if>" +
            "</script>")
    long count(@Param("module") String module,
              @Param("action") String action,
              @Param("keyword") String keyword,
              @Param("bizNo") String bizNo,
              @Param("status") Integer status,
              @Param("from") LocalDateTime from,
              @Param("to") LocalDateTime to);

    @Select("<script>" +
            "SELECT id, module, action, biz_type, biz_id, biz_no, operator_id, operator_name, operator_real_name, " +
            "operator_type, request_method, request_url, status, error_msg, cost_ms, client_ip, create_time " +
            "FROM sys_oper_log WHERE 1 = 1" +
            "<if test='module != null and module != \"\"'> AND module = #{module}</if>" +
            "<if test='action != null and action != \"\"'> AND action LIKE CONCAT('%', #{action}, '%')</if>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            " AND (operator_name LIKE CONCAT('%', #{keyword}, '%')" +
            " OR operator_real_name LIKE CONCAT('%', #{keyword}, '%'))</if>" +
            "<if test='bizNo != null and bizNo != \"\"'> AND biz_no LIKE CONCAT('%', #{bizNo}, '%')</if>" +
            "<if test='status != null'> AND status = #{status}</if>" +
            "<if test='from != null'> AND create_time &gt;= #{from}</if>" +
            "<if test='to != null'> AND create_time &lt; #{to}</if>" +
            " ORDER BY id DESC LIMIT #{offset}, #{size}" +
            "</script>")
    List<OperLogSummary> selectPage(@Param("module") String module,
                                    @Param("action") String action,
                                    @Param("keyword") String keyword,
                                    @Param("bizNo") String bizNo,
                                    @Param("status") Integer status,
                                    @Param("from") LocalDateTime from,
                                    @Param("to") LocalDateTime to,
                                    @Param("offset") int offset,
                                    @Param("size") int size);

    @Select("SELECT * FROM sys_oper_log WHERE id = #{id}")
    SysOperLog findById(Long id);

    @Select("SELECT DISTINCT module FROM sys_oper_log WHERE module IS NOT NULL AND module != '' ORDER BY module")
    List<String> distinctModules();

    @Select("<script>" +
            "SELECT DISTINCT action FROM sys_oper_log WHERE action IS NOT NULL AND action != ''" +
            "<if test='module != null and module != \"\"'> AND module = #{module}</if>" +
            " ORDER BY action" +
            "</script>")
    List<String> distinctActions(@Param("module") String module);
}
