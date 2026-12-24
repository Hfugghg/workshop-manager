package probe;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Prints sizes and SHA-256 of downloaded files (excluding .DepotDownloader metadata). */
public final class FileHasher {
    private FileHasher() {}

    public static void printDir(Path dir) {
        if (!Files.isDirectory(dir)) {
            System.out.println("[probe] output dir missing: " + dir);
            return;
        }
        List<Path> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.filter(Files::isRegularFile)
                    .filter(p -> !p.toString().replace('\\', '/').contains("/.DepotDownloader/"))
                    .sorted(Comparator.comparing(Path::toString))
                    .forEach(files::add);
        } catch (IOException e) {
            System.out.println("[probe] walk failed: " + e);
            return;
        }
        System.out.println("[probe] files under " + dir + ":");
        long total = 0;
        for (Path p : files) {
            try {
                long size = Files.size(p);
                total += size;
                System.out.printf("[probe]   %12d  %s  %s%n", size, sha256(p),
                        dir.relativize(p).toString().replace('\\', '/'));
            } catch (Exception e) {
                System.out.println("[probe]   ERROR hashing " + p + ": " + e);
            }
        }
        System.out.println("[probe] total bytes (excluding .DepotDownloader) = " + total + ", files = " + files.size());
    }

    public static String sha256(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(p)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
