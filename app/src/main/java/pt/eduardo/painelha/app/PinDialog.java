package pt.eduardo.painelha.app;

import android.app.AlertDialog;
import android.content.Intent;
import android.text.InputType;
import android.widget.EditText;

/** Pede o PIN antes de abrir o menu do painel. */
public final class PinDialog {
    private PinDialog() {}

    public static void show(final MainActivity activity) {
        final EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint("PIN");
        new AlertDialog.Builder(activity)
                .setTitle("Menu do painel")
                .setView(input)
                .setPositiveButton("Entrar", (d, w) -> {
                    if (input.getText().toString().equals(activity.config().pin())) {
                        activity.startActivity(new Intent(activity, SettingsActivity.class));
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }
}
