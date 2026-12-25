package be.assistent.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** De alarmen van de meldingen: opnieuw kijken, of er is er een aan de beurt. */
public class MeldingOntvanger extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Context app = c.getApplicationContext();
        if (AppMeldingen.KIJK.equals(i.getAction())) {
            if (!new Keuzes(app).meldingen()) return;
            AppMeldingen.planKijk(app, 15 * 60_000L);
            MeldingTaak.start(app);
        } else if (AppMeldingen.AF.equals(i.getAction())) {
            PendingResult af = goAsync();
            new Thread(() -> {
                try {
                    // Vinkte je de taak net af of verzette je ze? Zonder snel antwoord komt de melding gewoon.
                    CountDownLatch klaar = new CountDownLatch(1);
                    new Thread(() -> { AppMeldingen.kijk(app); klaar.countDown(); }, "melding-kijk").start();
                    try { klaar.await(2500, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { /* dan meteen tonen */ }
                    AppMeldingen.toonRijpe(app);
                } finally { af.finish(); }
            }, "melding").start();
        }
    }
}
