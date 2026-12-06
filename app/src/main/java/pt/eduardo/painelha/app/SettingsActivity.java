package pt.eduardo.painelha.app;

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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import pt.eduardo.painelha.core.Version;

/** Menu local: endereço da configuração, administrador, saída e diagnóstico. */
public class SettingsActivity extends Activity {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView diagnostics;
    private EditText urlField;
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
        refresh();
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
                .append("\n").append(s.stateSummary())
                .append("\nAdministrador: ").append(s.isAdminActive() ? "ativo" : "INATIVO — o horário só escurece o ecrã")
                .append("\nBloqueio do Android: ").append(secure
                        ? "ATIVO — desativa-o (Definições → Ecrã de bloqueio → Nenhum) para o ecrã acordar direto no painel"
                        : "desligado");
        diagnostics.setText(sb.toString());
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
