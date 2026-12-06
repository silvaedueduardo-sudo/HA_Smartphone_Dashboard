package pt.eduardo.painelha.app;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;

import pt.eduardo.painelha.core.BrightnessCurve;
import pt.eduardo.painelha.core.BrightnessSmoother;
import pt.eduardo.painelha.core.Config;
import pt.eduardo.painelha.core.ThemeDecider;
import pt.eduardo.painelha.core.ThemeMode;

/** Brilho a partir do sensor de luz do telemóvel; também alimenta o tema "auto". */
public final class BrightnessController implements SensorEventListener {

    private final MainActivity activity;
    private final SensorManager sensors;
    private final Sensor light;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private Config config;
    private BrightnessCurve curve;
    private BrightnessSmoother smoother = new BrightnessSmoother(5, 10f, 3f);
    private float lux = -1f;
    private float luxAvg = -1f;
    private int percent = 60;
    private boolean forcedMinimum;
    private boolean listening;

    public BrightnessController(MainActivity activity) {
        this.activity = activity;
        this.sensors = (SensorManager) activity.getSystemService(Context.SENSOR_SERVICE);
        this.light = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_LIGHT);
    }

    public boolean hasLightSensor() { return light != null; }

    public float currentLux() { return lux; }

    public int currentPercent() { return percent; }

    public void apply(Config c) {
        config = c;
        curve = new BrightnessCurve(c.brilhoCurva());
        smoother = new BrightnessSmoother(5, 10f, 3f);
        if (!c.brilhoAutomatico() || light == null) {
            percent = c.brilhoFixo();
            push();
        } else if (lux >= 0f) {
            percent = Math.round(smoother.update(curve.percentFor(lux), SystemClock.elapsedRealtime()));
            push();
        }
        ui.removeCallbacks(themeTick);
        ui.post(themeTick);
    }

    public void start() {
        if (light != null && !listening) {
            sensors.registerListener(this, light, SensorManager.SENSOR_DELAY_NORMAL);
            listening = true;
        }
    }

    public void stop() {
        if (listening) {
            sensors.unregisterListener(this);
            listening = false;
        }
        ui.removeCallbacks(themeTick);
    }

    /** Usado pelo ScreenController quando o "desligar" é um ecrã preto (sem administrador). */
    public void setForcedMinimum(boolean value) {
        forcedMinimum = value;
        push();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        lux = Math.max(0f, event.values[0]);
        luxAvg = luxAvg < 0f ? lux : luxAvg * 0.8f + lux * 0.2f;
        if (config == null || !config.brilhoAutomatico()) return;
        percent = Math.round(smoother.update(curve.percentFor(lux), SystemClock.elapsedRealtime()));
        push();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void push() {
        WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
        lp.screenBrightness = forcedMinimum ? 0.01f : Math.max(0.01f, percent / 100f);
        activity.getWindow().setAttributes(lp);
    }

    private final Runnable themeTick = new Runnable() {
        @Override
        public void run() {
            if (config != null && config.tema() == ThemeMode.AUTO) {
                activity.setDark(ThemeDecider.isDark(ThemeMode.AUTO, luxAvg, activity.isDark()));
            }
            ui.postDelayed(this, 30_000L);
        }
    };
}
