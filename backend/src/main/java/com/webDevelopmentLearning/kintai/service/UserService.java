package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.dto.UserSaveRequest;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.RoleGroupMapper;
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
    private final RoleGroupMapper roleGroupMapper;
    private final PasswordEncoder passwordEncoder;
    private final CryptoService cryptoService;

    @Transactional(readOnly = true)
    public List<User> findAll(String prefix) {
        String key = cryptoService.getCryptoKey();
        String normalized = cryptoService.normalize(prefix);
        if (normalized.isEmpty()) {
            return userMapper.findAll(key);
        }
        String prefixHmac = cryptoService.computePrefixHmac(normalized);
        return userMapper.findByPrefixHmac(prefixHmac, key);
    }

    public User create(UserSaveRequest req) {
        String name = trimOrNull(req.getName());
        String loginId = trimOrNull(req.getLoginId());
        String password = req.getPassword();

        String nameHmac = validateNameAndLoginId(name, loginId, null);
        validateRoleGroup(req.getRoleGroupId());
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(ErrorMessages.PASSWORD_REQUIRED);
        }

        User user = new User();
        user.setName(name);
        user.setNameHmac(nameHmac);
        user.setNamePrefixHmac(cryptoService.computePrefixHmac(name));
        user.setLoginId(loginId);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRoleGroupId(req.getRoleGroupId());
        userMapper.insert(user, cryptoService.getCryptoKey());
        return userMapper.findById(user.getId(), cryptoService.getCryptoKey());
    }

    public User update(Long id, UserSaveRequest req) {
        String key = cryptoService.getCryptoKey();
        User existing = userMapper.findById(id, key);
        if (existing == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NOT_FOUND);
        }

        String name = trimOrNull(req.getName());
        String loginId = trimOrNull(req.getLoginId());
        String nameHmac = validateNameAndLoginId(name, loginId, id);
        Long roleGroupId = req.getRoleGroupId() != null ? req.getRoleGroupId() : existing.getRoleGroupId();
        validateRoleGroup(roleGroupId);

        User updated = new User();
        updated.setId(id);
        updated.setName(name);
        updated.setNameHmac(nameHmac);
        updated.setNamePrefixHmac(cryptoService.computePrefixHmac(name));
        updated.setLoginId(loginId);
        updated.setRoleGroupId(roleGroupId);
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            updated.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        }
        userMapper.update(updated, key);
        return userMapper.findById(id, key);
    }

    public void delete(Long id) {
        if (userMapper.findById(id, cryptoService.getCryptoKey()) == null) {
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

    private void validateRoleGroup(Long roleGroupId) {
        if (roleGroupId == null) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_REQUIRED);
        }
        if (roleGroupMapper.findById(roleGroupId) == null) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_NOT_FOUND);
        }
    }

    private String validateNameAndLoginId(String name, String loginId, Long selfId) {
        if (name == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NAME_REQUIRED);
        }
        if (loginId == null) {
            throw new IllegalArgumentException(ErrorMessages.LOGIN_ID_REQUIRED);
        }
        String key = cryptoService.getCryptoKey();
        String nameHmac = cryptoService.computeNameHmac(name);
        User sameName = userMapper.findByNameHmac(nameHmac, key);
        if (sameName != null && !sameName.getId().equals(selfId)) {
            throw new OptimisticLockConflictException(ErrorMessages.USER_NAME_ALREADY_EXISTS);
        }
        User sameLoginId = userMapper.findByLoginId(loginId, key);
        if (sameLoginId != null && !sameLoginId.getId().equals(selfId)) {
            throw new OptimisticLockConflictException(ErrorMessages.LOGIN_ID_ALREADY_EXISTS);
        }
        return nameHmac;
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
