// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian.japanese;

import android.content.Context;
import android.content.res.AssetFileDescriptor;

import androidx.annotation.Nullable;

import org.ponydroidos.equestrian.util.Logger;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** The converter and its memory, opened when Japanese is first typed. All the work is done on one thread of its own. */
public final class Japanese {
	private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "japanese"); t.setDaemon(true); return t; });
	private static volatile int newest;
	@Nullable private static Converter converter;
	@Nullable private static Memory memory;
	private static boolean opened;
	/** Japanese typing for the rest of the keyboard. The work is done on a thread of its own. */
	private Japanese() { }

	private static Boolean there;
	/** Without its dictionary there is only typing by Latin letters. */
	public static boolean available(Context c) {
		if (there == null) try (AssetFileDescriptor f = c.getAssets().openFd("japanese/ja.dict")) { there = true; } catch (IOException e) { there = false; }
		return there;
	}

	/** Opens the dictionary, once. */
	public static void open(Context c) {
		Context app = c.getApplicationContext();
		worker.execute(() -> {
			if (opened) return;
			opened = true;
			memory = new Memory(new File(app.getFilesDir(), "japanese.txt"));
			try (AssetFileDescriptor f = app.getAssets().openFd("japanese/ja.dict"); FileInputStream i = f.createInputStream()) {
				converter = new Converter(i.getChannel().map(FileChannel.MapMode.READ_ONLY, f.getStartOffset(), f.getLength()));
			} catch (IOException | RuntimeException e) { Logger.e("Japanese", "No dictionary, only kana: " + e); }
		});
	}
	/** Answers on the worker, and only if nothing newer was asked meanwhile. */
	public static void pick(String kana, Consumer<List<Converter.Pick>> then) {
		int n = ++newest;
		worker.execute(() -> {
			if (n != newest) return;
			List<Converter.Pick> learned = memory == null ? new ArrayList<>() : memory.find(kana), l;
			try { l = converter == null ? learned : converter.picks(kana, learned); }
			catch (RuntimeException e) { Logger.e("Japanese", "Can't convert: " + e); l = learned; }
			if (n == newest) then.accept(l);
		});
	}
	/** What is still being worked out isn't wanted any more. */
	public static void stop() { newest++; }
	/** Remembers a picked word, so it comes first next time. */
	public static void learn(String kana, String text) { worker.execute(() -> { if (memory != null) memory.picked(kana, text); }); }
	/** Stores what was learned. */
	public static void save() { worker.execute(() -> { if (memory != null) memory.save(); }); }
	/** Forgets everything that was learned. */
	public static void forget(Context c) { open(c); worker.execute(() -> { if (memory != null) memory.clear(); }); }
}
