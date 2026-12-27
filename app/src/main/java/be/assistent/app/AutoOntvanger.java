package be.assistent.app;

import android.app.NotificationManager;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.io.IOException;
import org.json.JSONException;
import org.json.JSONObject;

/** De gekozen auto verbindt via bluetooth: toon een melding en meld Situatie Auto aan de server. Uitgestapt: stop met luisteren. */
public class AutoOntvanger extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String wat = i.getAction();
        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
        Keuzes k = new Keuzes(c);
        if (d == null || wat == null || k.auto().isEmpty() || !k.auto().equals(d.getAddress())) return;
        boolean verbonden;
        if (wat.equals(BluetoothDevice.ACTION_ACL_CONNECTED)) {
            verbonden = true;
            if (!GesprekDienst.luistert()) Meldingen.vraagAuto(c, k.autoNaam());
        } else if (wat.equals(BluetoothDevice.ACTION_ACL_DISCONNECTED)) {
            verbonden = false;
            c.getSystemService(NotificationManager.class).cancel(App.NR_VRAAG);
            GesprekDienst.autoWeg();
        } else {
            return;
        }
        k.zetInAuto(verbonden);
        if (k.adressen().isEmpty()) return;
        Context app = c.getApplicationContext();
        PendingResult wacht = goAsync();
        new Thread(() -> {
            try {
                Keuzes ka = new Keuzes(app);
                JSONObject lichaam = new JSONObject()
                        .put("recht", Vertrek.recht(app))
                        .put("toestel", ka.toestel())
                        .put("thuis", ka.thuis())
                        .put("auto", verbonden);
                new Server(app).vertrek(lichaam);
            } catch (IOException | JSONException e) {
                /* server tijdelijk onbereikbaar; volgende vertrek-ronde geeft auto-status alsnog mee */
            } finally {
                wacht.finish();
            }
        }, "auto-stand").start();
    }
}
