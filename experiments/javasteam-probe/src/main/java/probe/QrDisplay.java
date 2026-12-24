package probe;

import pro.leaco.console.qrcode.ConsoleQrcode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Renders the rotating QR challenge URL to the console and to a file watched by qr_viewer.py. */
public final class QrDisplay {
    private final Path urlFile;

    public QrDisplay(Path urlFile) {
        this.urlFile = urlFile;
    }

    public void draw(String challengeUrl) {
        System.out.println();
        System.out.println("[probe] QR challenge URL: " + challengeUrl);
        try {
            Files.createDirectories(urlFile.getParent());
            Files.writeString(urlFile, challengeUrl, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.out.println("[probe] could not write qr url file: " + e);
        }
        try {
            ConsoleQrcode.INSTANCE.print(challengeUrl);
        } catch (Throwable t) {
            System.out.println("[probe] console QR render failed: " + t);
        }
    }
}
