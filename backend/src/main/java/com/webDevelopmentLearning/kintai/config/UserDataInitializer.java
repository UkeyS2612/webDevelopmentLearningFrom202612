package com.webDevelopmentLearning.kintai.config;

import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.mapper.RoleGroupMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * アプリ起動時に社員データが 0 件の場合のみ、初期アカウント（admin / user）および
 * ページネーション確認用のデモ社員データを {@link CryptoHelper} の鍵で暗号化して投入する。
 */
@Component
@RequiredArgsConstructor
public class UserDataInitializer implements ApplicationRunner {

    private static final String DEFAULT_INITIAL_PASSWORD = "pass1234";

    private static final String[] LAST_NAMES = {
            "佐藤", "鈴木", "高橋", "田中", "伊藤", "渡辺", "山本", "中村", "小林", "加藤",
            "吉田", "山田", "佐々木", "山口", "松本", "井上", "木村", "林", "斎藤", "清水"
    };
    private static final String[] LAST_KANAS = {
            "さとう", "すずき", "たかはし", "たなか", "いとう", "わたなべ", "やまもと", "なかむら", "こばやし", "かとう",
            "よしだ", "やまだ", "ささき", "やまぐち", "まつもと", "いのうえ", "きむら", "はやし", "さいとう", "しみず"
    };
    private static final String[] FIRST_NAMES = {
            "蓮", "陽菜", "翔太", "美咲", "健太", "花子", "大輔", "彩", "陸", "結衣",
            "拓海", "さくら", "悠人", "真由", "翼", "栞", "颯太", "凛", "太郎", "愛",
            "直樹", "優衣", "和也", "遥", "亮"
    };
    private static final String[] FIRST_KANAS = {
            "れん", "ひな", "しょうた", "みさき", "けんた", "はなこ", "だいすけ", "あや", "りく", "ゆい",
            "たくみ", "さくら", "ゆうと", "まゆ", "つばさ", "しおり", "そうた", "りん", "たろう", "あい",
            "なおき", "ゆい", "かずや", "はるか", "りょう"
    };

    private final UserMapper userMapper;
    private final RoleGroupMapper roleGroupMapper;
    private final PasswordEncoder passwordEncoder;
    private final CryptoHelper cryptoHelper;

    /**
     * 社員テーブルが空（0件）の初期環境でのみ、管理者・一般・デモ社員を一括登録する。
     * 既存データがある環境では何も変更せずそのまま温存する。
     *
     * @param args アプリケーション起動引数
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userMapper.countAll() > 0) {
            return;
        }

        RoleGroup adminGroup = roleGroupMapper.findByCode("ADMIN");
        RoleGroup generalGroup = roleGroupMapper.findByCode("GENERAL");
        if (adminGroup == null || generalGroup == null) {
            return;
        }

        String cryptoKey = cryptoHelper.getCryptoKey();
        String passwordHash = passwordEncoder.encode(DEFAULT_INITIAL_PASSWORD);

        // 初期管理者アカウント & 一般アカウント
        insertUser("管理 太郎", "かんりたろう", "admin", passwordHash, adminGroup.getId(), cryptoKey);
        insertUser("一般 花子", "いっぱんはなこ", "user", passwordHash, generalGroup.getId(), cryptoKey);

        // ページネーション・ひらがな検索確認用のデモ社員（500名）
        int seq = 1;
        for (int i = 0; i < LAST_NAMES.length; i++) {
            for (int j = 0; j < FIRST_NAMES.length; j++) {
                String fullName = LAST_NAMES[i] + " " + FIRST_NAMES[j];
                String fullKana = LAST_KANAS[i] + FIRST_KANAS[j];
                String loginId = String.format("demo%03d", seq++);
                insertUser(fullName, fullKana, loginId, passwordHash, generalGroup.getId(), cryptoKey);
            }
        }
    }

    private void insertUser(
            String name,
            String nameKana,
            String loginId,
            String passwordHash,
            Long roleGroupId,
            String cryptoKey
    ) {
        User user = new User();
        user.setName(name);
        user.setNameKana(nameKana);
        user.setNameHmac(cryptoHelper.computeNameHmac(name));
        user.setNamePrefixHmac(cryptoHelper.computePrefixHmac(nameKana));
        user.setLoginId(loginId);
        user.setPasswordHash(passwordHash);
        user.setRoleGroupId(roleGroupId);
        userMapper.insert(user, cryptoKey);
    }
}
