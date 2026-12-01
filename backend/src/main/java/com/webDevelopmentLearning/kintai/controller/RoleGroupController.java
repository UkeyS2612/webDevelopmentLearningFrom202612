package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.dto.RoleGroupSaveRequest;
import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.service.AuthService;
import com.webDevelopmentLearning.kintai.service.RoleGroupService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/role-groups")
@RequiredArgsConstructor
public class RoleGroupController {

    private final RoleGroupService roleGroupService;
    private final AuthService authService;

    @GetMapping
    public List<RoleGroup> getRoleGroups(HttpSession session) {
        authService.requireSessionUser(session);
        return roleGroupService.findAll();
    }

    @PostMapping
    public ResponseEntity<RoleGroup> createRoleGroup(
            @RequestBody RoleGroupSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(roleGroupService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RoleGroup> updateRoleGroup(
            @PathVariable Long id,
            @RequestBody RoleGroupSaveRequest request,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        return ResponseEntity.ok(roleGroupService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRoleGroup(
            @PathVariable Long id,
            HttpSession session
    ) {
        authService.requireAdmin(session);
        roleGroupService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
