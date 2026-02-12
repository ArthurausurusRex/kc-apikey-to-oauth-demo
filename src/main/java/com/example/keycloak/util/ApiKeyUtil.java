package com.example.keycloak.util;

import org.apache.commons.codec.binary.Hex;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Utility class for API key operations.
 */
public class ApiKeyUtil {

    private ApiKeyUtil() {
        // Utility class - prevent instantiation
    }

    /**
     * Hashes an API key using SHA-256 and returns the hex-encoded string.
     *
     * @param apiKey the plain text API key
     * @return the SHA-256 hash as a lowercase hex string
     * @throws RuntimeException if SHA-256 algorithm is not available
     */
    public static String hashApiKey(String apiKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(apiKey.getBytes(StandardCharsets.UTF_8));
            return Hex.encodeHexString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Error hashing API key: SHA-256 algorithm not available", e);
        }
    }
}
