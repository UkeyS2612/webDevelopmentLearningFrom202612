package com.webDevelopmentLearning.kintai.util;

import lombok.Getter;
import lombok.SneakyThrows;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

/**
 * 社員名・ふりがなの pgcrypto 暗号化キーおよび HMAC-SHA256 ブラインドインデックス生成ヘルパー
 */
@Component
public class CryptoHelper {

    @Getter
    private final String cryptoKey;
    private final byte[] hmacKeyBytes;

    /**
     * 暗号化キーおよび HMAC 秘密鍵をプロパティから受け取って初期化する。
     * <p>
     * 注意: 本ファイルでは学習・開発環境での動かしやすさを優先してデフォルト値を設定している。
     * 本番環境へ展開する際は、デフォルト値（{@code :kintai-dev-...}）を削除して起動時必須とし、
     * 環境変数やシークレットマネージャから必ず専用の秘密鍵を注入すること。
     *
     * @param cryptoKey PostgreSQL pgcrypto 用の共通暗号化キー
     * @param hmacKey   ブラインドインデックス生成用の HMAC-SHA256 秘密鍵
     */
    public CryptoHelper(
            @Value("${app.crypto.key:kintai-dev-secret-key}") String cryptoKey,
            @Value("${app.crypto.hmac-key:kintai-dev-hmac-key}") String hmacKey
    ) {
        this.cryptoKey = cryptoKey;
        this.hmacKeyBytes = hmacKey.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 氏名（空白除去後）の HMAC-SHA256 ハッシュ値を計算する（完全一致・重複チェック用）。
     *
     * @param name 社員氏名
     * @return 16進文字列の HMAC-SHA256 ダイジェスト
     */
    public String computeNameHmac(String name) {
        return hmacSha256Hex(normalize(name));
    }

    /**
     * 検索文字列の先頭2文字（空白除去後）の HMAC-SHA256 ハッシュ値を計算する。
     * DB の暗号化カラムを直接 LIKE 検索できないため、先頭2文字のブラインドインデックスで絞り込む用途に使う。
     *
     * @param nameOrPrefix ふりがなまたは検索キーワード
     * @return 先頭2文字分の 16進 HMAC-SHA256 ダイジェスト
     */
    public String computePrefixHmac(String nameOrPrefix) {
        String normalized = normalize(nameOrPrefix);
        String prefix = normalized.substring(0, Math.min(2, normalized.length()));
        return hmacSha256Hex(prefix);
    }

    /**
     * 半角・全角スペース等の空白文字を除去して検索用に正規化する。
     *
     * @param value 対象文字列
     * @return 正規化後の文字列（null の場合は空文字）
     */
    public String normalize(String value) {
        if (value == null) return "";
        return value.replaceAll("\\s+", "");
    }

    /**
     * 指定文字列に対して HMAC-SHA256 を計算し、小文字の16進文字列で返す。
     * チェック例外は {@link SneakyThrows} により try-catch せず上位の {@code GlobalExceptionHandler} へ委譲する。
     *
     * @param value ハッシュ化対象の文字列
     * @return 16進表現の HMAC-SHA256 ダイジェスト
     */
    @SneakyThrows(GeneralSecurityException.class)
    private String hmacSha256Hex(String value) {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(hmacKeyBytes, "HmacSHA256"));
        byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }
}
