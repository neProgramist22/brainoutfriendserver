package com.desertkun.brainout.client.states;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.TreeMap;

final class BuildFingerprint {
    private static String hash(Path file) throws Exception {
        MessageDigest h = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) != -1;) h.update(buf, 0, n);
        }
        return hex(h.digest());
    }

    private static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        for (byte b : bytes) text.append(String.format("%02x", b & 255));
        return text.toString();
    }

    static String read() throws Exception {
        TreeMap<String,String> files = new TreeMap<>();
        Path jar = Paths.get(BuildFingerprint.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        files.put("client/brainout-desktop.jar", hash(jar));
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(Paths.get("packages"), "*.zip")) {
            for (Path path : paths) files.put("client/packages/" + path.getFileName(), hash(path));
        }
        MessageDigest h = MessageDigest.getInstance("SHA-256");
        files.forEach((path, value) -> h.update((path + "=" + value + "\n").getBytes(StandardCharsets.UTF_8)));
        return hex(h.digest());
    }
}
