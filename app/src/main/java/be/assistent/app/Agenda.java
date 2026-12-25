package be.assistent.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import java.io.IOException;
import java.time.ZoneId;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Zet afspraken in de agenda's die al op deze telefoon staan. Android werkt daarna het account bij (Google, Outlook...).
 * Afspraken die ze niet zelf maakte, past Vreemd aan.
 */
final class Agenda {
    private static final Object slot = new Object();
    private Agenda() {}

    static boolean mag(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean aan(Context c) { return new Keuzes(c).agenda() && mag(c); }

    /** Zichtbare agenda's waarin geschreven mag worden. */
    static JSONArray lijst(Context c) throws JSONException {
        JSONArray uit = new JSONArray();
        if (!mag(c)) return uit;
        String[] velden = {Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME};
        try (Cursor r = c.getContentResolver().query(Calendars.CONTENT_URI, velden,
                Calendars.CALENDAR_ACCESS_LEVEL + " >= " + Calendars.CAL_ACCESS_CONTRIBUTOR + " AND " + Calendars.VISIBLE + " = 1", null, Calendars._ID)) {
            while (r != null && r.moveToNext())
                uit.put(new JSONObject().put("id", r.getLong(0)).put("naam", tekst(r.getString(1))).put("account", tekst(r.getString(2))));
        }
        return uit;
    }

    private static String tekst(String s) { return s == null ? "" : s; }

    /** Laat de assistent weten welke agenda's er zijn, maar alleen als er iets veranderde: elk bericht telt daar als gebruik. */
    static void meld(Context c, Server server) throws IOException {
        Keuzes k = new Keuzes(c);
        try {
            JSONArray er = aan(c) ? lijst(c) : new JSONArray();
            if (er.toString().equals(k.agendasGemeld())) return;
            server.json("/api/app-agendas", new JSONObject().put("app", k.toestel()).put("agendas", er), 15_000);
            k.zetAgendasGemeld(er.toString());
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    /** Doet wat er klaarstaat. Geeft de tekst van het laatste resultaat, of "" als er niets was. Niet op de hoofddraad. */
    static String werk(Context c, Server server) throws IOException {
        if (!aan(c)) return "";
        synchronized (slot) {
            Keuzes k = new Keuzes(c);
            String uit = "";
            try {
                JSONArray werk = server.haal("/api/app-werk?kan=herhaal,wijzig&app=" + k.toestel()).optJSONArray("werk");
                for (int i = 0; werk != null && i < werk.length(); i++) {
                    JSONObject w = werk.getJSONObject(i);
                    if (w.optString("soort").equals("vreemd")) { uit = vreemd(c, k, server, w, uit); continue; }
                    if (!w.optString("sla_over").isEmpty() && wachtOpAccount(c, k, w)) continue;
                    JSONObject wie = new JSONObject().put("app", k.toestel()).put("id", w.getInt("id"));
                    if (!server.json("/api/app-neem", wie, 15_000).optBoolean("mag")) continue;
                    String event = "", fout = "";
                    try {
                        event = w.getString("actie").equals("weg") ? schrap(c, k, w) : zet(c, k, w);
                    } catch (IOException | RuntimeException e) {
                        fout = e instanceof IOException ? e.getMessage() : "Je telefoon weigerde de afspraak.";
                    }
                    uit = server.json("/api/app-klaar", wie.put("gelukt", fout.isEmpty()).put("event", event).put("fout", fout), 15_000).optString("tekst", uit);
                }
            } catch (JSONException e) {
                throw new IOException(e);
            }
            return uit;
        }
    }

    /** Een afspraak die de assistent niet maakte. Eerst zoeken, zodat een andere telefoon ze kan nemen als ze hier niet staat. */
    private static String vreemd(Context c, Keuzes k, Server server, JSONObject w, String uit) throws JSONException, IOException {
        String sleutel = w.getString("sleutel"), fout = "";
        boolean al = !k.gemaakt(sleutel).isEmpty();  // viel de verbinding weg na het schrijven, dan is het al gebeurd
        JSONObject wie = new JSONObject().put("app", k.toestel()).put("id", w.getInt("id"));
        Vreemd.Plek plek = null;
        if (!al) {
            try {
                plek = Vreemd.zoek(c, w);
                if (plek == null) return server.json("/api/app-vreemd", wie.put("stap", "niet"), 15_000).optString("tekst", uit);
            } catch (IOException | RuntimeException e) {
                fout = e instanceof IOException ? e.getMessage() : "Je telefoon kon de afspraak niet opzoeken.";
            }
        }
        if (!server.json("/api/app-vreemd", wie.put("stap", "neem"), 15_000).optBoolean("mag")) return uit;
        if (plek != null) {
            try {
                Vreemd.pasAan(c, w, plek);
                k.zetGemaakt(sleutel, "1");
            } catch (IOException | RuntimeException e) {
                fout = e instanceof IOException ? e.getMessage() : "Je telefoon weigerde de wijziging.";
            }
        }
        return server.json("/api/app-vreemd", wie.put("stap", "klaar").put("gelukt", fout.isEmpty()).put("fout", fout), 15_000).optString("tekst", uit);
    }

    private static String zet(Context c, Keuzes k, JSONObject w) throws JSONException, IOException {
        String al = k.gemaakt(w.getString("sleutel"));  // viel de verbinding weg na het schrijven, dan staat ze er al
        if (!al.isEmpty()) return al;
        ContentResolver r = c.getContentResolver();
        long agenda = w.getLong("agenda");
        ContentValues v = velden(w);
        v.put(Events.CALENDAR_ID, agenda);
        try (Cursor er = r.query(ContentUris.withAppendedId(Calendars.CONTENT_URI, agenda), new String[]{Calendars._ID}, null, null, null)) {
            if (er == null || !er.moveToFirst()) throw new IOException("Die agenda staat niet meer op je telefoon.");
        }
        Uri nieuw = r.insert(Events.CONTENT_URI, v);
        if (nieuw == null) throw new IOException("Je telefoon weigerde de afspraak.");
        String nummer = String.valueOf(ContentUris.parseId(nieuw));
        k.zetGemaakt(w.getString("sleutel"), nummer);
        return nummer;
    }

    private static ContentValues velden(JSONObject w) throws JSONException {
        boolean heledag = w.getBoolean("heledag");
        ContentValues v = new ContentValues();
        v.put(Events.TITLE, w.getString("titel"));
        v.put(Events.EVENT_LOCATION, w.getString("plaats"));
        v.put(Events.DTSTART, Tekst.moment(w.getString("begin"), heledag, ZoneId.systemDefault()));
        v.put(Events.DTEND, Tekst.moment(w.getString("einde"), heledag, ZoneId.systemDefault()));
        v.put(Events.ALL_DAY, heledag ? 1 : 0);
        v.put(Events.EVENT_TIMEZONE, heledag ? "UTC" : ZoneId.systemDefault().getId());
        String herhaal = w.optString("herhaal");
        if (!herhaal.isEmpty()) {  // Android wil bij een reeks de duur in plaats van het einde
            v.put(Events.DURATION, Tekst.duurVan(v.getAsLong(Events.DTSTART), v.getAsLong(Events.DTEND), heledag));
            v.remove(Events.DTEND);
            v.put(Events.RRULE, herhaal);
        }
        return v;
    }

    private static String schrap(Context c, Keuzes k, JSONObject w) throws JSONException, IOException {
        String nummer = k.gemaakt(w.getString("sleutel"));
        if (nummer.isEmpty()) throw new IOException("Die afspraak maakte ik niet op deze telefoon.");
        ContentResolver r = c.getContentResolver();
        Uri uri = ContentUris.withAppendedId(Events.CONTENT_URI, Long.parseLong(nummer));
        String over = w.optString("sla_over"), kap = w.optString("kap");
        if (!over.isEmpty()) { slaOver(r, uri, Tekst.moment(over, w.getBoolean("heledag"), ZoneId.systemDefault())); return nummer; }
        if (!kap.isEmpty() && kort(r, uri, Tekst.moment(kap, w.getBoolean("heledag"), ZoneId.systemDefault()), w.getBoolean("heledag"))) return nummer;
        // Is ze intussen al weg, dan is het ook goed.
        r.delete(uri, null, null);
        return nummer;
    }

    private static final String[] REEKS = {Events._SYNC_ID, Events.ACCOUNT_TYPE, Events.RRULE, Events.EXDATE, Events.DTSTART};

    /**
     * Zolang Google of Outlook een nieuwe reeks nog niet kent, verbergt Android na het overslaan van één keer
     * ook alle andere keren (gezien in de emulator). Dan doen we dit bij de volgende ronde.
     */
    private static boolean wachtOpAccount(Context c, Keuzes k, JSONObject w) throws JSONException {
        String nummer = k.gemaakt(w.getString("sleutel"));
        if (nummer.isEmpty()) return false;
        try (Cursor er = c.getContentResolver().query(ContentUris.withAppendedId(Events.CONTENT_URI, Long.parseLong(nummer)), REEKS, Events.DELETED + " = 0", null, null)) {
            return er != null && er.moveToFirst() && tekst(er.getString(0)).isEmpty() && !CalendarContract.ACCOUNT_TYPE_LOCAL.equals(er.getString(1));
        }
    }

    /** Laat één keer uit een reeks vallen. De rest blijft staan. */
    private static void slaOver(ContentResolver r, Uri uri, long moment) throws IOException {
        String nummer = uri.getLastPathSegment();
        ContentValues v = new ContentValues();
        try (Cursor er = r.query(uri, REEKS, Events.DELETED + " = 0", null, null)) {
            if (er == null || !er.moveToFirst()) return;  // de hele reeks is al weg
            if (tekst(er.getString(0)).isEmpty()) {  // een agenda die enkel op deze telefoon bestaat
                v.put(Events.EXDATE, Tekst.metUitzondering(tekst(er.getString(3)), moment));
                v.put(Events.RRULE, er.getString(2));
                v.put(Events.DTSTART, er.getLong(4));  // zonder begintijd tekent Android de reeks niet opnieuw
                if (r.update(uri, v, null, null) != 1) throw new IOException("Je telefoon weigerde de wijziging.");
                return;
            }
        }
        try (Cursor al = r.query(Events.CONTENT_URI, new String[]{Events._ID}, Events.ORIGINAL_ID + " = ? AND " + Events.ORIGINAL_INSTANCE_TIME + " = ? AND "
                + Events.STATUS + " = " + Events.STATUS_CANCELED, new String[]{nummer, String.valueOf(moment)}, null)) {
            if (al != null && al.moveToFirst()) return;  // viel de verbinding daarnet weg, dan is het al gebeurd
        }
        v.put(Events.ORIGINAL_INSTANCE_TIME, moment);
        v.put(Events.STATUS, Events.STATUS_CANCELED);
        if (r.insert(Uri.withAppendedPath(Events.CONTENT_EXCEPTION_URI, nummer), v) == null) throw new IOException("Je telefoon weigerde de wijziging.");
    }

    /** Laat een reeks stoppen voor dit moment. Geeft false als er dan niets overblijft: dan mag ze helemaal weg. */
    private static boolean kort(ContentResolver r, Uri uri, long vanaf, boolean heledag) throws IOException {
        try (Cursor er = r.query(uri, new String[]{Events.DTSTART, Events.RRULE}, null, null, null)) {
            if (er == null || !er.moveToFirst() || er.getLong(0) >= vanaf || tekst(er.getString(1)).isEmpty()) return false;
            ContentValues v = new ContentValues();
            v.put(Events.RRULE, Tekst.regelTot(er.getString(1), vanaf, heledag));
            v.put(Events.DTSTART, er.getLong(0));  // zonder begintijd tekent Android de reeks niet opnieuw
            if (r.update(uri, v, null, null) != 1) throw new IOException("Je telefoon weigerde de wijziging.");
            return true;
        }
    }
}
