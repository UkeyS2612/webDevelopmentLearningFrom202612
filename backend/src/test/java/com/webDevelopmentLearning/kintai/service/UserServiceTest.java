package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.dto.UserSaveRequest;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserMapper userMapper;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @InjectMocks
    private UserService userService;

    @Test
    void create_encodesPasswordAndInserts() {
        UserSaveRequest req = new UserSaveRequest();
        req.setName("テスト太郎");
        req.setLoginId("taro");
        req.setPassword("secret123");

        when(userMapper.findByName("テスト太郎")).thenReturn(null);
        when(userMapper.findByLoginId("taro")).thenReturn(null);
        doAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return 1;
        }).when(userMapper).insert(any(User.class));
        when(userMapper.findById(10L)).thenAnswer(inv -> {
            User u = new User();
            u.setId(10L);
            u.setName("テスト太郎");
            u.setLoginId("taro");
            return u;
        });

        User created = userService.create(req);
        assertEquals(10L, created.getId());
        verify(userMapper).insert(argThat(u ->
                u.getPasswordHash() != null && passwordEncoder.matches("secret123", u.getPasswordHash())
        ));
    }

    @Test
    void create_throwsConflictOnDuplicateLoginId() {
        UserSaveRequest req = new UserSaveRequest();
        req.setName("新規ユーザー");
        req.setLoginId("admin");
        req.setPassword("pass1234");

        User existing = new User();
        existing.setId(1L);
        when(userMapper.findByName("新規ユーザー")).thenReturn(null);
        when(userMapper.findByLoginId("admin")).thenReturn(existing);

        assertThrows(OptimisticLockConflictException.class, () -> userService.create(req));
        verify(userMapper, never()).insert(any());
    }

    @Test
    void delete_throwsWhenUserHasAttendances() {
        when(userMapper.findById(1L)).thenReturn(new User());
        when(userMapper.countAll()).thenReturn(2);
        when(userMapper.countAttendancesByUserId(1L)).thenReturn(3);

        assertThrows(IllegalArgumentException.class, () -> userService.delete(1L));
        verify(userMapper, never()).deleteById(any());
    }
}
