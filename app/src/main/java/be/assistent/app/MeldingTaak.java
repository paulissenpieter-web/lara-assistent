package be.assistent.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;

/** Een ontvanger mag maar enkele seconden werken en heeft in slaapstand geen netwerk. Een dringende taak wel. */
public class MeldingTaak extends JobService {
    static void start(Context c) {
        ComponentName wie = new ComponentName(c, MeldingTaak.class);
        JobScheduler j = c.getSystemService(JobScheduler.class);
        // Geen NETWORK_TYPE_ANY: dat wacht tot het internet werkt, en de assistent staat in huis. Een VPN mag ook.
        NetworkRequest net = new NetworkRequest.Builder().removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build();
        JobInfo.Builder b = new JobInfo.Builder(4, wie).setRequiredNetwork(net);
        if (j.schedule(b.setExpedited(true).build()) != JobScheduler.RESULT_SUCCESS)
            j.schedule(new JobInfo.Builder(4, wie).setRequiredNetwork(net).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> { try { AppMeldingen.kijk(this); } finally { jobFinished(p, false); } }, "meldingen").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }  // het volgende alarm staat al klaar
}
