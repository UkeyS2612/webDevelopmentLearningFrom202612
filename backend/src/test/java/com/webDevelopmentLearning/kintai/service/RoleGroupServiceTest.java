package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.exception.ResourceNotFoundException;
import com.webDevelopmentLearning.kintai.generated.model.RoleGroupSaveRequest;
import com.webDevelopmentLearning.kintai.mapper.RoleGroupMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * {@link RoleGroupService} の作成・保護グループ更新制限・削除制約の単体テスト。
 */
@ExtendWith(MockitoExtension.class)
class RoleGroupServiceTest {

    @Mock
    private RoleGroupMapper roleGroupMapper;

    @InjectMocks
    private RoleGroupService roleGroupService;

    @Test
    void create_normalizesCodeToUpperCase() {
        RoleGroupSaveRequest req = new RoleGroupSaveRequest("manager", "マネージャー", true);
        when(roleGroupMapper.findByCode("MANAGER")).thenReturn(null);
        when(roleGroupMapper.findByName("マネージャー")).thenReturn(null);
        doAnswer(inv -> {
            RoleGroup rg = inv.getArgument(0);
            rg.setId(3L);
            return 1;
        }).when(roleGroupMapper).insert(any(RoleGroup.class));

        RoleGroup saved = new RoleGroup();
        saved.setId(3L);
        saved.setCode("MANAGER");
        saved.setName("マネージャー");
        saved.setCanViewAll(true);
        when(roleGroupMapper.findById(3L)).thenReturn(saved);

        RoleGroup result = roleGroupService.create(req);
        assertEquals("MANAGER", result.getCode());
        verify(roleGroupMapper).insert(argThat(rg -> "MANAGER".equals(rg.getCode())));
    }

    @Test
    void create_throwsConflictWhenCodeAlreadyExists() {
        RoleGroup existing = new RoleGroup();
        existing.setId(1L);
        when(roleGroupMapper.findByCode("ADMIN")).thenReturn(existing);

        RoleGroupSaveRequest req = new RoleGroupSaveRequest("admin", "別名", true);
        assertThrows(OptimisticLockConflictException.class, () -> roleGroupService.create(req));
        verify(roleGroupMapper, never()).insert(any());
    }

    @Test
    void update_preservesCodeAndCanViewAllForProtectedGroup() {
        RoleGroup admin = new RoleGroup();
        admin.setId(1L);
        admin.setCode("ADMIN");
        admin.setName("管理者");
        admin.setCanViewAll(true);

        when(roleGroupMapper.findById(1L)).thenReturn(admin);
        when(roleGroupMapper.findByCode("ADMIN")).thenReturn(admin);
        when(roleGroupMapper.findByName("システム管理者")).thenReturn(null);

        RoleGroupSaveRequest req = new RoleGroupSaveRequest("HACKED", "システム管理者", false);
        roleGroupService.update(1L, req);

        // 保護対象 ADMIN はコードと canViewAll が変更されず、名称のみ更新される
        verify(roleGroupMapper).update(argThat(rg ->
                "ADMIN".equals(rg.getCode())
                        && "システム管理者".equals(rg.getName())
                        && Boolean.TRUE.equals(rg.getCanViewAll())
        ));
    }

    @Test
    void delete_throwsForProtectedOrInUseGroupAndDeletesUnusedCustomGroup() {
        RoleGroup admin = new RoleGroup();
        admin.setId(1L);
        admin.setCode("ADMIN");
        when(roleGroupMapper.findById(1L)).thenReturn(admin);
        assertThrows(IllegalArgumentException.class, () -> roleGroupService.delete(1L));

        RoleGroup custom = new RoleGroup();
        custom.setId(3L);
        custom.setCode("MANAGER");
        when(roleGroupMapper.findById(3L)).thenReturn(custom);
        when(roleGroupMapper.countUsersByRoleGroupId(3L)).thenReturn(2);
        assertThrows(IllegalArgumentException.class, () -> roleGroupService.delete(3L));

        when(roleGroupMapper.countUsersByRoleGroupId(3L)).thenReturn(0);
        roleGroupService.delete(3L);
        verify(roleGroupMapper).deleteById(3L);
    }

    @Test
    void updateAndDelete_throwNotFoundWhenRoleGroupDoesNotExist() {
        when(roleGroupMapper.findById(999L)).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> roleGroupService.update(999L, new RoleGroupSaveRequest("TEST", "テスト", false)));
        assertThrows(ResourceNotFoundException.class, () -> roleGroupService.delete(999L));
        verify(roleGroupMapper, never()).update(any());
        verify(roleGroupMapper, never()).deleteById(any());
    }
}
