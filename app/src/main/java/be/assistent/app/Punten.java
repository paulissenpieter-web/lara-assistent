package be.assistent.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Metingen die de assistent nog niet kreeg, omdat er geen verbinding was. Ze gaan weg zodra ze verstuurd zijn.
 * Van een plaats waar je blijft, bewaren we alleen de eerste en de laatste meting.
 */
final class Punten {
    static final int MAX = 300;
    static final long GELDIG = 3 * 24 * 3600_000L;
    private static final double DICHT = 100;  // meter
    private Punten() {}

    static JSONArray lees(String s) {
        try { return new JSONArray(s); } catch (JSONException e) { return new JSONArray(); }
    }

    /** Voegt een meting toe. 'ms' is het tijdstip, en 'tijd' hetzelfde voor de server. */
    static String voegToe(String lijst, double lat, double lon, double nauwkeurig, long ms, String tijd) throws JSONException {
        JSONArray al = lees(lijst), uit = new JSONArray();
        for (int i = 0; i < al.length(); i++) {
            JSONObject p = al.optJSONObject(i);
            if (p != null && ms - p.optLong("ms") < GELDIG && p.optLong("ms") < ms) uit.put(p);
        }
        JSONObject nieuw = new JSONObject().put("lat", lat).put("lon", lon).put("nauwkeurig", nauwkeurig).put("ms", ms).put("tijd", tijd);
        int n = uit.length();
        if (n >= 2 && meter(uit.getJSONObject(n - 1), nieuw) < DICHT && meter(uit.getJSONObject(n - 2), nieuw) < DICHT) uit.remove(n - 1);
        uit.put(nieuw);
        while (uit.length() > MAX) uit.remove(0);
        return uit.toString();
    }

    static double meter(JSONObject a, JSONObject b) {
        double x = Math.toRadians(b.optDouble("lon") - a.optDouble("lon")) * Math.cos(Math.toRadians(a.optDouble("lat"))), y = Math.toRadians(b.optDouble("lat") - a.optDouble("lat"));
        return 6_371_000 * Math.hypot(x, y);
    }
}
