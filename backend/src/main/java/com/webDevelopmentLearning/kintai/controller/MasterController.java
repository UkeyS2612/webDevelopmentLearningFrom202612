package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.dto.RoleGroupSaveRequest;
import com.webDevelopmentLearning.kintai.dto.UserPageResponse;
import com.webDevelopmentLearning.kintai.dto.UserSaveRequest;
import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.service.AuthService;
import com.webDevelopmentLearning.kintai.service.RoleGroupService;
import com.webDevelopmentLearning.kintai.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * マスタ管理系（社員マスタ・権限グループマスタ）の REST API を一括で受け付けるコントローラ。
 * 一般ユーザーは自ユーザー情報および権限グループ一覧の参照のみ可能で、登録・更新・削除は管理者権限が必要。
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MasterController {

    private final UserService userService;
    private final RoleGroupService roleGroupService;
    private final AuthService authService;

    // =========================================================================
    // 社員マスタ (/api/users)
    // =========================================================================

    /**
     * 社員一覧を取得する。一般ユーザーの場合は自分自身のみを返す。
     */
    @GetMapping("/users")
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
    @GetMapping("/users/page")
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
    @PostMapping("/users")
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
    @PutMapping("/users/{id}")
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
    @PatchMapping("/users/{id}")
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
    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // =========================================================================
    // 権限グループマスタ (/api/role-groups)
    // =========================================================================

    /**
     * 権限グループ一覧を取得する（ログイン済み全ユーザー利用可）。
     */
    @GetMapping("/role-groups")
    public List<RoleGroup> getRoleGroups(HttpSession session) {
        authService.requireSessionUser(session);
        return roleGroupService.findAll();
    }

    /**
     * 権限グループを新規作成する（管理者のみ）。
     */
    @PostMapping("/role-groups")
    public ResponseEntity<RoleGroup> createRoleGroup(
            @RequestBody RoleGroupSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(roleGroupService.create(request));
    }

    /**
     * 権限グループを更新する（管理者のみ）。
     */
    @PutMapping("/role-groups/{id}")
    public ResponseEntity<RoleGroup> updateRoleGroup(
            @PathVariable Long id,
            @RequestBody RoleGroupSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(roleGroupService.update(id, request));
    }

    /**
     * 権限グループを削除する（管理者のみ）。
     */
    @DeleteMapping("/role-groups/{id}")
    public ResponseEntity<Void> deleteRoleGroup(
            @PathVariable Long id,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        roleGroupService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
