// SPDX-License-Identifier: Apache-2.0
// From Traditional T9, Copyright Dimo Karaivanov and contributors. Shortened by PonyDroidOS, December 2026.
package org.ponydroidos.equestrian.hacks;

import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.Nullable;

import org.ponydroidos.equestrian.ime.helpers.StandardInputType;

import java.util.Arrays;
import java.util.List;

/** What a text field is for, with the apps that describe theirs wrongly. */
public class InputType extends StandardInputType {
	private static final List<String> CHAT_APPS = Arrays.asList(
		"com.discord", "com.google.android.apps.dynamite", "com.instagram.android", "com.kakao.talk", "jp.naver.line.android", "chat.rocket.android",
		"org.thoughtcrime.securesms", "com.Slack", "com.snapchat.android", "com.microsoft.teams", "org.telegram.messenger", "org.telegram.messenger.web",
		"com.ss.android.ugc.trill", "com.viber.voip", "com.tencent.mm", "com.wire", "com.yahoo.mobile.client.android.im", "com.beint.zangi", "com.zing.zalo");
	private final String app;

	public InputType(@Nullable InputMethodService ims, EditorInfo field) { super(ims, field); app = field == null || field.packageName == null ? "" : field.packageName; }

	/** Private windows of browsers ask keyboards to forget what is typed. */
	public boolean mayLearn() { return field == null || (field.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0; }
	private boolean is(String app, int bits) { return this.app.equals(app) && (field.inputType & bits) == bits; }
	public boolean isUs() { return ims != null && ims.getPackageName().equals(app); }

	public boolean isWhatsApp() { return app.equals("com.whatsapp") && (field.inputType == 180225 || field.inputType == 147457); }
	public boolean isChatField() { return isMultilineText() && (isWhatsApp() || is("com.facebook.orca", 147457) || CHAT_APPS.contains(app)); }
	boolean isSlack() { return app.equals("com.Slack"); }
	public boolean isTeamsInitial() { return is("com.microsoft.teams", EditorInfo.TYPE_NULL); }
	public boolean isTermux() { return is("com.termux", EditorInfo.TYPE_NULL) && field.fieldId > 0; }
	public boolean isFirefoxUrl() { return is("org.mozilla.firefox", EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_VARIATION_URI) && (field.imeOptions & EditorInfo.IME_FLAG_NO_FULLSCREEN) != 0; }
	/** Files has its own OK in its text editor: a new line, or saving when it is held. */
	boolean isMultilineTextInNonSystemApp() { return !app.isEmpty() && !app.contains("android") && !app.equals("org.ponydroidos.files") && isMultilineText(); }

	/** The search of the old Contacts calls itself an e-mail address. */
	@Override public boolean isEmail() { return super.isEmail() && !(app.equals("com.android.contacts") && field.inputType == 33 && (field.imeOptions & EditorInfo.IME_FLAG_NO_EXTRACT_UI) != 0); }
	@Override public boolean isDefectiveText() {
		return is("com.duolingo", 0) && field.inputType == EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS && field.imeOptions == EditorInfo.IME_ACTION_DONE
			|| is("com.google.android.contacts", 0) && field.inputType != EditorInfo.TYPE_NULL
			|| is("com.zzkko", EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
	}
	/** These read the number keys themselves. */
	@Override protected boolean isSpecialNumeric(Context c) { return (app.endsWith("calculator") || app.endsWith(".calc")) && isNumeric() || app.endsWith(".dialer") && !isText(); }
}
