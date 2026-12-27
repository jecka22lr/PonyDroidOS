// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.look;

import java.text.Normalizer;

/** Names typed with the number keys, one press per letter. Each script goes on the keys its phones have it on. */
public final class T9 {
    /** Only functions, nothing to make. */
    private T9() { }
    private static final String[] KEYS = {
        "0わをんゎ", "1あいうえおぁぃぅぇぉ", "2abcαβγабвгґדהובتةثかきくけこ", "3defδεζдежзєאבגاءさしすせそ", "4ghiηθιийкліמםנןسشصضたちつてとっ", "5jklκλμмнопיכךלدذرزなにぬねの",
        "6mnoνξορстуזחטجحخはひふへほ", "7pqrsπρσςфхцчרשתنهويىまみむめも", "8tuvτυφшщъыצץקفقكلمやゆよゃゅょ", "9wxyzχψωьэюяסעפףطظعغらりるれろ"};
    private static final java.util.HashMap<Character, Character> MAP = new java.util.HashMap<>();
    static { for (int i = 0; i < 10; i++) for (char c : KEYS[i].toCharArray()) MAP.putIfAbsent(c, (char) ('0' + i)); }

    /** The key a letter is on, 0 if none. */
    public static char key(char c) {
        if (c < 128) { if (c >= 'A' && c <= 'Z') c += 32; }
        else {
            c = Character.toLowerCase(c); String n = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFKD); if (!n.isEmpty()) c = Character.toLowerCase(n.charAt(0));
            if (c >= 'ァ' && c <= 'ヶ') c -= 0x60;
            switch (c) { case 'ß': c = 's'; break; case 'ø': c = 'o'; break; case 'ł': c = 'l'; break; case 'đ': case 'ð': c = 'd'; break; case 'æ': c = 'a'; break; case 'œ': c = 'o'; break; case 'þ': c = 't'; break; case 'ı': c = 'i'; break; }
        }
        Character k = MAP.get(c); return k == null ? 0 : k;
    }
    /** Where the typed keys begin a word: {from, to}, or null. Spaces and dots in between don't count. */
    public static int[] find(String name, String typed) {
        if (name == null) return null;
        boolean word = true;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i); boolean letter = Character.isLetterOrDigit(c);
            if (word && letter) { int j = i, t = 0; for (; j < name.length() && t < typed.length(); j++) { char k = key(name.charAt(j)); if (k == typed.charAt(t)) t++; else if (k != 0 || Character.isLetterOrDigit(name.charAt(j))) break; } if (t == typed.length()) return new int[]{i, j}; }
            word = !letter && Character.getType(c) != Character.NON_SPACING_MARK;
        }
        return null;
    }
    /** Only the digits of a number. */
    public static String digits(String number) { StringBuilder s = new StringBuilder(); for (char c : number.toCharArray()) { int n = Character.digit(c, 10); if (n >= 0) s.append((char) ('0' + n)); } return s.toString(); }
    /** 06 12.. also finds +31 6 12.. */
    public static boolean inNumber(String digits, String typed) { return digits.contains(typed) || typed.length() > 3 && typed.charAt(0) == '0' && typed.charAt(1) != '0' && digits.contains(typed.substring(1)); }
}
