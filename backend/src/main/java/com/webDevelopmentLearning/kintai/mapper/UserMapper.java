package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 社員マスタ（{@code users}）への DB アクセスを行う MyBatis Mapper。
 * 氏名・ふりがなは PostgreSQL の {@code pgp_sym_encrypt} / {@code pgp_sym_decrypt} で暗号化・復号される。
 */
@Mapper
public interface UserMapper {

    /**
     * 全社員を復号して ID 昇順で取得する。
     */
    List<User> findAll(@Param("cryptoKey") String cryptoKey);

    /**
     * ふりがな先頭2文字の HMAC に一致する社員候補を抽出する（サジェスト・絞り込み用）。
     */
    List<User> findByPrefixHmac(
            @Param("prefixHmac") String prefixHmac,
            @Param("cryptoKey") String cryptoKey
    );

    /**
     * ページネーション付きで社員一覧を取得する。{@code prefixHmac} が null でない場合は前方一致候補で絞り込む。
     */
    List<User> findPage(
            @Param("prefixHmac") String prefixHmac,
            @Param("limit") int limit,
            @Param("offset") int offset,
            @Param("cryptoKey") String cryptoKey
    );

    /**
     * 検索条件（{@code prefixHmac}）に一致する社員件数を取得する。
     */
    long countByPrefixHmac(@Param("prefixHmac") String prefixHmac);

    /**
     * 主キー（ID）で社員を1件取得する。
     */
    User findById(@Param("id") Long id, @Param("cryptoKey") String cryptoKey);

    /**
     * ログインIDで社員を1件取得する（ログイン認証・重複チェック用）。
     */
    User findByLoginId(@Param("loginId") String loginId, @Param("cryptoKey") String cryptoKey);

    /**
     * 氏名 HMAC で社員を1件取得する（氏名の重複チェック用）。
     */
    User findByNameHmac(@Param("nameHmac") String nameHmac, @Param("cryptoKey") String cryptoKey);

    /**
     * 全社員数を取得する（最後の1名削除防止チェック用）。
     */
    int countAll();

    /**
     * 指定社員に紐づく勤怠実績の件数を取得する（削除前の使用中チェック用）。
     */
    int countAttendancesByUserId(@Param("userId") Long userId);

    /**
     * 社員を新規登録する（氏名・ふりがなは SQL 内で暗号化して保存する）。
     */
    int insert(@Param("user") User user, @Param("cryptoKey") String cryptoKey);

    /**
     * 社員情報を更新する（{@code passwordHash} が null でない場合のみパスワードも更新する）。
     */
    int update(@Param("user") User user, @Param("cryptoKey") String cryptoKey);

    /**
     * 指定IDの社員を削除する。
     */
    int deleteById(@Param("id") Long id);
}
