package probe;

import in.dragonbra.javasteam.steam.authentication.AuthPollResult;
import in.dragonbra.javasteam.steam.authentication.AuthSessionDetails;
import in.dragonbra.javasteam.steam.authentication.QrAuthSession;
import in.dragonbra.javasteam.steam.authentication.SteamAuthentication;
import in.dragonbra.javasteam.steam.handlers.steamuser.LogOnDetails;
import in.dragonbra.javasteam.steam.handlers.steamuser.SteamUser;
import in.dragonbra.javasteam.steam.steamclient.SteamClient;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Cached refresh-token logon, or QR logon with reconnect/retry while the challenge URL rotates. */
public final class LoginFlow {
    private final SteamClient steamClient;
    private final SteamUser steamUser;
    private final ProbeOptions opts;
    private final TokenStore tokens;
    private final QrDisplay qr;
    private final ExecutorService executor;
    private final BooleanSupplier active;
    private final Consumer<Throwable> onFatal;
    private final AtomicBoolean started = new AtomicBoolean();

    public LoginFlow(SteamClient steamClient, SteamUser steamUser, ProbeOptions opts, TokenStore tokens,
                     QrDisplay qr, ExecutorService executor, BooleanSupplier active, Consumer<Throwable> onFatal) {
        this.steamClient = steamClient;
        this.steamUser = steamUser;
        this.opts = opts;
        this.tokens = tokens;
        this.qr = qr;
        this.executor = executor;
        this.active = active;
        this.onFatal = onFatal;
    }

    /** Only the first CM connection triggers the worker; it retries across disconnects itself. */
    public void onConnected() {
        if (started.compareAndSet(false, true)) executor.submit(this::worker);
    }

    private void worker() {
        try {
            TokenStore.Token cached = opts.forceQr ? null : tokens.load();
            if (cached != null) {
                System.out.println("[probe] using cached refresh token for account " + cached.accountName());
                logOn(cached.accountName(), cached.refreshToken());
                return;
            }
            qrLoginWithRetry();
        } catch (Throwable t) {
            onFatal.accept(t);
        }
    }

    private void qrLoginWithRetry() {
        int attempt = 0;
        while (active.getAsBoolean() && attempt < 40) {
            attempt++;
            try {
                if (!waitForConnection(20000)) {
                    System.out.println("[probe] still not connected, retrying...");
                    continue;
                }
                qrLogin();
                return; // logOn() called; outcome arrives via LoggedOnCallback
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Throwable t) {
                System.out.println("[probe] QR login attempt " + attempt + " interrupted: " + rootMessage(t));
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
        if (active.getAsBoolean()) onFatal.accept(new IllegalStateException("QR login did not complete after retries"));
    }

    private boolean waitForConnection(long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (active.getAsBoolean()) {
            if (steamClient.isConnected()) return true;
            if (System.currentTimeMillis() > deadline) return false;
            Thread.sleep(300);
        }
        return steamClient.isConnected();
    }

    private void qrLogin() throws Exception {
        System.out.println("[probe] starting QR login session...");
        SteamAuthentication auth = new SteamAuthentication(steamClient);
        AuthSessionDetails details = new AuthSessionDetails();
        details.deviceFriendlyName = "Workshop Manager probe (JavaSteam)";

        QrAuthSession session = auth.beginAuthSessionViaQR(details).get(30, TimeUnit.SECONDS);
        session.setChallengeUrlChanged(s -> qr.draw(s.getChallengeUrl()));
        qr.draw(session.getChallengeUrl());

        System.out.println("[probe] waiting for scan confirmation in Steam Mobile App...");
        AuthPollResult result = session.pollingWaitForResult().get(10, TimeUnit.MINUTES);

        System.out.println("[probe] authenticated as " + result.getAccountName());
        tokens.save(result.getAccountName(), result.getRefreshToken());
        logOn(result.getAccountName(), result.getRefreshToken());
    }

    private void logOn(String accountName, String token) {
        System.out.println("[probe] logging on as " + accountName + "...");
        LogOnDetails d = new LogOnDetails();
        d.setUsername(accountName);
        d.setAccessToken(token);
        d.setLoginID(149);
        d.setShouldRememberPassword(true);
        steamUser.logOn(d);
    }

    private static String rootMessage(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null && c.getCause() != c) c = c.getCause();
        String m = c.getMessage();
        return c.getClass().getSimpleName() + (m == null ? "" : (": " + m));
    }
}
