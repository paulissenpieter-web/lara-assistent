package be.assistent.app;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import org.json.JSONObject;

/** Wat de server zegt op /api/vertrek. */
final class VertrekAntwoord {
    static final long GELDIG = 20 * 60_000L;  // zo lang heeft een waarschuwing nog zin

    static final class Melding {
        final String id, titel, tekst, spreek; final long om;
        Melding(JSONObject j, long om) throws IOException {
            id = j.optString("id"); titel = j.optString("titel"); tekst = j.optString("tekst"); spreek = j.optString("spreek");
            this.om = om;
            if (id.isEmpty() || titel.isEmpty()) throw new IOException("onleesbare waarschuwing");
        }
        String bewaar() {
            try { return new JSONObject().put("id", id).put("titel", titel).put("tekst", tekst).put("spreek", spreek).put("ms", om).toString(); }
            catch (org.json.JSONException e) { return ""; }
        }
        /** Leest terug wat 'bewaar' maakte. Null als er niets staat. */
        static Melding lees(String s) {
            try { JSONObject j = new JSONObject(s); return new Melding(j, j.getLong("ms")); }
            catch (org.json.JSONException | IOException e) { return null; }
        }
        boolean verlopen(long nu) { return nu - om > GELDIG; }
    }

    final boolean aan, locatieNodig, plaatsen, nieuws;  // plaatsen: ook aankomst en vertrek onthouden. nieuws: er staat een melding klaar
    final long wacht;  // milliseconden tot de volgende keer
    final Melding melding, gepland;

    VertrekAntwoord(JSONObject j, long nu) throws IOException {
        aan = j.optBoolean("aan");
        locatieNodig = j.optBoolean("locatie_nodig");
        plaatsen = j.optBoolean("plaatsen");
        nieuws = j.optBoolean("nieuws");
        // Android laat in slaapstand ongeveer om de 9 minuten een alarm toe.
        wacht = Math.max(600, Math.min(j.optLong("volgende", 3600), 6 * 3600)) * 1000;
        JSONObject m = j.optJSONObject("melding"), g = j.optJSONObject("gepland");
        melding = m == null ? null : new Melding(m, nu);
        try { gepland = g == null ? null : new Melding(g, OffsetDateTime.parse(g.optString("om")).toInstant().toEpochMilli()); }
        catch (DateTimeException e) { throw new IOException("onleesbaar tijdstip"); }
    }
}
