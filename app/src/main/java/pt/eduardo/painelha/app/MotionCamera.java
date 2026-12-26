package pt.eduardo.painelha.app;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;

import java.util.List;

import pt.eduardo.painelha.core.MotionDetector;
import pt.eduardo.painelha.core.MotionSensitivity;

/**
 * Câmara da frente em resolução mínima, ~3 imagens por segundo, só para detetar movimento.
 * Nenhuma imagem é guardada nem enviada. Pausa se a bateria aquecer.
 * Usa a API antiga da câmara (Android 6/7), que continua a funcionar com o ecrã apagado.
 */
@SuppressWarnings("deprecation")
final class MotionCamera {
    interface Listener {
        void onMotion();
    }

    private static final long FRAME_GAP_MS = 300;
    private static final long RETRY_MS = 30_000;
    private static final long HEAT_CHECK_MS = 60_000;
    private static final int HOT = 450;
    private static final int COOL = 420;

    private final Context ctx;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final MotionDetector detector = new MotionDetector();
    private HandlerThread thread;
    private Handler bg;
    private Camera camera;
    private SurfaceTexture texture;
    private int width;
    private int height;
    private long nextHeatCheck;
    private boolean hot;
    private volatile String status = "desligada";
    private volatile long lastMotion;
    private volatile boolean dark;

    MotionCamera(Context ctx, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.listener = listener;
    }

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    boolean isRunning() {
        return thread != null;
    }

    void start(final MotionSensitivity s) {
        if (thread == null) {
            thread = new HandlerThread("movimento");
            thread.start();
            bg = new Handler(thread.getLooper());
            bg.post(open);
        }
        bg.post(new Runnable() {
            @Override
            public void run() {
                detector.setSensitivity(s);
            }
        });
    }

    void stop() {
        if (thread == null) return;
        bg.removeCallbacksAndMessages(null);
        bg.post(new Runnable() {
            @Override
            public void run() {
                close();
            }
        });
        thread.quitSafely();
        thread = null;
        bg = null;
        status = "desligada";
    }

    void suppress(final long millis) {
        if (bg == null) return;
        bg.post(new Runnable() {
            @Override
            public void run() {
                detector.suppress(SystemClock.elapsedRealtime(), millis);
            }
        });
    }

    String summary() {
        if (!isRunning()) return status;
        String s = status;
        if (dark && s.equals("a ver")) s = "a ver, mas está escuro demais";
        return s + (lastMotion == 0 ? ", ainda sem movimento"
                : ", último movimento há " + (SystemClock.elapsedRealtime() - lastMotion) / 1000 + " s");
    }

    private final Runnable open = new Runnable() {
        @Override
        public void run() {
            final Handler h = bg;
            if (h == null) return;
            if (!allowed(ctx)) {
                status = "falta a permissão da câmara";
                h.postDelayed(this, RETRY_MS);
                return;
            }
            if (tooHot()) {
                status = "em pausa: bateria quente";
                h.postDelayed(this, HEAT_CHECK_MS);
                return;
            }
            try {
                camera = Camera.open(frontId());
                Camera.Parameters p = camera.getParameters();
                Camera.Size best = smallest(p.getSupportedPreviewSizes());
                p.setPreviewSize(best.width, best.height);
                p.setPreviewFormat(ImageFormat.NV21);
                int[] slow = null;
                for (int[] r : p.getSupportedPreviewFpsRange()) {
                    if (slow == null || r[1] < slow[1] || (r[1] == slow[1] && r[0] < slow[0])) slow = r;
                }
                if (slow != null) p.setPreviewFpsRange(slow[0], slow[1]);
                camera.setParameters(p);
                Camera.Size used = camera.getParameters().getPreviewSize();
                width = used.width;
                height = used.height;
                texture = new SurfaceTexture(0);
                camera.setPreviewTexture(texture);
                camera.setErrorCallback(new Camera.ErrorCallback() {
                    @Override
                    public void onError(int error, Camera c) {
                        retry("erro " + error);
                    }
                });
                camera.setPreviewCallbackWithBuffer(frames);
                camera.addCallbackBuffer(new byte[width * height * ImageFormat.getBitsPerPixel(ImageFormat.NV21) / 8]);
                camera.startPreview();
                detector.suppress(SystemClock.elapsedRealtime(), 2000);
                status = "a ver";
            } catch (Exception e) {
                retry("ocupada ou indisponível");
            }
        }
    };

    private void retry(String why) {
        close();
        status = why + ", nova tentativa em 30 s";
        Handler h = bg;
        if (h != null) {
            h.removeCallbacks(open);
            h.postDelayed(open, RETRY_MS);
        }
    }

    private final Camera.PreviewCallback frames = new Camera.PreviewCallback() {
        @Override
        public void onPreviewFrame(final byte[] data, final Camera c) {
            if (c != camera || data == null) return;
            long now = SystemClock.elapsedRealtime();
            boolean moved = detector.onFrame(MotionDetector.grid(data, width, height), now);
            dark = detector.isDark();
            if (moved) {
                lastMotion = now;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isRunning()) listener.onMotion();
                    }
                });
            }
            Handler h = bg;
            if (h == null) return;
            if (now >= nextHeatCheck) {
                nextHeatCheck = now + HEAT_CHECK_MS;
                if (tooHot()) {
                    close();
                    h.post(open);
                    return;
                }
            }
            // Devolver o espaço só passado um bocado: limita a ~3 imagens por segundo.
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (c == camera) c.addCallbackBuffer(data);
                }
            }, FRAME_GAP_MS);
        }
    };

    private void close() {
        Camera c = camera;
        camera = null;
        if (c != null) {
            try {
                c.setPreviewCallbackWithBuffer(null);
                c.stopPreview();
            } catch (RuntimeException ignored) {
                // a câmara já tinha caído
            }
            c.release();
        }
        if (texture != null) {
            texture.release();
            texture = null;
        }
    }

    private boolean tooHot() {
        Intent i = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int t = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        hot = t >= (hot ? COOL : HOT);
        return hot;
    }

    private static int frontId() {
        Camera.CameraInfo info = new Camera.CameraInfo();
        for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
            Camera.getCameraInfo(i, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) return i;
        }
        throw new RuntimeException("sem câmara da frente");
    }

    private static Camera.Size smallest(List<Camera.Size> sizes) {
        Camera.Size best = null;
        for (Camera.Size s : sizes) {
            if (s.width < 160 || s.height < 120) continue;
            if (best == null || s.width * s.height < best.width * best.height) best = s;
        }
        return best != null ? best : sizes.get(0);
    }
}
