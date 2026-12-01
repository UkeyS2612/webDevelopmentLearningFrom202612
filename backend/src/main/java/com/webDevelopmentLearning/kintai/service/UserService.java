package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.dto.UserSaveRequest;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<User> findAll() {
        return userMapper.findAll();
    }

    public User create(UserSaveRequest req) {
        String name = trimOrNull(req.getName());
        String loginId = trimOrNull(req.getLoginId());
        String password = req.getPassword();

        validateNameAndLoginId(name, loginId, null);
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(ErrorMessages.PASSWORD_REQUIRED);
        }

        User user = new User();
        user.setName(name);
        user.setLoginId(loginId);
        user.setPasswordHash(passwordEncoder.encode(password));
        userMapper.insert(user);
        return userMapper.findById(user.getId());
    }

    public User update(Long id, UserSaveRequest req) {
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NOT_FOUND);
        }

        String name = trimOrNull(req.getName());
        String loginId = trimOrNull(req.getLoginId());
        validateNameAndLoginId(name, loginId, id);

        User updated = new User();
        updated.setId(id);
        updated.setName(name);
        updated.setLoginId(loginId);
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            updated.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        }
        userMapper.update(updated);
        return userMapper.findById(id);
    }

    public void delete(Long id) {
        if (userMapper.findById(id) == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NOT_FOUND);
        }
        if (userMapper.countAll() <= 1) {
            throw new IllegalArgumentException(ErrorMessages.CANNOT_DELETE_LAST_USER);
        }
        if (userMapper.countAttendancesByUserId(id) > 0) {
            throw new IllegalArgumentException(ErrorMessages.USER_HAS_ATTENDANCE_RECORDS);
        }
        userMapper.deleteById(id);
    }

    private void validateNameAndLoginId(String name, String loginId, Long selfId) {
        if (name == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NAME_REQUIRED);
        }
        if (loginId == null) {
            throw new IllegalArgumentException(ErrorMessages.LOGIN_ID_REQUIRED);
        }
        User sameName = userMapper.findByName(name);
        if (sameName != null && !sameName.getId().equals(selfId)) {
            throw new OptimisticLockConflictException(ErrorMessages.USER_NAME_ALREADY_EXISTS);
        }
        User sameLoginId = userMapper.findByLoginId(loginId);
        if (sameLoginId != null && !sameLoginId.getId().equals(selfId)) {
            throw new OptimisticLockConflictException(ErrorMessages.LOGIN_ID_ALREADY_EXISTS);
        }
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
