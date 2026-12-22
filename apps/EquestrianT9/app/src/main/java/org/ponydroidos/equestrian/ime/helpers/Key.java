// SPDX-License-Identifier: Apache-2.0
// From Traditional T9, Copyright Dimo Karaivanov and contributors. Shortened by PonyDroidOS, December 2026.
package org.ponydroidos.equestrian.ime.helpers;

import android.view.KeyEvent;

import org.ponydroidos.equestrian.settings.SettingsStore;

public final class Key {
	public static boolean isArrow(int k) { return k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT; }
	public static boolean isArrowUp(int k) { return k == KeyEvent.KEYCODE_DPAD_UP; }
	public static boolean isArrowLeft(int k) { return k == KeyEvent.KEYCODE_DPAD_LEFT; }
	public static boolean isArrowRight(int k) { return k == KeyEvent.KEYCODE_DPAD_RIGHT; }
	public static boolean isHardwareBackspace(int k) { return k == KeyEvent.KEYCODE_DEL || k == KeyEvent.KEYCODE_CLEAR; }
	public static boolean isBackspace(SettingsStore s, int k) { return isHardwareBackspace(k) || k == s.getKeyBackspace(); }
	public static boolean isPoundOrStar(int k) { return k == KeyEvent.KEYCODE_POUND || k == KeyEvent.KEYCODE_STAR; }
	public static boolean isOK(int k) { return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER; }
	public static boolean isNumber(int k) { return codeToNumber(k) >= 0; }
	public static int codeToNumber(int k) {
		if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) return k - KeyEvent.KEYCODE_0;
		return k >= KeyEvent.KEYCODE_NUMPAD_0 && k <= KeyEvent.KEYCODE_NUMPAD_9 ? k - KeyEvent.KEYCODE_NUMPAD_0 : -1;
	}
	public static int numberToCode(int n) { return KeyEvent.KEYCODE_0 + n; }
}
