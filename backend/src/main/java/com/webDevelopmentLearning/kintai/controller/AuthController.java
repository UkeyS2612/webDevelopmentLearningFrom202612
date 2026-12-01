package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.dto.LoginRequest;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.UnauthorizedException;
import com.webDevelopmentLearning.kintai.service.AuthService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String SESSION_USER_ID = "LOGIN_USER_ID";

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<User> login(@RequestBody LoginRequest request, HttpSession session) {
        User user = authService.authenticate(request.getLoginId(), request.getPassword());
        session.setAttribute(SESSION_USER_ID, user.getId());
        return ResponseEntity.ok(user);
    }

    @GetMapping("/me")
    public ResponseEntity<User> me(HttpSession session) {
        Object userId = session.getAttribute(SESSION_USER_ID);
        if (!(userId instanceof Long id)) {
            throw new UnauthorizedException(ErrorMessages.UNAUTHORIZED);
        }
        return ResponseEntity.ok(authService.getById(id));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpSession session) {
        session.invalidate();
        return ResponseEntity.noContent().build();
    }
}
