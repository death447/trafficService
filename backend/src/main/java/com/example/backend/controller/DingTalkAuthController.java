package com.example.backend.controller;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.Result;
import com.example.backend.dto.DingTalkBindRequest;
import com.example.backend.dto.DingTalkClientConfigResponse;
import com.example.backend.dto.DingTalkJsapiConfigResponse;
import com.example.backend.dto.DingTalkLoginRequest;
import com.example.backend.dto.LoginResponse;
import com.example.backend.exception.DingTalkNotBoundException;
import com.example.backend.security.CustomUserDetails;
import com.example.backend.service.DingTalkAuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/dingtalk")
public class DingTalkAuthController {

    @Autowired
    private DingTalkAuthService dingTalkAuthService;

    @GetMapping("/client-config")
    public Result<DingTalkClientConfigResponse> clientConfig() {
        return Result.success(dingTalkAuthService.clientConfig());
    }

    @GetMapping("/jsapi-config")
    public Result<DingTalkJsapiConfigResponse> jsapiConfig(@RequestParam String url) {
        try {
            return Result.success(dingTalkAuthService.jsapiConfig(url));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/login")
    @OperationLog(module = "认证", action = "钉钉免登")
    public Result<LoginResponse> login(@Valid @RequestBody DingTalkLoginRequest req) {
        try {
            return Result.success(dingTalkAuthService.login(req.getAuthCode()));
        } catch (DingTalkNotBoundException e) {
            return Result.error(40401, e.getMessage());
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/bind")
    @OperationLog(module = "认证", action = "钉钉绑定", operatorName = "#request.username")
    public Result<LoginResponse> bind(@Valid @RequestBody DingTalkBindRequest request) {
        try {
            return Result.success(dingTalkAuthService.bind(
                    request.getAuthCode(), request.getUsername(), request.getPassword()));
        } catch (AuthenticationException e) {
            // Same contract as AuthController.login → GlobalExceptionHandler (HTTP 401)
            throw e;
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/unbind")
    @OperationLog(module = "认证", action = "解除钉钉绑定")
    public Result<Void> unbind() {
        try {
            dingTalkAuthService.unbind(currentUserId());
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    private Long currentUserId() {
        CustomUserDetails principal =
                (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal.getId();
    }
}
