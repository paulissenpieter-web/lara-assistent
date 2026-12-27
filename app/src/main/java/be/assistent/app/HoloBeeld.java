package be.assistent.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;

/** De bewegende figuur zelf. Alles zit in de app: er gaat niets over het netwerk. */
@SuppressLint("ViewConstructor")
final class HoloBeeld extends FrameLayout {
    private static final String BASIS = "https://hologram.invalid/";
    private final Handler hoofd = new Handler(Looper.getMainLooper());
    private WebView web;
    private boolean klaar;
    private String fase = "luister", zin;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    HoloBeeld(Context c, String stijl, String beeld, String naam, Runnable klikWeg, Runnable verberg) {
        super(c);
        web = new WebView(c);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        web.addJavascriptInterface(new Brug(stijl, beeld), "app");
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView w, WebResourceRequest r) { return bestand(r.getUrl().toString()); }
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) { return true; }
            @Override public boolean onRenderProcessGone(WebView w, RenderProcessGoneDetail d) { hoofd.post(verberg); return true; }  // zonder dit stopt de hele app
        });
        addView(web, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView kruis = new TextView(c);
        kruis.setText("✕");
        kruis.setTextColor(Color.WHITE);
        kruis.setTextSize(16);
        kruis.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable rond = new android.graphics.drawable.GradientDrawable();
        rond.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        rond.setColor(0xEB0C2F29);
        int rand = Scherm.dp(this, 6), maat = Scherm.dp(this, 48);
        kruis.setBackground(new android.graphics.drawable.InsetDrawable(rond, rand));
        kruis.setContentDescription("Stop het gesprek met " + naam);
        kruis.setOnClickListener(v -> klikWeg.run());
        addView(kruis, new LayoutParams(maat, maat, Gravity.TOP | Gravity.END));
        setOnClickListener(v -> klikWeg.run());
        web.loadUrl(BASIS + "index.html");
    }

    // De webpagina zelf reageert niet op aanraken: een tik ergens op de figuur sluit het gesprek.
    @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e) { return e.getX() < getWidth() - Scherm.dp(this, 48) || e.getY() > Scherm.dp(this, 48); }

    private WebResourceResponse bestand(String link) {
        String naam = link.startsWith(BASIS) ? link.substring(BASIS.length()) : "";
        String soort = naam.endsWith(".js") ? "text/javascript" : naam.endsWith(".webp") ? "image/webp" : "text/html";
        try {
            if (naam.matches("[a-z]+(-[a-z]+)?\\.(html|js|webp)|modellen/[a-z]+\\.webp")) {
                return new WebResourceResponse(soort, "utf-8", getContext().getAssets().open("hologram/" + naam));
            }
        } catch (IOException e) { /* bestaat niet */ }
        return new WebResourceResponse("text/plain", "utf-8", 404, "Niet gevonden", Map.of(), new ByteArrayInputStream(new byte[0]));
    }

    private final class Brug {
        private final String stijl, beeld;
        Brug(String s, String b) { stijl = s; beeld = b == null ? "" : b; }
        @JavascriptInterface public double luid() { return Microfoon.luid; }
        @JavascriptInterface public String stijl() { return stijl; }
        @JavascriptInterface public String beeld() { return beeld; }
        @JavascriptInterface public void klaar() {
            hoofd.post(() -> {
                klaar = true;
                if (zin != null) js("zin", zin); else js("fase", fase);
            });
        }
    }

    // Alles hieronder op de hoofddraad.
    void fase(String f) { fase = f; zin = null; js("fase", f); }
    void zin(String t) { fase = "spreek"; zin = t; js("zin", t); }
    void woord(int plaats) { js("woord", plaats); }
    void stil() { zin = null; js("stil", 0); }
    void verdwijn() { js("weg", 0); }
    void loop(boolean aan) { if (web == null) return; if (aan) web.onResume(); js("loop", aan); if (!aan) web.onPause(); }

    private void js(String wat, Object waarde) {
        if (web == null || !klaar) return;
        String w = waarde instanceof String ? org.json.JSONObject.quote((String) waarde) : String.valueOf(waarde);
        web.evaluateJavascript("holo." + wat + "(" + w + ")", null);
    }

    void sluit() {
        if (web == null) return;
        removeView(web);
        web.destroy();
        web = null;
    }
}
