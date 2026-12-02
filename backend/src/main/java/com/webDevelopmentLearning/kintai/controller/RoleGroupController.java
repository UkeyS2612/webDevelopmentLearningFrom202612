package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.dto.RoleGroupSaveRequest;
import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.service.AuthService;
import com.webDevelopmentLearning.kintai.service.RoleGroupService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 権限グループマスタの CRUD エンドポイントを提供する REST コントローラ。
 * 作成・更新・削除は管理者権限（{@code canViewAll == true}）のみ実行可能。
 */
@RestController
@RequestMapping("/api/role-groups")
@RequiredArgsConstructor
public class RoleGroupController {

    private final RoleGroupService roleGroupService;
    private final AuthService authService;

    /**
     * 権限グループ一覧を取得する（ログイン済み全ユーザー利用可）。
     */
    @GetMapping
    public List<RoleGroup> getRoleGroups(HttpSession session) {
        authService.requireSessionUser(session);
        return roleGroupService.findAll();
    }

    /**
     * 権限グループを新規作成する（管理者のみ）。
     */
    @PostMapping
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
    @PutMapping("/{id}")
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
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRoleGroup(
            @PathVariable Long id,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        roleGroupService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
