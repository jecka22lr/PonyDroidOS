package org.ponydroidos.t;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;

/** PonyDroidOS: every text a person reads comes from res/values/strings.xml through here. English is the source, translations sit next to it. */
public class Tr extends Application {
    private static Context sApp;
    private String mLocale;

    /** Remembers the app, so texts can be asked for from anywhere in it. */
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        sApp = this; mLocale = locale(getResources().getConfiguration());
    }

    /** Lists of texts are read once per process, so a new language starts a new one. */
    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (!locale(c).equals(mLocale)) android.os.Process.killProcess(android.os.Process.myPid());
    }

    /** The languages of the phone, for noticing a change. */
    private static String locale(Configuration c) { return c.getLocales().toLanguageTags(); }

    /** The texts themselves, for looking one up by name. */
    public static android.content.res.Resources res() { return sApp.getResources(); }

    /** A text in the language of the phone. */
    public static String tr(int id) { return sApp.getString(id); }

    /** Blanks are filled as plain text. A translation with a broken blank shows the raw text instead of crashing. */
    public static String tr(int id, Object... a) {
        String[] s = new String[a.length];
        for (int i = 0; i < a.length; i++) s[i] = String.valueOf(a[i]);
        try { return sApp.getString(id, (Object[]) s); }
        catch (java.util.IllegalFormatException e) { return sApp.getString(id); }
    }

    /** One, few, many: each language has its own forms. */
    public static String trn(int id, int n, Object... a) {
        String[] s = new String[a.length];
        for (int i = 0; i < a.length; i++) s[i] = String.valueOf(a[i]);
        try { return sApp.getResources().getQuantityString(id, n, (Object[]) s); }
        catch (java.util.IllegalFormatException e) { return sApp.getResources().getQuantityString(id, n); }
    }
}
