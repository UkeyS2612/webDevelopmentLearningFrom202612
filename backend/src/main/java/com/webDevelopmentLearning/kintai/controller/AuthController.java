package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.dto.LoginRequest;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.service.AuthService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<User> login(@RequestBody LoginRequest request, HttpSession session) {
        User user = authService.authenticate(request.getLoginId(), request.getPassword());
        session.setAttribute(AuthService.SESSION_USER_ID, user.getId());
        return ResponseEntity.ok(user);
    }

    @GetMapping("/me")
    public ResponseEntity<User> me(HttpSession session) {
        return ResponseEntity.ok(authService.requireSessionUser(session));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpSession session) {
        session.invalidate();
        return ResponseEntity.noContent().build();
    }
}
