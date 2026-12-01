package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.dto.UserPageResponse;
import com.webDevelopmentLearning.kintai.dto.UserSaveRequest;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.RoleGroupMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class UserService {

    private static final String HIRAGANA_PATTERN = "^[ぁ-んー]+$";

    private final UserMapper userMapper;
    private final RoleGroupMapper roleGroupMapper;
    private final PasswordEncoder passwordEncoder;
    private final CryptoHelper cryptoHelper;

    @Transactional(readOnly = true)
    public List<User> findAll(String prefix) {
        String key = cryptoHelper.getCryptoKey();
        String normalized = cryptoHelper.normalize(prefix);
        if (normalized.isEmpty()) {
            return userMapper.findAll(key);
        }
        if (!normalized.matches(HIRAGANA_PATTERN)) {
            throw new IllegalArgumentException(ErrorMessages.USER_NAME_KANA_HIRAGANA_ONLY);
        }
        String prefixHmac = cryptoHelper.computePrefixHmac(normalized);
        return userMapper.findByPrefixHmac(prefixHmac, key);
    }

    @Transactional(readOnly = true)
    public UserPageResponse findPage(String prefix, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 1);

        String normalized = cryptoHelper.normalize(prefix);
        String prefixHmac = null;
        if (!normalized.isEmpty()) {
            if (!normalized.matches(HIRAGANA_PATTERN)) {
                throw new IllegalArgumentException(ErrorMessages.USER_NAME_KANA_HIRAGANA_ONLY);
            }
            prefixHmac = cryptoHelper.computePrefixHmac(normalized);
        }

        long total = userMapper.countByPrefixHmac(prefixHmac);
        int totalPages = total == 0 ? 1 : (int) Math.ceil((double) total / safeSize);
        if (safePage > totalPages) {
            safePage = totalPages;
        }
        int offset = (safePage - 1) * safeSize;
        List<User> items = total == 0
                ? List.of()
                : userMapper.findPage(prefixHmac, safeSize, offset, cryptoHelper.getCryptoKey());

        return new UserPageResponse(items, total, safePage, safeSize, totalPages);
    }

    public User create(UserSaveRequest req) {
        String name = trimOrNull(req.getName());
        String nameKana = normalizeHiraganaRequired(req.getNameKana());
        String loginId = trimOrNull(req.getLoginId());
        String password = req.getPassword();

        String nameHmac = validateNameAndLoginId(name, loginId, null);
        validateRoleGroup(req.getRoleGroupId());
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(ErrorMessages.PASSWORD_REQUIRED);
        }

        User user = new User();
        user.setName(name);
        user.setNameKana(nameKana);
        user.setNameHmac(nameHmac);
        user.setNamePrefixHmac(cryptoHelper.computePrefixHmac(nameKana));
        user.setLoginId(loginId);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRoleGroupId(req.getRoleGroupId());
        userMapper.insert(user, cryptoHelper.getCryptoKey());
        return userMapper.findById(user.getId(), cryptoHelper.getCryptoKey());
    }

    public User update(Long id, UserSaveRequest req) {
        String key = cryptoHelper.getCryptoKey();
        User existing = userMapper.findById(id, key);
        if (existing == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NOT_FOUND);
        }

        String rawName = trimOrNull(req.getName());
        String rawNameKana = trimOrNull(req.getNameKana());
        String rawLoginId = trimOrNull(req.getLoginId());
        String rawPassword = req.getPassword() != null && !req.getPassword().isBlank() ? req.getPassword() : null;
        Long rawRoleGroupId = req.getRoleGroupId();

        if (rawName == null && rawNameKana == null && rawLoginId == null && rawPassword == null && rawRoleGroupId == null) {
            throw new IllegalArgumentException(ErrorMessages.NO_UPDATE_FIELDS);
        }

        String name = rawName != null ? rawName : existing.getName();
        String nameKana = rawNameKana != null ? validateHiragana(rawNameKana) : existing.getNameKana();
        String loginId = rawLoginId != null ? rawLoginId : existing.getLoginId();
        String nameHmac = validateNameAndLoginId(name, loginId, id);
        Long roleGroupId = rawRoleGroupId != null ? rawRoleGroupId : existing.getRoleGroupId();
        validateRoleGroup(roleGroupId);

        User updated = new User();
        updated.setId(id);
        updated.setName(name);
        updated.setNameKana(nameKana);
        updated.setNameHmac(nameHmac);
        updated.setNamePrefixHmac(cryptoHelper.computePrefixHmac(nameKana));
        updated.setLoginId(loginId);
        updated.setRoleGroupId(roleGroupId);
        if (rawPassword != null) {
            updated.setPasswordHash(passwordEncoder.encode(rawPassword));
        }
        userMapper.update(updated, key);
        return userMapper.findById(id, key);
    }

    public void delete(Long id) {
        if (userMapper.findById(id, cryptoHelper.getCryptoKey()) == null) {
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
        String key = cryptoHelper.getCryptoKey();
        String nameHmac = cryptoHelper.computeNameHmac(name);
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

    private String normalizeHiraganaRequired(String value) {
        String trimmed = trimOrNull(value);
        if (trimmed == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NAME_KANA_REQUIRED);
        }
        return validateHiragana(trimmed);
    }

    private String validateHiragana(String value) {
        String normalized = cryptoHelper.normalize(value);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(ErrorMessages.USER_NAME_KANA_REQUIRED);
        }
        if (!normalized.matches(HIRAGANA_PATTERN)) {
            throw new IllegalArgumentException(ErrorMessages.USER_NAME_KANA_HIRAGANA_ONLY);
        }
        return normalized;
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
