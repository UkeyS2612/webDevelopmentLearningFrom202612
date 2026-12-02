package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.generated.model.UserCreateRequest;
import com.webDevelopmentLearning.kintai.generated.model.UserPageResponse;
import com.webDevelopmentLearning.kintai.generated.model.UserUpdateRequest;
import com.webDevelopmentLearning.kintai.mapper.RoleGroupMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import com.webDevelopmentLearning.kintai.util.DtoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 社員マスタの検索・ページング取得・登録・更新・削除を行うサービス。
 * 個人情報保護のため氏名・ふりがなは DB 上で暗号化し、検索・重複チェックには HMAC ブラインドインデックスを用いる。
 */
@Service
@Transactional
@RequiredArgsConstructor
public class UserService {

    /** ふりがな入力チェック用の正規表現（ひらがな・長音記号のみ許可） */
    private static final String HIRAGANA_PATTERN = "^[ぁ-んー]+$";

    private final UserMapper userMapper;
    private final RoleGroupMapper roleGroupMapper;
    private final PasswordEncoder passwordEncoder;
    private final CryptoHelper cryptoHelper;

    /**
     * 社員一覧を取得する。{@code prefix}（ひらがな）が指定された場合は先頭2文字の HMAC で絞り込む。
     */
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

    /**
     * 社員一覧をページネーション付きで取得する。
     *
     * @param prefix 検索キーワード（ひらがな。空なら全件）
     * @param page   ページ番号（1始まり）
     * @param size   1ページあたり件数（1〜100 にクランプ）
     */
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

        // 検索条件に一致する総件数から総ページ数を算出し、範囲外ページを補正
        long total = userMapper.countByPrefixHmac(prefixHmac);
        int totalPages = total == 0 ? 1 : (int) Math.ceil((double) total / safeSize);
        if (safePage > totalPages) {
            safePage = totalPages;
        }
        int offset = (safePage - 1) * safeSize;
        List<User> items = total == 0
                ? List.of()
                : userMapper.findPage(prefixHmac, safeSize, offset, cryptoHelper.getCryptoKey());

        return new UserPageResponse(DtoMapper.toUserResponseList(items), total, safePage, safeSize, totalPages);
    }

    /**
     * 社員を新規登録する。パスワードは BCrypt でハッシュ化し、氏名・ふりがなは暗号化して保存する。
     */
    public User create(UserCreateRequest req) {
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

    /**
     * 社員情報を部分更新する。未入力（null/空文字）の項目は既存の値を維持する。
     */
    public User update(Long id, UserUpdateRequest req) {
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

        // 変更項目が1つも指定されていない場合はエラー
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

    /**
     * 指定IDの社員を削除する。最後の1名または勤怠データが存在する社員は削除不可。
     */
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

    /** 権限グループIDの必須・実在チェック */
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
