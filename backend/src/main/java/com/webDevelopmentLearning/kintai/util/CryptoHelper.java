package com.webDevelopmentLearning.kintai.util;

import lombok.Getter;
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

    public CryptoHelper(
            @Value("${app.crypto.key:kintai-dev-secret-key}") String cryptoKey,
            @Value("${app.crypto.hmac-key:kintai-dev-hmac-key}") String hmacKey
    ) {
        this.cryptoKey = cryptoKey;
        this.hmacKeyBytes = hmacKey.getBytes(StandardCharsets.UTF_8);
    }

    public String computeNameHmac(String name) {
        return hmacSha256Hex(normalize(name));
    }

    public String computePrefixHmac(String nameOrPrefix) {
        String normalized = normalize(nameOrPrefix);
        String prefix = normalized.substring(0, Math.min(2, normalized.length()));
        return hmacSha256Hex(prefix);
    }

    public String normalize(String value) {
        if (value == null) return "";
        return value.replaceAll("\\s+", "");
    }

    private String hmacSha256Hex(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKeyBytes, "HmacSHA256"));
            byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 の計算に失敗しました。", e);
        }
    }
}
