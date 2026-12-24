package probe;

import in.dragonbra.javasteam.enums.EResult;
import in.dragonbra.javasteam.networking.steam3.ProtocolTypes;
import in.dragonbra.javasteam.steam.handlers.steamapps.License;
import in.dragonbra.javasteam.steam.handlers.steamapps.PICSProductInfo;
import in.dragonbra.javasteam.steam.handlers.steamapps.PICSRequest;
import in.dragonbra.javasteam.steam.handlers.steamapps.SteamApps;
import in.dragonbra.javasteam.steam.handlers.steamapps.callback.LicenseListCallback;
import in.dragonbra.javasteam.steam.handlers.steamapps.callback.PICSProductInfoCallback;
import in.dragonbra.javasteam.steam.handlers.steamuser.LogOnDetails;
import in.dragonbra.javasteam.steam.handlers.steamuser.SteamUser;
import in.dragonbra.javasteam.steam.handlers.steamuser.callback.LoggedOnCallback;
import in.dragonbra.javasteam.steam.steamclient.SteamClient;
import in.dragonbra.javasteam.steam.steamclient.callbackmgr.CallbackManager;
import in.dragonbra.javasteam.steam.steamclient.callbacks.ConnectedCallback;
import in.dragonbra.javasteam.steam.steamclient.configuration.SteamConfiguration;
import in.dragonbra.javasteam.types.KeyValue;
import in.dragonbra.javasteam.types.AsyncJobMultiple;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Experiment: licenses -> PICS packages -> appids -> PICS app info (names/types). */
public class OwnedGamesProbe {
    private static final int PKG_BATCH = 100;
    private static final int APP_BATCH = 200;

    private final CountDownLatch done = new CountDownLatch(1);
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final ExecutorService worker = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "games-worker");
        t.setDaemon(true);
        return t;
    });
    private SteamClient client;
    private SteamUser user;
    private SteamApps apps;
    private TokenStore tokens;
    private CallbackManager mgr;
    private volatile boolean loggedOn;
    private volatile String account;
    private volatile String token;
    private volatile int attempts;

    private int appId;

    public static void main(String[] args) throws Exception {
        ProbeOptions o = ProbeOptions.parse(args);
        OwnedGamesProbe p = new OwnedGamesProbe();
        p.appId = o.appId;
        p.tokens = new TokenStore(o.tokenFile);
        SteamConfiguration cfg = SteamConfiguration.create(b -> b
                .withHttpClient(HttpClients.build(o, false))
                .withProtocolTypes(ProtocolTypes.WEB_SOCKET));
        p.client = new SteamClient(cfg);
        p.user = p.client.getHandler(SteamUser.class);
        p.apps = p.client.getHandler(SteamApps.class);
        p.mgr = new CallbackManager(p.client);
        p.mgr.subscribe(ConnectedCallback.class, cb -> p.onConnected());
        p.mgr.subscribe(LoggedOnCallback.class, p::onLoggedOn);
        p.mgr.subscribe(LicenseListCallback.class, p::onLicenses);
        p.client.connect();
        long deadline = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(5);
        while (p.done.getCount() > 0 && System.currentTimeMillis() < deadline) {
            if (p.done.await(200, TimeUnit.MILLISECONDS)) break;
            p.mgr.runWaitCallbacks(100);
        }
        try { p.client.disconnect(); } catch (Exception ignored) {}
        p.worker.shutdownNow();
        System.exit(p.done.getCount() == 0 ? 0 : 2);
    }

    private void onConnected() {
        TokenStore.Token t = tokens.load();
        if (t == null) {
            System.out.println("[games] no cached token");
            finish();
            return;
        }
        if (!loggedOn) {
            if (account == null) { account = t.accountName(); token = t.refreshToken(); }
            worker.submit(this::logOn);
        }
    }

    private void logOn() {
        attempts++;
        System.out.println("[games] logon attempt " + attempts + " for " + account);
        LogOnDetails d = new LogOnDetails();
        d.setUsername(account);
        d.setAccessToken(token);
        d.setLoginID(149);
        d.setShouldRememberPassword(true);
        user.logOn(d);
    }

    private void onLoggedOn(LoggedOnCallback cb) {
        System.out.println("[games] logon result: " + cb.getResult() + " / " + cb.getExtendedResult());
        if (cb.getResult() == EResult.OK) {
            loggedOn = true;
            return;
        }
        if (cb.getResult() == EResult.TryAnotherCM && attempts < 5) {
            worker.submit(() -> {
                try {
                    Thread.sleep(800);
                    client.disconnect();
                    Thread.sleep(600);
                    client.connect();
                } catch (Exception e) {
                    System.out.println("[games] reconnect failed: " + e);
                }
            });
            return;
        }
        finish();
    }

    private void onLicenses(LicenseListCallback cb) {
        if (cb.getResult() != EResult.OK) {
            System.out.println("[games] license list failed: " + cb.getResult());
            finish();
            return;
        }
        List<Integer> pkgIds = new ArrayList<>();
        for (License l : cb.getLicenseList()) pkgIds.add(l.getPackageID());
        System.out.println("[games] licenses: " + pkgIds.size());
        worker.submit(() -> queryAll(pkgIds));
    }

    private void queryAll(List<Integer> pkgIds) {
        long t0 = System.currentTimeMillis();
        try {
            Map<Integer, PICSProductInfo> pkgs = new LinkedHashMap<>();
            for (int i = 0; i < pkgIds.size(); i += PKG_BATCH) {
                List<PICSRequest> reqs = new ArrayList<>();
                for (int id : pkgIds.subList(i, Math.min(pkgIds.size(), i + PKG_BATCH))) reqs.add(new PICSRequest(id));
                List<PICSProductInfoCallback> cbs = await(apps.picsGetProductInfo(Collections.emptyList(), reqs, false).runBlock());
                Set<Integer> unknown = new LinkedHashSet<>();
                for (PICSProductInfoCallback c : cbs) {
                    pkgs.putAll(c.getPackages());
                    unknown.addAll(c.getUnknownPackages());
                }
                System.out.println("[games] package batch " + (i / PKG_BATCH + 1) + ": got " + pkgs.size()
                        + ", unknown in batch " + unknown.size());
            }
            System.out.println("[games] packages fetched in " + (System.currentTimeMillis() - t0) + " ms");

            // Dump KV shape of the first package that has appids, then collect app ids.
            boolean dumped = false;
            Set<Integer> appIds = new LinkedHashSet<>();
            for (PICSProductInfo p : pkgs.values()) {
                KeyValue kv = p.getKeyValues();
                if (!dumped) {
                    dumped = true;
                    System.out.println("[games] sample package " + p.getId() + " kv head: "
                            + kv.getChildren().stream().limit(12).map(k -> k.getName() + "="
                            + (k.getValue() == null ? "{" + k.getChildren().size() + "}" : k.getValue()))
                            .toList());
                }
                KeyValue appids = kv.get("appids");
                for (KeyValue c : appids.getChildren()) {
                    String v = c.getValue();
                    if (v != null) {
                        try { appIds.add(Integer.parseInt(v.trim())); } catch (NumberFormatException ignored) {}
                    }
                }
            }
            System.out.println("[games] unique app ids from packages: " + appIds.size());
            long t1 = System.currentTimeMillis();
            List<Integer> ids = new ArrayList<>(appIds);
            Map<Integer, String[]> info = new TreeMap<>(); // id -> [type, name]
            int missing = 0;
            for (int i = 0; i < ids.size(); i += APP_BATCH) {
                List<PICSRequest> reqs = new ArrayList<>();
                for (int id : ids.subList(i, Math.min(ids.size(), i + APP_BATCH))) reqs.add(new PICSRequest(id));
                List<PICSProductInfoCallback> cbs = await(apps.picsGetProductInfo(reqs, Collections.emptyList(), false).runBlock());
                for (PICSProductInfoCallback c : cbs) {
                    missing += c.getUnknownApps().size();
                    for (PICSProductInfo a : c.getApps().values()) {
                        KeyValue common = a.getKeyValues().get("common");
                        String name = common.get("name").getValue();
                        String type = common.get("type").getValue();
                        if (a.isMissingToken()) missing++;
                        info.put(a.getId(), new String[]{type == null ? "?" : type, name == null ? "?" : name});
                        if (a.getId() == appId) {
                            KeyValue k = a.getKeyValues();
                            System.out.println("[games] " + appId + " type=" + type + " name=" + name + " rootKeys="
                                    + k.getChildren().stream().map(KeyValue::getName).toList());
                            System.out.println("[games] " + appId + " workshop keys=" + findKeys(k, "workshop", 12));
                        }
                    }
                }
            }
            System.out.println("[games] app info fetched in " + (System.currentTimeMillis() - t1) + " ms, missing=" + missing);
            Map<String, Integer> byType = new TreeMap<>();
            for (String[] v : info.values()) byType.merge(v[0], 1, Integer::sum);
            System.out.println("[games] types: " + byType);
            System.out.println("[games] sample games:");
            info.entrySet().stream()
                    .filter(e -> e.getValue()[0].equalsIgnoreCase("game") || e.getValue()[0].equalsIgnoreCase("tool"))
                    .limit(25)
                    .forEach(e -> System.out.println("  " + e.getKey() + " [" + e.getValue()[0] + "] " + e.getValue()[1]));
            if (appId > 0) {
                System.out.println("[games] " + appId + " info: " + java.util.Arrays.toString(info.get(appId)));
            }
            System.out.println("[games] applications:");
            info.entrySet().stream().filter(e -> e.getValue()[0].equalsIgnoreCase("application")).limit(15)
                    .forEach(e -> System.out.println("  " + e.getKey() + " " + e.getValue()[1]));
            System.out.println("[games] total ms: " + (System.currentTimeMillis() - t0));
        } catch (Throwable t) {
            System.out.println("[games] PICS failed: " + t);
            t.printStackTrace();
        }
        finish();
    }

    private static List<PICSProductInfoCallback> await(AsyncJobMultiple.ResultSet<PICSProductInfoCallback> rs) {
        return rs.getResults();
    }

    private static List<String> findKeys(KeyValue kv, String needle, int limit) {
        List<String> out = new ArrayList<>();
        collectKeys(kv, needle, out, limit);
        return out;
    }

    private static void collectKeys(KeyValue kv, String needle, List<String> out, int limit) {
        if (out.size() >= limit) return;
        for (KeyValue c : kv.getChildren()) {
            if (out.size() >= limit) return;
            String n = c.getName() == null ? "" : c.getName();
            if (n.toLowerCase().contains(needle)) out.add(n + "=" + c.getValue());
            collectKeys(c, needle, out, limit);
        }
    }

    private void finish() {
        if (running.compareAndSet(true, false)) done.countDown();
    }
}
