package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.ForbiddenException;
import com.webDevelopmentLearning.kintai.exception.UnauthorizedException;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * ログイン認証およびセッションベースの認可チェックを行うサービス。
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AuthService {

    /** HTTP セッションにログイン中ユーザーの ID を格納するためのキー名 */
    public static final String SESSION_USER_ID = "LOGIN_USER_ID";

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final CryptoHelper cryptoHelper;

    /**
     * ログインIDと平文パスワードで認証を行い、一致した社員情報を返す。
     *
     * @throws UnauthorizedException 認証失敗時（ID未入力・ユーザー不在・パスワード不一致）
     */
    public User authenticate(String loginId, String password) {
        if (loginId == null || loginId.isBlank() || password == null || password.isBlank()) {
            throw new UnauthorizedException(ErrorMessages.LOGIN_FAILED);
        }
        // DB からログインIDに一致する社員を取得し、BCrypt でパスワードを照合
        User user = userMapper.findByLoginId(loginId.trim(), cryptoHelper.getCryptoKey());
        if (user == null || user.getPasswordHash() == null
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException(ErrorMessages.LOGIN_FAILED);
        }
        return user;
    }

    /**
     * 社員IDからユーザー情報を取得する。存在しない場合は未認証例外を送出する。
     */
    public User getById(Long id) {
        User user = userMapper.findById(id, cryptoHelper.getCryptoKey());
        if (user == null) {
            throw new UnauthorizedException(ErrorMessages.UNAUTHORIZED);
        }
        return user;
    }

    /**
     * 現在の HTTP セッションからログイン中ユーザーを取得する。未ログイン時は 401 例外。
     */
    public User requireSessionUser(HttpSession session) {
        if (session == null) {
            throw new UnauthorizedException(ErrorMessages.UNAUTHORIZED);
        }
        Object userId = session.getAttribute(SESSION_USER_ID);
        if (!(userId instanceof Long id)) {
            throw new UnauthorizedException(ErrorMessages.UNAUTHORIZED);
        }
        return getById(id);
    }

    /**
     * 管理者権限（{@code canViewAll == true}）を持つログインユーザーであることを検証する。
     * 権限不足時は 403 例外。
     */
    public User requireAdmin(HttpSession session) {
        User user = requireSessionUser(session);
        if (!Boolean.TRUE.equals(user.getCanViewAll())) {
            throw new ForbiddenException(ErrorMessages.FORBIDDEN);
        }
        return user;
    }

    /**
     * 指定された対象社員（{@code targetUserId}）の勤怠データへアクセスできるか検証する。
     * 管理者、または本人自身のデータである場合のみ許可する。
     */
    public void assertCanAccessUser(HttpSession session, Long targetUserId) {
        User loginUser = requireSessionUser(session);
        if (!Boolean.TRUE.equals(loginUser.getCanViewAll()) && !loginUser.getId().equals(targetUserId)) {
            throw new ForbiddenException(ErrorMessages.FORBIDDEN);
        }
    }

    /**
     * 現在のリクエストスレッドに紐づく {@link HttpSession} を取得する（未作成時は {@code null} を返す）。
     * OpenAPI 自動生成インターフェースの引数に {@code HttpSession} を含めないために使用する。
     */
    public HttpSession currentSession() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        return attrs.getRequest().getSession(false);
    }

    /**
     * 現在のリクエストに紐づく HTTP セッションが存在する場合のみ破棄する。
     */
    public void invalidateCurrentSession() {
        HttpSession session = currentSession();
        if (session != null) {
            session.invalidate();
        }
    }

    /**
     * ログイン成功時のセッション固定攻撃（Session Fixation）対策として、
     * 既存セッションがある場合はセッションIDを再生成し、新しいセッションを返す。
     */
    public HttpSession rotateSession() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        HttpServletRequest request = attrs.getRequest();
        HttpSession existing = request.getSession(false);
        if (existing != null) {
            request.changeSessionId();
            return existing;
        }
        return request.getSession(true);
    }

    /** 現在のリクエストのセッションからログイン中ユーザーを取得する */
    public User requireSessionUser() {
        return requireSessionUser(currentSession());
    }

    /** 現在のリクエストのセッションが管理者権限であることを検証する */
    public User requireAdmin() {
        return requireAdmin(currentSession());
    }

    /** 現在のリクエストのセッションが指定社員へアクセス可能か検証する */
    public void assertCanAccessUser(Long targetUserId) {
        assertCanAccessUser(currentSession(), targetUserId);
    }
}
