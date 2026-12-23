package be.assistent.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/** Uitslag van de installatie. */
public class InstallatieOntvanger extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (s == PackageInstaller.STATUS_SUCCESS) return;
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent vraag = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
            if (vraag == null) return;
            new Keuzes(c).zetUpdateStand("Tik op de melding om de update te bevestigen.");
            Meldingen.update(c, "Update klaar", "Tik om de nieuwe versie te installeren.", vraag.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        String waarom = s == PackageInstaller.STATUS_FAILURE_STORAGE ? "er is te weinig opslag vrij."
                : s == PackageInstaller.STATUS_FAILURE_CONFLICT ? "de ondertekening klopt niet."
                : s == PackageInstaller.STATUS_FAILURE_ABORTED ? "je hebt ze geannuleerd." : "Android weigerde ze (code " + s + ").";
        new Keuzes(c).zetUpdateStand("Niet gelukt: " + waarom);
        Meldingen.update(c, "Update niet gelukt", "De update is niet geïnstalleerd: " + waarom + " Je huidige versie blijft werken.", null);
    }
}
