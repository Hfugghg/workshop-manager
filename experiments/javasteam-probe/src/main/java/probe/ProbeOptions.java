package probe;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Command line options for the probe. */
public final class ProbeOptions {
    public int appId;
    public long itemId;
    public Path outDir;
    public Path tokenFile;
    public Path qrUrlFile;
    public String proxySpec = "";
    public boolean forceQr;
    public boolean debug;
    public boolean useUgcItem;

    public static ProbeOptions parse(String[] args) {
        ProbeOptions o = new ProbeOptions();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--app" -> o.appId = Integer.parseInt(args[++i]);
                case "--item" -> o.itemId = Long.parseLong(args[++i]);
                case "--out" -> o.outDir = Paths.get(args[++i]).toAbsolutePath();
                case "--token" -> o.tokenFile = Paths.get(args[++i]).toAbsolutePath();
                case "--proxy" -> o.proxySpec = args[++i];
                case "--force-qr" -> o.forceQr = true;
                case "--debug" -> o.debug = true;
                case "--ugc" -> o.useUgcItem = true;
                default -> {
                    System.err.println("Unknown argument: " + args[i]);
                    System.exit(64);
                }
            }
        }
        if (o.outDir == null) o.outDir = Paths.get("out").toAbsolutePath();
        if (o.tokenFile == null) o.tokenFile = o.outDir.resolveSibling("token").resolve("refresh_token.txt");
        if (o.qrUrlFile == null) o.qrUrlFile = o.outDir.resolveSibling("qr_url.txt");
        if (o.proxySpec.isEmpty()) {
            String env = System.getenv("HTTPS_PROXY");
            if (env == null || env.isEmpty()) env = System.getenv("HTTP_PROXY");
            o.proxySpec = env == null ? "" : env;
        }
        if (o.proxySpec.equalsIgnoreCase("none") || o.proxySpec.equalsIgnoreCase("direct")) {
            o.proxySpec = "";
        }
        return o;
    }

    /** Returns an HTTP proxy for proxySpec, or null when connecting directly. */
    public Proxy parseProxy() {
        if (proxySpec.isEmpty()) return null;
        try {
            URI uri = proxySpec.contains("://") ? URI.create(proxySpec) : URI.create("http://" + proxySpec);
            int port = uri.getPort() > 0 ? uri.getPort() : 80;
            return new Proxy(Proxy.Type.HTTP, new InetSocketAddress(uri.getHost(), port));
        } catch (Exception e) {
            return null;
        }
    }
}
