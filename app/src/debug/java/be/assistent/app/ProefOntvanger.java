package be.assistent.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Alleen in de testversie: doet na wat GesprekDienst tijdens een gesprek aan Hologram meldt. */
public class ProefOntvanger extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String doe = String.valueOf(i.getStringExtra("doe")), t = i.getStringExtra("tekst");
        switch (doe) {
            case "begin" -> Hologram.begin(c);
            case "fase" -> Hologram.fase(t);
            case "zin" -> Hologram.VOLGER.zin(t);
            case "stil" -> Hologram.VOLGER.stil();
            case "einde" -> Hologram.einde();
            case "gezicht" -> new Keuzes(c).zetGezicht(t);
            default -> { }
        }
    }
}
