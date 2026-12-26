package pt.eduardo.painelha.app;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import com.google.gson.JsonObject;

import pt.eduardo.painelha.core.Config;
import pt.eduardo.painelha.core.MotionSensitivity;
import pt.eduardo.painelha.core.ProximityMode;
import pt.eduardo.painelha.core.Version;

/** Menu local: endereço da configuração, administrador, saída e diagnóstico. */
public class SettingsActivity extends Activity {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView diagnostics;
    private EditText urlField;
    private RadioGroup proximityGroup;
    private EditText offSecondsField;
    private CheckBox motionBox;
    private RadioGroup motionGroup;
    private boolean dark;
    private int fg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MainActivity main = MainActivity.current();
        if (main == null) {
            finish();
            return;
        }
        dark = main.isDark();
        int bg = dark ? Color.rgb(17, 17, 17) : Color.rgb(250, 250, 250);
        fg = dark ? Color.rgb(230, 230, 230) : Color.rgb(33, 33, 33);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 40, 40, 40);
        box.setBackgroundColor(bg);

        box.addView(label("Painel HA " + Version.NAME, 24));
        box.addView(label("Neste telemóvel", 20));
        box.addView(label("O que escolher aqui manda neste telemóvel, por cima do config.json.", 14));
        Config cfg = main.config();
        box.addView(label("Proximidade (passar a mão à frente do topo do ecrã):", 16));
        proximityGroup = new RadioGroup(this);
        proximityGroup.addView(radio(1, "Desligada"));
        proximityGroup.addView(radio(2, "Acenar: passar a mão liga/apaga o ecrã"));
        proximityGroup.addView(radio(3, "Tapado: apagado enquanto estiver tapado"));
        proximityGroup.check(!cfg.proximidadeAtivo() ? 1 : (cfg.proximidadeModo() == ProximityMode.WAVE ? 2 : 3));
        box.addView(proximityGroup);
        motionBox = new CheckBox(this);
        motionBox.setText("Ligar o ecrã quando alguém passa (câmara da frente)");
        motionBox.setTextColor(fg);
        motionBox.setChecked(cfg.movimentoAtivo());
        box.addView(motionBox);
        box.addView(label("As imagens não são guardadas nem enviadas. Às escuras não vê ninguém.", 14));
        motionGroup = new RadioGroup(this);
        motionGroup.addView(radio(11, "Sensibilidade baixa: só movimentos grandes ou perto"));
        motionGroup.addView(radio(12, "Sensibilidade média"));
        motionGroup.addView(radio(13, "Sensibilidade alta: também movimentos pequenos ou longe"));
        motionGroup.check(cfg.movimentoSensibilidade() == MotionSensitivity.LOW ? 11
                : cfg.movimentoSensibilidade() == MotionSensitivity.HIGH ? 13 : 12);
        box.addView(motionGroup);
        box.addView(label("Apagar o ecrã após X segundos sem toques nem movimento (0 = nunca):", 16));
        offSecondsField = new EditText(this);
        offSecondsField.setInputType(InputType.TYPE_CLASS_NUMBER);
        offSecondsField.setText(String.valueOf(cfg.apagarAposSegundos()));
        offSecondsField.setTextColor(fg);
        box.addView(offSecondsField);
        box.addView(button("Guardar neste telemóvel", v -> saveLocal()));
        box.addView(button("Repor valores do ficheiro", v -> {
            MainActivity m = MainActivity.current();
            if (m != null) m.repository().setLocalOverrides("");
            recreate();
        }));

        box.addView(label("Endereço do ficheiro de configuração:", 16));
        urlField = new EditText(this);
        urlField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlField.setText(main.repository().configUrl());
        urlField.setTextColor(fg);
        box.addView(urlField);

        box.addView(button("Guardar endereço e recarregar", v -> {
            MainActivity m = MainActivity.current();
            if (m != null) m.repository().setConfigUrl(urlField.getText().toString());
            refreshSoon();
        }));
        box.addView(button("Recarregar configuração", v -> {
            MainActivity m = MainActivity.current();
            if (m != null) m.repository().reloadNow();
            refreshSoon();
        }));
        box.addView(button("Ativar administrador (apagar o ecrã a sério)", v -> {
            MainActivity m = MainActivity.current();
            if (m != null) startActivity(m.screen().adminRequestIntent());
        }));
        box.addView(button("Remover administrador (antes de desinstalar)", v -> {
            MainActivity m = MainActivity.current();
            if (m != null) m.screen().removeAdmin();
            refreshSoon();
        }));
        box.addView(button("Escolher outra app principal", v ->
                startActivity(new Intent(Settings.ACTION_HOME_SETTINGS))));
        box.addView(button("Sair do modo painel (Definições do Android)", v ->
                startActivity(new Intent(Settings.ACTION_SETTINGS))));
        box.addView(button("Voltar ao painel", v -> finish()));

        box.addView(label("Diagnóstico", 20));
        diagnostics = label("", 15);
        box.addView(diagnostics);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bg);
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ui.post(live);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(live);
    }

    /** Diagnóstico ao vivo, para experimentar o movimento em frente ao telemóvel. */
    private final Runnable live = new Runnable() {
        @Override
        public void run() {
            refresh();
            ui.postDelayed(this, 1000);
        }
    };

    /** Mexer neste menu conta como usar o painel, senão o ecrã apagava-se a meio. */
    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        MainActivity m = MainActivity.current();
        if (m != null && m.screen() != null) m.screen().onUserTouch();
    }

    private void refreshSoon() {
        ui.postDelayed(this::refresh, 2000);
    }

    private void refresh() {
        MainActivity m = MainActivity.current();
        if (m == null || diagnostics == null) return;
        ConfigRepository repo = m.repository();
        BrightnessController b = m.brightness();
        ScreenController s = m.screen();
        KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        boolean secure = km != null && km.isKeyguardSecure();
        String last = repo.lastFetchMillis() == 0 ? "ainda não"
                : new SimpleDateFormat("dd/MM HH:mm:ss", Locale.ROOT).format(new Date(repo.lastFetchMillis()));
        String err = repo.lastError().isEmpty() ? "nenhum" : repo.lastError();

        StringBuilder sb = new StringBuilder();
        sb.append("Modelo: ").append(Build.MODEL)
                .append("\nAndroid: ").append(Build.VERSION.RELEASE)
                .append("\nÚltima leitura da configuração: ").append(last)
                .append("\nErros na configuração: ").append(err)
                .append("\nSensor de luz: ").append(b.hasLightSensor()
                        ? String.format(Locale.ROOT, "%.0f lux", b.currentLux()) : "não existe")
                .append("\nBrilho aplicado: ").append(b.currentPercent()).append(" %")
                .append("\nTema: ").append(m.isDark() ? "escuro" : "claro")
                .append("\nApagar sem toques: ").append(m.config().apagarAposSegundos() == 0
                        ? "nunca" : m.config().apagarAposSegundos() + " s")
                .append("\nDefinições deste telemóvel: ").append(repo.localOverrides().isEmpty()
                        ? "nenhuma (segue o ficheiro)" : repo.localOverrides())
                .append("\n").append(s.stateSummary())
                .append("\nAdministrador: ").append(s.isAdminActive() ? "ativo" : "INATIVO — o horário só escurece o ecrã")
                .append("\nBloqueio do Android: ").append(secure
                        ? "ATIVO — desativa-o (Definições → Ecrã de bloqueio → Nenhum) para o ecrã acordar direto no painel"
                        : "desligado");
        diagnostics.setText(sb.toString());
    }

    private void saveLocal() {
        MainActivity m = MainActivity.current();
        if (m == null) return;
        int seconds;
        try {
            seconds = Math.max(0, Integer.parseInt(offSecondsField.getText().toString().trim()));
        } catch (NumberFormatException e) {
            seconds = 0;
        }
        boolean motion = motionBox.isChecked();
        if (motion && seconds == 0) {
            seconds = 60;
            offSecondsField.setText("60");
        }
        if (motion && !MotionCamera.allowed(this)) {
            requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
        }
        JsonObject local = new JsonObject();
        JsonObject mov = new JsonObject();
        int level = motionGroup.getCheckedRadioButtonId();
        mov.addProperty("ativo", motion);
        mov.addProperty("sensibilidade", level == 11 ? "baixa" : level == 13 ? "alta" : "media");
        local.add("movimento", mov);
        local.addProperty("apagar_apos_segundos", seconds);
        JsonObject prox = new JsonObject();
        int checked = proximityGroup.getCheckedRadioButtonId();
        prox.addProperty("ativo", checked != 1);
        prox.addProperty("modo", checked == 3 ? "tapado" : "acenar");
        local.add("proximidade", prox);
        m.repository().setLocalOverrides(local.toString());
        refreshSoon();
    }

    private RadioButton radio(int id, String text) {
        RadioButton r = new RadioButton(this);
        r.setId(id);
        r.setText(text);
        r.setTextColor(fg);
        return r;
    }

    private TextView label(String text, int sizeSp) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sizeSp);
        t.setTextColor(fg);
        t.setPadding(0, 24, 0, 8);
        return t;
    }

    private Button button(String text, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(onClick);
        return b;
    }
}
