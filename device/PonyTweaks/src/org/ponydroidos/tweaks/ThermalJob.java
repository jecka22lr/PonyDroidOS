package org.ponydroidos.tweaks;

import static org.ponydroidos.t.Tr.*;


import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

/** Opt-in thermal warning: samples every 15 minutes, keeps the hour's peak, warns once per hour at most. */
public class ThermalJob extends JobService {
    static final int ID = 4201;
    static final String CH = "thermal";

    /** Plans or stops looking at the temperature. */
    static void schedule(Context c, boolean on) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (!on) { js.cancel(ID); return; }
        js.schedule(new JobInfo.Builder(ID, new ComponentName(c, ThermalJob.class))
                .setPeriodic(15 * 60 * 1000L).setPersisted(true).build());
    }

    /** Looks at the temperature and warns when it is too high. */
    @Override public boolean onStartJob(JobParameters p) {
        SharedPreferences sp = Sys.prefs(this);
        long now = System.currentTimeMillis();
        int cpu = Sys.cpuMaxC(), batt = Sys.batteryC();
        int cpuLimit;
        try { cpuLimit = Integer.parseInt(sp.getString("therm_cpu", "80")); } catch (NumberFormatException e) { cpuLimit = 80; }
        int battLimit = 45;
        // rolling peak for the current hour
        if (now - sp.getLong("peak_start", 0) > 3600_000L) {
            sp.edit().putLong("peak_start", now).putInt("peak_cpu", cpu).putInt("peak_batt", batt).apply();
        } else {
            sp.edit().putInt("peak_cpu", Math.max(cpu, sp.getInt("peak_cpu", cpu)))
                    .putInt("peak_batt", Math.max(batt, sp.getInt("peak_batt", batt))).apply();
        }
        boolean hot = cpu >= cpuLimit || batt >= battLimit;
        if (hot && now - sp.getLong("last_warn", 0) > 3600_000L) {
            sp.edit().putLong("last_warn", now).apply();
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CH, tr(R.string.thermal_warnings), NotificationManager.IMPORTANCE_HIGH));
            String what = cpu >= cpuLimit ? tr(R.string.cpu_reached_c, cpu) : tr(R.string.battery_reached_c, batt);
            nm.notify(ID, new Notification.Builder(this, CH)
                    .setSmallIcon(R.drawable.ic_sun)
                    .setContentTitle(tr(R.string.phone_is_running_hot))
                    .setContentText(tr(R.string.peak_this_hour_cpu_c_battery_c, what, sp.getInt("peak_cpu", cpu), sp.getInt("peak_batt", batt)))
                    .setStyle(new Notification.BigTextStyle().bigText(tr(R.string.peak_this_hour_cpu_c_battery_c, what, sp.getInt("peak_cpu", cpu), sp.getInt("peak_batt", batt))))
                    .setAutoCancel(true).build());
        }
        return false;
    }

    /** Android had to stop it: the next time will do. */
    @Override public boolean onStopJob(JobParameters p) { return false; }
}
