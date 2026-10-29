package com.example.backend.aspect;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.Result;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.entity.SysOperLog;
import com.example.backend.entity.User;
import com.example.backend.mapper.DispatchOrderMapper;
import com.example.backend.mapper.SysOperLogMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 采集被 {@link OperationLog} 标注的控制器方法的执行信息，写入 sys_oper_log。
 *
 * <p>日志写入与业务完全隔离：序列化或入库失败只打 warn，不改变接口返回值。</p>
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);

    static final int MAX_PARAMS_LENGTH = 8000;
    static final int MAX_RESPONSE_LENGTH = 20000;
    static final int MAX_URL_LENGTH = 300;
    static final int MAX_METHOD_LENGTH = 200;
    static final int MAX_BIZ_NO_LENGTH = 64;
    static final int MAX_IP_LENGTH = 64;
    static final int MAX_UA_LENGTH = 500;
    static final int MAX_ERROR_LENGTH = 1000;

    private static final String BIZ_DISPATCH_ORDER = "dispatch_order";
    private static final String MOBILE_URI_SEGMENT = "/api/mobile/";
    private static final Pattern NUMERIC = Pattern.compile("\\d+");

    @Autowired
    private SysOperLogMapper operLogMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private DispatchOrderMapper dispatchOrderMapper;

    @Autowired
    private LogPayloadSanitizer sanitizer;

    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final DefaultParameterNameDiscoverer parameterNameDiscoverer =
            new DefaultParameterNameDiscoverer();

    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint joinPoint, OperationLog operationLog) throws Throwable {
        long startNanos = System.nanoTime();
        HttpServletRequest request = currentRequest();
        Operator operator = resolveOperator(operationLog, joinPoint);
        String operatorType = resolveOperatorType(request);
        String clientIp = resolveClientIp(request);
        String userAgent = LogPayloadSanitizer.truncate(
                request == null ? null : request.getHeader("User-Agent"), MAX_UA_LENGTH);

        Object result = null;
        Throwable error = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable throwable) {
            error = throwable;
            throw throwable;
        } finally {
            int costMs = (int) ((System.nanoTime() - startNanos) / 1_000_000L);
            try {
                persist(joinPoint, operationLog, operator, operatorType, clientIp, userAgent,
                        request, result, error, costMs);
            } catch (Exception persistError) {
                log.warn("操作日志写入失败：{}，原因：{}",
                        describe(joinPoint), persistError.getMessage());
            }
        }
    }

    private void persist(ProceedingJoinPoint joinPoint, OperationLog operationLog, Operator operator,
                         String operatorType, String clientIp, String userAgent,
                         HttpServletRequest request, Object result, Throwable error, int costMs) {
        SysOperLog row = new SysOperLog();
        row.setModule(operationLog.module());
        row.setAction(operationLog.action());
        row.setOperatorId(operator.id());
        row.setOperatorName(operator.username());
        row.setOperatorRealName(operator.realName());
        row.setOperatorType(operatorType);
        row.setRequestMethod(request == null ? null : request.getMethod());
        row.setRequestUrl(LogPayloadSanitizer.truncate(
                request == null ? null : request.getRequestURI(), MAX_URL_LENGTH));
        row.setClassMethod(LogPayloadSanitizer.truncate(describe(joinPoint), MAX_METHOD_LENGTH));
        row.setRequestParams(sanitizer.sanitize(collectArgs(joinPoint), MAX_PARAMS_LENGTH));
        row.setResponseBody(sanitizer.sanitize(result, MAX_RESPONSE_LENGTH));
        row.setCostMs(costMs);
        row.setClientIp(clientIp);
        row.setUserAgent(userAgent);

        if (error != null) {
            row.setStatus(0);
            row.setErrorMsg(LogPayloadSanitizer.truncate(
                    error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName(),
                    MAX_ERROR_LENGTH));
        } else if (result instanceof Result<?> apiResult
                && (apiResult.getCode() == null || apiResult.getCode() != 200)) {
            row.setStatus(0);
            row.setErrorMsg(LogPayloadSanitizer.truncate(apiResult.getMessage(), MAX_ERROR_LENGTH));
        } else {
            row.setStatus(1);
        }

        applyBiz(operationLog, joinPoint, result, row);
        operLogMapper.insert(row);
    }

    /** 解析业务类型对应的业务主键/单号：工单优先取响应里的 orderNo，其次按 id 回查。 */
    private void applyBiz(OperationLog operationLog, ProceedingJoinPoint joinPoint,
                          Object result, SysOperLog row) {
        String bizType = operationLog.bizType() == null || operationLog.bizType().isBlank()
                ? null : operationLog.bizType().trim();
        row.setBizType(bizType);

        Object expressionValue = evaluate(operationLog.bizNo(), joinPoint, result);
        Long bizId = parseLong(expressionValue);
        String bizNo = null;

        if (BIZ_DISPATCH_ORDER.equals(bizType)) {
            DispatchOrder fromResult = extractDispatchOrder(result);
            if (fromResult != null) {
                if (fromResult.getId() != null) {
                    bizId = fromResult.getId();
                }
                bizNo = fromResult.getOrderNo();
            }
            if (bizNo == null && bizId != null) {
                DispatchOrder found = dispatchOrderMapper.findById(bizId);
                if (found != null) {
                    bizNo = found.getOrderNo();
                }
            }
        } else if (expressionValue != null && bizId == null) {
            bizNo = String.valueOf(expressionValue);
        }

        row.setBizId(bizId);
        row.setBizNo(LogPayloadSanitizer.truncate(bizNo, MAX_BIZ_NO_LENGTH));
    }

    private Map<String, Object> collectArgs(ProceedingJoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String[] names = parameterNameDiscoverer.getParameterNames(signature.getMethod());
        Object[] args = joinPoint.getArgs();
        Map<String, Object> params = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (LogPayloadSanitizer.isIgnored(arg)) {
                continue;
            }
            String key = names != null && i < names.length ? names[i] : "arg" + i;
            params.put(key, sanitizer.toLoggable(arg));
        }
        return params;
    }

    private Operator resolveOperator(OperationLog operationLog, ProceedingJoinPoint joinPoint) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails principal) {
            return new Operator(principal.getId(), principal.getUsername(), lookupRealName(principal.getId()));
        }
        Object fromExpression = evaluate(operationLog.operatorName(), joinPoint, null);
        if (fromExpression != null) {
            return new Operator(null, String.valueOf(fromExpression), null);
        }
        return new Operator(null, null, null);
    }

    private String lookupRealName(Long userId) {
        try {
            User user = userMapper.findById(userId);
            return user == null ? null : user.getRealName();
        } catch (Exception e) {
            return null;
        }
    }

    private Object evaluate(String expression, ProceedingJoinPoint joinPoint, Object result) {
        if (expression == null || expression.isBlank()) {
            return null;
        }
        try {
            StandardEvaluationContext context = new StandardEvaluationContext();
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            String[] names = parameterNameDiscoverer.getParameterNames(signature.getMethod());
            Object[] args = joinPoint.getArgs();
            for (int i = 0; i < args.length; i++) {
                context.setVariable("p" + i, args[i]);
                if (names != null && i < names.length) {
                    context.setVariable(names[i], args[i]);
                }
            }
            context.setVariable("result", result);
            return expressionParser.parseExpression(expression).getValue(context);
        } catch (Exception e) {
            log.debug("操作日志 SpEL 解析失败：{}", expression, e);
            return null;
        }
    }

    private DispatchOrder extractDispatchOrder(Object result) {
        if (result instanceof DispatchOrder order) {
            return order;
        }
        if (result instanceof Result<?> apiResult && apiResult.getData() instanceof DispatchOrder order) {
            return order;
        }
        return null;
    }

    private Long parseLong(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (!NUMERIC.matcher(text).matches()) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String resolveOperatorType(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String uri = request.getRequestURI();
        return uri != null && uri.contains(MOBILE_URI_SEGMENT) ? "MOBILE" : "PC";
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            if (!first.isEmpty()) {
                return LogPayloadSanitizer.truncate(first, MAX_IP_LENGTH);
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return LogPayloadSanitizer.truncate(realIp.trim(), MAX_IP_LENGTH);
        }
        return LogPayloadSanitizer.truncate(request.getRemoteAddr(), MAX_IP_LENGTH);
    }

    private HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes instanceof ServletRequestAttributes servletAttributes
                ? servletAttributes.getRequest() : null;
    }

    private String describe(ProceedingJoinPoint joinPoint) {
        return joinPoint.getSignature().getDeclaringType().getSimpleName()
                + "#" + joinPoint.getSignature().getName();
    }

    private record Operator(Long id, String username, String realName) {
    }
}
