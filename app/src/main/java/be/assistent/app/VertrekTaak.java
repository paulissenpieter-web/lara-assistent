package be.assistent.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;

/** Een ontvanger mag maar enkele seconden werken en heeft in slaapstand geen netwerk. Een dringende taak wel. */
public class VertrekTaak extends JobService {
    static void start(Context c) {
        ComponentName wie = new ComponentName(c, VertrekTaak.class);
        JobScheduler j = c.getSystemService(JobScheduler.class);
        // Met een netwerk wachten we daarop, ook als dat alleen je wifi thuis of een VPN is.
        // Zonder netwerk loopt de taak toch: dan bewaart ze alleen waar je bent, voor later.
        NetworkRequest net = !new Keuzes(c).plaatsen() || heeftNet(c) ? new NetworkRequest.Builder().removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build() : null;
        if (j.schedule(new JobInfo.Builder(2, wie).setRequiredNetwork(net).setExpedited(true).build()) != JobScheduler.RESULT_SUCCESS)
            j.schedule(new JobInfo.Builder(2, wie).setRequiredNetwork(net).setMinimumLatency(0).build());
    }

    /** Niet getActiveNetwork: dat geeft in slaapstand niets, ook als er wel een netwerk is. */
    @SuppressWarnings("deprecation")
    private static boolean heeftNet(Context c) {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        for (Network n : m.getAllNetworks()) {
            NetworkCapabilities k = m.getNetworkCapabilities(n);
            if (k != null && k.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return true;
        }
        return false;
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> { try { Vertrek.kijk(this); } finally { jobFinished(p, false); } }, "vertrek").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }  // het volgende alarm staat al klaar
}
