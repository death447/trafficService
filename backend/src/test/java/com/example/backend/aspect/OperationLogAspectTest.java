package com.example.backend.aspect;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.Result;
import com.example.backend.dto.LoginRequest;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.entity.SysOperLog;
import com.example.backend.entity.User;
import com.example.backend.mapper.DispatchOrderMapper;
import com.example.backend.mapper.SysOperLogMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.CustomUserDetails;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OperationLogAspectTest {

    static class DemoController {
        @OperationLog(module = "派单管理", action = "派单", bizType = "dispatch_order", bizNo = "#id")
        public Result<DispatchOrder> assign(Long id) {
            return null;
        }

        @OperationLog(module = "认证", action = "登录", operatorName = "#request.username")
        public Result<Void> login(LoginRequest request) {
            return Result.success(null);
        }

        @OperationLog(module = "救援执行", action = "认领事故车", bizType = "dispatch_order", bizNo = "#orderId")
        public Result<Void> claim(Long orderId, Long accidentVehicleId) {
            return Result.success(null);
        }
    }

    private SysOperLogMapper operLogMapper;
    private UserMapper userMapper;
    private DispatchOrderMapper dispatchOrderMapper;
    private OperationLogAspect aspect;

    @BeforeEach
    void setUp() {
        operLogMapper = mock(SysOperLogMapper.class);
        userMapper = mock(UserMapper.class);
        dispatchOrderMapper = mock(DispatchOrderMapper.class);
        aspect = new OperationLogAspect();
        ReflectionTestUtils.setField(aspect, "operLogMapper", operLogMapper);
        ReflectionTestUtils.setField(aspect, "userMapper", userMapper);
        ReflectionTestUtils.setField(aspect, "dispatchOrderMapper", dispatchOrderMapper);
        ReflectionTestUtils.setField(aspect, "sanitizer", new LogPayloadSanitizer(new ObjectMapper()));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/dispatch/19/assign");
        request.setRemoteAddr("10.1.2.3");
        request.addHeader("User-Agent", "JUnit");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        CustomUserDetails principal = new CustomUserDetails(1L, "admin", "x", true, List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    private OperationLog annotation(String methodName, Class<?>... argTypes) throws NoSuchMethodException {
        Method method = DemoController.class.getMethod(methodName, argTypes);
        return method.getAnnotation(OperationLog.class);
    }

    private ProceedingJoinPoint joinPoint(String methodName, Object[] args, Class<?>... argTypes)
            throws NoSuchMethodException {
        Method method = DemoController.class.getMethod(methodName, argTypes);
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(method);
        when(signature.getName()).thenReturn(method.getName());
        when(signature.getDeclaringType()).thenReturn(DemoController.class);
        when(joinPoint.getArgs()).thenReturn(args);
        return joinPoint;
    }

    private DispatchOrder order() {
        DispatchOrder order = new DispatchOrder();
        order.setId(19L);
        order.setOrderNo("RO202610280002");
        return order;
    }

    @Test
    void recordsSuccessfulOperation() throws Throwable {
        User user = new User();
        user.setRealName("系统管理员");
        when(userMapper.findById(1L)).thenReturn(user);

        ProceedingJoinPoint joinPoint = joinPoint("assign", new Object[]{19L}, Long.class);
        Result<DispatchOrder> businessResult = Result.success(order());
        when(joinPoint.proceed()).thenReturn(businessResult);

        Object returned = aspect.around(joinPoint, annotation("assign", Long.class));

        assertSame(businessResult, returned);
        ArgumentCaptor<SysOperLog> captor = ArgumentCaptor.forClass(SysOperLog.class);
        verify(operLogMapper).insert(captor.capture());
        SysOperLog row = captor.getValue();

        assertEquals("派单管理", row.getModule());
        assertEquals("派单", row.getAction());
        assertEquals("dispatch_order", row.getBizType());
        assertEquals(19L, row.getBizId());
        assertEquals("RO202610280002", row.getBizNo());
        assertEquals(1L, row.getOperatorId());
        assertEquals("admin", row.getOperatorName());
        assertEquals("系统管理员", row.getOperatorRealName());
        assertEquals("PC", row.getOperatorType());
        assertEquals("POST", row.getRequestMethod());
        assertEquals("/api/dispatch/19/assign", row.getRequestUrl());
        assertEquals("DemoController#assign", row.getClassMethod());
        assertEquals(1, row.getStatus());
        assertNull(row.getErrorMsg());
        assertEquals("10.1.2.3", row.getClientIp());
        assertEquals("JUnit", row.getUserAgent());
        assertNotNull(row.getCostMs());
        assertTrue(row.getRequestParams().contains("19"));
        assertTrue(row.getResponseBody().contains("RO202610280002"));
    }

    @Test
    void recordsFailedResult() throws Throwable {
        ProceedingJoinPoint joinPoint = joinPoint("assign", new Object[]{19L}, Long.class);
        when(joinPoint.proceed()).thenReturn(Result.<DispatchOrder>error("工单已中止"));

        aspect.around(joinPoint, annotation("assign", Long.class));

        ArgumentCaptor<SysOperLog> captor = ArgumentCaptor.forClass(SysOperLog.class);
        verify(operLogMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getStatus());
        assertEquals("工单已中止", captor.getValue().getErrorMsg());
    }

    @Test
    void recordsExceptionAndRethrows() throws Throwable {
        ProceedingJoinPoint joinPoint = joinPoint("assign", new Object[]{19L}, Long.class);
        when(joinPoint.proceed()).thenThrow(new IllegalStateException("服务异常"));

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> aspect.around(joinPoint, annotation("assign", Long.class)));

        assertEquals("服务异常", thrown.getMessage());
        ArgumentCaptor<SysOperLog> captor = ArgumentCaptor.forClass(SysOperLog.class);
        verify(operLogMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getStatus());
        assertEquals("服务异常", captor.getValue().getErrorMsg());
    }

    @Test
    void insertFailureDoesNotBreakBusiness() throws Throwable {
        ProceedingJoinPoint joinPoint = joinPoint("assign", new Object[]{19L}, Long.class);
        Result<DispatchOrder> businessResult = Result.success(order());
        when(joinPoint.proceed()).thenReturn(businessResult);
        when(operLogMapper.insert(any())).thenThrow(new RuntimeException("db down"));

        Object returned = aspect.around(joinPoint, annotation("assign", Long.class));

        assertSame(businessResult, returned);
    }

    @Test
    void resolvesOrderNoByIdWhenResultHasNoOrder() throws Throwable {
        ProceedingJoinPoint joinPoint = joinPoint("claim", new Object[]{19L, 7L}, Long.class, Long.class);
        when(joinPoint.proceed()).thenReturn(Result.success(null));
        when(dispatchOrderMapper.findById(19L)).thenReturn(order());

        aspect.around(joinPoint, annotation("claim", Long.class, Long.class));

        ArgumentCaptor<SysOperLog> captor = ArgumentCaptor.forClass(SysOperLog.class);
        verify(operLogMapper).insert(captor.capture());
        assertEquals(19L, captor.getValue().getBizId());
        assertEquals("RO202610280002", captor.getValue().getBizNo());
        assertEquals("救援执行", captor.getValue().getModule());
    }

    @Test
    void marksMobileOperatorType() throws Throwable {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/api/mobile/rescuer/tasks/19/accept");
        request.setRemoteAddr("10.9.9.9");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        ProceedingJoinPoint joinPoint = joinPoint("assign", new Object[]{19L}, Long.class);
        when(joinPoint.proceed()).thenReturn(Result.success(order()));

        aspect.around(joinPoint, annotation("assign", Long.class));

        ArgumentCaptor<SysOperLog> captor = ArgumentCaptor.forClass(SysOperLog.class);
        verify(operLogMapper).insert(captor.capture());
        assertEquals("MOBILE", captor.getValue().getOperatorType());
        assertEquals("10.9.9.9", captor.getValue().getClientIp());
    }

    @Test
    void fallsBackToExpressionWhenNotLoggedIn() throws Throwable {
        SecurityContextHolder.clearContext();
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("123456");

        ProceedingJoinPoint joinPoint = joinPoint("login", new Object[]{request}, LoginRequest.class);
        when(joinPoint.proceed()).thenReturn(Result.success(null));

        aspect.around(joinPoint, annotation("login", LoginRequest.class));

        ArgumentCaptor<SysOperLog> captor = ArgumentCaptor.forClass(SysOperLog.class);
        verify(operLogMapper).insert(captor.capture());
        SysOperLog row = captor.getValue();
        assertEquals("认证", row.getModule());
        assertEquals("admin", row.getOperatorName());
        assertNull(row.getOperatorId());
        assertFalse(row.getRequestParams().contains("123456"));
        assertTrue(row.getRequestParams().contains("***"));
    }

    @Test
    void usesForwardedIpWhenPresent() throws Throwable {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/dispatch/19/assign");
        request.addHeader("X-Forwarded-For", "203.0.113.9, 10.0.0.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        ProceedingJoinPoint joinPoint = joinPoint("assign", new Object[]{19L}, Long.class);
        when(joinPoint.proceed()).thenReturn(Result.success(order()));

        aspect.around(joinPoint, annotation("assign", Long.class));

        ArgumentCaptor<SysOperLog> captor = ArgumentCaptor.forClass(SysOperLog.class);
        verify(operLogMapper).insert(captor.capture());
        assertEquals("203.0.113.9", captor.getValue().getClientIp());
    }
}
