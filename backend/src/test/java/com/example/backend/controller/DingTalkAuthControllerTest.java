package com.example.backend.controller;

import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.config.SecurityConfig;
import com.example.backend.dto.DingTalkClientConfigResponse;
import com.example.backend.dto.LoginResponse;
import com.example.backend.exception.DingTalkNotBoundException;
import com.example.backend.security.CustomUserDetailsService;
import com.example.backend.security.JwtAuthenticationFilter;
import com.example.backend.security.JwtTokenProvider;
import com.example.backend.service.DingTalkAuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = DingTalkAuthController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class DingTalkAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DingTalkAuthService dingTalkAuthService;
    @MockBean
    private JwtTokenProvider tokenProvider;
    @MockBean
    private CustomUserDetailsService userDetailsService;
    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void passThroughJwtFilter() throws Exception {
        doAnswer(invocation -> {
            ServletRequest request = invocation.getArgument(0);
            ServletResponse response = invocation.getArgument(1);
            FilterChain chain = invocation.getArgument(2);
            chain.doFilter(request, response);
            return null;
        }).when(jwtAuthenticationFilter).doFilter(any(), any(), any());
    }

    @Test
    void login_unbound_returns40401() throws Exception {
        when(dingTalkAuthService.login("orphan-code"))
                .thenThrow(new DingTalkNotBoundException("未绑定钉钉账号"));

        mockMvc.perform(post("/api/auth/dingtalk/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"authCode\":\"orphan-code\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40401))
                .andExpect(jsonPath("$.message").value("未绑定钉钉账号"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void login_bound_returnsToken() throws Exception {
        when(dingTalkAuthService.login("ok-code"))
                .thenReturn(LoginResponse.builder().token("jwt").userId(1L).username("alice").build());

        mockMvc.perform(post("/api/auth/dingtalk/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"authCode\":\"ok-code\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").value("jwt"));
    }

    @Test
    void clientConfig_permitAllWithoutAuth() throws Exception {
        when(dingTalkAuthService.clientConfig())
                .thenReturn(DingTalkClientConfigResponse.builder()
                        .enabled(true)
                        .corpId("corp")
                        .clientId("appkey")
                        .agentId("agent")
                        .build());

        mockMvc.perform(get("/api/auth/dingtalk/client-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.clientId").value("appkey"))
                .andExpect(jsonPath("$.data.enabled").value(true));
    }

    @Test
    void jsapiConfig_permitAllWithoutAuth() throws Exception {
        when(dingTalkAuthService.jsapiConfig(anyString()))
                .thenReturn(com.example.backend.dto.DingTalkJsapiConfigResponse.builder()
                        .agentId("a")
                        .corpId("c")
                        .timeStamp("1")
                        .nonceStr("n")
                        .signature("sig")
                        .type(0)
                        .build());

        mockMvc.perform(get("/api/auth/dingtalk/jsapi-config").param("url", "https://ex.com/h5#/x"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.signature").value("sig"))
                .andExpect(jsonPath("$.data.type").value(0));
    }

    @Test
    void bind_permitAllWithoutAuth() throws Exception {
        when(dingTalkAuthService.bind("c", "u", "p"))
                .thenReturn(LoginResponse.builder().token("t").userId(2L).username("u").build());

        mockMvc.perform(post("/api/auth/dingtalk/bind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"authCode\":\"c\",\"username\":\"u\",\"password\":\"p\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").value("t"));
    }

    @Test
    void bind_wrongPassword_returns401LikeLogin() throws Exception {
        when(dingTalkAuthService.bind("c", "u", "wrong"))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/auth/dingtalk/bind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"authCode\":\"c\",\"username\":\"u\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("用户名或密码错误"));
    }

    @Test
    void unbind_requiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/auth/dingtalk/unbind"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }
}
