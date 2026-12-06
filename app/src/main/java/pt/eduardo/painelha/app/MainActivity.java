package pt.eduardo.painelha.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

import pt.eduardo.painelha.core.Version;

/** Atividade principal. Nesta versão só mostra o nome da app. */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView text = new TextView(this);
        text.setText("Painel HA " + Version.NAME);
        text.setGravity(Gravity.CENTER);
        text.setTextSize(28);
        setContentView(text);
    }
}
