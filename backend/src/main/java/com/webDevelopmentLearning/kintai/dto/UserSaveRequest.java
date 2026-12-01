package com.webDevelopmentLearning.kintai.dto;

import lombok.Data;

@Data
public class UserSaveRequest {
    private String name;
    private String nameKana;
    private String loginId;
    private String password;
    private Long roleGroupId;
}
