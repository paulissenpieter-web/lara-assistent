package be.assistent.app;

import android.app.NotificationManager;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** De gekozen auto verbindt via bluetooth: toon een melding. Uitgestapt: stop met luisteren. */
public class AutoOntvanger extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String wat = i.getAction();
        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
        Keuzes k = new Keuzes(c);
        if (d == null || wat == null || k.auto().isEmpty() || !k.auto().equals(d.getAddress())) return;
        if (wat.equals(BluetoothDevice.ACTION_ACL_CONNECTED)) {
            if (!GesprekDienst.luistert()) Meldingen.vraagAuto(c, k.autoNaam());
        } else if (wat.equals(BluetoothDevice.ACTION_ACL_DISCONNECTED)) {
            c.getSystemService(NotificationManager.class).cancel(App.NR_VRAAG);
            GesprekDienst.autoWeg();
        }
    }
}
