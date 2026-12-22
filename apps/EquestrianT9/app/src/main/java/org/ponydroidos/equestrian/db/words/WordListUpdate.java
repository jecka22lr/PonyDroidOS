// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian.db.words;

import android.content.Context;

import org.ponydroidos.equestrian.db.entities.WordFile;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.settings.SettingsStore;
import org.ponydroidos.equestrian.util.Logger;
import org.ponydroidos.equestrian.util.SupremeExecutor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.function.IntConsumer;

import org.json.JSONArray;

/** Asks Traditional T9's repository for newer word lists. Only when told to, and sends nothing but the name of the list. */
public final class WordListUpdate {
	private static final String COMMITS = "https://api.github.com/repos/sspanak/tt9/commits?per_page=1&path=downloads/";

	/** done gets how many were newer, they are being loaded then, or -1 without an answer. On the main thread. */
	public static void check(Context c, SettingsStore settings, ArrayList<Language> languages, IntConsumer done) {
		SupremeExecutor.submit(() -> {
			ArrayList<Language> newer = new ArrayList<>();
			boolean failed = false;
			for (Language l : languages) try {
				String file = l.getDictionaryFile(), own = new WordFile(c, l, c.getAssets()).getOwnRevision(), have = settings.getWordListRevision(l, own);
				String latest = new JSONArray(get(COMMITS + file.substring(file.lastIndexOf('/') + 1))).getJSONObject(0).getString("sha");
				if (!latest.matches("[0-9a-f]{40}")) throw new IOException("not a revision");
				if (latest.equals(have.isEmpty() ? own : have)) continue;
				settings.setWordListRevision(l, own, latest);
				newer.add(l);
			} catch (Exception e) { failed = true; Logger.e("WordListUpdate", "" + e); }
			int n = failed && newer.isEmpty() ? -1 : newer.size();
			SupremeExecutor.executeOnMainThread(() -> { if (n > 0) DictionaryLoader.load(c, settings, newer); done.accept(n); });
		});
	}
	private static String get(String url) throws IOException {
		HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
		h.setRequestProperty("User-Agent", "EquestrianT9");
		h.setConnectTimeout(SettingsStore.DICTIONARY_DOWNLOAD_CONNECTION_TIMEOUT); h.setReadTimeout(SettingsStore.DICTIONARY_DOWNLOAD_READ_TIMEOUT);
		try (InputStream in = h.getInputStream()) {
			ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096];
			for (int n; (n = in.read(b)) > 0 && o.size() < 200_000; ) o.write(b, 0, n);
			return o.toString("UTF-8");
		} finally { h.disconnect(); }
	}
}
