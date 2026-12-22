package org.ponydroidos.equestrian.db.words;

import android.content.Context;
import android.inputmethodservice.InputMethodService;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;

import org.ponydroidos.equestrian.db.DataStore;
import org.ponydroidos.equestrian.db.entities.WordBatch;
import org.ponydroidos.equestrian.db.entities.WordFile;
import org.ponydroidos.equestrian.db.exceptions.DictionaryImportAbortedException;
import org.ponydroidos.equestrian.db.exceptions.DictionaryImportException;
import org.ponydroidos.equestrian.db.sqlite.DeleteOps;
import org.ponydroidos.equestrian.db.sqlite.InsertOps;
import org.ponydroidos.equestrian.db.sqlite.SQLiteOpener;
import org.ponydroidos.equestrian.db.sqlite.Tables;
import org.ponydroidos.equestrian.db.sqlite.WordDbOpener;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.languages.LanguageKind;
import org.ponydroidos.equestrian.languages.exceptions.InvalidLanguageCharactersException;
import org.ponydroidos.equestrian.settings.SettingsStore;
import org.ponydroidos.equestrian.R;
import org.ponydroidos.equestrian.util.Logger;
import org.ponydroidos.equestrian.util.SupremeExecutor;
import org.ponydroidos.equestrian.util.Timer;

public class DictionaryLoader {
	private static final String LOG_TAG = "DictionaryLoader";
	@Nullable private static DictionaryLoader self;
	private static final String IMPORT_TIMER = "importTime";

	@NonNull private final SQLiteOpener sqlite;
	@NonNull private final InsertOps insertOps = new InsertOps();

	@Nullable private Thread loadThread;

	/** After a failure, like no internet, a language is left alone for a while. */
	@NonNull private static final HashMap<Integer, Long> nextTry = new HashMap<>();

	// what the bar and the settings show
	private static final ArrayList<Runnable> listeners = new ArrayList<>();
	private static volatile int percent;
	@NonNull private static volatile String languageName = "";
	@Nullable private static volatile String error;

	/** Called on the main thread whenever the progress changes. */
	public static void listen(@NonNull Runnable r, boolean on) { if (on) listeners.add(r); else listeners.remove(r); }
	public static int percent() { return percent; }
	@NonNull public static String language() { return languageName; }
	/** Why the last one failed, once it has ended. */
	@Nullable public static String error() { return isRunning() ? null : error; }
	private static void tell() { SupremeExecutor.executeOnMainThread(() -> { for (Runnable r : new ArrayList<>(listeners)) r.run(); }); }
	private void fail(@NonNull Context c, @Nullable Language l, @NonNull Throwable e) {
		String name = l == null ? "?" : l.getName();
		error = e instanceof java.net.UnknownHostException || e instanceof java.net.SocketException || e instanceof java.net.SocketTimeoutException
			? c.getString(R.string.dictionary_load_no_internet, name)
			: c.getString(R.string.dictionary_load_error, name, e.getClass().getSimpleName());
		if (l != null) nextTry.put(l.getId(), System.currentTimeMillis() + SettingsStore.DICTIONARY_AUTO_LOAD_COOLDOWN_TIME);
	}

	private static boolean skipNextAutoLoad = false;
	private int currentFile = 0;


	private DictionaryLoader(Context context) {
		sqlite = WordDbOpener.getInstance(context);
	}


	public static void abort() {
		if (self != null) {
			self.stop();
		}
	}


	public static boolean load(@NonNull Context context, @NonNull SettingsStore settings, @Nullable ArrayList<Language> languages) {
		if (isRunning()) {
			return false;
		}

		if (languages == null || languages.isEmpty()) {
			Logger.d(LOG_TAG, "Nothing to do");
			return true;
		}

		if (self == null) {
			self = new DictionaryLoader(context);
		}
		self.loadThread = new Thread(() -> {
			try {
				self.loadSync(context, settings, languages);
			} finally {
				self.loadThread = null;
				self = null;
				tell();
			}
		});
		self.loadThread.start();

		return true;
	}


	public static void load(@NonNull Context context, @NonNull SettingsStore settings, @Nullable Language language) {
		ArrayList<Language> languages = new ArrayList<>(1);
		languages.add(language);
		load(context, settings, languages);
	}


	/** Loads the word list if there is none yet, or if this app or the user brought a newer one. */
	public static void autoLoad(@NonNull InputMethodService context, @NonNull SettingsStore settings, @NonNull Language language) {
		if (!settings.getPredictiveMode() || isRunning()) {
			return;
		}
		final Long wait = nextTry.get(language.getId());
		if (wait != null && System.currentTimeMillis() < wait) {
			return;
		}
		DataStore.getLastLanguageUpdateTime(
			(hash) -> {
				if (hash == null || !hash.equals(new WordFile(context, language, context.getAssets()).getHash())) {
					load(context, settings, language);
				}
			},
			language
		);
	}


	private void stop() {
		if (loadThread != null) {
			loadThread.interrupt();
		}
		Timer.stop(IMPORT_TIMER);
	}


	public static boolean isRunning() {
		return self != null && self.loadThread != null && self.loadThread.isAlive();
	}


	private void loadSync(@NonNull Context context, @NonNull SettingsStore settings, @NonNull ArrayList<Language> languages) {
		currentFile = 0;
		Timer.start(IMPORT_TIMER);

		error = null;

		// SQLite does not support parallel queries, so let's import them one by one
		for (Language lang : languages) {
			if (loadThread != null && loadThread.isInterrupted()) {
				sendProgressMessage(lang, 0);
				break;
			}
			importAll(context, settings, lang);
			currentFile++;
		}

		Timer.stop(IMPORT_TIMER);
	}


	private void importAll(@NonNull Context context, @NonNull SettingsStore settings, @Nullable Language language) {
		if (language == null) {
			Logger.e(LOG_TAG, "Failed loading a dictionary for NULL language.");
			return;
		}

		try {
			Timer.start(LOG_TAG);

			float progress = 1;

			sqlite.beginTransaction();

			Tables.dropWordsIndexes(sqlite.getDb(), language);
			sendProgressMessage(language, ++progress);
			logLoadingStep("Indexes dropped", language, Timer.restart());

			DeleteOps.delete(sqlite.getDb(), language.getId());
			sendProgressMessage(language, ++progress);
			logLoadingStep("Storage cleared", language, Timer.restart());

			int lettersCount = importLetters(language);
			sendProgressMessage(language, ++progress);
			logLoadingStep("Letters imported", language, Timer.restart());

			importWordFile(context, language, lettersCount, progress, 88);
			progress = 88;
			sendProgressMessage(language, progress);
			logLoadingStep("Dictionary file imported", language, Timer.restart());

			Tables.createPositionIndex(sqlite.getDb(), language);
			progress = progress + (98f - progress) / 2f;
			sendProgressMessage(language, progress);
			Tables.createWordIndex(sqlite.getDb(), language);
			sendProgressMessage(language, progress = 98);
			logLoadingStep("Indexes restored", language, Timer.restart());

			int purgedWords = DeleteOps.purgeCustomWords(sqlite.getDb(), language.getId());
			sendProgressMessage(language, ++progress);
			logLoadingStep("Removed " + purgedWords + " custom words, which are already in the dictionary", language, Timer.restart());

			InsertOps.restoreCustomWords(sqlite.getDb(), language);
			sendProgressMessage(language, ++progress);
			logLoadingStep("Custom words restored", language, Timer.restart());

			sqlite.finishTransaction();
			SlowQueryStats.clear();
		} catch (DictionaryImportAbortedException e) {
			sqlite.failTransaction();
			stop();
			Logger.i(LOG_TAG, e.getMessage() + ". File '" + language.getDictionaryFile() + "' not imported.");
		} catch (DictionaryImportException e) {
			stop();
			sqlite.failTransaction();
			fail(context, language, e);

			Logger.e(
				LOG_TAG,
				" Invalid word in dictionary: '" + language.getDictionaryFile() + "'"
				+ " of language '" + language.getName() + "'. "
				+ e.getMessage()
			);
		} catch (Exception | Error e) {
			stop();
			sqlite.failTransaction();
			fail(context, language, e);


			Logger.e(
				LOG_TAG,
				"Failed loading dictionary: " + language.getDictionaryFile()
				+ " for language '" + language.getName() + "'. "
				+ e.getClass().getSimpleName() + ": "
				+ e.getMessage()
			);
		} finally {
			Timer.stop(LOG_TAG);
		}
	}


	private int importLetters(Language language) throws InvalidLanguageCharactersException {
		if (language.isTranscribed()) {
			return 0;
		}

		int lettersCount = 0;
		boolean isEnglish = LanguageKind.isEnglish(language);
		WordBatch letters = new WordBatch(language);

		for (int key = 2; key <= 9; key++) {
			for (String langChar : language.getKeyCharacters(key)) {
				langChar = (isEnglish && langChar.equals("i")) ? langChar.toUpperCase(Locale.ENGLISH) : langChar;
				letters.add(langChar, 0, key);
				lettersCount++;
			}
		}

		saveWordBatch(letters);

		return lettersCount;
	}


	private void importWordFile(Context context, Language language, int positionShift, float minProgress, float maxProgress) throws Exception {
		WordFile wordFile = new WordFile(context, language, context.getAssets());
		WordBatch batch = new WordBatch(language, SettingsStore.DICTIONARY_IMPORT_BATCH_SIZE + 1);
		float progressRatio = (maxProgress - minProgress) / wordFile.getWords();
		int wordCount = 0;

		positionShift = positionShift == 0 ? 1 : positionShift;

		try (BufferedReader ignored = wordFile.getReader()) {
			while (wordFile.notEOF()) {
				if (loadThread != null && loadThread.isInterrupted()) {
					throw new DictionaryImportAbortedException();
				}

				try {
					String digitSequence = wordFile.getNextSequence();
					ArrayList<String> words = wordFile.getNextWords(digitSequence);
					batch.add(words, digitSequence, wordCount + positionShift);
					wordCount += words.size();

					if (batch.getWords().size() > SettingsStore.DICTIONARY_IMPORT_BATCH_SIZE) {
						saveWordBatch(batch);
						batch.clear();
					}
				} catch (IOException e) {
					throw new DictionaryImportException(e.getMessage(), wordCount);
				}

				sendProgressMessage(language, minProgress + progressRatio * wordCount);
			}
		}

		saveWordBatch(batch);
		InsertOps.replaceLanguageMeta(sqlite.getDb(), language.getId(), wordFile.getHash());
	}


	private void saveWordBatch(WordBatch batch) {
		for (int i = 0, end = batch.getWords().size(); i < end; i++) {
			insertOps.insertWord(sqlite.getDb(), batch.getLanguage(), batch.getWords().get(i));
		}

		for (int i = 0, end = batch.getPositions().size(); i < end; i++) {
			insertOps.insertWordPosition(sqlite.getDb(), batch.getLanguage(), batch.getPositions().get(i));
		}
	}


	private void sendProgressMessage(Language language, float progress) {
		final int p = Math.min(99, Math.round(progress));
		if (p == percent && language.getName().equals(languageName)) {
			return;
		}
		percent = p;
		languageName = language.getName();
		tell();
	}


	private void logLoadingStep(String message, Language language, long time) {
		if (Logger.isDebugLevel()) {
			Logger.d(LOG_TAG, message + " for language '" + language.getName() + "' (" + language.getId() + ") in: " + time + " ms");
		}
	}
}
