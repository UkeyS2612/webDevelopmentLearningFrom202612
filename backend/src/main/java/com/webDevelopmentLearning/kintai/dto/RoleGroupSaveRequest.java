package com.webDevelopmentLearning.kintai.dto;

import lombok.Data;

@Data
public class RoleGroupSaveRequest {
    private String code;
    private String name;
    private Boolean canViewAll;
}
