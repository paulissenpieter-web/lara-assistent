package be.assistent.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/** Een timer is af, of je tikt op Stop in de melding. */
public class KlokOntvanger extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int id;
        try { id = Integer.parseInt(i.getData().getSchemeSpecificPart()); } catch (RuntimeException e) { return; }
        if (Klok.STOP.equals(i.getAction())) { Klok.stop(c, id); return; }
        if (!Klok.AF.equals(i.getAction())) return;
        JSONObject t = Klok.neem(c, id);
        if (t == null) return;
        PendingResult af = goAsync();
        Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                if (!eldersGestopt(app, id)) {
                    Meldingen.timer(app, id, t.optString("naam"), Tekst.duur(t.optInt("seconden")));
                    GesprekDienst.zegInAuto(t.optString("naam").isEmpty() ? "Je timer is af." : "Je timer " + t.optString("naam") + " is af.");
                }
            } finally { af.finish(); }
        }, "timer").start();
    }

    /** Stopte je hem op de computer? Zonder snel antwoord gaat hij gewoon af. */
    private static boolean eldersGestopt(Context c, int id) {
        CountDownLatch klaar = new CountDownLatch(1);
        boolean[] weg = {false};
        new Thread(() -> {
            try {
                JSONArray w = new Server(c).haal("/api/timers").optJSONArray("weg");
                for (int i = 0; w != null && i < w.length(); i++) if (w.optInt(i) == id) weg[0] = true;
            } catch (IOException e) { /* geen verbinding */ }
            klaar.countDown();
        }, "timer-kijk").start();
        try { klaar.await(1500, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { return false; }
        return weg[0];
    }
}
