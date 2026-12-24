package probe;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Persists account name + refresh token in a local file. SENSITIVE: never commit or log the token. */
public final class TokenStore {
    public record Token(String accountName, String refreshToken) {}

    private final Path file;

    public TokenStore(Path file) {
        this.file = file;
    }

    public Token load() {
        if (!Files.isRegularFile(file)) return null;
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            if (lines.size() >= 2 && !lines.get(0).isBlank() && !lines.get(1).isBlank()) {
                return new Token(lines.get(0).trim(), lines.get(1).trim());
            }
        } catch (IOException e) {
            System.out.println("[probe] could not read token file: " + e);
        }
        return null;
    }

    public void save(String accountName, String refreshToken) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, accountName + "\n" + refreshToken + "\n", StandardCharsets.UTF_8);
            System.out.println("[probe] refresh token saved to " + file + " (sensitive, do not share)");
        } catch (IOException e) {
            System.out.println("[probe] WARNING: could not save token: " + e);
        }
    }

    public void delete() {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
        }
    }
}
