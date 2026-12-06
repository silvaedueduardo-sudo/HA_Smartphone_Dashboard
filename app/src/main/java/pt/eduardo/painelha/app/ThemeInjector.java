package pt.eduardo.painelha.app;

import android.webkit.WebView;

/**
 * Aplica o tema escuro/claro ao dashboard do HA escrevendo a preferência de tema que
 * o HA guarda no browser (localStorage "selectedTheme") e recarregando se mudou.
 * Só tenta uma vez por tema e por sessão da página, para nunca entrar em ciclo de recargas.
 */
public final class ThemeInjector {
    private ThemeInjector() {}

    public static void apply(WebView web, boolean dark) {
        String js = "(function(){try{"
                + "var want=" + dark + ";"
                + "var raw=localStorage.getItem('selectedTheme');"
                + "var cur=raw?JSON.parse(raw):null;"
                + "if(!cur||cur.dark!==want){"
                + "var tried=sessionStorage.getItem('painelTheme');"
                + "if(tried===String(want))return 'gave-up';"
                + "sessionStorage.setItem('painelTheme',String(want));"
                + "var next=cur&&typeof cur==='object'?cur:{theme:'default'};"
                + "next.dark=want;"
                + "localStorage.setItem('selectedTheme',JSON.stringify(next));"
                + "location.reload();return 'changed';}"
                + "return 'same';}catch(e){return 'error:'+e;}})()";
        web.evaluateJavascript(js, null);
    }
}
