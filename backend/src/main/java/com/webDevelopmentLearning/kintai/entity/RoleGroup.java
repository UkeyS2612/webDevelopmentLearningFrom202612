package com.webDevelopmentLearning.kintai.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RoleGroup {
    private Long id;
    private String code;
    private String name;
    private Boolean canViewAll;
    private LocalDateTime createdAt;
}
