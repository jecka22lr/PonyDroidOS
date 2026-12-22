package org.ponydroidos.update;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** The daily check: at most once every 24 hours, only with a network and when the battery isn't low. */
public class CheckJob extends JobService {
    static final int ID = 42;

    /** Plans a look once a day, or none when that is switched off. */
    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (!Check.prefs(c).getBoolean("auto", true)) { js.cancel(ID); return; }
        if (js.getPendingJob(ID) != null) return;
        js.schedule(new JobInfo.Builder(ID, new ComponentName(c, CheckJob.class))
                .setPeriodic(24 * 3600_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setRequiresBatteryNotLow(true).setPersisted(true).build());
    }

    /** Time to look. */
    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> { Check.run(this, true); jobFinished(p, false); }).start();
        return true;
    }

    /** Android had to stop it: try again later. */
    @Override public boolean onStopJob(JobParameters p) { return true; }
}
