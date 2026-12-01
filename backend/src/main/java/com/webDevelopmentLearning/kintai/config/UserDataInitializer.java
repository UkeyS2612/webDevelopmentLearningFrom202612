package com.webDevelopmentLearning.kintai.config;

import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * パスワード未設定の初期ユーザーに初期パスワード (pass1234) を設定する
 */
@Component
@RequiredArgsConstructor
public class UserDataInitializer implements ApplicationRunner {

    private static final String DEFAULT_INITIAL_PASSWORD = "pass1234";

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        List<User> users = userMapper.findAll();
        for (User user : users) {
            if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
                user.setPasswordHash(passwordEncoder.encode(DEFAULT_INITIAL_PASSWORD));
                userMapper.update(user);
            }
        }
    }
}
