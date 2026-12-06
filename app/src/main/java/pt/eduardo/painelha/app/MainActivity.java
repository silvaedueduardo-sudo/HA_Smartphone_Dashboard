package pt.eduardo.painelha.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import pt.eduardo.painelha.core.Backoff;
import pt.eduardo.painelha.core.EdgeSwipeDetector;
import pt.eduardo.painelha.core.BurnInShifter;
import pt.eduardo.painelha.core.Config;
import pt.eduardo.painelha.core.ThemeDecider;

/** Painel: dashboard do HA em ecrã inteiro, com configuração remota, tema e recuperação de falhas. */
public class MainActivity extends Activity implements ConfigRepository.Listener {

    private static java.lang.ref.WeakReference<MainActivity> instance = new java.lang.ref.WeakReference<>(null);

    /** A instância ativa do painel (usada pelo menu). */
    public static MainActivity current() {
        return instance.get();
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private static final float EXIT_CORNER_DP = 80f;
    private static final long EXIT_HOLD_MS = 5000L;
    private boolean exitArmed;

    private ConfigRepository repo;
    private Config config;
    private WebView web;
    private ErrorView errorView;
    private FrameLayout root;
    private View blackout;
    private BrightnessController brightness;
    private ScreenController screen;

    private String loadedUrl;
    private boolean dark;
    private boolean mainFrameError;
    private int attempt;
    private long retryAt;
    private int burnInStep;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        instance = new java.lang.ref.WeakReference<>(this);
        repo = new ConfigRepository(this);
        config = repo.current();

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = createWebView();
        errorView = new ErrorView(this);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(errorView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        battery = new BatteryPanel(this);
        root.addView(battery, BatteryPanel.layoutParams(this));
        blackout = new View(this);
        blackout.setBackgroundColor(Color.BLACK);
        blackout.setVisibility(View.GONE);
        root.addView(blackout, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        brightness = new BrightnessController(this);
        screen = new ScreenController(this, brightness, blackout);
        brightness.start();
        screen.start();
        battery.start();

        dark = ThemeDecider.isDark(config.tema(), -1f, false);
        applyConfig(config);
        repo.start(this);
        registerReceiver(connectivityReceiver, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
    }

    @SuppressLint("SetJavaScriptEnabled")
    private WebView createWebView() {
        WebView w = new WebView(this);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(false);
        CookieManager.getInstance().setAcceptCookie(true);
        w.setBackgroundColor(Color.BLACK);
        w.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                mainFrameError = false;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    mainFrameError = true;
                    scheduleRetry();
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                    WebResourceResponse response) {
                if (request.isForMainFrame() && response.getStatusCode() >= 500) {
                    mainFrameError = true;
                    scheduleRetry();
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (mainFrameError) return;
                attempt = 0;
                ui.removeCallbacks(retryTick);
                errorView.hide();
                ThemeInjector.apply(view, dark);
            }
        });
        return w;
    }

    /** Aplica uma configuração nova (chamado ao arrancar e quando o config.json muda). */
    public void applyConfig(Config c) {
        config = c;
        battery.setCloseAfterSeconds(c.bateriaFecharAposSegundos());
        if (!c.url().equals(loadedUrl)) {
            loadedUrl = c.url();
            web.loadUrl(loadedUrl);
        }
        ui.removeCallbacks(periodicReload);
        if (c.recarregarHoras() > 0) {
            ui.postDelayed(periodicReload, c.recarregarHoras() * 3600_000L);
        }
        ui.removeCallbacks(burnIn);
        if (c.antiQueimaAtivo() && c.antiQueimaPixeis() > 0) {
            ui.postDelayed(burnIn, c.antiQueimaMinutos() * 60_000L);
        } else {
            web.setTranslationX(0);
            web.setTranslationY(0);
        }
        setDark(ThemeDecider.isDark(c.tema(), -1f, dark));
        brightness.apply(c);
        screen.apply(c);
    }

    /** Muda o tema do dashboard e dos ecrãs da app. */
    public void setDark(boolean value) {
        boolean changed = value != dark;
        dark = value;
        errorView.setDark(value);
        root.setBackgroundColor(value ? Color.BLACK : Color.WHITE);
        if (changed && !mainFrameError) {
            ThemeInjector.apply(web, value);
        }
    }

    public boolean isDark() {
        return dark;
    }

    public Config config() {
        return config;
    }

    public ConfigRepository repository() {
        return repo;
    }

    public BrightnessController brightness() {
        return brightness;
    }

    public ScreenController screen() {
        return screen;
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (screen != null) screen.onUserTouch();
        if (handleBatteryGesture(ev)) return true;
        float corner = EXIT_CORNER_DP * getResources().getDisplayMetrics().density;
        int action = ev.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN && ev.getX() < corner && ev.getY() < corner) {
            exitArmed = true;
            ui.postDelayed(exitGesture, EXIT_HOLD_MS);
        } else if (exitArmed && (action == android.view.MotionEvent.ACTION_UP
                || action == android.view.MotionEvent.ACTION_CANCEL
                || action == android.view.MotionEvent.ACTION_POINTER_DOWN
                || (action == android.view.MotionEvent.ACTION_MOVE && (ev.getX() > corner || ev.getY() > corner)))) {
            exitArmed = false;
            ui.removeCallbacks(exitGesture);
        }
        return super.dispatchTouchEvent(ev);
    }

    private static final int EDGE_DP = 28;
    private BatteryPanel battery;
    private EdgeSwipeDetector edgeSwipe;
    private boolean edgeConsuming;
    private float panelDownX;
    private boolean panelDownInside;

    /** Arrastar da borda direita abre o painel da bateria; com ele aberto, os toques são dele. */
    private boolean handleBatteryGesture(android.view.MotionEvent ev) {
        if (battery == null) return false;
        int action = ev.getActionMasked();
        if (battery.isShowing()) {
            if (action == android.view.MotionEvent.ACTION_DOWN) {
                panelDownX = ev.getX();
                panelDownInside = ev.getX() >= battery.getLeft() && ev.getX() <= battery.getRight()
                        && ev.getY() >= battery.getTop() && ev.getY() <= battery.getBottom();
                if (panelDownInside) battery.touched(); else battery.hide();
            } else if (action == android.view.MotionEvent.ACTION_MOVE && panelDownInside
                    && ev.getX() - panelDownX > root.getWidth() * 0.15f) {
                panelDownInside = false;
                battery.hide();
            }
            return true;
        }
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            float density = getResources().getDisplayMetrics().density;
            edgeSwipe = new EdgeSwipeDetector(root.getWidth(), root.getHeight(),
                    Math.round(EDGE_DP * density), Math.round(root.getWidth() * 0.15f));
            edgeConsuming = edgeSwipe.onDown(ev.getX(), ev.getY());
            return edgeConsuming;
        }
        if (!edgeConsuming) return false;
        if (action == android.view.MotionEvent.ACTION_MOVE && edgeSwipe.onMove(ev.getX())) {
            battery.show();
        } else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
            edgeConsuming = false;
        }
        return true;
    }

    private final Runnable exitGesture = new Runnable() {
        @Override
        public void run() {
            if (exitArmed) {
                exitArmed = false;
                PinDialog.show(MainActivity.this);
            }
        }
    };

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (screen != null) screen.evaluate();
    }

    @Override
    public void onConfigChanged(Config c) {
        applyConfig(c);
    }

    private void scheduleRetry() {
        long delay = Backoff.delayMillis(attempt++);
        retryAt = System.currentTimeMillis() + delay;
        ui.removeCallbacks(retryTick);
        ui.post(retryTick);
    }

    private void retryNow() {
        ui.removeCallbacks(retryTick);
        web.loadUrl(config.url());
    }

    private final Runnable retryTick = new Runnable() {
        @Override
        public void run() {
            long left = retryAt - System.currentTimeMillis();
            if (left <= 0) {
                retryNow();
                return;
            }
            errorView.showRetry((left + 999) / 1000);
            ui.postDelayed(this, 1000);
        }
    };

    private final Runnable periodicReload = new Runnable() {
        @Override
        public void run() {
            web.reload();
            if (config.recarregarHoras() > 0) {
                ui.postDelayed(this, config.recarregarHoras() * 3600_000L);
            }
        }
    };

    private final Runnable burnIn = new Runnable() {
        @Override
        public void run() {
            int[] o = BurnInShifter.offsetFor(++burnInStep, config.antiQueimaPixeis());
            web.setTranslationX(o[0]);
            web.setTranslationY(o[1]);
            ui.postDelayed(this, config.antiQueimaMinutos() * 60_000L);
        }
    };

    private final BroadcastReceiver connectivityReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            NetworkInfo info = cm == null ? null : cm.getActiveNetworkInfo();
            if (info != null && info.isConnected()) {
                repo.reloadNow();
                if (errorView.getVisibility() == View.VISIBLE) {
                    attempt = 0;
                    retryNow();
                }
            }
        }
    };

    private void hideSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
        web.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
        }
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(connectivityReceiver);
        screen.stop();
        battery.stop();
        brightness.stop();
        repo.stop();
        ui.removeCallbacksAndMessages(null);
        web.destroy();
        super.onDestroy();
    }
}
