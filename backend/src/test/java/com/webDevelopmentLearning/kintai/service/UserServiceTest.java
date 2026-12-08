package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.exception.ResourceNotFoundException;
import com.webDevelopmentLearning.kintai.generated.model.UserCreateRequest;
import com.webDevelopmentLearning.kintai.generated.model.UserUpdateRequest;
import com.webDevelopmentLearning.kintai.mapper.RoleGroupMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private RoleGroupMapper roleGroupMapper;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Spy
    private CryptoHelper cryptoHelper = new CryptoHelper("kintai-dev-secret-key", "kintai-dev-hmac-key");

    @InjectMocks
    private UserService userService;

    @Test
    void create_encodesPasswordAndComputesHiraganaPrefixHmac() {
        UserCreateRequest req = new UserCreateRequest();
        req.setName("テスト太郎");
        req.setNameKana("てすとたろう");
        req.setLoginId("taro");
        req.setPassword("secret123");
        req.setRoleGroupId(2L);

        when(roleGroupMapper.findById(2L)).thenReturn(new RoleGroup());
        when(userMapper.findByLoginId("taro", "kintai-dev-secret-key")).thenReturn(null);
        doAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return 1;
        }).when(userMapper).insert(any(User.class), eq("kintai-dev-secret-key"));
        when(userMapper.findById(10L, "kintai-dev-secret-key")).thenAnswer(inv -> {
            User u = new User();
            u.setId(10L);
            u.setName("テスト太郎");
            u.setNameKana("てすとたろう");
            u.setLoginId("taro");
            u.setRoleGroupId(2L);
            return u;
        });

        User created = userService.create(req);
        assertEquals(10L, created.getId());
        verify(userMapper).insert(argThat(u ->
                u.getPasswordHash() != null
                        && passwordEncoder.matches("secret123", u.getPasswordHash())
                        && "てすとたろう".equals(u.getNameKana())
                        && u.getNamePrefixHmac() != null && u.getNamePrefixHmac().length() == 64
                        && u.getNamePrefixHmac().equals(cryptoHelper.computePrefixHmac("てす"))
                        && Long.valueOf(2L).equals(u.getRoleGroupId())
        ), eq("kintai-dev-secret-key"));
    }

    @Test
    void create_throwsWhenNameKanaIsNotHiragana() {
        UserCreateRequest req = new UserCreateRequest();
        req.setName("テスト太郎");
        req.setNameKana("テストタロウ");
        req.setLoginId("taro");
        req.setPassword("secret123");
        req.setRoleGroupId(2L);

        assertThrows(IllegalArgumentException.class, () -> userService.create(req));
        verify(userMapper, never()).insert(any(), anyString());
    }

    @Test
    void create_throwsConflictOnDuplicateLoginId() {
        UserCreateRequest req = new UserCreateRequest();
        req.setName("新規ユーザー");
        req.setNameKana("しんきゆーざー");
        req.setLoginId("admin");
        req.setPassword("pass1234");
        req.setRoleGroupId(2L);

        User existing = new User();
        existing.setId(1L);
        when(userMapper.findByLoginId("admin", "kintai-dev-secret-key")).thenReturn(existing);

        assertThrows(OptimisticLockConflictException.class, () -> userService.create(req));
        verify(userMapper, never()).insert(any(), anyString());
    }

    @Test
    void findAll_queriesByHiraganaPrefixHmac() {
        userService.findAll("かん");
        String expectedHmac = cryptoHelper.computePrefixHmac("かん");
        verify(userMapper).findByPrefixHmac(expectedHmac, "kintai-dev-secret-key");
    }

    @Test
    void findAll_throwsWhenSearchPrefixIsNotHiragana() {
        assertThrows(IllegalArgumentException.class, () -> userService.findAll("管理"));
    }

    @Test
    void findPage_calculatesLimitAndOffsetCorrectly() {
        when(userMapper.countByPrefixHmac(null)).thenReturn(50L);
        when(userMapper.findPage(null, 20, 20, "kintai-dev-secret-key")).thenReturn(java.util.List.of(new User()));

        var pageRes = userService.findPage(null, 2, 20);

        assertEquals(50L, pageRes.getTotal());
        assertEquals(2, pageRes.getPage());
        assertEquals(3, pageRes.getTotalPages());
        assertEquals(1, pageRes.getItems().size());
        verify(userMapper).findPage(null, 20, 20, "kintai-dev-secret-key");
    }

    @Test
    void update_onlyUpdatesProvidedFields() {
        User existing = new User();
        existing.setId(2L);
        existing.setName("一般 花子");
        existing.setNameKana("いっぱんはなこ");
        existing.setLoginId("user");
        existing.setRoleGroupId(2L);

        when(userMapper.findById(2L, "kintai-dev-secret-key")).thenReturn(existing);
        when(roleGroupMapper.findById(2L)).thenReturn(new RoleGroup());
        when(userMapper.findByLoginId("user", "kintai-dev-secret-key")).thenReturn(existing);

        UserUpdateRequest req = new UserUpdateRequest();
        req.setName("一般 花子（新）");

        userService.update(2L, req);

        verify(userMapper).update(argThat(u ->
                u.getName().equals("一般 花子（新）")
                        && u.getNameKana().equals("いっぱんはなこ")
                        && u.getLoginId().equals("user")
                        && Long.valueOf(2L).equals(u.getRoleGroupId())
                        && u.getPasswordHash() == null
        ), eq("kintai-dev-secret-key"));
    }

    @Test
    void update_throwsWhenNoFieldsProvided() {
        when(userMapper.findById(2L, "kintai-dev-secret-key")).thenReturn(new User());

        assertThrows(IllegalArgumentException.class, () -> userService.update(2L, new UserUpdateRequest()));
        verify(userMapper, never()).update(any(), anyString());
    }

    @Test
    void delete_throwsWhenUserHasAttendances() {
        when(userMapper.findById(1L, "kintai-dev-secret-key")).thenReturn(new User());
        when(userMapper.countAll()).thenReturn(2);
        when(userMapper.countAttendancesByUserId(1L)).thenReturn(3);

        assertThrows(IllegalArgumentException.class, () -> userService.delete(1L));
        verify(userMapper, never()).deleteById(any());
    }

    @Test
    void updateAndDelete_throwNotFoundWhenUserDoesNotExist() {
        when(userMapper.findById(999L, "kintai-dev-secret-key")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class, () -> userService.update(999L, new UserUpdateRequest()));
        assertThrows(ResourceNotFoundException.class, () -> userService.delete(999L));
        verify(userMapper, never()).update(any(), anyString());
        verify(userMapper, never()).deleteById(any());
    }
}
