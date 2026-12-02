package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.generated.api.AuthApi;
import com.webDevelopmentLearning.kintai.generated.model.LoginRequest;
import com.webDevelopmentLearning.kintai.generated.model.UserResponse;
import com.webDevelopmentLearning.kintai.security.Public;
import com.webDevelopmentLearning.kintai.service.AuthService;
import com.webDevelopmentLearning.kintai.util.DtoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * ログイン・ログアウトおよび現在ログイン中のユーザー情報取得を提供する REST コントローラ。
 * OpenAPI から生成された {@link AuthApi} インターフェースを実装し、仕様との整合性をコンパイル時に保証する。
 */
@RestController
@RequiredArgsConstructor
public class AuthController implements AuthApi {

    private final AuthService authService;

    /**
     * ログインID・パスワードを検証し、セッションIDを再生成したうえでユーザーIDを保存する（セッション固定攻撃対策）。
     */
    @Public
    @Override
    public ResponseEntity<UserResponse> login(LoginRequest loginRequest) {
        User user = authService.authenticate(loginRequest.getLoginId(), loginRequest.getPassword());
        authService.rotateSession().setAttribute(AuthService.SESSION_USER_ID, user.getId());
        return ResponseEntity.ok(DtoMapper.toUserResponse(user));
    }

    /**
     * セッションから現在ログイン中のユーザー情報を返す（未ログイン時は 401）。
     */
    @Override
    public ResponseEntity<UserResponse> me() {
        return ResponseEntity.ok(DtoMapper.toUserResponse(authService.requireSessionUser()));
    }

    /**
     * 現在の HTTP セッションを破棄してログアウトする。
     */
    @Public
    @Override
    public ResponseEntity<Void> logout() {
        authService.currentSession().invalidate();
        return ResponseEntity.noContent().build();
    }
}
