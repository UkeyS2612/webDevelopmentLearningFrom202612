package com.webDevelopmentLearning.kintai.security;

import com.webDevelopmentLearning.kintai.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * {@code /api/**} へのリクエストに対して、コントローラ実行前に認証・管理者認可を一括で検証するインターセプター。
 *
 * <ul>
 *   <li>{@link Public} が付与されたメソッドは認証チェックをスキップする。</li>
 *   <li>{@link RequireAdmin} が付与されたメソッド／クラスは管理者権限を必須とする。</li>
 *   <li>上記以外の API はデフォルトでログイン済みユーザーであることを必須とする（付け忘れ防止）。</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final AuthService authService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // OPTIONS プリフライトリクエストなど、コントローラメソッド以外のハンドラは素通しする
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }

        if (hasAnnotation(method, Public.class)) {
            return true;
        }

        if (hasAnnotation(method, RequireAdmin.class)) {
            authService.requireAdmin();
            return true;
        }

        authService.requireSessionUser();
        return true;
    }

    private boolean hasAnnotation(HandlerMethod method, Class<? extends java.lang.annotation.Annotation> annotationType) {
        return method.hasMethodAnnotation(annotationType)
                || method.getBeanType().isAnnotationPresent(annotationType);
    }
}
