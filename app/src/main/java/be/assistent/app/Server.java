package be.assistent.app;

import android.content.Context;
import android.webkit.CookieManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Praat met de assistent op de OnePlus 10 Pro. Meldt zich aan met de cookie van de pagina. */
final class Server {
    /** Een fout die we letterlijk aan de gebruiker tonen of voorlezen. */
    static final class Fout extends IOException { Fout(String t) { super(t); } }

    static final class Antwoord {
        final String tekst; final boolean gestopt, werk;
        String wie = "", modus = "";  // wie er antwoordt, en met wie je daarna verder praat
        JSONArray opdrachten;
        Opdracht opdracht;  // wat er na het voorlezen opengaat
        Antwoord(String tekst, boolean gestopt, boolean werk) { this.tekst = tekst; this.gestopt = gestopt; this.werk = werk; }
        /** Gaat dit antwoord over een afspraak die de app nu moet opslaan of schrappen? */
        boolean overAgenda() { return werk && (tekst.startsWith("Ik zet ze in je agenda") || tekst.startsWith("Ik haal ")); }
    }

    private static final int HOME = 1;
    private final Keuzes keuzes;
    private volatile String basis;

    private final Context c;
    Server(Context c) { this.c = c.getApplicationContext(); keuzes = new Keuzes(c); }

    /** Zoekt het eerste adres dat antwoordt. Null als er geen is. Niet op de hoofddraad. */
    String zoek() {
        List<String> alle = keuzes.adressen();
        for (String a : alle) {
            try {
                JSONObject s = vraag(a, "GET", "/api/stand", null, null, 4000, null);
                if (!s.has("versie")) continue;
                String naam = s.optString("naam", "");
                if (!naam.isEmpty()) keuzes.zetNaam(naam);
                JSONObject namen = s.optJSONObject("namen");
                for (String wie : new String[]{Keuzes.AURORA, Keuzes.BARBARA}) if (namen != null) keuzes.zetNaam(wie, namen.optString(wie, ""));
                JSONObject sit = s.optJSONObject("situatie");
                if (sit != null) keuzes.zetSituatie(sit.optString("actief", ""));
                return basis = a;
            } catch (IOException e) { /* volgende proberen */ }
        }
        return basis = null;
    }

    private String basis() throws Fout {
        String b = basis != null ? basis : zoek();
        if (b == null) throw new Fout("Ik krijg geen verbinding met de assistent thuis.");
        return b;
    }

    /** Klaarzetten van de spraakherkenning, en het gesprek al laten lezen, terwijl er nog gesproken wordt. */
    void maakSpraakKlaar() {
        new Thread(() -> { try { json("/api/spraak-klaar", new JSONObject().put("gesprek", HOME), 60_000); } catch (IOException | org.json.JSONException e) { /* niet erg */ } }).start();
    }

    /** Een verzoek dat je onderweg kunt afbreken; de server stopt dan met rekenen. */
    static final class Verzoek {
        private HttpURLConnection lijn;
        private boolean weg;
        synchronized void begin(HttpURLConnection v) throws Fout { if (weg) throw new Fout("Afgebroken."); lijn = v; }
        void breekAf() {
            HttpURLConnection v;
            synchronized (this) { weg = true; v = lijn; }
            if (v != null) v.disconnect();
        }
        synchronized boolean weg() { return weg; }
    }

    static final class Verstaan {
        final String tekst; final boolean klaar, cloud;
        Verstaan(String tekst, boolean klaar, boolean cloud) { this.tekst = tekst; this.klaar = klaar; this.cloud = cloud; }
    }

    Verstaan versta(byte[] wav, Verzoek verzoek) throws IOException {
        JSONObject r = metUitwijk("/api/spraak", "audio/wav", wav, 120_000, verzoek);
        if (!r.optString("fout").isEmpty()) throw new Fout(r.optString("fout"));
        return new Verstaan(r.optString("tekst").trim(), r.optBoolean("klaar"), "cloud".equals(r.optString("via")));
    }

    Antwoord zeg(String tekst, String nummer, String wie) throws IOException {
        try {
            JSONObject v = new JSONObject().put("tekst", tekst).put("gesprek", HOME).put("nummer", nummer).put("wie", wie)
                    .put("model", Keuzes.AURORA.equals(wie) ? "lokaal" : "auto")  // voor een assistent van voor versie 24
                    .put("kan", new JSONArray(List.of(Opdracht.KAN.split(" "))));
            // Geen tweede poging: het bericht kan al aangekomen zijn en iets op de lijst gezet hebben.
            JSONObject r = vraag(basis(), "POST", "/api/bericht", "application/json", v.toString().getBytes(StandardCharsets.UTF_8), 300_000, null);
            if (!r.optString("fout").isEmpty()) throw new Fout(r.optString("fout"));
            JSONObject a = r.optJSONObject("antwoord");
            if (a == null) throw new Fout("Ik kreeg geen antwoord.");
            String melding = a.isNull("melding") ? "" : a.optString("melding");
            MeldingTaak.start(c);  // misschien vroeg je net een herinnering
            Antwoord uit = new Antwoord(a.optString("tekst") + (melding.isEmpty() ? "" : "\n" + melding), "gestopt".equals(a.optString("bron")), r.optInt("app_werk") > 0);
            uit.opdrachten = a.optJSONArray("opdrachten");
            uit.wie = a.optString("wie");
            uit.modus = r.optString("modus");
            return uit;
        } catch (org.json.JSONException e) {
            throw new Fout("Het antwoord was onleesbaar.");
        }
    }

    VertrekAntwoord vertrek(JSONObject meting) throws IOException {
        return new VertrekAntwoord(json("/api/vertrek", meting, 60_000), System.currentTimeMillis());
    }

    /** Volgt een antwoord terwijl het gemaakt wordt. Stopt vanzelf als het klaar is, of als de server dit nog niet kent. */
    void volg(String nummer, Stroom stroom, BooleanSupplier door) {
        int al = 0;
        try {
            while (door.getAsBoolean()) {
                JSONObject r = vraag(basis(), "GET", "/api/tussen?nummer=" + nummer + "&vanaf=" + al, null, null, 20_000, null);
                if (r.optBoolean("klaar")) return;
                String t = r.optString("tekst");
                if (t.length() > al) { al = t.length(); stroom.groeit(t.stripLeading()); }
            }
        } catch (IOException e) { /* het volledige antwoord komt toch */ }
    }

    /** Hoelang het duurde van je laatste woord tot haar eerste. */
    void meet(String nummer, double seconden) {
        try { json("/api/meting", new JSONObject().put("nummer", nummer).put("eerste_woord", Math.round(seconden * 100) / 100.0), 10_000); }
        catch (IOException | org.json.JSONException e) { /* oudere server */ }
    }

    void stop(String nummer) {
        new Thread(() -> {
            try { json("/api/stop", new JSONObject().put("nummer", nummer).put("gesprek", HOME), 10_000); }
            catch (IOException | org.json.JSONException e) { /* dan loopt het antwoord gewoon af */ }
        }).start();
    }

    JSONObject haal(String pad) throws IOException { return vraag(basis(), "GET", pad, null, null, 15_000, null); }

    JSONObject json(String pad, JSONObject v, int wacht) throws IOException {
        return metUitwijk(pad, "application/json", v.toString().getBytes(StandardCharsets.UTF_8), wacht, null);
    }

    /** Geeft tussentijdse voortgang bij het doorsturen of ophalen van een bestand (pct = 0..100, of -1 als onbekend). */
    interface Voortgang { void op(int pct, String tekst); }

    /** Stuurt een bestand als stream (zonder het helemaal in het geheugen te laden) naar de assistent. */
    JSONObject uploadBestand(String pad, InputStream in, long lengte, String metaB64, int wacht) throws IOException {
        return uploadBestand(pad, in, lengte, metaB64, wacht, null);
    }

    JSONObject uploadBestand(String pad, InputStream in, long lengte, String metaB64, int wacht, Voortgang voortgang) throws IOException {
        String b = basis();
        HttpURLConnection v = (HttpURLConnection) new URL(b + pad).openConnection();
        try {
            v.setRequestMethod("POST");
            v.setInstanceFollowRedirects(false);
            v.setConnectTimeout(6000);
            v.setReadTimeout(wacht);
            v.setDoOutput(true);
            String koek = CookieManager.getInstance().getCookie(b);
            if (koek != null) v.setRequestProperty("Cookie", koek);
            v.setRequestProperty("Content-Type", "application/octet-stream");
            v.setRequestProperty("X-Doc-Meta", metaB64);
            if (lengte > 0) v.setFixedLengthStreamingMode(lengte);
            else v.setChunkedStreamingMode(65536);
            try (OutputStream o = v.getOutputStream()) {
                byte[] buf = new byte[65536];
                long totaal = 0, laatsteTijd = 0;
                int laatstePct = -1;
                for (int n; (n = in.read(buf)) > 0; ) {
                    totaal += n;
                    if (totaal > Documenten.MAX_BYTES) throw new Fout("Dit bestand is groter dan 50 MB.");
                    o.write(buf, 0, n);
                    if (voortgang != null && lengte > 0) {
                        int pct = (int) Math.min(100, totaal * 100 / lengte);
                        long nu = System.currentTimeMillis();
                        if (pct >= laatstePct + 5 || nu - laatsteTijd > 250 || pct == 100) {
                            laatstePct = pct;
                            laatsteTijd = nu;
                            voortgang.op(pct, "");
                        }
                    }
                }
            }
            int code = v.getResponseCode();
            if (code == 401) throw new Fout("Open eerst de app en meld je aan met je wachtwoord.");
            try (InputStream resp = code < 400 ? v.getInputStream() : v.getErrorStream()) {
                ByteArrayOutputStream uit = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                for (int n; resp != null && (n = resp.read(buf)) > 0; ) uit.write(buf, 0, n);
                JSONObject r = new JSONObject(uit.toString("UTF-8"));
                if (code >= 400) throw new Fout(r.optString("fout", "De assistent gaf een fout (" + code + ")."));
                return r;
            } catch (org.json.JSONException e) {
                throw new Fout("Op dit adres antwoordt iets anders dan je assistent.");
            }
        } finally {
            v.disconnect();
        }
    }

    /** Haalt een opgeslagen bestand veilig op van de server naar een stream (max 50 MB). */
    void haalBestand(String pad, OutputStream uit, int wacht, Voortgang voortgang) throws IOException {
        String b = basis();
        HttpURLConnection v = (HttpURLConnection) new URL(b + pad).openConnection();
        try {
            v.setRequestMethod("GET");
            v.setInstanceFollowRedirects(false);
            v.setConnectTimeout(6000);
            v.setReadTimeout(wacht);
            String koek = CookieManager.getInstance().getCookie(b);
            if (koek != null) v.setRequestProperty("Cookie", koek);
            int code = v.getResponseCode();
            if (code == 401) throw new Fout("Open eerst de app en meld je aan met je wachtwoord.");
            if (code >= 400) throw new Fout("Ik kon het bestand niet ophalen van de server (" + code + ").");
            long lengte = v.getContentLengthLong();
            if (lengte > Documenten.MAX_BYTES) throw new Fout("Dit bestand is groter dan 50 MB.");
            try (InputStream in = v.getInputStream()) {
                byte[] buf = new byte[65536];
                long totaal = 0, laatsteTijd = 0;
                int laatstePct = -1;
                for (int n; (n = in.read(buf)) > 0; ) {
                    totaal += n;
                    if (totaal > Documenten.MAX_BYTES) throw new Fout("Dit bestand is groter dan 50 MB.");
                    uit.write(buf, 0, n);
                    if (voortgang != null && lengte > 0) {
                        int pct = (int) Math.min(100, totaal * 100 / lengte);
                        long nu = System.currentTimeMillis();
                        if (pct >= laatstePct + 5 || nu - laatsteTijd > 250 || pct == 100) {
                            laatstePct = pct;
                            laatsteTijd = nu;
                            voortgang.op(pct, "");
                        }
                    }
                }
            }
        } finally {
            v.disconnect();
        }
    }

    /** Bij het verlaten van huis wisselt het netwerk: dan een keer opnieuw zoeken. */
    private JSONObject metUitwijk(String pad, String soort, byte[] inhoud, int wacht, Verzoek verzoek) throws IOException {
        try {
            return vraag(basis(), "POST", pad, soort, inhoud, wacht, verzoek);
        } catch (Fout f) {
            throw f;
        } catch (IOException e) {
            if (verzoek != null && verzoek.weg()) throw e;
            basis = null;
            return vraag(basis(), "POST", pad, soort, inhoud, wacht, verzoek);
        }
    }

    private static JSONObject vraag(String basis, String wijze, String pad, String soort, byte[] inhoud, int wacht, Verzoek verzoek) throws IOException {
        HttpURLConnection v = (HttpURLConnection) new URL(basis + pad).openConnection();
        try {
            if (verzoek != null) verzoek.begin(v);
            v.setRequestMethod(wijze);
            v.setInstanceFollowRedirects(false);
            v.setConnectTimeout(4000);
            v.setReadTimeout(wacht);
            String koek = CookieManager.getInstance().getCookie(basis);
            if (koek != null) v.setRequestProperty("Cookie", koek);
            if (inhoud != null) {
                v.setDoOutput(true);
                v.setRequestProperty("Content-Type", soort);
                v.setFixedLengthStreamingMode(inhoud.length);
                try (OutputStream o = v.getOutputStream()) { o.write(inhoud); }
            }
            int code = v.getResponseCode();
            if (code == 401) throw new Fout("Open eerst de app en meld je aan met je wachtwoord.");
            try (InputStream in = code < 400 ? v.getInputStream() : v.getErrorStream()) {
                ByteArrayOutputStream uit = new ByteArrayOutputStream();
                byte[] b = new byte[16384];
                for (int n; in != null && (n = in.read(b)) > 0; ) uit.write(b, 0, n);
                JSONObject r = new JSONObject(uit.toString("UTF-8"));
                if (code >= 400) throw new Fout(r.optString("fout", "De assistent gaf een fout (" + code + ")."));
                return r;
            } catch (org.json.JSONException e) {
                throw new Fout("Op dit adres antwoordt iets anders dan je assistent.");
            }
        } finally {
            v.disconnect();
        }
    }
}
