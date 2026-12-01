package com.webDevelopmentLearning.kintai.dto;

import com.webDevelopmentLearning.kintai.entity.User;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class UserPageResponse {
    private List<User> items;
    private long total;
    private int page;
    private int size;
    private int totalPages;
}
