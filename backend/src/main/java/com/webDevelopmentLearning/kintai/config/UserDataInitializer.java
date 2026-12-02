package com.webDevelopmentLearning.kintai.config;

import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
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
    private final CryptoHelper cryptoHelper;

    /**
     * アプリ起動時に全ユーザーを走査し、パスワードハッシュが未設定のレコードに対して
     * 初期パスワードと暗号化用ブラインドインデックス（HMAC）を補完する。
     *
     * @param args アプリケーション起動引数
     */
    @Override
    public void run(ApplicationArguments args) {
        String key = cryptoHelper.getCryptoKey();
        // DB から全ユーザーを復号して取得
        List<User> users = userMapper.findAll(key);
        for (User user : users) {
            if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
                // 氏名完全一致検索用の HMAC と、前方一致検索用の先頭2文字 HMAC を生成
                user.setNameHmac(cryptoHelper.computeNameHmac(user.getName()));
                String kanaSource = user.getNameKana() != null && !user.getNameKana().isBlank()
                        ? user.getNameKana()
                        : user.getName();
                user.setNamePrefixHmac(cryptoHelper.computePrefixHmac(kanaSource));
                // 初期パスワードを BCrypt でハッシュ化して DB を更新
                user.setPasswordHash(passwordEncoder.encode(DEFAULT_INITIAL_PASSWORD));
                userMapper.update(user, key);
            }
        }
    }
}
