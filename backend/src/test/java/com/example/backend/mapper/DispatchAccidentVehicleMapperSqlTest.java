package com.example.backend.mapper;

import java.lang.reflect.Method;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SQL 谓词的回归守卫：本仓库没有 mapper/DB 测试基础设施（无 @MybatisTest、无 H2），
 * 而 forceAssign 的 WHERE 条件是「调度员能否指定待认领车辆」的唯一实现点，
 * 因此退化为对注解文本的断言——改动谓词必须显式改这个测试。
 */
class DispatchAccidentVehicleMapperSqlTest {

    private String sqlOf(Method m) {
        return String.join(" ", m.getAnnotation(Update.class).value()).replaceAll("\\s+", " ");
    }

    @Test
    void forceAssignAcceptsPendingAndHandlingOnly() throws Exception {
        String sql = sqlOf(DispatchAccidentVehicleMapper.class
                .getMethod("forceAssign", Long.class, Long.class, Long.class));
        String where = sql.substring(sql.indexOf("WHERE"));

        assertTrue(where.contains("handle_status IN ('PENDING', 'HANDLING')"),
                "forceAssign 的 WHERE 必须接受 PENDING（调度员指定待认领车）与 HANDLING（改派）：" + where);
        assertFalse(where.contains("handle_status = 'HANDLING'"),
                "forceAssign 的 WHERE 不能退回只接受 HANDLING，否则 PC 端「指定」永远失败：" + where);
        assertFalse(where.contains("DONE"),
                "forceAssign 必须挡住终态 DONE：" + where);
    }

    @Test
    void forceReleaseStaysHandlingOnly() throws Exception {
        String sql = sqlOf(DispatchAccidentVehicleMapper.class
                .getMethod("forceRelease", Long.class, Long.class, String.class));

        assertTrue(sql.contains("handle_status = 'HANDLING'"),
                "forceRelease 只应在处理中可释放：" + sql);
    }
}
