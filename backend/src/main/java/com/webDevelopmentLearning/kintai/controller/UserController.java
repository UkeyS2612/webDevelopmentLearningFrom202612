package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.dto.UserPageResponse;
import com.webDevelopmentLearning.kintai.dto.UserSaveRequest;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.service.AuthService;
import com.webDevelopmentLearning.kintai.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    @GetMapping
    public List<User> getUsers(
            @RequestParam(required = false) String prefix,
            HttpSession session
    ) {
        User loginUser = authService.requireSessionUser(session);
        if (!Boolean.TRUE.equals(loginUser.getCanViewAll())) {
            return List.of(loginUser);
        }
        return userService.findAll(prefix);
    }

    @GetMapping("/page")
    public UserPageResponse getUsersPage(
            @RequestParam(required = false) String prefix,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return userService.findPage(prefix, page, size);
    }

    @PostMapping
    public ResponseEntity<User> createUser(
            @RequestBody UserSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(userService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<User> updateUser(
            @PathVariable Long id,
            @RequestBody UserSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(userService.update(id, request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<User> patchUser(
            @PathVariable Long id,
            @RequestBody UserSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(userService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
