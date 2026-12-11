package com.desertkun.brainout.online;

import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Base64;

public final class FriendsAccounts {
    private static Path directory(String login) {
        if (login == null || !login.matches("[a-z][a-z0-9_-]{0,23}")) {
            throw new IllegalArgumentException("Invalid login");
        }
        return Paths.get("accounts", login);
    }

    public static boolean authenticate(String login, String secret) {
        if (secret == null || !secret.matches("[A-Za-z0-9_-]{43}")) return false;
        try {
            byte[] expected = Base64.getDecoder().decode(
                new String(Files.readAllBytes(directory(login).resolve("key.sha256")), StandardCharsets.US_ASCII).trim());
            byte[] actual = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.US_ASCII));
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    public static JSONObject load(String login) throws IOException {
        return new JSONObject(new String(Files.readAllBytes(directory(login).resolve("profile.json")), StandardCharsets.UTF_8));
    }

    public static void save(String login, JSONObject data) throws IOException {
        Path dir = directory(login);
        Path temporary = Files.createTempFile(dir, "progress-", ".tmp");
        try {
            Files.write(temporary, data.toString(2).getBytes(StandardCharsets.UTF_8));
            Files.move(temporary, dir.resolve("profile.json"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
