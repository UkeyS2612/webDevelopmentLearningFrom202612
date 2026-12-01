package com.webDevelopmentLearning.kintai.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class User {
    private Long id;
    private String name;
    private String nameKana;
    @JsonIgnore
    private String nameHmac;
    @JsonIgnore
    private String namePrefixHmac;
    private String loginId;
    @JsonIgnore
    private String passwordHash;
    private Long roleGroupId;
    private String roleGroupCode;
    private String roleGroupName;
    private Boolean canViewAll;
    private LocalDateTime createdAt;
}
