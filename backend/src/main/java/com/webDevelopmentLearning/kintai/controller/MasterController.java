package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.generated.api.MasterApi;
import com.webDevelopmentLearning.kintai.generated.model.RoleGroupResponse;
import com.webDevelopmentLearning.kintai.generated.model.RoleGroupSaveRequest;
import com.webDevelopmentLearning.kintai.generated.model.UserCreateRequest;
import com.webDevelopmentLearning.kintai.generated.model.UserPageResponse;
import com.webDevelopmentLearning.kintai.generated.model.UserResponse;
import com.webDevelopmentLearning.kintai.generated.model.UserUpdateRequest;
import com.webDevelopmentLearning.kintai.service.AuthService;
import com.webDevelopmentLearning.kintai.service.RoleGroupService;
import com.webDevelopmentLearning.kintai.service.UserService;
import com.webDevelopmentLearning.kintai.util.DtoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * マスタ管理系（社員マスタ・権限グループマスタ）の REST API を一括で受け付けるコントローラ。
 * OpenAPI から生成された {@link MasterApi} インターフェースを実装する。
 */
@RestController
@RequiredArgsConstructor
public class MasterController implements MasterApi {

    private final UserService userService;
    private final RoleGroupService roleGroupService;
    private final AuthService authService;

    // =========================================================================
    // 社員マスタ (/api/users)
    // =========================================================================

    @Override
    public ResponseEntity<List<UserResponse>> getUsers(String prefix) {
        User loginUser = authService.requireSessionUser();
        if (!Boolean.TRUE.equals(loginUser.getCanViewAll())) {
            return ResponseEntity.ok(List.of(DtoMapper.toUserResponse(loginUser)));
        }
        return ResponseEntity.ok(DtoMapper.toUserResponseList(userService.findAll(prefix)));
    }

    @Override
    public ResponseEntity<UserPageResponse> getUsersPage(String prefix, Integer page, Integer size) {
        authService.requireAdmin();
        return ResponseEntity.ok(userService.findPage(prefix, page, size));
    }

    @Override
    public ResponseEntity<UserResponse> createUser(UserCreateRequest userCreateRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toUserResponse(userService.create(userCreateRequest)));
    }

    @Override
    public ResponseEntity<UserResponse> updateUser(Long id, UserUpdateRequest userUpdateRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toUserResponse(userService.update(id, userUpdateRequest)));
    }

    @Override
    public ResponseEntity<UserResponse> patchUser(Long id, UserUpdateRequest userUpdateRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toUserResponse(userService.update(id, userUpdateRequest)));
    }

    @Override
    public ResponseEntity<Void> deleteUser(Long id) {
        authService.requireAdmin();
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // =========================================================================
    // 権限グループマスタ (/api/role-groups)
    // =========================================================================

    @Override
    public ResponseEntity<List<RoleGroupResponse>> getRoleGroups() {
        authService.requireSessionUser();
        return ResponseEntity.ok(DtoMapper.toRoleGroupResponseList(roleGroupService.findAll()));
    }

    @Override
    public ResponseEntity<RoleGroupResponse> createRoleGroup(RoleGroupSaveRequest roleGroupSaveRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toRoleGroupResponse(roleGroupService.create(roleGroupSaveRequest)));
    }

    @Override
    public ResponseEntity<RoleGroupResponse> updateRoleGroup(Long id, RoleGroupSaveRequest roleGroupSaveRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toRoleGroupResponse(roleGroupService.update(id, roleGroupSaveRequest)));
    }

    @Override
    public ResponseEntity<Void> deleteRoleGroup(Long id) {
        authService.requireAdmin();
        roleGroupService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
