package be.assistent.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.io.IOException;

/** Haalt elk kwartier de afspraken op die je op je pc of een ander toestel maakte. */
public class AgendaTaak extends JobService {
    static void plan(Context c) {
        JobScheduler j = c.getSystemService(JobScheduler.class);
        if (!Agenda.aan(c)) { j.cancel(3); return; }
        if (j.getPendingJob(3) != null) return;
        j.schedule(new JobInfo.Builder(3, new ComponentName(c, AgendaTaak.class)).setPeriodic(15 * 60_000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            try {
                Server server = new Server(this);
                Agenda.meld(this, server);
                Agenda.werk(this, server);
            } catch (IOException e) { /* geen verbinding: de volgende keer opnieuw */
            } finally { jobFinished(p, false); }
        }, "agenda").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }
}
