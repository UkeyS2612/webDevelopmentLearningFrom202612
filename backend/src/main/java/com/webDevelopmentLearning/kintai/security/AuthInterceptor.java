package com.webDevelopmentLearning.kintai.security;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.exception.ForbiddenException;
import com.webDevelopmentLearning.kintai.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * {@code /api/**} へのリクエストに対して、コントローラ実行前に CSRF カスタムヘッダ検証および
 * 認証・管理者認可を一括で検証するインターセプター。
 *
 * <ul>
 *   <li>状態変更メソッド（POST / PUT / PATCH / DELETE）には {@code X-Requested-With: XMLHttpRequest} を必須とする（CSRF 対策）。</li>
 *   <li>{@link Public} が付与されたメソッドは認証チェックをスキップする。</li>
 *   <li>{@link RequireAdmin} が付与されたメソッド／クラスは管理者権限を必須とする。</li>
 *   <li>上記以外の API はデフォルトでログイン済みユーザーであることを必須とする（付け忘れ防止）。</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    public static final String CSRF_HEADER_NAME = "X-Requested-With";
    public static final String CSRF_HEADER_VALUE = "XMLHttpRequest";
    private static final Set<String> STATE_CHANGING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final AuthService authService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // OPTIONS プリフライトリクエストなど、コントローラメソッド以外のハンドラは素通しする
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }

        // 状態変更リクエストに対してカスタムヘッダを検証（外部サイトの form 送信等による CSRF を防止）
        if (STATE_CHANGING_METHODS.contains(request.getMethod())) {
            String header = request.getHeader(CSRF_HEADER_NAME);
            if (!CSRF_HEADER_VALUE.equals(header)) {
                throw new ForbiddenException(ErrorMessages.CSRF_HEADER_REQUIRED);
            }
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
