package be.assistent.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** De alarmen van "op tijd vertrekken". */
public class VertrekOntvanger extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Vertrek.MELD.equals(i.getAction())) Vertrek.meldGepland(c);
        else if (Vertrek.KIJK.equals(i.getAction()) && new Keuzes(c).vertrek()) {
            Vertrek.planKijk(c, 15 * 60_000L);  // ook als de taak niet aan bod komt, blijft de ketting lopen
            VertrekTaak.start(c);
        }
    }
}
