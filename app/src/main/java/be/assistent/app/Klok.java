package be.assistent.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Timers die op deze telefoon aflopen, ook als de app dicht is of er geen verbinding is. */
final class Klok {
    static final String AF = "be.assistent.TIMER_AF", STOP = "be.assistent.TIMER_STOP";
    private static final Object slot = new Object();
    private Klok() {}

    static void zet(Context c, int id, int seconden, String naam) throws JSONException {
        if (seconden < 1 || seconden > 24 * 3600) return;
        long eind = System.currentTimeMillis() + seconden * 1000L;
        synchronized (slot) {
            Keuzes k = new Keuzes(c);
            JSONArray uit = zonder(lees(k), id);
            uit.put(new JSONObject().put("id", id).put("eind", eind).put("naam", naam).put("seconden", seconden));
            k.zetTimers(uit.toString());
        }
        alarm(c, id, eind);
    }

    /** Stopt een timer die loopt, en ook het geluid als hij net afging. */
    static void stop(Context c, int id) {
        neem(c, id);
        c.getSystemService(AlarmManager.class).cancel(tik(c, AF, id));
        Meldingen.timerWeg(c, id);
    }

    /** Haalt een timer uit de lijst. Null als hij er niet meer in zat: dan ging hij al af of is hij gestopt. */
    static JSONObject neem(Context c, int id) {
        synchronized (slot) {
            Keuzes k = new Keuzes(c);
            JSONArray alle = lees(k);
            JSONObject t = null;
            for (int i = 0; i < alle.length(); i++) if (alle.optJSONObject(i).optInt("id") == id) t = alle.optJSONObject(i);
            if (t != null) k.zetTimers(zonder(alle, id).toString());
            return t;
        }
    }

    /** Alarmen verdwijnen bij een herstart of een update van de app. */
    static void herstel(Context c) {
        long nu = System.currentTimeMillis();
        JSONArray alle;
        synchronized (slot) { alle = lees(new Keuzes(c)); }
        for (int i = 0; i < alle.length(); i++) {
            JSONObject t = alle.optJSONObject(i);
            if (t.optLong("eind") < nu - 10 * 60_000L) neem(c, t.optInt("id"));
            else alarm(c, t.optInt("id"), Math.max(nu + 1000, t.optLong("eind")));
        }
    }

    private static JSONArray lees(Keuzes k) {
        try { return new JSONArray(k.timers()); } catch (JSONException e) { return new JSONArray(); }
    }
    private static JSONArray zonder(JSONArray alle, int id) {
        JSONArray uit = new JSONArray();
        for (int i = 0; i < alle.length(); i++) if (alle.optJSONObject(i).optInt("id") != id) uit.put(alle.optJSONObject(i));
        return uit;
    }

    static PendingIntent tik(Context c, String wat, int id) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, KlokOntvanger.class).setAction(wat).setData(Uri.parse("timer:" + id)),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Als wekker, want die laat Android ook in slaapstand op tijd afgaan. */
    private static void alarm(Context c, int id, long eind) {
        PendingIntent scherm = PendingIntent.getActivity(c, 31, new Intent(c, HoofdActivity.class), PendingIntent.FLAG_IMMUTABLE);
        AlarmManager a = c.getSystemService(AlarmManager.class);
        if (a.canScheduleExactAlarms()) a.setAlarmClock(new AlarmManager.AlarmClockInfo(eind, scherm), tik(c, AF, id));
        else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, eind, tik(c, AF, id));
    }
}
