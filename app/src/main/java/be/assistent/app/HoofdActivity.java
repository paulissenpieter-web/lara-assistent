package be.assistent.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Toont de pagina van de assistent. */
public class HoofdActivity extends Activity {
    static final String LUISTER = "be.assistent.scherm.LUISTER", VERSLAG = "be.assistent.scherm.VERSLAG";
    private static final int VRAAG_MIC = 1, KIES_BESTAND = 2, VRAAG_MELDINGEN = 3;

    private static long paginaWeg;

    private WebView web;
    private LinearLayout melding;
    private TextView meldingTekst;
    private PaginaBrug brug;
    private volatile String basis;
    private volatile boolean vertrouwd;
    private String geladenVoor = "", anker = "";
    private boolean mislukt, zoekt;
    private Runnable naMic, zonderMic;
    private ValueCallback<Uri[]> bestand;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (App.veiligeStand(this)) { startActivity(new Intent(this, InstellingenActivity.class)); finish(); return; }

        FrameLayout alles = new FrameLayout(this);
        Scherm.binnenRanden(alles);
        web = new WebView(this);
        alles.addView(web);
        melding = Scherm.kolom(this);
        melding.setGravity(android.view.Gravity.CENTER);
        meldingTekst = Scherm.tekst(melding, "Verbinden met je assistent…", 18);
        meldingTekst.setGravity(android.view.Gravity.CENTER);
        Scherm.knop(melding, "Opnieuw proberen", this::laad);
        Scherm.knop(melding, "Instellingen", this::instellingen);
        alles.addView(melding, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(alles);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setGeolocationEnabled(false);
        s.setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptCookie(true);
        brug = new PaginaBrug(this);
        web.addJavascriptInterface(brug, "AssistentApp");
        web.setWebViewClient(new Paginakijker());
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (bestand != null) bestand.onReceiveValue(null);
                bestand = cb;
                try { startActivityForResult(p.createIntent(), KIES_BESTAND); return true; }
                catch (ActivityNotFoundException e) { bestand = null; return false; }
            }
        });
        web.setDownloadListener((link, agent, inhoud, soort, lengte) -> download(link, inhoud, soort));
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                () -> { if (web.canGoBack()) web.goBack(); else moveTaskToBack(true); });
        behandel(getIntent());
    }

    private final class Paginakijker extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
            String link = r.getUrl().toString();
            if (Adres.hoortBij(link, basis)) return false;
            // Andere sites horen in de browser, niet in een scherm dat bij je assistent kan.
            String soort = String.valueOf(r.getUrl().getScheme());
            if (r.hasGesture() && (soort.equals("https") || soort.equals("http"))) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (ActivityNotFoundException e) { /* geen browser */ }
            }
            return true;
        }
        @Override public void onPageStarted(WebView w, String link, android.graphics.Bitmap f) { vertrouwd = Adres.hoortBij(link, basis); }
        @Override public void onReceivedError(WebView w, WebResourceRequest r, WebResourceError e) {
            if (r.isForMainFrame()) { mislukt = true; toonFout("De verbinding met je assistent viel weg."); }
        }
        @Override public void onPageFinished(WebView w, String link) {
            if (!mislukt && vertrouwd) { melding.setVisibility(View.GONE); web.setVisibility(View.VISIBLE); leesGezicht(); }
        }
        @Override public boolean onRenderProcessGone(WebView w, android.webkit.RenderProcessGoneDetail d) {
            // Android ruimde de pagina op, bv. door weinig geheugen. Een keer vanzelf herstellen; daarna niet blijven herhalen.
            long nu = android.os.SystemClock.elapsedRealtime();
            boolean alNet = paginaWeg > 0 && nu - paginaWeg < 300_000;
            paginaWeg = nu;
            if (!alNet) { recreate(); return true; }
            vertrouwd = false;
            toonFout("De pagina stopte onverwacht. Sluit de app en open ze opnieuw. Blijft dit gebeuren, werk dan \"Android System WebView\" bij in de Play Store.");
            return true;
        }
    }

    boolean vertrouwd() { return vertrouwd; }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); behandel(i); }

    private void behandel(Intent i) {
        String wat = i == null ? null : i.getAction();
        if (VERSLAG.equals(wat)) {
            if (vertrouwd && !mislukt) web.evaluateJavascript("location.hash = ''; location.hash = 'verslag'", null);
            else anker = "#verslag";
        }
        String naar = i == null ? null : i.getStringExtra("naar");  // na een tik op een melding
        if (naar != null && naar.matches("[a-z][a-z0-9-]{0,30}")) {
            if (vertrouwd && !mislukt) web.evaluateJavascript("location.hash = ''; location.hash = '" + naar + "'", null);
            else anker = "#" + naar;
        }
        if (Intent.ACTION_SEND.equals(wat) || Intent.ACTION_SEND_MULTIPLE.equals(wat)) {
            verwerkGedeeld(i, wat);
        }
        // LUISTER hoeft hier niets: onResume zet de thuisluisteraar aan.
        setIntent(new Intent(this, HoofdActivity.class));
    }

    private void verwerkGedeeld(Intent i, String wat) {
        Keuzes k = new Keuzes(this);
        if (k.adressen().isEmpty()) {
            Toast.makeText(this, "Stel eerst het adres van je assistent in.", Toast.LENGTH_LONG).show();
            return;
        }
        List<Uri> uris = new ArrayList<>();
        if (Intent.ACTION_SEND.equals(wat)) {
            Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
            if (u != null) uris.add(u);
        } else {
            ArrayList<Uri> lijst = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri.class);
            if (lijst != null) {
                for (Uri u : lijst) if (u != null && !uris.contains(u)) uris.add(u);
            }
        }
        if (uris.isEmpty() && i.getClipData() != null) {
            ClipData cd = i.getClipData();
            for (int n = 0; n < cd.getItemCount(); n++) {
                Uri u = cd.getItemAt(n).getUri();
                if (u != null && !uris.contains(u)) uris.add(u);
            }
        }
        CharSequence ruwTekst = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        CharSequence ruwOnd = i.getCharSequenceExtra(Intent.EXTRA_SUBJECT);
        String tekst = ruwTekst == null ? "" : ruwTekst.toString().trim();
        String onderwerp = ruwOnd == null ? "" : ruwOnd.toString().trim();
        if (uris.isEmpty() && tekst.isEmpty()) {
            Toast.makeText(this, "Niets ontvangen om door te sturen.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!vertrouwd || mislukt) anker = "#gesprek";
        if (!uris.isEmpty()) {
            int max = Math.min(uris.size(), 5);
            List<Uri> teDoen = new ArrayList<>(uris.subList(0, max));
            String vraag = !tekst.isEmpty() ? tekst : onderwerp;
            Toast.makeText(this, max == 1 ? "Bestand doorsturen naar Lara…" : max + " bestanden doorsturen naar Lara…", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                Server server = new Server(getApplicationContext());
                int ok = 0;
                String laatsteFout = "";
                for (int idx = 0; idx < teDoen.size(); idx++) {
                    Uri u = teDoen.get(idx);
                    int nr = idx + 1;
                    Documenten.OpslagResultaat r = Documenten.stuurGedeeld(getApplicationContext(), server, u, idx == 0 ? vraag : "", (pct, st) -> {
                        String label = teDoen.size() > 1 ? "(" + nr + "/" + teDoen.size() + ") " + st : st;
                        stuurAppEvent("doc_status", label, pct);
                    });
                    if (r.gelukt) ok++;
                    else laatsteFout = r.tekst;
                }
                stuurAppEvent("doc_status", "", -1);
                String meldingUit = ok > 0
                        ? (ok == 1 ? "Doorgestuurd naar Lara." : ok + " bestanden doorgestuurd naar Lara.") + (laatsteFout.isEmpty() ? "" : " Let op: " + laatsteFout)
                        : (laatsteFout.isEmpty() ? "Doorsturen naar Lara lukte niet." : laatsteFout);
                int geslaagd = ok;
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    Toast.makeText(this, meldingUit, geslaagd > 0 ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
                    if (geslaagd > 0) stuurAppEvent("ververs", "gesprek", 0);
                });
            }, "delen-bestand").start();
            return;
        }
        Toast.makeText(this, "Tekst doorsturen naar Lara…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String fout = "";
            try {
                JSONObject antw = new Server(getApplicationContext()).json("/api/deel-tekst",
                        new JSONObject().put("tekst", tekst).put("onderwerp", onderwerp).put("gesprek", 1), 60_000);
                fout = antw.optString("fout");
            } catch (IOException | JSONException e) {
                fout = e.getMessage() == null || e.getMessage().isEmpty() ? "Doorsturen lukte niet." : e.getMessage();
            }
            String eindFout = fout;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (eindFout.isEmpty()) {
                    Toast.makeText(this, "Gedeeld met Lara.", Toast.LENGTH_SHORT).show();
                    stuurAppEvent("ververs", "gesprek", 0);
                } else {
                    Toast.makeText(this, eindFout, Toast.LENGTH_LONG).show();
                }
            });
        }, "delen-tekst").start();
    }

    private void stuurAppEvent(String soort, String tekst, int waarde) {
        try {
            naarPagina(new JSONObject().put("soort", soort).put("tekst", tekst).put("waarde", waarde).toString());
        } catch (JSONException e) { /* onmogelijk met vaste velden */ }
    }

    @Override protected void onResume() {
        super.onResume();
        if (web == null) return;
        brug.kijkMee(true);
        Keuzes k = new Keuzes(this);
        if (k.adressen().isEmpty()) { startActivity(new Intent(this, InstellingenActivity.class)); return; }
        if (!geladenVoor.equals(k.adressen().toString()) || mislukt || basis == null) laad();
        MeldingTaak.start(this);
        // Mag de locatie enkel als de app openstaat, dan is dit het moment om te kijken.
        if (k.vertrek() && !Vertrek.magAltijd(this) && System.currentTimeMillis() - k.vertrekOpen() > 5 * 60_000L) { k.zetVertrekOpen(System.currentTimeMillis()); VertrekTaak.start(this); }
        if (!"[]".equals(k.documentMappen()) && System.currentTimeMillis() - k.documentOpen() > 5 * 60_000L) {
            k.zetDocumentOpen(System.currentTimeMillis());
            new Thread(() -> { try { Documenten.meld(getApplicationContext(), new Server(getApplicationContext()), false); } catch (java.io.IOException e) { /* later opnieuw */ } }, "documenten").start();
        }
        if (k.meldingen() && !Meldingen.mag(this) && !k.meldingenGevraagd()) {
            k.zetMeldingenGevraagd();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, VRAAG_MELDINGEN);
        } else vraagHologram(k);
        // Thuisluisteraar: nu is de app zichtbaar, dus mag de microfoon aan.
        if (k.thuis() && (!GesprekDienst.luistert() || GesprekDienst.isDoof()) && magOpnemen()) GesprekDienst.start(this, GesprekDienst.LUISTER);
    }

    @Override protected void onPause() { super.onPause(); if (vertrouwd && !mislukt) leesGezicht(); CookieManager.getInstance().flush(); }
    @Override protected void onStop() { super.onStop(); if (brug != null) { brug.kijkMee(false); brug.stopAlles(); } }

    /** Welke tekenstijl je op Home koos, tenzij je in de app al een eigen fotomodel koos. */
    private void leesGezicht() {
        Keuzes k = new Keuzes(this);
        if (HoloCatalogus.isFotoModel(k.gezicht())) return;
        web.evaluateJavascript("localStorage.getItem('gezicht')", s -> {
            if (s != null && s.matches("\"[a-z]{2,20}\"")) {
                String stijl = s.substring(1, s.length() - 1);
                if (HoloCatalogus.isBekend(stijl)) k.zetGezicht(stijl);
            }
        });
    }

    /** Eén keer, zodra de app haar gewone werk kan doen. Later kan het nog bij Instellingen van de app. */
    private void vraagHologram(Keuzes k) {
        if (k.hologramGevraagd() || !magOpnemen() || !(k.hologram() || k.hologramDonker())) return;
        k.zetHologramGevraagd();
        if (Hologram.mag(this)) return;
        new android.app.AlertDialog.Builder(this).setTitle("Mag " + k.naam(Keuzes.AURORA) + " in beeld komen?")
                .setMessage("Als je haar roept, kan ze verschijnen boven de app die openstaat, en je scherm laten oplichten als het uit is. Zet in het volgende scherm \"Weergeven over andere apps\" aan voor Assistent.")
                .setPositiveButton("Verder", (d, w) -> startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton("Niet nu", null).show();
    }

    private void laad() {
        if (zoekt) return;
        zoekt = true;
        mislukt = false;
        melding.setVisibility(View.VISIBLE);
        web.setVisibility(View.INVISIBLE);
        meldingTekst.setText("Verbinden met je assistent…");
        String voor = new Keuzes(this).adressen().toString();
        new Thread(() -> {
            String gevonden = new Server(this).zoek();
            runOnUiThread(() -> {
                zoekt = false;
                if (isDestroyed()) return;
                geladenVoor = voor;
                basis = gevonden;
                if (gevonden == null) {
                    mislukt = true;
                    toonFout("Ik vind je assistent niet.\n\nKijk of hij draait in Termux. Ben je niet thuis, zet dan Tailscale aan.");
                } else { web.loadUrl(gevonden + "/" + anker); anker = ""; }
            });
        }).start();
    }

    private void toonFout(String t) { meldingTekst.setText(t); melding.setVisibility(View.VISIBLE); web.setVisibility(View.INVISIBLE); }

    void naarPagina(String json) { runOnUiThread(() -> { if (!isDestroyed() && vertrouwd) web.evaluateJavascript("window.vanApp && vanApp(" + json + ")", null); }); }
    void instellingen() { startActivity(new Intent(this, InstellingenActivity.class)); }

    private void download(String link, String inhoud, String soort) {
        if (!Adres.hoortBij(link, basis)) return;
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(link));
            String naam = URLUtil.guessFileName(link, inhoud, soort);
            r.addRequestHeader("Cookie", CookieManager.getInstance().getCookie(link));
            r.setTitle(naam).setMimeType(soort).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, naam);
            getSystemService(DownloadManager.class).enqueue(r);
            Toast.makeText(this, "Bewaard in Download", Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            Toast.makeText(this, "Downloaden lukte niet", Toast.LENGTH_LONG).show();
        }
    }

    // --- Toestemming voor de microfoon ---

    private boolean magOpnemen() { return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED; }

    void metMicrofoon(Runnable goed, Runnable slecht) {
        if (magOpnemen()) { goed.run(); return; }
        naMic = goed; zonderMic = slecht;
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS}, VRAAG_MIC);
    }

    @Override public void onRequestPermissionsResult(int nr, String[] w, int[] u) {
        super.onRequestPermissionsResult(nr, w, u);
        if (nr != VRAAG_MIC) return;
        Runnable r = magOpnemen() ? naMic : zonderMic;
        naMic = zonderMic = null;
        if (r != null) r.run();
    }

    @Override protected void onActivityResult(int nr, int uitslag, Intent i) {
        super.onActivityResult(nr, uitslag, i);
        if (nr == KIES_BESTAND && bestand != null) { bestand.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(uitslag, i)); bestand = null; }
    }

    @Override protected void onDestroy() {
        if (brug != null) brug.sluit();
        if (web != null) { ((ViewGroup) web.getParent()).removeView(web); web.destroy(); }
        super.onDestroy();
    }
}
