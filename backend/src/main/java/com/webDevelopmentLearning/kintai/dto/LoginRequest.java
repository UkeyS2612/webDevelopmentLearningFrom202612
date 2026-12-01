package com.webDevelopmentLearning.kintai.dto;

import lombok.Data;

@Data
public class LoginRequest {
    private String loginId;
    private String password;
}
