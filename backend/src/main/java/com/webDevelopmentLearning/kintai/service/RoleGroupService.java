package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.dto.RoleGroupSaveRequest;
import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.RoleGroupMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@Transactional
@RequiredArgsConstructor
public class RoleGroupService {

    private static final Set<String> PROTECTED_CODES = Set.of("ADMIN", "GENERAL");

    private final RoleGroupMapper roleGroupMapper;

    @Transactional(readOnly = true)
    public List<RoleGroup> findAll() {
        return roleGroupMapper.findAll();
    }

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

    public RoleGroup update(Long id, RoleGroupSaveRequest req) {
        RoleGroup existing = roleGroupMapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_NOT_FOUND);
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

    public void delete(Long id) {
        RoleGroup existing = roleGroupMapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_NOT_FOUND);
        }
        if (PROTECTED_CODES.contains(existing.getCode())) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_SYSTEM_PROTECTED);
        }
        if (roleGroupMapper.countUsersByRoleGroupId(id) > 0) {
            throw new IllegalArgumentException(ErrorMessages.ROLE_GROUP_IN_USE);
        }
        roleGroupMapper.deleteById(id);
    }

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
