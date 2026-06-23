package com.nextalk.crypto;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;

// AES-256/CBC з випадковим IV на кожен виклик encrypt.
// IV (16 байт) передається разом із шифротекстом: перші 16 байт результату — IV.
public class AesService {

    private static final String ALGORITHM = "AES/CBC/PKCS5Padding";
    private static final int IV_LEN = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec keySpec;

    // keyBytes має бути 32 байти (256 біт)
    public AesService(byte[] keyBytes) {
        if (keyBytes.length != 32) {
            throw new IllegalArgumentException("AES-256 key must be 32 bytes, got: " + keyBytes.length);
        }
        this.keySpec = new SecretKeySpec(keyBytes, "AES");
    }

    // Повертає IV(16) + ciphertext
    public byte[] encrypt(byte[] plaintext) throws Exception {
        byte[] iv = new byte[IV_LEN];
        RANDOM.nextBytes(iv);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, new IvParameterSpec(iv));
        byte[] ciphertext = cipher.doFinal(plaintext);

        byte[] result = new byte[IV_LEN + ciphertext.length];
        System.arraycopy(iv, 0, result, 0, IV_LEN);
        System.arraycopy(ciphertext, 0, result, IV_LEN, ciphertext.length);
        return result;
    }

    // Очікує IV(16) + ciphertext
    public byte[] decrypt(byte[] ivAndCiphertext) throws Exception {
        if (ivAndCiphertext.length < IV_LEN) {
            throw new IllegalArgumentException("Data too short to contain IV");
        }
        byte[] iv = new byte[IV_LEN];
        System.arraycopy(ivAndCiphertext, 0, iv, 0, IV_LEN);

        byte[] ciphertext = new byte[ivAndCiphertext.length - IV_LEN];
        System.arraycopy(ivAndCiphertext, IV_LEN, ciphertext, 0, ciphertext.length);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, keySpec, new IvParameterSpec(iv));
        return cipher.doFinal(ciphertext);
    }
}
