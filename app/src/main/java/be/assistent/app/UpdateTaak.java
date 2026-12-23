package be.assistent.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Kijkt twee keer per dag, op wifi, of er een nieuwe versie is. */
public class UpdateTaak extends JobService {
    static void plan(Context c) {
        JobScheduler j = c.getSystemService(JobScheduler.class);
        if (BuildConfig.UPDATE_ADRES.isEmpty() || !new Keuzes(c).zelfBijwerken()) { j.cancel(1); return; }
        if (j.getPendingJob(1) != null) return;
        j.schedule(new JobInfo.Builder(1, new ComponentName(c, UpdateTaak.class)).setPeriodic(12 * 3600_000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> { Bijwerker.kijk(this, true); jobFinished(p, false); }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return true; }
}
