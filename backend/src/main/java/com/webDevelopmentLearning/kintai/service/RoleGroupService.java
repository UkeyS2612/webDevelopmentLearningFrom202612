package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.exception.ResourceNotFoundException;
import com.webDevelopmentLearning.kintai.generated.model.RoleGroupSaveRequest;
import com.webDevelopmentLearning.kintai.mapper.RoleGroupMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 権限グループマスタの取得・作成・更新・削除を行うサービス。
 * システム標準の {@code ADMIN}・{@code GENERAL} はコード変更や削除から保護されている。
 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class RoleGroupService {

    /** 削除およびコード・閲覧権限の変更を禁止するシステム標準グループコード */
    private static final Set<String> PROTECTED_CODES = Set.of("ADMIN", "GENERAL");

    private final RoleGroupMapper roleGroupMapper;

    /**
     * 全権限グループを ID 昇順で取得する。
     */
    @Transactional(readOnly = true)
    public List<RoleGroup> findAll() {
        return roleGroupMapper.findAll();
    }

    /**
     * 権限グループを新規作成する（コードは大文字へ正規化される）。
     */
    public RoleGroup create(RoleGroupSaveRequest req) {
        String code = normalizeCode(req.getCode());
        String name = trimOrNull(req.getName());
        validate(code, name, null);

        RoleGroup group = new RoleGroup();
        group.setCode(code);
        group.setName(name);
        group.setCanViewAll(Boolean.TRUE.equals(req.getCanViewAll()));
        roleGroupMapper.insert(group);
        return roleGroupMapper.findById(group.getId());
    }

    /**
     * 権限グループを更新する。
     * システム保護対象グループの場合は表示名のみ変更可能とし、コードと閲覧権限は元の値を維持する。
     */
    public RoleGroup update(Long id, RoleGroupSaveRequest req) {
        RoleGroup existing = roleGroupMapper.findById(id);
        if (existing == null) {
            throw new ResourceNotFoundException(ErrorMessages.ROLE_GROUP_NOT_FOUND);
        }

        String code = PROTECTED_CODES.contains(existing.getCode())
                ? existing.getCode()
                : normalizeCode(req.getCode());
        String name = trimOrNull(req.getName());
        validate(code, name, id);

        RoleGroup updated = new RoleGroup();
        updated.setId(id);
        updated.setCode(code);
        updated.setName(name);
        updated.setCanViewAll(
                PROTECTED_CODES.contains(existing.getCode())
                        ? existing.getCanViewAll()
                        : Boolean.TRUE.equals(req.getCanViewAll())
        );
        roleGroupMapper.update(updated);
        return roleGroupMapper.findById(id);
    }

    /**
     * 権限グループを削除する。保護対象または社員に割り当て済みの場合はエラーとする。
     */
    public void delete(Long id) {
        RoleGroup existing = roleGroupMapper.findById(id);
        if (existing == null) {
            throw new ResourceNotFoundException(ErrorMessages.ROLE_GROUP_NOT_FOUND);
        }
        if (PROTECTED_CODES.contains(existing.getCode())) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_SYSTEM_PROTECTED);
        }
        // 使用中の権限グループは外部キー制約違反になるため事前に件数チェック
        if (roleGroupMapper.countUsersByRoleGroupId(id) > 0) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_IN_USE);
        }
        roleGroupMapper.deleteById(id);
    }

    /**
     * コード・名称の必須チェックおよび他レコードとの重複チェックを行う。
     */
    private void validate(String code, String name, Long selfId) {
        if (code == null) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_CODE_REQUIRED);
        }
        if (name == null) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_NAME_REQUIRED);
        }
        RoleGroup sameCode = roleGroupMapper.findByCode(code);
        if (sameCode != null && !sameCode.getId().equals(selfId)) {
            throw new OptimisticLockConflictException(ErrorMessages.ROLE_GROUP_CODE_ALREADY_EXISTS);
        }
        RoleGroup sameName = roleGroupMapper.findByName(name);
        if (sameName != null && !sameName.getId().equals(selfId)) {
            throw new OptimisticLockConflictException(ErrorMessages.ROLE_GROUP_NAME_ALREADY_EXISTS);
        }
    }

    private String normalizeCode(String value) {
        String trimmed = trimOrNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
