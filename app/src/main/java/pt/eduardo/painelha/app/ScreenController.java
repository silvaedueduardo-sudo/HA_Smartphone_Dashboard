package pt.eduardo.painelha.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;

import java.util.Calendar;

import pt.eduardo.painelha.core.Config;
import pt.eduardo.painelha.core.FlapGuard;
import pt.eduardo.painelha.core.ProximityMode;
import pt.eduardo.painelha.core.ReturnGate;
import pt.eduardo.painelha.core.Schedule;
import pt.eduardo.painelha.core.ScreenDecider;
import pt.eduardo.painelha.core.WaveDetector;

/**
 * Liga e desliga o ecrã: horário, campo "ecra", tempo sem toques, proximidade
 * (acenar ou tapado) e o botão de ligar. Desligar é real com administrador do
 * dispositivo; sem ele, é um ecrã preto com o brilho no mínimo.
 */
public final class ScreenController implements SensorEventListener {

    private static final long TICK_MS = 1_000L;

    private final MainActivity activity;
    private final BrightnessController brightness;
    private final View blackout;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final PowerManager power;
    private final DevicePolicyManager dpm;
    private final ComponentName admin;
    private final SensorManager sensors;
    private final WifiManager.WifiLock wifiLock;
    private final PowerManager.WakeLock cpuLock;
    private final WaveDetector wave = new WaveDetector();
    private final FlapGuard guard = new FlapGuard(6, 30_000L, 600_000L);
    private static final long SENSOR_SETTLE_MS = 2_000L;
    private final ReturnGate returnGate = new ReturnGate(30_000L);
    private final MotionCamera motion;
    private final PowerManager.WakeLock motionLock;

    private Config config;
    private Boolean userOverride;
    private boolean coverCovered;
    private long settleUntil = Long.MIN_VALUE;
    private boolean lastScheduleOff;
    private boolean scheduleInitialized;
    private long lastTouchMillis = SystemClock.elapsedRealtime();
    private boolean softOff;
    private boolean proximityRegistered;
    private boolean wanted = true;

    public ScreenController(MainActivity activity, BrightnessController brightness, View blackout) {
        this.activity = activity;
        this.brightness = brightness;
        this.blackout = blackout;
        Context app = activity.getApplicationContext();
        power = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
        dpm = (DevicePolicyManager) app.getSystemService(Context.DEVICE_POLICY_SERVICE);
        admin = new ComponentName(app, AdminReceiver.class);
        sensors = (SensorManager) app.getSystemService(Context.SENSOR_SERVICE);
        WifiManager wifi = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
        wifiLock = wifi == null ? null : wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "painel:wifi");
        cpuLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "painel:proximidade");
        motionLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "painel:movimento");
        motion = new MotionCamera(app, new MotionCamera.Listener() {
            @Override
            public void onMotion() {
                onMotionSeen();
            }
        });

        // FLAG_TURN_SCREEN_ON não fica permanente: com ele, o Android reacendia o ecrã
        // logo a seguir a cada lockNow(). Só é usado no instante em que a app acorda o ecrã.
        activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
    }

    public void start() {
        if (wifiLock != null && !wifiLock.isHeld()) wifiLock.acquire();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        activity.registerReceiver(screenReceiver, f);
        ui.post(tick);
    }

    public void stop() {
        ui.removeCallbacks(tick);
        activity.unregisterReceiver(screenReceiver);
        unregisterProximity();
        setMotion(false);
        if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
    }

    public void apply(Config c) {
        config = c;
        alarmDirty = true;
        if (c.proximidadeAtivo()) {
            registerProximity();
        } else {
            unregisterProximity();
            coverCovered = false;
        }
        evaluate();
    }

    /** A câmara só trabalha quando há um tempo para apagar e fora do horário desligado. */
    private void setMotion(boolean on) {
        if (on) {
            if (!motionLock.isHeld()) motionLock.acquire();
            motion.start(config.movimentoSensibilidade());
        } else if (motion.isRunning()) {
            motion.stop();
            if (motionLock.isHeld()) motionLock.release();
        }
    }

    /** Alguém passou: conta como um toque e acende o ecrã, se estiver apagado. */
    private void onMotionSeen() {
        long now = SystemClock.elapsedRealtime();
        if (config == null || lastScheduleOff || guard.tripped(now)) return;
        if (Boolean.FALSE.equals(userOverride)) {
            if (!returnGate.onMotion(now)) return;
            userOverride = null;
        }
        lastTouchMillis = now;
        evaluate();
    }

    /** Chamado em cada toque no ecrã. */
    public void onUserTouch() {
        lastTouchMillis = SystemClock.elapsedRealtime();
        if (softOff) {
            userOverride = Boolean.TRUE;
            evaluate();
        }
    }

    public boolean isAdminActive() {
        return dpm != null && dpm.isAdminActive(admin);
    }

    public Intent adminRequestIntent() {
        Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
        i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
        i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Permite ao Painel HA apagar o ecrã a sério nas horas do horário.");
        return i;
    }

    public void removeAdmin() {
        if (isAdminActive()) dpm.removeActiveAdmin(admin);
    }

    public String stateSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Ecrã: ").append(wanted ? "ligado" : "desligado");
        if (softOff) sb.append(" (ecrã preto: falta o administrador)");
        if (guard.tripped(SystemClock.elapsedRealtime())) {
            sb.append("\nPROTEÇÃO ANTI-CICLO ATIVA: o ecrã mudou de estado demasiadas vezes; "
                    + "proximidade ignorada e sem apagar a sério durante 10 min.");
        }
        sb.append("\nHorário: ").append(lastScheduleOff ? "período desligado" : "período ligado");
        sb.append("\nEscolha manual: ").append(userOverride == null ? "nenhuma"
                : (userOverride ? "ligar" : "desligar"));
        if (config != null && config.proximidadeAtivo()) {
            sb.append("\nProximidade: ").append(config.proximidadeModo() == ProximityMode.WAVE ? "acenar" : "tapado")
                    .append(proximityRegistered ? "" : " (sem sensor)");
        }
        if (config != null && config.movimentoAtivo()) {
            sb.append("\nMovimento (câmara): ").append(config.apagarAposSegundos() == 0
                    ? "parado, porque o ecrã nunca apaga" : lastScheduleOff
                    ? "parado durante o horário desligado" : motion.summary());
        }
        return sb.toString();
    }

    /** Recalcula se o ecrã deve estar ligado e age em conformidade. */
    public void evaluate() {
        if (config == null) return;
        Calendar now = Calendar.getInstance();
        int dow = now.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY ? 7 : now.get(Calendar.DAY_OF_WEEK) - 1;
        int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        boolean scheduleOff = config.horarioAtivo() && Schedule.isOff(config.periodos(), dow, minute);

        if (!scheduleInitialized || scheduleOff != lastScheduleOff) {
            alarmDirty = true;
            userOverride = null;
            lastScheduleOff = scheduleOff;
            scheduleInitialized = true;
        }

        setMotion(config.movimentoAtivo() && config.apagarAposSegundos() > 0 && !scheduleOff);

        long idleMs = SystemClock.elapsedRealtime() - lastTouchMillis;
        long idleLimitMs = config.apagarAposSegundos() * 1000L;
        if (Boolean.TRUE.equals(userOverride)) {
            long limit = scheduleOff ? config.acordarToqueMinutos() * 60_000L
                    : (idleLimitMs > 0 ? idleLimitMs : -1);
            if (limit < 0 || idleMs >= limit) userOverride = null;
        }
        boolean idleExpired = idleLimitMs > 0 && idleMs >= idleLimitMs;
        boolean covered = config.proximidadeAtivo() && config.proximidadeModo() == ProximityMode.COVER
                && coverCovered && SystemClock.elapsedRealtime() >= settleUntil
                && !guard.tripped(SystemClock.elapsedRealtime());

        boolean want = ScreenDecider.shouldBeOn(config.ecra(), scheduleOff, covered, userOverride, idleExpired);
        if (want) {
            turnOn();
        } else {
            turnOff();
        }
        if (alarmDirty) {
            alarmDirty = false;
            scheduleAlarm(dow, minute);
        }
    }

    private boolean alarmDirty = true;

    private void turnOn() {
        wanted = true;
        activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (softOff) {
            softOff = false;
            blackout.setVisibility(View.GONE);
            brightness.setForcedMinimum(false);
        }
        if (!power.isInteractive()) {
            settle(SystemClock.elapsedRealtime());
            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
            PowerManager.WakeLock wl = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                    | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "painel:acordar");
            wl.acquire(3000);
            ui.removeCallbacks(clearTurnOn);
            ui.postDelayed(clearTurnOn, 3000);
        }
    }

    private void turnOff() {
        wanted = false;
        activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (!power.isInteractive()) return;
        settle(SystemClock.elapsedRealtime());
        if (isAdminActive() && !guard.tripped(SystemClock.elapsedRealtime())) {
            if (softOff) {
                softOff = false;
                blackout.setVisibility(View.GONE);
                brightness.setForcedMinimum(false);
            }
            dpm.lockNow();
        } else if (!softOff) {
            softOff = true;
            blackout.setVisibility(View.VISIBLE);
            brightness.setForcedMinimum(true);
        }
    }

    private void scheduleAlarm(int dow, int minute) {
        AlarmManager alarms = (AlarmManager) activity.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getActivity(activity, 1,
                new Intent(activity, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        alarms.cancel(pi);
        if (config == null || !config.horarioAtivo()) return;
        int minutes = Schedule.minutesUntilNextChange(config.periodos(), dow, minute);
        if (minutes < 0) return;
        Calendar at = Calendar.getInstance();
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        at.add(Calendar.MINUTE, minutes);
        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.getTimeInMillis() + 2000, pi);
    }

    private void registerProximity() {
        if (proximityRegistered || sensors == null) return;
        Sensor s = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY, true);
        if (s == null) s = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        if (s == null) return;
        sensors.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL);
        proximityRegistered = true;
        if (!cpuLock.isHeld()) cpuLock.acquire();
    }

    private void unregisterProximity() {
        if (!proximityRegistered) return;
        sensors.unregisterListener(this);
        proximityRegistered = false;
        if (cpuLock.isHeld()) cpuLock.release();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (config == null || guard.tripped(SystemClock.elapsedRealtime())) return;
        boolean covered = event.values[0] < event.sensor.getMaximumRange();
        if (config.proximidadeModo() == ProximityMode.COVER) {
            coverCovered = covered;
            if (SystemClock.elapsedRealtime() < settleUntil) return;
            if (!covered) lastTouchMillis = SystemClock.elapsedRealtime();
            evaluate();
        } else if (wave.onProximity(covered, SystemClock.elapsedRealtime())) {
            boolean onNow = wanted && power.isInteractive() && !softOff;
            userOverride = onNow ? Boolean.FALSE : Boolean.TRUE;
            if (onNow) returnGate.close(SystemClock.elapsedRealtime());
            lastTouchMillis = SystemClock.elapsedRealtime();
            evaluate();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long now = SystemClock.elapsedRealtime();
            guard.onScreenChange(now);
            settle(now);
            if (Intent.ACTION_SCREEN_ON.equals(intent.getAction()) && !wanted) {
                // Ligado pelo botão de ligar durante um período desligado.
                userOverride = Boolean.TRUE;
                lastTouchMillis = SystemClock.elapsedRealtime();
                evaluate();
            } else if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction()) && wanted) {
                // Desligado pelo botão de ligar: a app só apaga quando "wanted" é falso,
                // por isso isto foi o utilizador. Respeita até ao próximo aceno/botão/período.
                userOverride = Boolean.FALSE;
                returnGate.close(now);
                evaluate();
            }
        }
    };

    /** Depois de cada mudança de ecrã, os sinais do sensor de proximidade são ignorados uns segundos. */
    private void settle(long now) {
        settleUntil = Math.max(settleUntil, now + SENSOR_SETTLE_MS);
        wave.suppress(now, SENSOR_SETTLE_MS);
        motion.suppress(SENSOR_SETTLE_MS + 500);
    }

    private final Runnable clearTurnOn = new Runnable() {
        @Override
        public void run() {
            activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            evaluate();
            ui.postDelayed(this, TICK_MS);
        }
    };
}
