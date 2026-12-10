import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.Base64;
import org.json.JSONObject;

class CreateAccount {
    public static void main(String[] args) {
        try {
            System.out.print("New login (lowercase letters, digits, - or _): ");
            System.out.flush();
            String login = new BufferedReader(new InputStreamReader(System.in)).readLine();
            if (login == null || !login.matches("[a-z][a-z0-9_-]{0,23}") ||
                login.matches("con|prn|aux|nul|com[0-9]|lpt[0-9]")) {
                throw new IOException("Invalid login. Example: friend4");
            }
            Path created = create(login);
            System.out.println("Invitation created: " + created.toAbsolutePath());
        } catch (Exception e) {
            System.err.println("Could not create account: " + e.getMessage());
            System.exit(1);
        }
    }

    private static Path create(String login) throws Exception {
        Path store = Files.createDirectories(Paths.get("server", "accounts"));
        Path invitations = Files.createDirectories(Paths.get("Invitations"));
        Path account = store.resolve(login);
        Path invite = invitations.resolve(login);
        if (Files.exists(account) || Files.exists(invite)) throw new IOException("Account already exists: " + login);
        JSONObject profile = new JSONObject(Files.readString(Paths.get("server", "new-player.json"), StandardCharsets.UTF_8));
        profile.put("name", login);
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        String hash = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
                .digest(secret.getBytes(StandardCharsets.US_ASCII)));
        Path staging = Files.createTempDirectory(store, ".new-");
        Path ticket = invite.resolve("account.txt");
        boolean reserved = false;
        boolean published = false;
        try {
            Files.createDirectory(invite);
            reserved = true;
            Files.writeString(staging.resolve("profile.json"), profile.toString(2));
            Files.writeString(staging.resolve("key.sha256"), hash);
            Files.writeString(ticket, login + "\r\n" + secret + "\r\n", StandardOpenOption.CREATE_NEW);
            Files.move(staging, account);
            published = true;
            return ticket;
        } finally {
            if (!published) {
                if (reserved) {
                    Files.deleteIfExists(ticket);
                    Files.deleteIfExists(invite);
                }
                Files.deleteIfExists(staging.resolve("key.sha256"));
                Files.deleteIfExists(staging.resolve("profile.json"));
                Files.deleteIfExists(staging);
            }
        }
    }
}
