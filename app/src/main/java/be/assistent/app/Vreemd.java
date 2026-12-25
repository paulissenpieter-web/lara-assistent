package be.assistent.app;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Attendees;
import android.provider.CalendarContract.Events;
import android.provider.CalendarContract.Instances;
import android.provider.CalendarContract.Reminders;
import java.io.IOException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Wijzigt of schrapt een afspraak die de assistent niet zelf maakte. Dat gebeurt op de plaats waar ze staat, zodat notities en
 * herinneringen blijven. Van een reeks verandert alleen die ene keer. Staan er genodigden bij, dan blijft de app eraf: die zouden bericht krijgen.
 */
final class Vreemd {
    static final class Plek {
        final long nummer, begin;
        String titel, plaats, zone, regel, eigenaar, account, organisator, sync, uid, uitzonderingen, notitie;
        boolean lokaal, reeks, los, organisatorAnders, heledag;
        long agenda, start;
        Plek(long nummer, long begin) { this.nummer = nummer; this.begin = begin; }
    }

    private static final String[] VELDEN = {Events.TITLE, Events.EVENT_LOCATION, Events.EVENT_TIMEZONE, Events.RRULE, Events.RDATE, Events.OWNER_ACCOUNT, Events.ACCOUNT_NAME, Events.ORGANIZER,
            Events.IS_ORGANIZER, Events._SYNC_ID, Events.UID_2445, Events.ORIGINAL_ID, Events.ORIGINAL_SYNC_ID, Events.ACCOUNT_TYPE, Events.CALENDAR_ID, Events.DTSTART, Events.EXDATE, Events.DESCRIPTION, Events.ALL_DAY};
    private static final String WEIGERT = "Je telefoon weigerde de wijziging.";

    private Vreemd() {}

    private static String tekst(String s) { return s == null ? "" : s; }
    private static long moment(JSONObject o, String wat) throws JSONException { return Tekst.moment(o.getString(wat), o.getBoolean("heledag"), ZoneId.systemDefault()); }

    /** Zoekt de afspraak op naam en uur in de agenda's waarin de assistent mag schrijven. Geeft null als ze er niet staat. */
    static Plek zoek(Context c, JSONObject w) throws JSONException, IOException {
        ContentResolver r = c.getContentResolver();
        long begin = moment(w, "begin"), einde = moment(w, "einde");
        JSONArray agendas = w.getJSONArray("agendas");
        Uri.Builder waar = Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(waar, begin);
        ContentUris.appendId(waar, Math.max(einde, begin + 1));
        List<Plek> kans = new ArrayList<>();
        try (Cursor er = r.query(waar.build(), new String[]{Instances.EVENT_ID, Instances.BEGIN, Instances.CALENDAR_ID, Instances.TITLE}, Instances.BEGIN + " = " + begin + " AND " + Instances.END + " = " + einde
                + " AND " + Instances.ALL_DAY + " = " + (w.getBoolean("heledag") ? 1 : 0), null, null)) {
            while (er != null && er.moveToNext())
                if (staatIn(agendas, er.getLong(2)) && Tekst.zelfdeNaam(er.getString(3), w.getString("titel"))) kans.add(new Plek(er.getLong(0), er.getLong(1)));
        }
        List<Plek> zeker = new ArrayList<>();
        for (Plek p : kans) if (lees(r, p) && Tekst.zelfdeUid(w.optString("uid"), p.sync, p.uid)) zeker.add(p);
        if (!zeker.isEmpty()) kans = zeker;
        if (kans.isEmpty()) return null;
        if (kans.size() > 1) throw new IOException("Er staan er meerdere met die naam op dat uur, dus ik weet niet welke je bedoelt.");
        return kans.get(0);
    }

    private static boolean staatIn(JSONArray agendas, long nummer) {
        for (int i = 0; i < agendas.length(); i++) if (agendas.optLong(i, -1) == nummer) return true;
        return false;
    }

    private static boolean lees(ContentResolver r, Plek p) {
        try (Cursor er = r.query(ContentUris.withAppendedId(Events.CONTENT_URI, p.nummer), VELDEN, null, null, null)) {
            if (er == null || !er.moveToFirst()) return false;
            p.titel = tekst(er.getString(0));
            p.plaats = tekst(er.getString(1));
            p.zone = tekst(er.getString(2));
            p.regel = tekst(er.getString(3));
            p.reeks = !p.regel.isEmpty() || !tekst(er.getString(4)).isEmpty();
            p.eigenaar = tekst(er.getString(5));
            p.account = tekst(er.getString(6));
            p.organisator = tekst(er.getString(7));
            p.organisatorAnders = !er.isNull(8) && er.getInt(8) == 0 && !p.organisator.isEmpty() && !p.organisator.equalsIgnoreCase(p.eigenaar) && !p.organisator.equalsIgnoreCase(p.account);
            p.sync = tekst(er.getString(9));
            p.uid = tekst(er.getString(10));
            p.los = !tekst(er.getString(11)).isEmpty() || !tekst(er.getString(12)).isEmpty();
            p.lokaal = CalendarContract.ACCOUNT_TYPE_LOCAL.equals(er.getString(13));
            p.agenda = er.getLong(14);
            p.start = er.getLong(15);
            p.uitzonderingen = tekst(er.getString(16));
            p.notitie = tekst(er.getString(17));
            p.heledag = er.getInt(18) == 1;
            return true;
        }
    }

    private static boolean genodigden(ContentResolver r, Plek p) {
        try (Cursor er = r.query(Attendees.CONTENT_URI, new String[]{Attendees.ATTENDEE_EMAIL}, Attendees.EVENT_ID + " = " + p.nummer, null, null)) {
            while (er != null && er.moveToNext()) {
                String wie = tekst(er.getString(0));
                if (!wie.isEmpty() && !wie.equalsIgnoreCase(p.eigenaar) && !wie.equalsIgnoreCase(p.account)) return true;
            }
        }
        return false;
    }

    static void pasAan(Context c, JSONObject w, Plek p) throws JSONException, IOException {
        ContentResolver r = c.getContentResolver();
        if (p.organisatorAnders) throw new IOException("Iemand anders maakte die afspraak, dus wijzig je ze best zelf in je agenda.");
        if (genodigden(r, p)) throw new IOException("Er staan genodigden bij en die zouden een bericht krijgen, dus wijzig je ze best zelf in je agenda.");
        Uri uri = ContentUris.withAppendedId(Events.CONTENT_URI, p.nummer);
        ContentValues v = w.getString("actie").equals("weg") ? null : velden(w, p);
        if (v != null && v.size() == 0) return;
        if (!p.reeks) {
            if (v == null && p.los) {  // een keer die al apart gewijzigd was: gewoon wissen zou de oude terugbrengen
                v = new ContentValues();
                v.put(Events.STATUS, Events.STATUS_CANCELED);
            }
            if ((v == null ? r.delete(uri, null, null) : r.update(uri, v, null, null)) != 1) throw new IOException(WEIGERT);
            return;
        }
        if (p.lokaal && p.sync.isEmpty()) {
            if (v != null) kopie(r, w, p);
            ContentValues over = new ContentValues();
            over.put(Events.EXDATE, Tekst.metUitzondering(p.uitzonderingen, p.begin));
            over.put(Events.RRULE, p.regel);
            over.put(Events.DTSTART, p.start);  // zonder begintijd tekent Android de reeks niet opnieuw
            if (r.update(uri, over, null, null) != 1) throw new IOException(WEIGERT);
            return;
        }
        // Zolang het account een reeks nog niet kent, verbergt Android anders ook alle andere keren.
        if (p.sync.isEmpty()) throw new IOException("Je agenda heeft die reeks nog niet bijgewerkt. Probeer het straks nog eens.");
        if (v == null) {
            v = new ContentValues();
            v.put(Events.STATUS, Events.STATUS_CANCELED);
        } else if (v.containsKey(Events.DTEND)) {
            v.put(Events.DURATION, Tekst.duurVan(v.getAsLong(Events.DTSTART), v.getAsLong(Events.DTEND), w.getJSONObject("nieuw").getBoolean("heledag")));
            v.remove(Events.DTEND);
        }
        v.put(Events.ORIGINAL_INSTANCE_TIME, p.begin);
        if (r.insert(Uri.withAppendedPath(Events.CONTENT_EXCEPTION_URI, String.valueOf(p.nummer)), v) == null) throw new IOException(WEIGERT);
    }

    /** Alleen wat anders moet, zodat de rest blijft zoals het er stond. */
    private static ContentValues velden(JSONObject w, Plek p) throws JSONException {
        JSONObject n = w.getJSONObject("nieuw");
        ContentValues v = new ContentValues();
        boolean heledag = n.getBoolean("heledag");
        if (!n.getString("titel").equals(w.getString("titel"))) v.put(Events.TITLE, n.getString("titel"));
        if (!n.getString("plaats").equals(w.getString("plaats"))) v.put(Events.EVENT_LOCATION, n.getString("plaats"));
        if (heledag != w.getBoolean("heledag") || !n.getString("begin").equals(w.getString("begin")) || !n.getString("einde").equals(w.getString("einde"))) {
            v.put(Events.DTSTART, moment(n, "begin"));
            v.put(Events.DTEND, moment(n, "einde"));
            v.put(Events.ALL_DAY, heledag ? 1 : 0);
            v.put(Events.EVENT_TIMEZONE, heledag ? "UTC" : p.heledag || p.zone.isEmpty() ? ZoneId.systemDefault().getId() : p.zone);
        }
        return v;
    }

    /** In een agenda die enkel op deze telefoon bestaat, wordt een gewijzigde keer een eigen afspraak, met dezelfde notities en herinneringen. */
    private static void kopie(ContentResolver r, JSONObject w, Plek p) throws JSONException, IOException {
        JSONObject n = w.getJSONObject("nieuw");
        boolean heledag = n.getBoolean("heledag");
        ContentValues v = new ContentValues();
        v.put(Events.CALENDAR_ID, p.agenda);
        v.put(Events.TITLE, n.getString("titel"));
        v.put(Events.EVENT_LOCATION, n.getString("plaats").equals(w.getString("plaats")) ? p.plaats : n.getString("plaats"));
        v.put(Events.DESCRIPTION, p.notitie);
        v.put(Events.DTSTART, moment(n, "begin"));
        v.put(Events.DTEND, moment(n, "einde"));
        v.put(Events.ALL_DAY, heledag ? 1 : 0);
        v.put(Events.EVENT_TIMEZONE, heledag ? "UTC" : ZoneId.systemDefault().getId());
        Uri nieuw = r.insert(Events.CONTENT_URI, v);
        if (nieuw == null) throw new IOException(WEIGERT);
        try (Cursor er = r.query(Reminders.CONTENT_URI, new String[]{Reminders.MINUTES, Reminders.METHOD}, Reminders.EVENT_ID + " = " + p.nummer, null, null)) {
            while (er != null && er.moveToNext()) {
                ContentValues h = new ContentValues();
                h.put(Reminders.EVENT_ID, ContentUris.parseId(nieuw));
                h.put(Reminders.MINUTES, er.getInt(0));
                h.put(Reminders.METHOD, er.getInt(1));
                r.insert(Reminders.CONTENT_URI, h);
            }
        }
    }
}
