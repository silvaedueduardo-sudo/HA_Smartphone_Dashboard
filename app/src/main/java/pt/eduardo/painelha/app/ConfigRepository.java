package pt.eduardo.painelha.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

import pt.eduardo.painelha.core.Config;
import pt.eduardo.painelha.core.ConfigParser;
import pt.eduardo.painelha.core.ParseResult;

/**
 * Lê periodicamente o config.json do Home Assistant, guarda a última versão válida
 * e avisa quando a configuração muda. Nunca fica sem configuração.
 */
public final class ConfigRepository {

    public interface Listener {
        void onConfigChanged(Config c);
    }

    static final String PREFS = "painel";
    static final String KEY_LAST_CONFIG = "last_config";
    static final String KEY_CONFIG_URL = "config_url";
    static final String KEY_LOCAL = "local_overrides";
    static final String DEFAULT_CONFIG_URL = "http://192.168.1.134:8123/local/painel/config.json";

    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler worker;
    private Listener listener;

    private volatile Config current;
    private volatile String lastError = "";
    private volatile long lastFetchMillis;

    public ConfigRepository(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        lastBody = prefs.getString(KEY_LAST_CONFIG, null);
        current = parseCurrent().config();
    }

    private volatile String lastBody;

    private ParseResult parseCurrent() {
        return ConfigParser.parse(lastBody == null ? "{}" : lastBody, Build.MODEL, localOverrides());
    }

    /** Escolhas feitas no menu deste telemóvel (JSON); mandam por cima do config.json. */
    public String localOverrides() {
        return prefs.getString(KEY_LOCAL, "");
    }

    /** Guarda as escolhas locais (ou "" para voltar ao ficheiro) e aplica já. */
    public void setLocalOverrides(String json) {
        prefs.edit().putString(KEY_LOCAL, json == null ? "" : json).apply();
        ParseResult r = parseCurrent();
        if (!r.config().equals(current)) {
            current = r.config();
            if (listener != null) listener.onConfigChanged(current);
        }
    }

    public Config current() { return current; }

    public String lastError() { return lastError; }

    public long lastFetchMillis() { return lastFetchMillis; }

    public String configUrl() {
        return prefs.getString(KEY_CONFIG_URL, DEFAULT_CONFIG_URL);
    }

    public void setConfigUrl(String url) {
        prefs.edit().putString(KEY_CONFIG_URL, url.trim()).apply();
        reloadNow();
    }

    public void start(Listener l) {
        listener = l;
        if (thread != null) return;
        thread = new HandlerThread("painel-config");
        thread.start();
        worker = new Handler(thread.getLooper());
        worker.post(fetchLoop);
    }

    public void stop() {
        if (thread == null) return;
        worker.removeCallbacksAndMessages(null);
        thread.quitSafely();
        thread = null;
        worker = null;
    }

    public void reloadNow() {
        Handler w = worker;
        if (w != null) {
            w.removeCallbacks(fetchLoop);
            w.post(fetchLoop);
        }
    }

    private final Runnable fetchLoop = new Runnable() {
        @Override
        public void run() {
            fetchOnce();
            Handler w = worker;
            if (w != null) {
                w.postDelayed(this, current.releituraSegundos() * 1000L);
            }
        }
    };

    private void fetchOnce() {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(configUrl() + (configUrl().contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis());
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setUseCaches(false);
            int code = conn.getResponseCode();
            lastFetchMillis = System.currentTimeMillis();
            if (code != 200) {
                lastError = "HTTP " + code + " ao ler " + configUrl();
                return;
            }
            String body = readAll(conn.getInputStream());
            ParseResult r = ConfigParser.parse(body, Build.MODEL, localOverrides());
            if (!r.ok()) {
                lastError = join(r.errors()) + " (a manter a última configuração válida)";
                return;
            }
            lastError = join(r.errors());
            prefs.edit().putString(KEY_LAST_CONFIG, body).apply();
            lastBody = body;
            if (!r.config().equals(current)) {
                current = r.config();
                final Config c = current;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onConfigChanged(c);
                    }
                });
            }
        } catch (Exception e) {
            lastFetchMillis = System.currentTimeMillis();
            lastError = "Sem acesso a " + configUrl() + ": " + e.getClass().getSimpleName();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readAll(InputStream in) throws java.io.IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }

    private static String join(List<String> errors) {
        StringBuilder sb = new StringBuilder();
        for (String e : errors) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(e);
        }
        return sb.toString();
    }
}
