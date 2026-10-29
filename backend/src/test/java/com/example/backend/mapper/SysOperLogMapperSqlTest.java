package com.example.backend.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.scripting.xmltags.XMLLanguageDriver;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 回归守卫：MyBatis 会把 {@code <script>} 注解里的 SQL 当 XML 解析，
 * 文本中的 {@code <>}、裸 {@code <} 会让应用启动失败（本次 {@code <> ''} 就踩过）。
 * 这里不连库，只校验每个注解 SQL 能被解析。
 */
class SysOperLogMapperSqlTest {

    private final XMLLanguageDriver driver = new XMLLanguageDriver();
    private final Configuration configuration = new Configuration();

    @Test
    void allSelectScriptsAreWellFormedXml() {
        for (Method method : SysOperLogMapper.class.getDeclaredMethods()) {
            Select select = method.getAnnotation(Select.class);
            if (select == null) {
                continue;
            }
            String sql = String.join(" ", select.value());
            assertDoesNotThrow(() -> driver.createSqlSource(configuration, sql, Object.class),
                    () -> "Select 注解必须是合法 XML：" + method.getName() + " -> " + sql);
        }
    }

    @Test
    void allInsertStatementsAreParsable() {
        for (Method method : SysOperLogMapper.class.getDeclaredMethods()) {
            Insert insert = method.getAnnotation(Insert.class);
            if (insert == null) {
                continue;
            }
            String sql = String.join(" ", insert.value());
            assertDoesNotThrow(() -> driver.createSqlSource(configuration, sql, Object.class),
                    () -> "Insert 注解必须可解析：" + method.getName());
        }
    }
}
