package com.example.backend.service;

import com.example.backend.config.DingTalkProperties;
import com.example.backend.dingtalk.DingTalkClient;
import com.example.backend.dto.LoginResponse;
import com.example.backend.entity.User;
import com.example.backend.exception.DingTalkNotBoundException;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DingTalkAuthServiceTest {

    @Mock
    private DingTalkProperties properties;
    @Mock
    private DingTalkClient dingTalkClient;
    @Mock
    private UserMapper userMapper;
    @Mock
    private AuthService authService;
    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private DingTalkAuthService dingTalkAuthService;

    @BeforeEach
    void enableByDefault() {
        when(properties.isEnabled()).thenReturn(true);
    }

    @Test
    void whenDisabled_throwsNotEnabled() {
        when(properties.isEnabled()).thenReturn(false);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> dingTalkAuthService.login("code"));
        assertTrue(ex.getMessage().contains("钉钉登录未启用"));
    }

    @Test
    void login_boundActiveUser_returnsToken() {
        when(dingTalkClient.getUserIdByAuthCode("auth-1")).thenReturn("dt-user-1");
        User user = activeUser(10L, "alice");
        user.setDingtalkUserid("dt-user-1");
        when(userMapper.findByDingtalkUserid("dt-user-1")).thenReturn(user);
        LoginResponse expected = LoginResponse.builder().token("jwt").userId(10L).username("alice").build();
        when(authService.toLoginResponse(user)).thenReturn(expected);

        LoginResponse actual = dingTalkAuthService.login("auth-1");

        assertEquals("jwt", actual.getToken());
        assertEquals(10L, actual.getUserId());
        assertEquals("alice", actual.getUsername());
    }

    @Test
    void login_unbound_throwsNotBound() {
        when(dingTalkClient.getUserIdByAuthCode("auth-2")).thenReturn("dt-orphan");
        when(userMapper.findByDingtalkUserid("dt-orphan")).thenReturn(null);

        DingTalkNotBoundException ex = assertThrows(DingTalkNotBoundException.class,
                () -> dingTalkAuthService.login("auth-2"));
        assertEquals("未绑定钉钉账号", ex.getMessage());
    }

    @Test
    void login_disabledUser_throws() {
        when(dingTalkClient.getUserIdByAuthCode("auth-3")).thenReturn("dt-disabled");
        User user = new User();
        user.setId(11L);
        user.setUsername("bob");
        user.setStatus(0);
        user.setDingtalkUserid("dt-disabled");
        when(userMapper.findByDingtalkUserid("dt-disabled")).thenReturn(user);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> dingTalkAuthService.login("auth-3"));
        assertTrue(ex.getMessage().contains("账号已停用"));
        verify(authService, never()).toLoginResponse(any(User.class));
    }

    @Test
    void bind_success_whenNoConflict() {
        CustomUserDetails principal = new CustomUserDetails(
                20L, "carol", "encoded", true,
                List.of(new SimpleGrantedAuthority("user:list")));
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);

        when(dingTalkClient.getUserIdByAuthCode("bind-code")).thenReturn("dt-new");
        when(userMapper.findByDingtalkUserid("dt-new")).thenReturn(null);

        User carol = activeUser(20L, "carol");
        when(userMapper.findById(20L)).thenReturn(carol);
        when(userMapper.bindDingtalk(20L, "dt-new")).thenReturn(1);

        LoginResponse expected = LoginResponse.builder().token("bound-jwt").userId(20L).username("carol").build();
        when(authService.toLoginResponse(principal)).thenReturn(expected);

        LoginResponse actual = dingTalkAuthService.bind("bind-code", "carol", "secret");

        assertEquals("bound-jwt", actual.getToken());
        verify(userMapper).bindDingtalk(20L, "dt-new");
    }

    @Test
    void bind_wrongPassword_doesNotConsumeAuthCode() {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class,
                () -> dingTalkAuthService.bind("bind-code", "carol", "wrong"));
        verify(dingTalkClient, never()).getUserIdByAuthCode(any());
        verify(userMapper, never()).bindDingtalk(any(), any());
    }

    @Test
    void bind_failsWhenUseridAlreadyBoundToOther() {
        when(dingTalkClient.getUserIdByAuthCode("bind-code")).thenReturn("dt-taken");
        User other = activeUser(99L, "other");
        other.setDingtalkUserid("dt-taken");
        when(userMapper.findByDingtalkUserid("dt-taken")).thenReturn(other);

        CustomUserDetails principal = new CustomUserDetails(
                20L, "carol", "encoded", true, List.of());
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(authenticationManager.authenticate(any())).thenReturn(authentication);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> dingTalkAuthService.bind("bind-code", "carol", "secret"));
        assertTrue(ex.getMessage().contains("已被") || ex.getMessage().contains("已绑定"));
        verify(userMapper, never()).bindDingtalk(eq(20L), any());
    }

    @Test
    void bind_failsWhenAccountAlreadyBoundToOtherUserid() {
        when(dingTalkClient.getUserIdByAuthCode("bind-code")).thenReturn("dt-new");
        when(userMapper.findByDingtalkUserid("dt-new")).thenReturn(null);

        CustomUserDetails principal = new CustomUserDetails(
                20L, "carol", "encoded", true, List.of());
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(authenticationManager.authenticate(any())).thenReturn(authentication);

        User carol = activeUser(20L, "carol");
        carol.setDingtalkUserid("dt-old");
        when(userMapper.findById(20L)).thenReturn(carol);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> dingTalkAuthService.bind("bind-code", "carol", "secret"));
        assertTrue(ex.getMessage().contains("已绑") || ex.getMessage().contains("已绑定"));
        verify(userMapper, never()).bindDingtalk(eq(20L), any());
    }

    @Test
    void unbind_clearsBinding() {
        dingTalkAuthService.unbind(30L);
        verify(userMapper).clearDingtalkBind(30L);
    }

    private static User activeUser(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setStatus(1);
        return user;
    }
}
