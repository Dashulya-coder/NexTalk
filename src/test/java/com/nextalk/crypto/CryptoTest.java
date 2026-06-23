package com.nextalk.crypto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class CryptoTest {

    private AesService aes;

    @BeforeEach
    void setUp() {
        byte[] key = "NexTalk-AES256-Key-32BytesLong!!".getBytes(StandardCharsets.UTF_8);
        aes = new AesService(key);
    }

    @Test
    void encrypt_decrypt_roundTrip() throws Exception {
        String original = "Hello, NexTalk!";
        byte[] encrypted = aes.encrypt(original.getBytes(StandardCharsets.UTF_8));
        byte[] decrypted = aes.decrypt(encrypted);
        assertEquals(original, new String(decrypted, StandardCharsets.UTF_8));
    }

    @Test
    void encrypt_producesDifferentCiphertextEachTime() throws Exception {
        byte[] data = "same message".getBytes(StandardCharsets.UTF_8);
        byte[] enc1 = aes.encrypt(data);
        byte[] enc2 = aes.encrypt(data);
        // IV is random, so ciphertexts must differ
        assertNotEquals(bytesToHex(enc1), bytesToHex(enc2));
    }

    @Test
    void encrypt_outputContainsIv_first16Bytes() throws Exception {
        byte[] data = "test".getBytes(StandardCharsets.UTF_8);
        byte[] enc1 = aes.encrypt(data);
        byte[] enc2 = aes.encrypt(data);
        // IVs (first 16 bytes) should differ
        String iv1 = bytesToHex(enc1).substring(0, 32);
        String iv2 = bytesToHex(enc2).substring(0, 32);
        assertNotEquals(iv1, iv2);
    }

    @Test
    void wrongKey_cannotDecrypt() {
        byte[] otherKey = "OtherKey-AES256-Key-32BytesLong!".getBytes(StandardCharsets.UTF_8);
        AesService otherAes = new AesService(otherKey);
        assertThrows(Exception.class, () -> {
            byte[] enc = aes.encrypt("secret".getBytes(StandardCharsets.UTF_8));
            otherAes.decrypt(enc);
        });
    }

    @Test
    void invalidKeyLength_throwsException() {
        byte[] shortKey = new byte[16]; // 128-bit, not 256-bit
        assertThrows(IllegalArgumentException.class, () -> new AesService(shortKey));
    }

    @Test
    void hashPassword_isSha256Hex() {
        String hash = HashService.hashPassword("password");
        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]+"));
    }

    @Test
    void hashPassword_sameInput_sameHash() {
        assertEquals(HashService.hashPassword("abc"), HashService.hashPassword("abc"));
    }

    @Test
    void hashPassword_differentInput_differentHash() {
        assertNotEquals(HashService.hashPassword("abc"), HashService.hashPassword("xyz"));
    }

    @Test
    void verifyPassword_correct() {
        String hash = HashService.hashPassword("mypassword");
        assertTrue(HashService.verifyPassword("mypassword", hash));
    }

    @Test
    void verifyPassword_wrong() {
        String hash = HashService.hashPassword("mypassword");
        assertFalse(HashService.verifyPassword("wrongpassword", hash));
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
