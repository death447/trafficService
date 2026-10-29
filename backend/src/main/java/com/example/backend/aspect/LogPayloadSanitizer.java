package com.example.backend.aspect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 操作日志内容的纯函数工具：跳过无关参数、文件参数降级为元信息、敏感字段脱敏、超长截断。
 * 不依赖请求上下文，便于单元测试。
 */
@Component
public class LogPayloadSanitizer {

    public static final String MASK = "***";
    public static final String UNSERIALIZABLE = "[unserializable]";
    public static final String TRUNCATED_SUFFIX = "...(truncated)";

    private static final Pattern SENSITIVE_KEY =
            Pattern.compile("(?i)(password|passwd|pwd|token|secret|credential)");

    private final ObjectMapper objectMapper;

    public LogPayloadSanitizer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 容器注入的参数无需记录（请求/响应对象、校验结果）。 */
    public static boolean isIgnored(Object arg) {
        return arg instanceof ServletRequest
                || arg instanceof ServletResponse
                || arg instanceof BindingResult;
    }

    /** 文件参数只保留文件名与大小，避免把二进制写进日志。 */
    public Object toLoggable(Object arg) {
        if (arg instanceof MultipartFile file) {
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("fileName", file.getOriginalFilename());
            meta.put("size", file.getSize());
            return meta;
        }
        if (arg instanceof MultipartFile[] files) {
            List<Object> list = new ArrayList<>();
            Arrays.stream(files).forEach(file -> list.add(toLoggable(file)));
            return list;
        }
        if (arg instanceof byte[]) {
            return "[binary]";
        }
        return arg;
    }

    /** 序列化 + 脱敏 + 截断。序列化失败时返回占位符，绝不影响业务。 */
    public String sanitize(Object value, int maxLength) {
        if (value == null) {
            return null;
        }
        try {
            JsonNode node = objectMapper.valueToTree(value);
            mask(node);
            return truncate(objectMapper.writeValueAsString(node), maxLength);
        } catch (Exception e) {
            return truncate(UNSERIALIZABLE, maxLength);
        }
    }

    public static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + TRUNCATED_SUFFIX;
    }

    private void mask(JsonNode node) {
        if (node instanceof ObjectNode object) {
            List<String> names = new ArrayList<>();
            object.fieldNames().forEachRemaining(names::add);
            for (String name : names) {
                if (SENSITIVE_KEY.matcher(name).find()) {
                    object.put(name, MASK);
                } else {
                    mask(object.get(name));
                }
            }
        } else if (node instanceof ArrayNode array) {
            array.forEach(this::mask);
        }
    }
}
