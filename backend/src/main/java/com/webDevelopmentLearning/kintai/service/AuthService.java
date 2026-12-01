package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.ForbiddenException;
import com.webDevelopmentLearning.kintai.exception.UnauthorizedException;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AuthService {

    public static final String SESSION_USER_ID = "LOGIN_USER_ID";

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final CryptoHelper cryptoHelper;

    public User authenticate(String loginId, String password) {
        if (loginId == null || loginId.isBlank() || password == null || password.isBlank()) {
            throw new UnauthorizedException(ErrorMessages.LOGIN_FAILED);
        }
        User user = userMapper.findByLoginId(loginId.trim(), cryptoHelper.getCryptoKey());
        if (user == null || user.getPasswordHash() == null
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException(ErrorMessages.LOGIN_FAILED);
        }
        return user;
    }

    public User getById(Long id) {
        User user = userMapper.findById(id, cryptoHelper.getCryptoKey());
        if (user == null) {
            throw new UnauthorizedException(ErrorMessages.UNAUTHORIZED);
        }
        return user;
    }

    public User requireSessionUser(HttpSession session) {
        Object userId = session.getAttribute(SESSION_USER_ID);
        if (!(userId instanceof Long id)) {
            throw new UnauthorizedException(ErrorMessages.UNAUTHORIZED);
        }
        return getById(id);
    }

    public User requireAdmin(HttpSession session) {
        User user = requireSessionUser(session);
        if (!Boolean.TRUE.equals(user.getCanViewAll())) {
            throw new ForbiddenException(ErrorMessages.FORBIDDEN);
        }
        return user;
    }

    public void assertCanAccessUser(HttpSession session, Long targetUserId) {
        User loginUser = requireSessionUser(session);
        if (!Boolean.TRUE.equals(loginUser.getCanViewAll()) && !loginUser.getId().equals(targetUserId)) {
            throw new ForbiddenException(ErrorMessages.FORBIDDEN);
        }
    }
}
