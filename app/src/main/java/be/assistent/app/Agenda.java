package be.assistent.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import java.io.IOException;
import java.time.ZoneId;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Zet afspraken in de agenda's die al op deze telefoon staan. Android werkt daarna het account bij (Google, Outlook...).
 * De app wijzigt of verwijdert alleen afspraken die ze zelf maakte.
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
                JSONArray werk = server.haal("/api/app-werk?app=" + k.toestel()).optJSONArray("werk");
                for (int i = 0; werk != null && i < werk.length(); i++) {
                    JSONObject w = werk.getJSONObject(i);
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
        return v;
    }

    private static String schrap(Context c, Keuzes k, JSONObject w) throws JSONException, IOException {
        String nummer = k.gemaakt(w.getString("sleutel"));
        if (nummer.isEmpty()) throw new IOException("Die afspraak maakte ik niet op deze telefoon.");
        // Is ze intussen al weg, dan is het ook goed.
        c.getContentResolver().delete(ContentUris.withAppendedId(Events.CONTENT_URI, Long.parseLong(nummer)), null, null);
        return nummer;
    }
}
