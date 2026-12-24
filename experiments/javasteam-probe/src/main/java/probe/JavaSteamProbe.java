package probe;

import in.dragonbra.javasteam.enums.EResult;
import in.dragonbra.javasteam.networking.steam3.ProtocolTypes;
import in.dragonbra.javasteam.steam.handlers.steamapps.License;
import in.dragonbra.javasteam.steam.handlers.steamapps.callback.LicenseListCallback;
import in.dragonbra.javasteam.steam.handlers.steamuser.SteamUser;
import in.dragonbra.javasteam.steam.handlers.steamuser.callback.LoggedOffCallback;
import in.dragonbra.javasteam.steam.handlers.steamuser.callback.LoggedOnCallback;
import in.dragonbra.javasteam.steam.steamclient.SteamClient;
import in.dragonbra.javasteam.steam.steamclient.callbackmgr.CallbackManager;
import in.dragonbra.javasteam.steam.steamclient.callbacks.ConnectedCallback;
import in.dragonbra.javasteam.steam.steamclient.callbacks.DisconnectedCallback;
import in.dragonbra.javasteam.steam.steamclient.configuration.SteamConfiguration;
import in.dragonbra.javasteam.util.log.DefaultLogListener;
import in.dragonbra.javasteam.util.log.LogManager;
import okhttp3.OkHttpClient;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Minimal probe for the "standalone Android app" route: QR/token logon against Steam CM with JavaSteam,
 * then download a Workshop item with PubFileItem.
 * NOTE: experimental tool. The refresh token file is sensitive — never commit or share it.
 */
public class JavaSteamProbe {
    private ProbeOptions opts;
    private TokenStore tokens;
    private OkHttpClient webClient;
    private SteamClient steamClient;
    private CallbackManager manager;
    private SteamUser steamUser;
    private LoginFlow login;
    private ExecutorService executor;

    private final CountDownLatch finished = new CountDownLatch(1);
    private final AtomicBoolean connectedOnce = new AtomicBoolean();
    private final AtomicBoolean downloadStarted = new AtomicBoolean();
    private volatile boolean loggedOn;
    private volatile List<License> licenses;
    private volatile boolean isRunning = true;
    private volatile int exitCode = 1;

    public static void main(String[] args) {
        JavaSteamProbe probe = new JavaSteamProbe();
        probe.opts = ProbeOptions.parse(args);
        if (probe.opts.appId <= 0 || probe.opts.itemId <= 0) {
            System.err.println("Usage: JavaSteamProbe --app <appId> --item <publishedFileId> [options]");
            System.exit(64);
        }
        System.out.println("[probe] app=" + probe.opts.appId + " item=" + probe.opts.itemId + " out=" + probe.opts.outDir
                + " token=" + probe.opts.tokenFile + " proxy="
                + (probe.opts.proxySpec.isEmpty() ? "<direct>" : probe.opts.proxySpec)
                + " forceQr=" + probe.opts.forceQr);
        probe.run();
        System.exit(probe.exitCode);
    }

    private void run() {
        if (opts.debug) LogManager.addListener(new DefaultLogListener());

        OkHttpClient httpClient;
        try {
            httpClient = HttpClients.build(opts, false); // fork 1.8.0-wm1 fixes CDN token itself
        } catch (IllegalArgumentException e) {
            System.err.println("[probe] " + e.getMessage());
            exitCode = 64;
            return;
        }
        webClient = httpClient;

        SteamConfiguration config = SteamConfiguration.create(b -> b
                .withHttpClient(httpClient)
                .withProtocolTypes(ProtocolTypes.WEB_SOCKET));
        steamClient = new SteamClient(config);
        manager = new CallbackManager(steamClient);
        steamUser = steamClient.getHandler(SteamUser.class);
        tokens = new TokenStore(opts.tokenFile);
        // Cached pool: the login worker blocks while polling QR auth; reconnect tasks must run concurrently.
        executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "probe-worker");
            t.setDaemon(true);
            return t;
        });
        login = new LoginFlow(steamClient, steamUser, opts, tokens, new QrDisplay(opts.qrUrlFile),
                executor, () -> isRunning && finished.getCount() > 0, t -> fail("login failed", t));

        manager.subscribe(ConnectedCallback.class, this::onConnected);
        manager.subscribe(DisconnectedCallback.class, this::onDisconnected);
        manager.subscribe(LoggedOnCallback.class, this::onLoggedOn);
        manager.subscribe(LoggedOffCallback.class, this::onLoggedOff);
        manager.subscribe(LicenseListCallback.class, this::onLicenseList);

        System.out.println("[probe] connecting to Steam CM (WebSocket)...");
        steamClient.connect();

        long deadline = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(30);
        while (isRunning && System.currentTimeMillis() < deadline) {
            try {
                if (finished.await(500, TimeUnit.MILLISECONDS)) break;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            manager.runWaitCallbacks(200);
        }
        if (finished.getCount() > 0) {
            System.err.println("[probe] timed out or stopped before completion");
            exitCode = 2;
        }
        try {
            manager.runWaitCallbacks(200);
        } catch (Exception ignored) {
        }
        executor.shutdownNow();
        try {
            steamClient.disconnect();
        } catch (Exception ignored) {
        }
    }

    private void onConnected(ConnectedCallback callback) {
        System.out.println("[probe] connected to Steam CM");
        connectedOnce.set(true);
        login.onConnected();
    }

    private void onLoggedOn(LoggedOnCallback callback) {
        if (callback.getResult() != EResult.OK) {
            System.out.println("[probe] logon failed: " + callback.getResult() + " / " + callback.getExtendedResult());
            tokens.delete();
            System.out.println("[probe] deleted cached token file, re-run to login again with QR");
            isRunning = false;
            exitCode = 1;
            finished.countDown();
            return;
        }
        System.out.println("[probe] logged on OK, waiting for license list...");
        loggedOn = true;
        maybeStartDownload();
    }

    private void onLicenseList(LicenseListCallback callback) {
        if (callback.getResult() != EResult.OK) {
            System.out.println("[probe] failed to get license list: " + callback.getResult());
            isRunning = false;
            exitCode = 1;
            finished.countDown();
            return;
        }
        licenses = callback.getLicenseList();
        System.out.println("[probe] got " + licenses.size() + " licenses");
        maybeStartDownload();
    }

    private void onLoggedOff(LoggedOffCallback callback) {
        System.out.println("[probe] logged off: " + callback.getResult());
        if (finished.getCount() > 0) isRunning = false;
    }

    private void onDisconnected(DisconnectedCallback callback) {
        System.out.println("[probe] disconnected from Steam (userInitiated=" + callback.isUserInitiated() + ")");
        if (finished.getCount() <= 0) return;
        if (!callback.isUserInitiated() && connectedOnce.get() && isRunning) {
            System.out.println("[probe] unexpected disconnect; reconnecting in 2s...");
            executor.submit(() -> {
                try {
                    Thread.sleep(2000);
                    steamClient.connect();
                } catch (Exception e) {
                    System.err.println("[probe] reconnect failed: " + e);
                }
            });
        } else if (!isRunning) {
            finished.countDown();
        }
    }

    private synchronized void maybeStartDownload() {
        if (!loggedOn || licenses == null) return;
        if (!downloadStarted.compareAndSet(false, true)) return;
        executor.submit(this::download);
    }

    private void download() {
        boolean ok = new DownloadRunner(opts, steamClient, licenses, webClient).run();
        exitCode = ok ? 0 : 1;
        try {
            steamUser.logOff();
        } catch (Exception ignored) {
        }
        try {
            Thread.sleep(1000);
        } catch (InterruptedException ignored) {
        }
        isRunning = false;
        finished.countDown();
    }

    private void fail(String message, Throwable t) {
        System.err.println("[probe] " + message + (t == null ? "" : ": " + t));
        if (t != null) t.printStackTrace();
        exitCode = 1;
        isRunning = false;
        finished.countDown();
    }
}
