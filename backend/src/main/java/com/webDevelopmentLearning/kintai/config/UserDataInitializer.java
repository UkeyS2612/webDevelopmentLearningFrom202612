package com.webDevelopmentLearning.kintai.config;

import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.service.CryptoService;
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
    private final CryptoService cryptoService;

    @Override
    public void run(ApplicationArguments args) {
        String key = cryptoService.getCryptoKey();
        List<User> users = userMapper.findAll(key);
        for (User user : users) {
            if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
                user.setNameHmac(cryptoService.computeNameHmac(user.getName()));
                String kanaSource = user.getNameKana() != null && !user.getNameKana().isBlank()
                        ? user.getNameKana()
                        : user.getName();
                user.setNamePrefixHmac(cryptoService.computePrefixHmac(kanaSource));
                user.setPasswordHash(passwordEncoder.encode(DEFAULT_INITIAL_PASSWORD));
                userMapper.update(user, key);
            }
        }
    }
}
