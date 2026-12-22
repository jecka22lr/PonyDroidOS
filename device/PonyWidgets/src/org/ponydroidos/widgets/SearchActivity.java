package org.ponydroidos.widgets;

import static org.ponydroidos.t.Tr.*;


import android.Manifest;
import android.app.Activity;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** PonyDroidOS (K9y): what the Search widgets open. Apps and contacts as you type, and the web. Nothing leaves the phone before
 *  "Search the web" is picked. */
public class SearchActivity extends Activity {
    /** One result. */
    private static final class Row { String title, sub; Drawable icon; Intent go; }
    /** An app, with its name in small letters for searching. */
    private static final class App { String name, low; ResolveInfo info; Drawable icon; }

    private final List<Row> mRows = new ArrayList<>();
    private List<App> mApps = new ArrayList<>();
    private EditText mText;
    private ListView mList;
    private int mTurn;

    /** Screen pixels for a size that is the same on every screen. */
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** Builds the screen: a field with results below it. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        mText = new EditText(this);
        mText.setSingleLine(true);
        mText.setHint(tr(R.string.apps_contacts_web));
        mText.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(10), dp(8), dp(10), dp(4));
        l.addView(mText, p);
        mList = new ListView(this);
        mList.setAdapter(mAdapter);
        mList.setOnItemClickListener((a, v, i, id) -> open(i));
        l.addView(mList, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(l);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        mText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            /** Searches again with every letter. */
            @Override public void afterTextChanged(Editable e) { look(); }
        });
        mText.setOnEditorActionListener((v, act, e) -> {   // the search key, or Enter: the first result
            if (e != null && e.getAction() != KeyEvent.ACTION_DOWN) return true;
            open(0);
            return true;
        });
        AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
            PackageManager pm = getPackageManager();
            List<App> out = new ArrayList<>();
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                App a = new App();
                a.info = r; a.name = String.valueOf(r.loadLabel(pm)); a.low = a.name.toLowerCase(Locale.getDefault());
                out.add(a);
            }
            out.sort((x, y) -> x.low.compareTo(y.low));
            runOnUiThread(() -> { mApps = out; look(); });
        });
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED && b == null && !getPreferences(0).getBoolean("asked", false)) {
            getPreferences(0).edit().putBoolean("asked", true).apply();
            requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, 1);
        }
    }

    /** Allowed or not: search with what we may see. */
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { look(); }

    /** Opens a result. */
    private void open(int i) {
        if (i < 0 || i >= mRows.size()) return;
        Intent go = mRows.get(i).go;
        try { startActivity(go); }
        catch (ActivityNotFoundException e) {
            if (!Intent.ACTION_WEB_SEARCH.equals(go.getAction())) return;
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(go.getStringExtra(SearchManager.QUERY))))); }
            catch (ActivityNotFoundException none) { return; }
        }
        finish();
    }

    /** Apps whose name, or a word in it, starts with the text; then contacts; the web last. */
    private void look() {
        final String words = mText.getText().toString().trim();
        final int turn = ++mTurn;
        if (words.isEmpty()) { show(new ArrayList<>()); return; }
        final List<App> apps = mApps;
        final boolean contacts = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
        AsyncTask.SERIAL_EXECUTOR.execute(() -> {
            if (turn != mTurn) return;
            PackageManager pm = getPackageManager();
            String low = words.toLowerCase(Locale.getDefault());
            List<Row> out = new ArrayList<>();
            for (int pass = 0; pass < 2; pass++) for (App a : apps) {
                if (out.size() >= 6) break;
                if (pass == 0 ? !a.low.startsWith(low) : a.low.startsWith(low) || !a.low.contains(" " + low)) continue;
                if (a.icon == null) a.icon = a.info.loadIcon(pm);
                Row r = new Row();
                r.title = a.name; r.sub = tr(R.string.app); r.icon = a.icon;
                r.go = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.info.activityInfo.packageName, a.info.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                out.add(r);
            }
            if (contacts) {
                Uri u = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(words));
                try (Cursor c = getContentResolver().query(u, new String[]{ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY,
                        ContactsContract.Contacts.DISPLAY_NAME_PRIMARY}, null, null, null)) {
                    for (int n = 0; c != null && n < 6 && c.moveToNext(); n++) {
                        Row r = new Row();
                        r.title = c.getString(2); r.sub = tr(R.string.contact);
                        r.go = new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(c.getLong(0), c.getString(1))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        out.add(r);
                    }
                } catch (RuntimeException e) { android.util.Log.w("PonySearch", "contacts: " + e); }
            }
            Row web = new Row();
            web.title = tr(R.string.search_the_web); web.sub = words;
            web.go = new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, words).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            out.add(web);
            runOnUiThread(() -> { if (turn == mTurn) show(out); });
        });
    }

    /** Shows the results. */
    private void show(List<Row> r) { mRows.clear(); mRows.addAll(r); mAdapter.notifyDataSetChanged(); }

    private final BaseAdapter mAdapter = new BaseAdapter() {
        @Override public int getCount() { return mRows.size(); }
        @Override public Object getItem(int i) { return mRows.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row. */
        @Override public View getView(int i, View old, ViewGroup parent) {
            LinearLayout l = (LinearLayout) old;
            if (l == null) {
                l = new LinearLayout(SearchActivity.this);
                l.setGravity(Gravity.CENTER_VERTICAL);
                l.setPadding(dp(12), dp(6), dp(12), dp(6));
                l.addView(new ImageView(SearchActivity.this), new LinearLayout.LayoutParams(dp(36), dp(36)));
                View t = getLayoutInflater().inflate(android.R.layout.simple_list_item_2, l, false);
                l.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            }
            Row r = mRows.get(i);
            ImageView iv = (ImageView) l.getChildAt(0);
            if (r.icon != null) { iv.setImageTintList(null); iv.setImageDrawable(r.icon); }
            else {
                iv.setImageResource(tr(R.string.contact).equals(r.sub) ? R.drawable.ic_person : R.drawable.s51_icon);
                iv.setImageTintList(((TextView) l.findViewById(android.R.id.text2)).getTextColors());
            }
            ((TextView) l.findViewById(android.R.id.text1)).setText(r.title);
            ((TextView) l.findViewById(android.R.id.text2)).setText(r.sub);
            return l;
        }
    };
}
