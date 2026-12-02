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

/**
 * 社員情報の取得・検索・登録・更新・削除を提供する REST コントローラ。
 * 一般ユーザーは自分自身の情報のみ取得でき、管理・編集操作は管理者権限のみ許可される。
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    /**
     * 社員一覧を取得する。一般ユーザーの場合は自分自身のみを返す。
     */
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

    /**
     * 社員一覧をページネーション付きで取得する（管理者のみ）。
     */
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

    /**
     * 社員を新規登録する（管理者のみ）。
     */
    @PostMapping
    public ResponseEntity<User> createUser(
            @RequestBody UserSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(userService.create(request));
    }

    /**
     * 社員情報を更新する（PUT / 管理者のみ）。
     */
    @PutMapping("/{id}")
    public ResponseEntity<User> updateUser(
            @PathVariable Long id,
            @RequestBody UserSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(userService.update(id, request));
    }

    /**
     * 社員情報を部分更新する（PATCH / 管理者のみ）。
     */
    @PatchMapping("/{id}")
    public ResponseEntity<User> patchUser(
            @PathVariable Long id,
            @RequestBody UserSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(userService.update(id, request));
    }

    /**
     * 指定IDの社員を削除する（管理者のみ）。
     */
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
