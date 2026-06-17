package com.finlab.assistant.infra;

import com.finlab.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 助教密钥静态加密（AES-256-GCM）。主密钥走环境变量 {@code finlab.assistant.crypto-key}（红线：DB 只存密文，主密钥不入库）。
 * 输出 Base64(iv ‖ ciphertext+tag)；GCM 自带完整性校验。未配置主密钥时退化为派生的开发密钥（仅供本地，启动告警）。
 */
@Component
public class AesGcmCipher {

    private static final int IV_LEN = 12;       // GCM 推荐 12 字节
    private static final int TAG_BITS = 128;
    private static final String DEV_FALLBACK = "finlab-dev-insecure-key";

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public AesGcmCipher(@Value("${finlab.assistant.crypto-key:}") String cryptoKey) {
        String material = (cryptoKey == null || cryptoKey.isBlank()) ? DEV_FALLBACK : cryptoKey;
        if (cryptoKey == null || cryptoKey.isBlank()) {
            System.err.println("[WARN] finlab.assistant.crypto-key 未配置，助教密钥用派生的开发密钥加密——"
                    + "生产务必通过环境变量设置 32+ 字节随机主密钥。");
        }
        this.key = new SecretKeySpec(sha256(material), "AES");   // 任意长度 → 固定 256 位
    }

    /** 加密明文 → Base64(iv ‖ ciphertext)。入参 null/空 返回 null（mock 无密钥）。 */
    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) return null;
        try {
            byte[] iv = new byte[IV_LEN];
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = c.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new BusinessException("ASSISTANT_KEY_ENCRYPT_FAILED", "密钥加密失败");
        }
    }

    /** 解密 Base64(iv ‖ ciphertext) → 明文。入参 null/空 返回 null。 */
    public String decrypt(String cipherB64) {
        if (cipherB64 == null || cipherB64.isEmpty()) return null;
        try {
            byte[] all = Base64.getDecoder().decode(cipherB64);
            byte[] iv = new byte[IV_LEN];
            System.arraycopy(all, 0, iv, 0, IV_LEN);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] pt = c.doFinal(all, IV_LEN, all.length - IV_LEN);
            return new String(pt, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new BusinessException("ASSISTANT_KEY_DECRYPT_FAILED", "密钥解密失败（主密钥不匹配或密文损坏）");
        }
    }

    /** 掩码展示：保留尾 4 位，其余以 • 替代（永不回显明文）。null/空 → "未配置"。 */
    public static String mask(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) return "未配置";
        if (plaintext.length() <= 4) return "••••";
        return "••••" + plaintext.substring(plaintext.length() - 4);
    }

    private static byte[] sha256(String s) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
