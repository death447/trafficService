package com.example.backend.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface RoleDetainDeptMapper {

    /** 用户是否还有未限制部门的角色。有则查看全部车辆。 */
    @Select("SELECT COUNT(*) FROM user_role ur " +
            "WHERE ur.user_id = #{userId} " +
            "AND NOT EXISTS (SELECT 1 FROM role_detain_dept d WHERE d.role_id = ur.role_id)")
    int countUnscopedRoles(@Param("userId") Long userId);

    @Select("SELECT d.dept_name FROM role_detain_dept d " +
            "JOIN user_role ur ON ur.role_id = d.role_id " +
            "WHERE ur.user_id = #{userId} ORDER BY d.dept_name")
    List<String> findDeptNamesByUserId(@Param("userId") Long userId);
}
