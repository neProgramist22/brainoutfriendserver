package com.desertkun.brainout.client;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import org.json.JSONObject;

final class SessionGuard {
    private static String expectedBuild() {
        try {
            Path jar = Paths.get(SessionGuard.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            String digest = new String(Files.readAllBytes(jar.resolveSibling("client.sha256")),
                StandardCharsets.US_ASCII).trim();
            if (digest.matches("[a-f0-9]{64}")) return com.desertkun.brainout.Version.VERSION + "/" + digest;
        } catch (Exception ignored) {}
        System.err.println("Missing or invalid client.sha256 beside the server jar");
        return null;
    }

    private static final String EXPECTED = expectedBuild();
    private static final Path LOG = Paths.get("security.log");
    private final HashMap<String,Integer> counts = new HashMap<>();
    private String build = "unknown";

    boolean accepts(String login, String value) {
        build = value != null && value.matches("[a-zA-Z0-9._/-]{1,96}") ? value : "invalid";
        if (EXPECTED != null && EXPECTED.equals(value)) return true;
        record(login, "version", EXPECTED == null ? "missing server fingerprint" : EXPECTED, build);
        return false;
    }

    synchronized void record(String user, String event, String expected, String actual) {
        int count = counts.merge(event, 1, Integer::sum);
        // Keep the first event and powers of two during a burst.
        if ((count & (count - 1)) != 0) return;
        String name = user == null ? "unknown" : user.substring(0, Math.min(64,user.length()));
        JSONObject row = new JSONObject().put("time", Instant.now().toString()).put("account", name)
            .put("build", build).put("event", event).put("expected", expected)
            .put("actual", actual).put("count", count);
        synchronized (SessionGuard.class) {
            try {
                if (Files.exists(LOG) && Files.size(LOG) >= 4194304)
                    Files.move(LOG, Paths.get("security.previous.log"), StandardCopyOption.REPLACE_EXISTING);
                Files.write(LOG, (row.toString() + "\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (java.io.IOException e) {
                System.err.println("Cannot write security.log: " + e.getMessage());
            }
        }
    }
}
