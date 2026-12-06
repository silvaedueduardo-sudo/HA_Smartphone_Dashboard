package pt.eduardo.painelha.app;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/** Ecrã simples mostrado quando o Home Assistant não responde. */
public final class ErrorView extends TextView {

    public ErrorView(Context context) {
        super(context);
        setGravity(Gravity.CENTER);
        setTextSize(22);
        setPadding(48, 48, 48, 48);
        setVisibility(View.GONE);
        setDark(true);
    }

    public void setDark(boolean dark) {
        setBackgroundColor(dark ? Color.rgb(17, 17, 17) : Color.rgb(250, 250, 250));
        setTextColor(dark ? Color.rgb(230, 230, 230) : Color.rgb(33, 33, 33));
    }

    public void showRetry(long seconds) {
        setText("Sem ligação ao Home Assistant\n\na tentar de novo em " + seconds + " s");
        setVisibility(View.VISIBLE);
    }

    public void hide() {
        setVisibility(View.GONE);
    }
}
