package be.assistent.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/** Na een herstart van de telefoon of een update: de vaste luisteraar thuis weer aanzetten. */
public class StartOntvanger extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String wat = i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(wat) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(wat)) return;
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(wat)) new Keuzes(c).zetUpdateStand("Bijgewerkt naar versie " + BuildConfig.VERSION_NAME + ".");
        if (!new Keuzes(c).thuis() || App.veiligeStand(c)) return;
        if (Settings.canDrawOverlays(c)) {
            // Met deze toestemming mag de app zichzelf openen, en krijgt ze de microfoon zonder tik.
            c.startActivity(new Intent(c, HoofdActivity.class).setAction(HoofdActivity.LUISTER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else Meldingen.vraagStart(c, "Tik om weer naar \"" + new Keuzes(c).trigger() + "\" te luisteren");
    }
}
