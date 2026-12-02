package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.generated.api.MasterApi;
import com.webDevelopmentLearning.kintai.generated.model.RoleGroupDto;
import com.webDevelopmentLearning.kintai.generated.model.RoleGroupSaveRequest;
import com.webDevelopmentLearning.kintai.generated.model.UserDto;
import com.webDevelopmentLearning.kintai.generated.model.UserPageResponse;
import com.webDevelopmentLearning.kintai.generated.model.UserSaveRequest;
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
    public ResponseEntity<List<UserDto>> getUsers(String prefix) {
        User loginUser = authService.requireSessionUser();
        if (!Boolean.TRUE.equals(loginUser.getCanViewAll())) {
            return ResponseEntity.ok(List.of(DtoMapper.toUserDto(loginUser)));
        }
        return ResponseEntity.ok(DtoMapper.toUserDtoList(userService.findAll(prefix)));
    }

    @Override
    public ResponseEntity<UserPageResponse> getUsersPage(String prefix, Integer page, Integer size) {
        authService.requireAdmin();
        return ResponseEntity.ok(userService.findPage(prefix, page, size));
    }

    @Override
    public ResponseEntity<UserDto> createUser(UserSaveRequest userSaveRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toUserDto(userService.create(userSaveRequest)));
    }

    @Override
    public ResponseEntity<UserDto> updateUser(Long id, UserSaveRequest userSaveRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toUserDto(userService.update(id, userSaveRequest)));
    }

    @Override
    public ResponseEntity<UserDto> patchUser(Long id, UserSaveRequest userSaveRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toUserDto(userService.update(id, userSaveRequest)));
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
    public ResponseEntity<List<RoleGroupDto>> getRoleGroups() {
        authService.requireSessionUser();
        return ResponseEntity.ok(DtoMapper.toRoleGroupDtoList(roleGroupService.findAll()));
    }

    @Override
    public ResponseEntity<RoleGroupDto> createRoleGroup(RoleGroupSaveRequest roleGroupSaveRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toRoleGroupDto(roleGroupService.create(roleGroupSaveRequest)));
    }

    @Override
    public ResponseEntity<RoleGroupDto> updateRoleGroup(Long id, RoleGroupSaveRequest roleGroupSaveRequest) {
        authService.requireAdmin();
        return ResponseEntity.ok(DtoMapper.toRoleGroupDto(roleGroupService.update(id, roleGroupSaveRequest)));
    }

    @Override
    public ResponseEntity<Void> deleteRoleGroup(Long id) {
        authService.requireAdmin();
        roleGroupService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
