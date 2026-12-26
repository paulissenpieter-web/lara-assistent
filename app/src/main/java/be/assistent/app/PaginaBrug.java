package be.assistent.app;

import android.webkit.JavascriptInterface;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.util.List;

/** Wat de webpagina aan de app mag vragen: window.AssistentApp. De app antwoordt met window.vanApp(...). */
final class PaginaBrug {
    private final HoofdActivity scherm;
    private final Server server;
    private final Spreker spreker;
    private volatile int beurt;
    private volatile boolean klaar;

    PaginaBrug(HoofdActivity s) {
        scherm = s;
        server = new Server(s);
        spreker = new Spreker(s);
        // Voor de lippen op Home: "zin" met de tekst, en "woord" met de plaats in die zin.
        spreker.volger = new Spreker.Volger() {
            @Override public void zin(String t) { stuur("zin", t, 0); }
            @Override public void woord(int plaats) { stuur("woord", "", plaats); }
        };
    }

    /** Volgt ook wat de app zelf zegt, bij "Hallo Aurora". Alleen terwijl de pagina te zien is. */
    private final GesprekDienst.Meekijker gesprek = new GesprekDienst.Meekijker() {
        @Override public void zin(String t) { stuur("zin", t, 0); }
        @Override public void woord(int plaats) { stuur("woord", "", plaats); }
        @Override public void stil() { stuur("stil", "", 0); }
        @Override public void niveau(double luid) { stuur("niveau", "", luid); }
        @Override public void gesprek(String fase, String wie, String vraag, String deel, boolean klaar, String fout) {
            try {
                stuur("gesprek", new JSONObject().put("fase", fase).put("wie", wie).put("vraag", vraag).put("deel", deel).put("klaar", klaar).put("fout", fout).toString(), 0);
            } catch (JSONException e) { /* kan niet */ }
        }
    };
    void kijkMee(boolean aan) {
        if (aan) { GesprekDienst.meekijker = gesprek; GesprekDienst.meldNu(); }
        else if (GesprekDienst.meekijker == gesprek) { GesprekDienst.meekijker = null; stuur("stil", "", 0); }
        Hologram.kijkNa();
    }

    private void stuur(String soort, String tekst, double waarde) {
        try {
            scherm.naarPagina(new JSONObject().put("soort", soort).put("tekst", tekst == null ? "" : tekst).put("waarde", waarde).toString());
        } catch (JSONException e) { /* kan niet */ }
    }

    @JavascriptInterface public String versie() { return BuildConfig.VERSION_NAME; }
    @JavascriptInterface public void instellingen() { if (scherm.vertrouwd()) scherm.runOnUiThread(scherm::instellingen); }

    /** De microfoonknop op Home: precies hetzelfde gesprek als na het triggerwoord. */
    @JavascriptInterface public void gesprek(String wie, boolean hardop) {
        if (!scherm.vertrouwd()) return;
        scherm.runOnUiThread(() -> scherm.metMicrofoon(() -> { spreker.stop(); GesprekDienst.praat(scherm, wie, hardop); },
                () -> gesprek.gesprek("", wie, "", "", true, "De app mag de microfoon niet gebruiken. Zet dat aan bij de rechten van de app.")));
    }

    /** De knop uitduwen, hetzelfde als "stop" zeggen. */
    @JavascriptInterface public void gesprekKnop() { GesprekDienst.knopUit(); }
    /** Het gesprek is voorbij, bijvoorbeeld omdat je begint te typen. */
    @JavascriptInterface public void gesprekUit() { GesprekDienst.klikWeg(); }

    /** De pagina staat op Home, of net niet meer. */
    @JavascriptInterface public void opHome(boolean ja) { if (scherm.vertrouwd()) { Hologram.paginaOpHome = ja; Hologram.kijkNa(); GesprekDienst.meldNu(); } }

    @JavascriptInterface public void luister() { luister(""); }

    /** Bij een verslag mag je langer nadenken voor de opname stopt. */
    @JavascriptInterface public void luister(String soort) {
        double stilte = "verslag".equals(soort) ? Opname.STILTE_VERSLAG : Opname.STILTE;
        if (scherm.vertrouwd()) scherm.runOnUiThread(() -> scherm.metMicrofoon(() -> neemOp(stilte), () -> stuur("fout", "De app mag de microfoon niet gebruiken. Zet dat aan bij de rechten van de app.", 0)));
    }

    /** Klaar met spreken: wat er al is, wordt verwerkt. */
    @JavascriptInterface public void stopLuisteren() { klaar = true; }

    private void neemOp(double stilte) {
        int mijn = ++beurt;
        klaar = false;
        spreker.stop();
        new Thread(() -> {
            Microfoon mic = null;
            GesprekDienst.pauze = true;
            try {
                server.maakSpraakKlaar();
                mic = new Microfoon(scherm, false);
                stuur("luistert", "", 0);
                long[] laatst = {0};
                List<short[]> op = Opname.neem(mic, new Stem(), null, 8000, stilte, () -> mijn == beurt, () -> klaar, n -> {
                    long nu = System.currentTimeMillis();
                    if (nu - laatst[0] > 60) { laatst[0] = nu; stuur("niveau", "", n); }
                });
                mic.sluit();
                if (mijn != beurt) return;
                if (op == null) { stuur("gestopt", "Ik hoorde niets.", 0); return; }
                stuur("herkent", "", 0);
                String t = server.versta(Wav.maak(op), null).tekst;
                if (mijn != beurt) return;
                if (t.isEmpty()) stuur("fout", "Ik heb je niet verstaan. Probeer het nog eens.", 0); else stuur("tekst", t, 0);
            } catch (Server.Fout e) {
                if (mijn == beurt) stuur("fout", e.getMessage(), 0);
            } catch (IOException e) {
                if (mijn == beurt) stuur("fout", mic == null ? e.getMessage() : "Geen verbinding met de assistent.", 0);
            } catch (InterruptedException e) { /* scherm weg */
            } finally {
                if (mic != null) mic.sluit();
                if (mijn == beurt) GesprekDienst.pauze = false;
            }
        }, "pagina-opname").start();
    }

    @JavascriptInterface public void leesVoor(String tekst) { leesVoorAls(Keuzes.AURORA, tekst); }

    /** Met de stem van "aurora" of "barbara". */
    @JavascriptInterface public void leesVoorAls(String wie, String tekst) {
        if (!scherm.vertrouwd() || tekst == null) return;
        spreker.wordt(wie);
        new Thread(() -> {
            GesprekDienst.pauze = true;  // anders reageert het triggerwoord op de eigen stem
            stuur("leest", "", 0);
            String fout = spreker.zeg(tekst, false, () -> { GesprekDienst.pauze = false; stuur("gelezen", "", 0); });
            if (fout != null) { GesprekDienst.pauze = false; stuur("fout", fout, 0); }
        }).start();
    }

    @JavascriptInterface public void stopLezen() { spreker.stop(); GesprekDienst.pauze = false; stuur("gestopt", "", 0); }

    /** Wat deze app kan, zodat de assistent het juiste antwoordt. Een oudere app heeft dit niet. */
    @JavascriptInterface public String kan() { return Opdracht.KAN; }

    private volatile Opdracht klaargezet;

    /** Een opdracht uit het antwoord dat net aankwam. De pagina krijgt de nieuwe tekst terug, of "". */
    @JavascriptInterface public void opdracht(String json) {
        if (!scherm.vertrouwd() || json == null) return;
        new Thread(() -> {
            Opdracht o = new Opdracht(scherm, server);
            String t = "";
            boolean doc = false;
            try {
                JSONObject obj = new JSONObject(json);
                doc = "document".equals(obj.optString("soort"));
                t = o.doe(obj, (pct, tekst) -> stuur("doc_status", tekst, pct));
            } catch (JSONException e) { /* onbekend: niets doen */ }
            finally {
                if (doc) stuur("doc_status", "", -1);
            }
            if (o.wacht()) klaargezet = o;
            stuur("opdracht", t, 0);
        }, "opdracht").start();
    }

    /** Na het voorlezen: open de navigatie of de telefoon. */
    @JavascriptInterface public void startOpdracht() {
        Opdracht o = klaargezet;
        klaargezet = null;
        if (o != null && scherm.vertrouwd()) scherm.runOnUiThread(o::start);
    }

    private volatile long agendaLaatst;

    /** Er wacht een afspraak die in de agenda van deze telefoon moet. De pagina vraagt dit bij elke verversing. */
    @JavascriptInterface public void agendaWerk() {
        long nu = android.os.SystemClock.elapsedRealtime();
        if (!scherm.vertrouwd() || !Agenda.aan(scherm) || agendaLaatst > 0 && nu - agendaLaatst < 5000) return;
        agendaLaatst = nu;
        new Thread(() -> { try { Agenda.werk(scherm, server); } catch (IOException e) { /* de volgende keer opnieuw */ } }, "agenda").start();
    }

    /** Een taak of timer veranderde: haal de meldingen meteen op. Met "test" ook als ze hier nog uit staan. */
    @JavascriptInterface public void meldingWerk(boolean test) {
        if (!scherm.vertrouwd()) return;
        if (test && !new Keuzes(scherm).meldingen()) { scherm.runOnUiThread(scherm::instellingen); return; }
        MeldingTaak.start(scherm);
    }

    void stopAlles() { beurt++; spreker.stop(); GesprekDienst.pauze = false; }
    void sluit() { stopAlles(); spreker.sluit(); }
}
