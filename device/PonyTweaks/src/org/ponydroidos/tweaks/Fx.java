package org.ponydroidos.tweaks;

import android.content.ContentResolver;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.provider.Settings;

/** PonyDroidOS sound effects (lid, charger, unlock, keys): own volume, own stream, own mute rule.
 *  Outer Lab has the same logic in OuterService.playSound; keep them in step. */
final class Fx {
    static final String SILENT = "/system/media/audio/ui/kc_silence";   // doesn't exist: Android's own copy stays quiet

    /** Plays a short sound at the volume set for effects. */
    static void play(Context c, String path, boolean ignoreMute) {
        ContentResolver cr = c.getContentResolver();
        int vol = Settings.System.getInt(cr, "pony_fx_volume", 100);
        if (vol <= 0) return;
        AudioManager am = c.getSystemService(AudioManager.class);
        String mute = Settings.System.getString(cr, "pony_fx_mute");
        if (mute == null) mute = "silent";
        if (!ignoreMute && am != null) {
            int rm = am.getRingerMode();
            if (rm == AudioManager.RINGER_MODE_SILENT && !"never".equals(mute)) return;
            if (rm == AudioManager.RINGER_MODE_VIBRATE && "vibrate".equals(mute)) return;
        }
        String st = Settings.System.getString(cr, "pony_fx_stream");
        int usage = "alarm".equals(st) ? AudioAttributes.USAGE_ALARM
                : "ring".equals(st) ? AudioAttributes.USAGE_ASSISTANCE_SONIFICATION : AudioAttributes.USAGE_MEDIA;   // K4d: media default
        float v = (vol / 100f) * (vol / 100f);   // squared: the slider feels even
        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            mp.setDataSource(path);
            mp.setVolume(v, v);
            mp.setOnCompletionListener(MediaPlayer::release);
            mp.setOnErrorListener((m, w, e) -> { m.release(); return true; });
            mp.setOnPreparedListener(MediaPlayer::start);
            mp.prepareAsync();
        } catch (Exception e) {
            mp.release();
        }
    }
}
