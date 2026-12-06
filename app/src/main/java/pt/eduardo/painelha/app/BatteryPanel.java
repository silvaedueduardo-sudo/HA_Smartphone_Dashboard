package pt.eduardo.painelha.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

import pt.eduardo.painelha.core.BatteryEstimator;

/** Painel da bateria que entra pela direita. Recolhe amostras sempre, mesmo fechado. */
final class BatteryPanel extends LinearLayout {
    private static final long REFRESH_MS = 2_000L;
    private static final String SYSFS_CURRENT = "/sys/class/power_supply/battery/current_now";

    private final BatteryManager bm;
    private final BatteryEstimator estimator = new BatteryEstimator();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final TextView title;
    private final TextView body;
    private final Integer designCapacityMah;
    private Intent lastBattery;
    private boolean showing;
    private long closeAfterMs = 15_000L;

    BatteryPanel(Context ctx) {
        super(ctx);
        bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
        designCapacityMah = readDesignCapacity(ctx);
        setOrientation(VERTICAL);
        int pad = dp(24);
        setPadding(pad, pad, pad, pad);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEE1E1E1E);
        bg.setCornerRadius(dp(20));
        setBackground(bg);
        title = new TextView(ctx);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        body = new TextView(ctx);
        body.setTextColor(0xFFDDDDDD);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        body.setLineSpacing(0, 1.3f);
        addView(title);
        addView(body);
        setVisibility(GONE);
    }

    static FrameLayout.LayoutParams layoutParams(Context ctx) {
        int w = (int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.8f);
        return new FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
    }

    void start() {
        Intent sticky = getContext().registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) onBattery(sticky);
    }

    void stop() {
        try {
            getContext().unregisterReceiver(batteryReceiver);
        } catch (IllegalArgumentException ignored) {
            // já não estava registado
        }
        ui.removeCallbacksAndMessages(null);
    }

    void setCloseAfterSeconds(int seconds) {
        closeAfterMs = seconds * 1000L;
    }

    boolean isShowing() {
        return showing;
    }

    void show() {
        if (showing) return;
        showing = true;
        refresh.run();
        setVisibility(VISIBLE);
        setTranslationX(getResources().getDisplayMetrics().widthPixels);
        animate().translationX(0).setDuration(220).start();
        ui.removeCallbacks(autoClose);
        ui.postDelayed(autoClose, closeAfterMs);
    }

    void hide() {
        if (!showing) return;
        showing = false;
        ui.removeCallbacks(refresh);
        ui.removeCallbacks(autoClose);
        animate().translationX(getResources().getDisplayMetrics().widthPixels).setDuration(180)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!showing) setVisibility(GONE);
                    }
                }).start();
    }

    /** Um toque no painel adia o fecho automático. */
    void touched() {
        ui.removeCallbacks(autoClose);
        ui.postDelayed(autoClose, closeAfterMs);
    }

    private final Runnable autoClose = new Runnable() {
        @Override
        public void run() {
            hide();
        }
    };

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            render();
            if (showing) ui.postDelayed(this, REFRESH_MS);
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            onBattery(intent);
        }
    };

    private void onBattery(Intent i) {
        lastBattery = i;
        estimator.addSample(SystemClock.elapsedRealtime(), level(i), charging(i));
        if (showing) render();
    }

    private static int level(Intent i) {
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return level < 0 || scale <= 0 ? 0 : Math.round(level * 100f / scale);
    }

    private static boolean charging(Intent i) {
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
    }

    private void render() {
        Intent i = lastBattery;
        if (i == null) {
            title.setText("—");
            body.setText("Sem dados da bateria.");
            return;
        }
        int level = level(i);
        boolean charging = charging(i);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        Integer current = readCurrentMa();
        Integer capacity = designCapacityMah != null ? designCapacityMah : capacityFromCounter(level);
        Integer minutes = estimator.minutesRemaining(level, charging, current, capacity, SystemClock.elapsedRealtime());

        title.setText(level + " %");
        StringBuilder sb = new StringBuilder();
        if (status == BatteryManager.BATTERY_STATUS_FULL || (charging && level >= 100)) {
            sb.append("Cheia").append(source(plugged));
        } else if (charging) {
            sb.append("A carregar").append(source(plugged));
        } else {
            sb.append("A descarregar");
        }
        sb.append("\n").append(charging ? "Corrente de carga: " : "Consumo: ")
                .append(current == null ? "— (o telemóvel não informa)" : current + " mA");
        if (!(charging && level >= 100)) {
            sb.append("\n").append(charging ? "Até cheia: " : "Até acabar: ");
            if (minutes == null) {
                sb.append("a calcular…");
            } else {
                sb.append("~").append(BatteryEstimator.format(minutes));
            }
        }
        int temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        if (temp != Integer.MIN_VALUE) {
            sb.append("\nTemperatura: ").append(String.format(Locale.ROOT, "%.1f", temp / 10f).replace('.', ','))
                    .append(" °C");
            if (temp >= 450) sb.append("  ⚠ quente");
        }
        int mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        if (mv > 0) {
            sb.append("\nTensão: ").append(String.format(Locale.ROOT, "%.2f", mv / 1000f).replace('.', ','))
                    .append(" V");
        }
        if (capacity != null) sb.append("\nCapacidade: ").append(capacity).append(" mAh");
        body.setText(sb.toString());
    }

    private static String source(int plugged) {
        switch (plugged) {
            case BatteryManager.BATTERY_PLUGGED_AC: return " (carregador)";
            case BatteryManager.BATTERY_PLUGGED_USB: return " (USB)";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return " (sem fios)";
            default: return "";
        }
    }

    private Integer readCurrentMa() {
        Integer fromApi = null;
        if (bm != null) {
            fromApi = BatteryEstimator.normalizeCurrentMa(bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW));
        }
        if (fromApi != null) return fromApi;
        try (BufferedReader r = new BufferedReader(new FileReader(SYSFS_CURRENT))) {
            String line = r.readLine();
            return line == null ? null : BatteryEstimator.normalizeCurrentMa(Long.parseLong(line.trim()));
        } catch (Exception e) {
            return null;
        }
    }

    private Integer capacityFromCounter(int level) {
        if (bm == null) return null;
        return BatteryEstimator.capacityFromChargeCounter(
                bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER), level);
    }

    /** Capacidade de fábrica via PowerProfile (API interna; disponível no Android 6/7). */
    private static Integer readDesignCapacity(Context ctx) {
        try {
            Class<?> cls = Class.forName("com.android.internal.os.PowerProfile");
            Object profile = cls.getConstructor(Context.class).newInstance(ctx);
            double mah = (Double) cls.getMethod("getBatteryCapacity").invoke(profile);
            return mah >= 300 && mah <= 20_000 ? (int) Math.round(mah) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
