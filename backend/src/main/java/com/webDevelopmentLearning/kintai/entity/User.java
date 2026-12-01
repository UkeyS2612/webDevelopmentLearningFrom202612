package com.webDevelopmentLearning.kintai.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class User {
    private Long id;
    private String name;
    private String loginId;
    @JsonIgnore
    private String passwordHash;
    private LocalDateTime createdAt;
}
