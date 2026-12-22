// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.telecom.PhoneAccount;
import android.telecom.TelecomManager;
import android.telephony.PhoneNumberUtils;
import android.telephony.TelephonyManager;
import android.widget.Toast;

/** Calling, the codes that are no calls, and the tones of the keys. */
final class Dial {
    /** Only functions, nothing to make. */
    private Dial() { }
    /** Calls a number. Codes like *#06# are done right here instead. */
    static void call(Activity a, String number) {
        if (number == null || number.trim().isEmpty()) return; if (code(a, number)) return; TelecomManager t = a.getSystemService(TelecomManager.class);
        // Android itself decides what an emergency number is and lets those through in any state
        try { t.placeCall(Uri.fromParts(number.contains("@") ? PhoneAccount.SCHEME_SIP : PhoneAccount.SCHEME_TEL, number, null), new Bundle()); } catch (SecurityException e) { android.util.Log.w("PonyPhone", "call", e); Toast.makeText(a, tr(R.string.cannot_call), Toast.LENGTH_LONG).show(); }
    }
    /** Calls the voicemail, or opens its settings when there is no number for it. */
    static void voicemail(Activity a) {
        TelephonyManager t = a.getSystemService(TelephonyManager.class); try { String n = t.getVoiceMailNumber(); if (n != null && !n.isEmpty()) { a.getSystemService(TelecomManager.class).placeCall(Uri.fromParts(PhoneAccount.SCHEME_VOICEMAIL, "", null), new Bundle()); return; } } catch (SecurityException e) { android.util.Log.w("PonyPhone", "voicemail", e); Toast.makeText(a, tr(R.string.cannot_call), Toast.LENGTH_LONG).show(); return; }
        new AlertDialog.Builder(a).setTitle(tr(R.string.voicemail)).setMessage(tr(R.string.no_voicemail)).setPositiveButton(tr(R.string.settings), (x, i) -> { try { a.startActivity(new Intent(TelephonyManager.ACTION_CONFIGURE_VOICEMAIL)); } catch (ActivityNotFoundException e) { a.startActivity(new Intent(TelecomManager.ACTION_SHOW_CALL_SETTINGS)); } }).setNegativeButton(android.R.string.cancel, null).show();
    }
    /** Codes the phone answers itself. Codes for the operator (*100#) are calls to Android. */
    static boolean code(Activity a, String s) {
        TelephonyManager t = a.getSystemService(TelephonyManager.class);
        if (s.equals("*#06#")) { StringBuilder b = new StringBuilder(); try { for (int i = 0; i < t.getPhoneCount(); i++) { String x = t.getImei(i); if (x != null) b.append(b.length() == 0 ? "" : "\n").append(x); } } catch (SecurityException ignored) { } new AlertDialog.Builder(a).setTitle("IMEI").setMessage(b.length() == 0 ? tr(R.string.unknown) : b).setPositiveButton(android.R.string.ok, null).show(); return true; }
        if (s.equals("*#07#")) { try { a.startActivity(new Intent(Settings.ACTION_SHOW_REGULATORY_INFO)); } catch (ActivityNotFoundException ignored) { } return true; }
        if (s.length() > 8 && s.startsWith("*#*#") && s.endsWith("#*#*")) { try { t.sendDialerSpecialCode(s.substring(4, s.length() - 4)); } catch (SecurityException e) { android.util.Log.w("PonyPhone", "code", e); } return true; }
        // changing the SIM's PIN or unblocking it
        try { return (s.startsWith("**04") || s.startsWith("**05")) && s.endsWith("#") && a.getSystemService(TelecomManager.class).handleMmi(s); } catch (SecurityException e) { android.util.Log.w("PonyPhone", "sim code", e); return false; }
    }
    /** These work the moment their last sign is typed, as on every phone. */
    static boolean atOnce(String s) { return s.equals("*#06#") || s.equals("*#07#") || s.length() > 8 && s.startsWith("*#*#") && s.endsWith("#*#*") || (s.startsWith("**04") || s.startsWith("**05")) && s.length() > 12 && s.endsWith("#") && s.split("\\*").length >= 6; }
    /** Only what can be dialled; letters become the digits on their keys. */
    static String clean(String s) { return PhoneNumberUtils.convertKeypadLettersToDigits(PhoneNumberUtils.replaceUnicodeDigits(s)).replaceAll("[^0-9+*#,;]", ""); }

    // ---- tones

    private static ToneGenerator tones; private static final String SIGNS = "0123456789*#";
    /** Whether keys make a sound, as set in Android's settings. */
    static boolean tonesOn(Context c) { return Settings.System.getInt(c.getContentResolver(), Settings.System.DTMF_TONE_WHEN_DIALING, 1) == 1; }
    /** The sound of a key; quiet when the phone is. */
    static synchronized void tone(Context c, char k) {
        int i = SIGNS.indexOf(k); if (i < 0 || !tonesOn(c) || c.getSystemService(AudioManager.class).getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        try { if (tones == null) tones = new ToneGenerator(AudioManager.STREAM_DTMF, 80); tones.startTone(i < 10 ? ToneGenerator.TONE_DTMF_0 + i : i == 10 ? ToneGenerator.TONE_DTMF_S : ToneGenerator.TONE_DTMF_P, 150); } catch (RuntimeException e) { tones = null; }
    }
    /** Lets go of the sound when the screen is left. */
    static synchronized void quiet() { if (tones != null) { tones.release(); tones = null; } }
}
