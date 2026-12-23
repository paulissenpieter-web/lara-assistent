package be.assistent.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Een ontvanger mag maar enkele seconden werken en heeft in slaapstand geen netwerk. Een dringende taak wel. */
public class VertrekTaak extends JobService {
    static void start(Context c) {
        ComponentName wie = new ComponentName(c, VertrekTaak.class);
        JobScheduler j = c.getSystemService(JobScheduler.class);
        JobInfo.Builder b = new JobInfo.Builder(2, wie).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
        if (j.schedule(b.setExpedited(true).build()) != JobScheduler.RESULT_SUCCESS)
            j.schedule(new JobInfo.Builder(2, wie).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> { try { Vertrek.kijk(this); } finally { jobFinished(p, false); } }, "vertrek").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }  // het volgende alarm staat al klaar
}
