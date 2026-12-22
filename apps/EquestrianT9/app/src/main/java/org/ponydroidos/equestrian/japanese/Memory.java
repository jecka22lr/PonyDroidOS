// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian.japanese;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What was picked before comes first the next time. A small text file that stays on the phone. */
public final class Memory {
	private static final int MOST = 1500;
	/** reading TAB text, the one picked last at the end; the value is how often. */
	private final LinkedHashMap<String, Integer> all = new LinkedHashMap<>(64, .75f, true);
	private final File file; private boolean changed;
	/** What the user picked before, in a file on this phone only. */
	public Memory(File file) {
		this.file = file;
		if (file.exists()) try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
			for (String l; (l = r.readLine()) != null; ) { String[] x = l.split("\t"); if (x.length == 3) try { all.put(x[0] + "\t" + x[1], Integer.parseInt(x[2])); } catch (NumberFormatException ignored) { } }
		} catch (IOException ignored) { }
	}
	/** Remembers a pick. */
	public synchronized void picked(String reading, String text) {
		if (reading.isEmpty() || text.isEmpty() || reading.length() > 40 || text.indexOf('\t') >= 0 || text.indexOf('\n') >= 0) return;
		String k = reading + "\t" + text; Integer n = all.get(k); all.put(k, n == null ? 1 : Math.min(n + 1, 9999)); changed = true;
		if (all.size() > MOST) all.remove(all.keySet().iterator().next());
	}
	/** Those that begin with these letters, the newest first. */
	public synchronized List<Converter.Pick> find(String typed) {
		ArrayList<Converter.Pick> r = new ArrayList<>();
		for (String k : all.keySet()) { int i = k.indexOf('\t'); if (i >= typed.length() && k.startsWith(typed)) r.add(0, new Converter.Pick(k.substring(i + 1), k.substring(0, i), typed.length(), 0)); }
		return r.size() > 6 ? new ArrayList<>(r.subList(0, 6)) : r;
	}
	/** Forgets everything. */
	public synchronized void clear() { all.clear(); changed = false; file.delete(); }
	/** Stores it, in a new file first so nothing gets lost halfway. */
	public synchronized void save() {
		if (!changed) return;
		File t = new File(file.getPath() + ".new");
		try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(t), StandardCharsets.UTF_8))) { for (Map.Entry<String, Integer> e : all.entrySet()) w.write(e.getKey() + "\t" + e.getValue() + "\n"); }
		catch (IOException e) { t.delete(); return; }
		if (t.renameTo(file)) changed = false;
	}
}
