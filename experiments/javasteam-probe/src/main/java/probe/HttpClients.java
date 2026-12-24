package probe;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import pro.leaco.console.qrcode.ConsoleQrcode;

import java.io.IOException;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Shared HTTP client and small output helpers. */
public final class HttpClients {
    private HttpClients() {}

    public static OkHttpClient build(ProbeOptions opts, boolean stripCdnQuestionMark) {
        OkHttpClient.Builder b = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS);
        if (!opts.proxySpec.isEmpty()) {
            Proxy proxy = opts.parseProxy();
            if (proxy == null) {
                throw new IllegalArgumentException("invalid proxy: " + opts.proxySpec + " (expected http://host:port)");
            }
            b.proxy(proxy);
            System.out.println("[probe] using HTTP proxy " + proxy.address());
        }
        if (stripCdnQuestionMark) {
            // Safety net for unpatched JavaSteam 1.8.0: "...?%3Fauth_key=..." -> 403 no-authkey.
            b.addInterceptor(chain -> {
                Request req = chain.request();
                HttpUrl u = req.url();
                String q = u.encodedQuery();
                if (q != null && q.contains("%3F")) {
                    String fixed = q.replaceFirst("^%3F", "").replace("&%3F", "&");
                    req = req.newBuilder().url(u.newBuilder().encodedQuery(fixed).build()).build();
                }
                return chain.proceed(req);
            });
        }
        return b.build();
    }
}
