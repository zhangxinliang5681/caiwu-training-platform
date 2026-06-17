package com.finlab.assistant.infra;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 密钥静态加密单测：往返一致 / 密文≠明文 / 随机 IV 致同明文密文不同 / 掩码不泄明文。 */
class AesGcmCipherTest {

    private final AesGcmCipher cipher = new AesGcmCipher("test-master-key-please-rotate");

    @Test
    void 加解密往返一致_且密文不等于明文() {
        String plain = "sk-deepseek-abcdef123456";
        String enc = cipher.encrypt(plain);
        assertNotNull(enc);
        assertNotEquals(plain, enc, "落库的应是密文");
        assertFalse(enc.contains(plain), "密文不得包含明文");
        assertEquals(plain, cipher.decrypt(enc));
    }

    @Test
    void 同明文两次加密密文不同_随机IV() {
        String plain = "sk-key";
        assertNotEquals(cipher.encrypt(plain), cipher.encrypt(plain), "随机 IV → 密文应不同");
    }

    @Test
    void 空值返回null() {
        assertNull(cipher.encrypt(null));
        assertNull(cipher.encrypt(""));
        assertNull(cipher.decrypt(null));
    }

    @Test
    void 掩码只露尾4位不泄明文() {
        assertEquals("未配置", AesGcmCipher.mask(null));
        assertEquals("••••3456", AesGcmCipher.mask("sk-xyz3456"));
        assertFalse(AesGcmCipher.mask("sk-secret-key-1234").contains("secret"));
    }

    @Test
    void 主密钥不匹配解密失败() {
        String enc = cipher.encrypt("sk-key");
        AesGcmCipher other = new AesGcmCipher("a-different-master-key");
        assertThrows(RuntimeException.class, () -> other.decrypt(enc));
    }
}
