package com.example.backend.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记需要写入操作日志的控制器方法（约定只标写操作）。
 *
 * <p>记录内容由 {@code OperationLogAspect} 统一采集：操作人、请求信息、入参、响应体、
 * 结果、耗时、客户端 IP；入参与响应中的密码类字段会被脱敏。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {

    /** 模块名，如「派单管理」。 */
    String module();

    /** 操作名，如「派单」。 */
    String action();

    /** 业务类型，如 {@code dispatch_order}；关联工单号时使用。 */
    String bizType() default "";

    /** 业务单号/主键的 SpEL 表达式，如 {@code "#id"}。 */
    String bizNo() default "";

    /** 无登录态时（如登录接口）从入参取操作人的 SpEL 表达式，如 {@code "#request.username"}。 */
    String operatorName() default "";
}
