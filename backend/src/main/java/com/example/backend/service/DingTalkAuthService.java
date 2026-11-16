package com.example.backend.service;

import com.example.backend.config.DingTalkProperties;
import com.example.backend.dingtalk.DingTalkClient;
import com.example.backend.dingtalk.DingTalkJsapiSign;
import com.example.backend.dto.DingTalkClientConfigResponse;
import com.example.backend.dto.DingTalkJsapiConfigResponse;
import com.example.backend.dto.LoginResponse;
import com.example.backend.entity.User;
import com.example.backend.exception.DingTalkNotBoundException;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.CustomUserDetails;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class DingTalkAuthService {

    @Autowired
    private DingTalkProperties properties;
    @Autowired
    private DingTalkClient dingTalkClient;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private AuthService authService;
    @Autowired
    private AuthenticationManager authenticationManager;

    public DingTalkClientConfigResponse clientConfig() {
        return DingTalkClientConfigResponse.builder()
                .enabled(properties.isEnabled())
                .corpId(nullToEmpty(properties.getCorpId()))
                .clientId(nullToEmpty(properties.getAppKey()))
                .agentId(nullToEmpty(properties.getAgentId()))
                .build();
    }

    public DingTalkJsapiConfigResponse jsapiConfig(String url) {
        ensureEnabled();
        String normalized = DingTalkJsapiSign.normalizeUrl(url);
        String ticket = dingTalkClient.getJsapiTicket();
        String nonceStr = UUID.randomUUID().toString().replace("-", "");
        String timeStamp = String.valueOf(System.currentTimeMillis() / 1000);
        String signature = DingTalkJsapiSign.sign(ticket, nonceStr, timeStamp, normalized);
        return DingTalkJsapiConfigResponse.builder()
                .agentId(nullToEmpty(properties.getAgentId()))
                .corpId(nullToEmpty(properties.getCorpId()))
                .timeStamp(timeStamp)
                .nonceStr(nonceStr)
                .signature(signature)
                .type(0)
                .build();
    }

    public LoginResponse login(String authCode) {
        ensureEnabled();
        String userid = dingTalkClient.getUserIdByAuthCode(authCode);
        User user = userMapper.findByDingtalkUserid(userid);
        if (user == null) {
            throw new DingTalkNotBoundException("未绑定钉钉账号");
        }
        if (user.getStatus() != null && user.getStatus() != 1) {
            throw new RuntimeException("账号已停用");
        }
        return authService.toLoginResponse(user);
    }

    public LoginResponse bind(String authCode, String username, String password) {
        ensureEnabled();
        // Validate password before consuming the one-time authCode
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password));
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();

        String userid = dingTalkClient.getUserIdByAuthCode(authCode);

        User bound = userMapper.findByDingtalkUserid(userid);
        if (bound != null && !bound.getId().equals(principal.getId())) {
            throw new RuntimeException("该钉钉账号已被其他用户绑定");
        }

        User account = userMapper.findById(principal.getId());
        if (account == null) {
            throw new RuntimeException("用户不存在");
        }
        if (account.getDingtalkUserid() != null && !account.getDingtalkUserid().isBlank()
                && !account.getDingtalkUserid().equals(userid)) {
            throw new RuntimeException("本账号已绑定其他钉钉账号");
        }

        if (bound == null) {
            userMapper.bindDingtalk(principal.getId(), userid);
        }
        return authService.toLoginResponse(principal);
    }

    public void unbind(Long userId) {
        ensureEnabled();
        userMapper.clearDingtalkBind(userId);
    }

    private void ensureEnabled() {
        if (!properties.isEnabled()) {
            throw new RuntimeException("钉钉登录未启用");
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
