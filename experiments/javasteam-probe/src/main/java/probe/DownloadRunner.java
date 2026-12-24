package probe;

import in.dragonbra.javasteam.depotdownloader.DepotDownloader;
import in.dragonbra.javasteam.depotdownloader.IDownloadListener;
import in.dragonbra.javasteam.depotdownloader.data.DownloadItem;
import in.dragonbra.javasteam.depotdownloader.data.PubFileItem;
import in.dragonbra.javasteam.depotdownloader.data.UgcItem;
import in.dragonbra.javasteam.steam.handlers.steamapps.License;
import in.dragonbra.javasteam.steam.steamclient.SteamClient;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Downloads one Workshop item and prints a hash report. */
public final class DownloadRunner implements IDownloadListener {
    private final ProbeOptions opts;
    private final SteamClient steamClient;
    private final List<License> licenses;
    private final OkHttpClient webClient;

    public DownloadRunner(ProbeOptions opts, SteamClient steamClient, List<License> licenses, OkHttpClient webClient) {
        this.opts = opts;
        this.steamClient = steamClient;
        this.licenses = licenses;
        this.webClient = webClient;
    }

    public boolean run() {
        long t0 = System.currentTimeMillis();
        try {
            System.out.println("[probe] downloading app " + opts.appId + " pubfile " + opts.itemId + " -> " + opts.outDir);
            try (DepotDownloader dd = new DepotDownloader(
                    steamClient, licenses, opts.debug, false, 8, 8, 1)) {
                dd.addListener(this);
                WorkshopPatch.ensureFileTypesSupported();

                DownloadItem item;
                if (!opts.useUgcItem) {
                    // 1.8.0 constructor: (appId, pubFile, installToGameNameDirectory, installDirectory, verify, downloadManifestOnly)
                    item = new PubFileItem(opts.appId, opts.itemId, false, opts.outDir.toString(), false, false);
                } else {
                    long hcontent = resolveHcontentFile(opts.itemId);
                    System.out.println("[probe] resolved hcontent_file = " + hcontent + "; using UgcItem");
                    item = new UgcItem(opts.appId, hcontent, false, opts.outDir.toString(), false, false);
                }
                dd.add(item);
                dd.finishAdding();
                dd.awaitCompletion();
                dd.removeListener(this);
            }
            System.out.println("[probe] download finished in " + ((System.currentTimeMillis() - t0) / 1000.0) + " s");
            FileHasher.printDir(opts.outDir);
            return true;
        } catch (Throwable t) {
            System.err.println("[probe] download failed: " + t);
            t.printStackTrace();
            return false;
        }
    }

    private long resolveHcontentFile(long publishedFileId) throws Exception {
        FormBody form = new FormBody.Builder()
                .add("itemcount", "1")
                .add("publishedfileids[0]", String.valueOf(publishedFileId))
                .build();
        Request req = new Request.Builder()
                .url("https://api.steampowered.com/ISteamRemoteStorage/GetPublishedFileDetails/v1/")
                .post(form)
                .build();
        try (Response resp = webClient.newCall(req).execute()) {
            String body = resp.body() == null ? "" : resp.body().string();
            if (!resp.isSuccessful()) throw new IllegalStateException("GetPublishedFileDetails HTTP " + resp.code());
            Matcher m = Pattern.compile("\"hcontent_file\"\\s*:\\s*\"?(\\d+)\"?").matcher(body);
            if (m.find()) return Long.parseLong(m.group(1));
            throw new IllegalStateException("hcontent_file not found in response");
        }
    }

    @Override
    public void onItemAdded(DownloadItem item) {
        System.out.println("[probe] item queued");
    }

    @Override
    public void onDownloadStarted(DownloadItem item) {
        System.out.println("[probe] download started");
    }

    @Override
    public void onDownloadCompleted(DownloadItem item) {
        System.out.println("[probe] onDownloadCompleted");
    }

    @Override
    public void onDownloadFailed(DownloadItem item, Throwable error) {
        System.err.println("[probe] onDownloadFailed: " + error);
    }

    @Override
    public void onStatusUpdate(String message) {
        System.out.println("[probe] status: " + message);
    }

    @Override
    public void onFileCompleted(int depotId, String fileName, float depotPercentComplete) {
        System.out.printf("[probe] file %s (%.1f%%)%n", fileName, depotPercentComplete * 100f);
    }

    @Override
    public void onChunkCompleted(int depotId, float depotPercentComplete, long compressedBytes, long uncompressedBytes) {
        System.out.printf("[probe] chunk depot=%d %.1f%% compressed=%d uncompressed=%d%n",
                depotId, depotPercentComplete * 100f, compressedBytes, uncompressedBytes);
    }

    @Override
    public void onDepotCompleted(int depotId, long compressedBytes, long uncompressedBytes) {
        System.out.println("[probe] depot completed: " + depotId + " compressed=" + compressedBytes
                + " uncompressed=" + uncompressedBytes);
    }
}
