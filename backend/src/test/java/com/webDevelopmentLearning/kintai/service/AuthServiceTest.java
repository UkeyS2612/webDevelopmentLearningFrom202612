package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.ForbiddenException;
import com.webDevelopmentLearning.kintai.exception.UnauthorizedException;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * {@link AuthService} の認証・セッション検証・管理者/本人アクセス権チェックの単体テスト。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserMapper userMapper;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Spy
    private CryptoHelper cryptoHelper = new CryptoHelper("kintai-dev-secret-key", "kintai-dev-hmac-key");

    @InjectMocks
    private AuthService authService;

    private User adminUser;
    private User generalUser;

    @BeforeEach
    void setUp() {
        adminUser = new User();
        adminUser.setId(1L);
        adminUser.setLoginId("admin");
        adminUser.setPasswordHash(passwordEncoder.encode("pass1234"));
        adminUser.setCanViewAll(true);

        generalUser = new User();
        generalUser.setId(2L);
        generalUser.setLoginId("demo001");
        generalUser.setPasswordHash(passwordEncoder.encode("pass1234"));
        generalUser.setCanViewAll(false);
    }

    @Test
    void authenticate_returnsUserWhenCredentialsMatch() {
        when(userMapper.findByLoginId("admin", "kintai-dev-secret-key")).thenReturn(adminUser);

        User result = authService.authenticate(" admin ", "pass1234");
        assertEquals(1L, result.getId());
    }

    @Test
    void authenticate_throwsUnauthorizedWhenPasswordMismatches() {
        when(userMapper.findByLoginId("admin", "kintai-dev-secret-key")).thenReturn(adminUser);

        assertThrows(UnauthorizedException.class, () -> authService.authenticate("admin", "wrong"));
    }

    @Test
    void requireSessionUser_throwsUnauthorizedWhenSessionHasNoUserId() {
        MockHttpSession session = new MockHttpSession();
        assertThrows(UnauthorizedException.class, () -> authService.requireSessionUser(session));
    }

    @Test
    void requireAdmin_throwsForbiddenForGeneralUser() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthService.SESSION_USER_ID, 2L);
        when(userMapper.findById(2L, "kintai-dev-secret-key")).thenReturn(generalUser);

        assertThrows(ForbiddenException.class, () -> authService.requireAdmin(session));
    }

    @Test
    void assertCanAccessUser_allowsSelfAndAdminButBlocksOtherForGeneral() {
        MockHttpSession generalSession = new MockHttpSession();
        generalSession.setAttribute(AuthService.SESSION_USER_ID, 2L);
        when(userMapper.findById(2L, "kintai-dev-secret-key")).thenReturn(generalUser);

        // 本人はアクセス可、他人は 403 Forbidden
        assertDoesNotThrow(() -> authService.assertCanAccessUser(generalSession, 2L));
        assertThrows(ForbiddenException.class, () -> authService.assertCanAccessUser(generalSession, 1L));

        MockHttpSession adminSession = new MockHttpSession();
        adminSession.setAttribute(AuthService.SESSION_USER_ID, 1L);
        when(userMapper.findById(1L, "kintai-dev-secret-key")).thenReturn(adminUser);

        // 管理者は他人のデータもアクセス可
        assertDoesNotThrow(() -> authService.assertCanAccessUser(adminSession, 2L));
    }

    @Test
    void requireSessionUser_throwsUnauthorizedWhenSessionIsNull() {
        assertThrows(UnauthorizedException.class, () -> authService.requireSessionUser(null));
    }

    @Test
    void invalidateCurrentSession_doesNotCreateSessionWhenUnauthenticatedAndInvalidatesExisting() {
        try {
            MockHttpServletRequest unauthRequest = new MockHttpServletRequest();
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(unauthRequest));

            authService.invalidateCurrentSession();
            assertNull(unauthRequest.getSession(false));

            MockHttpServletRequest authRequest = new MockHttpServletRequest();
            MockHttpSession session = (MockHttpSession) authRequest.getSession(true);
            session.setAttribute(AuthService.SESSION_USER_ID, 1L);
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(authRequest));

            authService.invalidateCurrentSession();
            assertTrue(session.isInvalid());
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }
}
