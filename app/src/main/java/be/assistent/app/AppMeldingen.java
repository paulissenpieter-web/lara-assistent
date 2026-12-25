package be.assistent.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.io.IOException;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Herinneringen en andere meldingen van de assistent, zonder dienst van buiten. De app haalt ze om het kwartier op en
 * telkens als je haar gebruikt. Wat later moet komen, staat hier klaar als alarm en komt dus ook zonder verbinding.
 */
final class AppMeldingen {
    static final String KIJK = "be.assistent.MELDING_KIJK", AF = "be.assistent.MELDING_AF";
    private static final long OPNIEUW = 15 * 60_000L;
    static final long GELDIG = 12 * 3600_000L;
    private static final Object slot = new Object(), netwerk = new Object();
    private AppMeldingen() {}

    /** Alarmen verdwijnen bij een herstart, een update of een gedwongen stop. */
    static void herstel(Context c) {
        if (!new Keuzes(c).meldingen()) return;
        planKijk(c, 5_000);
        zetVolgende(c);
    }

    static void zetAan(Context c, boolean aan) {
        new Keuzes(c).zetMeldingen(aan);
        if (aan) { MeldingTaak.start(c); planKijk(c, OPNIEUW); return; }
        AlarmManager a = c.getSystemService(AlarmManager.class);
        a.cancel(tik(c, KIJK));
        a.cancel(tik(c, AF));
        synchronized (slot) { new Keuzes(c).zetMeldingenKlaar("[]"); }
    }

    private static PendingIntent tik(Context c, String wat) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, MeldingOntvanger.class).setAction(wat), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void planKijk(Context c, long wacht) {
        zet(c, System.currentTimeMillis() + wacht, KIJK);
    }

    /** Haalt de lijst op en toont wat nu moet. Niet op de hoofddraad. Zonder verbinding blijft staan wat al klaarstond. */
    static boolean kijk(Context c) {
        Keuzes k = new Keuzes(c);
        if (!k.meldingen()) return false;
        try {
            synchronized (netwerk) {  // twee tegelijk zouden elkaars lijst kunnen terugzetten
                JSONObject r = new Server(c).json("/api/app-meldingen", new JSONObject().put("toestel", k.toestel()).put("mag", Meldingen.mag(c)), 15_000);
                JSONArray lijst = lees(r.optJSONArray("meldingen"));
                synchronized (slot) {
                    if (!k.meldingen()) return false;
                    k.zetMeldingenKlaar(lijst.toString());
                    if (!k.meldingenBegonnen()) {  // de eerste keer: niet alles van vandaag nog eens laten rinkelen
                        for (int i = 0; i < lijst.length(); i++) if (lijst.optJSONObject(i).optLong("ms") < System.currentTimeMillis() - 60_000) k.nieuweMelding(lijst.optJSONObject(i).optString("id"));
                        k.zetMeldingenBegonnen();
                    }
                }
            }
        } catch (Server.Fout e) {
            if ("Niet gevonden".equals(e.getMessage())) planKijk(c, 2 * 3600_000L);  // een assistent van voor versie 32: laat hem rustig bijwerken
            return false;
        } catch (IOException | JSONException e) { return false; }
        toonRijpe(c);
        return true;
    }

    /** Toont wat aan de beurt is en nog niet getoond werd, en zet het volgende alarm. */
    static void toonRijpe(Context c) {
        Keuzes k = new Keuzes(c);
        long nu = System.currentTimeMillis();
        synchronized (slot) {
            if (!k.meldingen()) return;
            JSONArray alle = klaar(k);
            for (int i = 0; i < alle.length(); i++) {
                JSONObject m = alle.optJSONObject(i);
                if (!rijp(m.optLong("ms"), nu) || !k.nieuweMelding(m.optString("id"))) continue;
                Meldingen.app(c, m);
                String t = m.optString("tekst");
                GesprekDienst.zegInAuto(m.optString("titel") + (t.isEmpty() ? "." : ": " + t));
            }
        }
        zetVolgende(c);
    }

    static boolean rijp(long om, long nu) { return om <= nu + 1500 && nu - om < GELDIG; }

    private static void zetVolgende(Context c) {
        Keuzes k = new Keuzes(c);
        long eerst = Long.MAX_VALUE, nu = System.currentTimeMillis();
        synchronized (slot) {
            JSONArray alle = klaar(k);
            for (int i = 0; i < alle.length(); i++) {
                JSONObject m = alle.optJSONObject(i);
                if (nu - m.optLong("ms") < GELDIG && !k.isGetoond(m.optString("id"))) eerst = Math.min(eerst, m.optLong("ms"));
            }
        }
        AlarmManager a = c.getSystemService(AlarmManager.class);
        if (eerst == Long.MAX_VALUE) { a.cancel(tik(c, AF)); return; }
        long om = Math.max(eerst, nu + 1000);
        zet(c, om, AF);
    }

    /** Stipt als het mag: een gewoon alarm schuift Android tot tien minuten op. */
    private static void zet(Context c, long om, String wat) {
        AlarmManager a = c.getSystemService(AlarmManager.class);
        if (a.canScheduleExactAlarms()) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, om, tik(c, wat));
        else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, om, tik(c, wat));
    }

    private static JSONArray klaar(Keuzes k) {
        try { return new JSONArray(k.meldingenKlaar()); } catch (JSONException e) { return new JSONArray(); }
    }

    /** De lijst van de server, met het tijdstip in milliseconden. Een onleesbare regel valt weg. */
    static JSONArray lees(JSONArray van) throws JSONException {
        JSONArray uit = new JSONArray();
        for (int i = 0; van != null && i < van.length(); i++) {
            JSONObject m = van.optJSONObject(i);
            if (m == null || m.optString("id").isEmpty() || m.optString("titel").isEmpty()) continue;
            try { m.put("ms", OffsetDateTime.parse(m.optString("om")).toInstant().toEpochMilli()); } catch (DateTimeException e) { continue; }
            uit.put(m);
        }
        return uit;
    }
}
