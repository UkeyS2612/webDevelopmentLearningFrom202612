package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserMapper userMapper;

    public UserController(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @GetMapping
    public List<User> getUsers() {
        return userMapper.findAll();
    }
}
