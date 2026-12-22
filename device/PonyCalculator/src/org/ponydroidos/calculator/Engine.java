/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.calculator;

import com.hp.creals.CR;

import org.ponydroidos.calculator.engine.BoundedRational;
import org.ponydroidos.calculator.engine.UnifiedReal;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;

/** Reads a list of tokens and calculates it with AOSP's exact numbers. No Android in here, so it can be tested on a computer. */
final class Engine {
    /** Something is missing or in the wrong place. */
    static final class Syntax extends RuntimeException { Syntax() { super("syntax"); } }

    static final List<String> FUNCTIONS = Arrays.asList("sin(", "cos(", "tan(", "sin⁻¹(", "cos⁻¹(", "tan⁻¹(", "ln(", "log(", "√(", "³√(", "abs(", "sinh(", "cosh(", "tanh(");
    private static final UnifiedReal HUNDRED = new UnifiedReal(100);

    private final List<String> t; private final boolean degrees; private final UnifiedReal ans, mem;
    private int i; private boolean percent;   // the last thing read was a plain percentage

    /** Works out one line of the calculator. The numbers are exact, so nothing gets lost in rounding. */
    private Engine(List<String> t, boolean degrees, UnifiedReal ans, UnifiedReal mem) { this.t = t; this.degrees = degrees; this.ans = ans; this.mem = mem; }

    /** Works out the whole line, or fails when it makes no sense. */
    static UnifiedReal eval(List<String> tokens, boolean degrees, UnifiedReal ans, UnifiedReal mem) {
        Engine e = new Engine(tokens, degrees, ans, mem);
        UnifiedReal r = e.sum();
        if (e.i != tokens.size()) throw new Syntax();
        return r;
    }

    /** What comes next, "" at the end. */
    private String peek() { return i < t.size() ? t.get(i) : ""; }
    /** Goes past it if it is this. */
    private boolean take(String s) { if (!peek().equals(s)) return false; i++; return true; }
    /** Whether it is part of a number. */
    private static boolean digit(String s) { return s.length() == 1 && (s.charAt(0) >= '0' && s.charAt(0) <= '9' || s.charAt(0) == '.'); }

    /** Plus and minus, which come last. A percent belongs to what is before it: 200 + 10 % is 220. */
    private UnifiedReal sum() {
        UnifiedReal a = product();
        while (true) {
            boolean plus = take("+");
            if (!plus && !take("−")) return a;
            UnifiedReal b = product();
            if (percent) b = a.multiply(b);   // 200 + 10 % = 220, like every pocket calculator
            percent = false;
            a = plus ? a.add(b) : a.subtract(b);
        }
    }

    /** Times and divided. The sign may be left out, as in 2π. */
    private UnifiedReal product() {
        percent = false;
        UnifiedReal a = signed();
        while (true) {
            String p = peek();
            if (take("×")) { a = a.multiply(signed()); percent = false; }
            else if (take("÷")) { a = a.divide(signed()); percent = false; }
            else if (starts(p)) { a = a.multiply(power()); percent = false; }   // 2π, 3(4 + 5)
            else return a;
        }
    }
    /** Whether something can begin here without a times sign. */
    private static boolean starts(String p) { return digit(p) || p.equals("(") || p.equals("π") || p.equals("e") || p.equals("Ans") || p.equals("M") || FUNCTIONS.contains(p); }

    /** A sign in front. */
    private UnifiedReal signed() {
        if (take("−")) { UnifiedReal r = signed().negate(); percent = false; return r; }
        if (take("+")) return signed();
        return power();
    }

    /** Powers. */
    private UnifiedReal power() {
        UnifiedReal a = postfix();
        if (take("^")) { UnifiedReal b = signed(); percent = false; return pow(a, b); }   // 2^3^2 = 2^9
        return a;
    }
    /** A to the power of b, exact as long as possible. */
    private static UnifiedReal pow(UnifiedReal a, UnifiedReal b) {
        if (a.definitelyZero() && b.signum() < 0) throw new UnifiedReal.ZeroDivisionException();
        double x = Math.abs(a.doubleValue()), n = Math.abs(b.doubleValue());
        if (x > 0) digits(Math.abs(Math.log10(Math.min(x, 1e300))) * n, a.boundedRationalValue() != null && b.bigIntegerValue() != null);
        return a.pow(b);
    }

    /** Refuses at once what would take minutes: more than 10^100000, or 10^3000 for numbers that go on forever. */
    private static void digits(double n, boolean rational) { if (!(n <= (rational ? 100000 : 3000))) throw new CR.PrecisionOverflowException(); }

    /** What is written behind: !, %, ² and so on. */
    private UnifiedReal postfix() {
        UnifiedReal a = atom(); percent = false;
        while (true) {
            if (take("!")) { a = a.fact(); percent = false; }
            else if (take("²")) { a = a.multiply(a); percent = false; }
            else if (take("³")) { a = a.multiply(a).multiply(a); percent = false; }
            else if (take("⁻¹")) { a = a.inverse(); percent = false; }
            else if (take("%")) { a = a.divide(HUNDRED); percent = true; }
            else return a;
        }
    }

    /** A number, a letter such as π, brackets or a function. */
    private UnifiedReal atom() {
        String p = peek();
        if (digit(p)) return number();
        i++;
        switch (p) {
            case "π": return UnifiedReal.PI;
            case "e": return UnifiedReal.E;
            case "Ans": return ans;
            case "M": return mem;
            case "(": return inside();
        }
        if (!FUNCTIONS.contains(p)) throw new Syntax();
        UnifiedReal x = inside();
        switch (p) {
            case "sin(": return angle(x).sin();
            case "cos(": return angle(x).cos();
            case "tan(": return angle(x).tan();
            case "sin⁻¹(": range(x); return back(x.asin());
            case "cos⁻¹(": range(x); return back(x.acos());
            case "tan⁻¹(": return back(x.atan());
            case "ln(": positive(x); return x.ln();
            case "log(": positive(x); return x.ln().divide(UnifiedReal.TEN.ln());
            case "√(": if (!x.definitelyZero() && x.signum(-200) < 0) throw new ArithmeticException("root"); return x.sqrt();
            case "³√(": return x.definitelyZero() ? x : x.signum() < 0 ? root3(x.negate()).negate() : root3(x);
            case "abs(": return x.definitelyZero() || x.signum(-200) >= 0 ? x : x.negate();
            case "sinh(": digits(Math.abs(x.doubleValue()) / 2.3, false); return x.exp().subtract(x.negate().exp()).divide(UnifiedReal.TWO);
            case "cosh(": digits(Math.abs(x.doubleValue()) / 2.3, false); return x.exp().add(x.negate().exp()).divide(UnifiedReal.TWO);
            default: if (Math.abs(x.doubleValue()) > 100) return x.signum() > 0 ? UnifiedReal.ONE : UnifiedReal.MINUS_ONE;   // the first 80 digits are 9
                UnifiedReal a = x.exp(), b = x.negate().exp(); return a.subtract(b).divide(a.add(b));
        }
    }
    /** The third root. */
    private static UnifiedReal root3(UnifiedReal x) {
        BoundedRational r = x.boundedRationalValue();   // 27 gives 3, not 2.99999
        if (r != null) {
            long g = Math.round(Math.cbrt(x.doubleValue()));
            if (g < 2000000 && x.definitelyEquals(new UnifiedReal(BigInteger.valueOf(g).pow(3)))) return new UnifiedReal(g);
        }
        return x.pow(UnifiedReal.ONE.divide(new UnifiedReal(3)));
    }
    /** A logarithm needs something above zero. */
    private static void positive(UnifiedReal x) { if (x.definitelyZero() || x.signum(-200) <= 0) throw new ArithmeticException("log"); }
    /** These functions only know -1 to 1. */
    private static void range(UnifiedReal x) { double d = x.doubleValue(); if (d > 1 || d < -1) throw new ArithmeticException("range"); }
    /** Degrees to what the functions count in. */
    private UnifiedReal angle(UnifiedReal x) { return degrees ? x.multiply(UnifiedReal.RADIANS_PER_DEGREE) : x; }
    /** And back to degrees. */
    private UnifiedReal back(UnifiedReal x) { return degrees ? x.divide(UnifiedReal.RADIANS_PER_DEGREE) : x; }

    /** Up to the closing bracket. At the end of the line it may be missing. */
    private UnifiedReal inside() {
        UnifiedReal r = sum(); percent = false;
        if (!take(")") && i != t.size()) throw new Syntax();
        return r;
    }

    /** Reads a number, with its power of ten if it has one. */
    private UnifiedReal number() {
        StringBuilder b = new StringBuilder();
        while (digit(peek())) b.append(t.get(i++));
        int dot = b.indexOf("."), exp = 0;
        if (dot >= 0 && b.indexOf(".", dot + 1) >= 0 || b.length() == 1 && dot == 0) throw new Syntax();
        if (take("E")) {
            boolean neg = take("−"); StringBuilder x = new StringBuilder();
            while (digit(peek()) && !peek().equals(".")) x.append(t.get(i++));
            if (x.length() == 0) throw new Syntax();
            if (x.length() > 4) throw new ArithmeticException("exponent");
            exp = Integer.parseInt(x.toString()) * (neg ? -1 : 1);
        }
        int places = dot < 0 ? 0 : b.length() - dot - 1;
        if (dot >= 0) b.deleteCharAt(dot);
        return ten(new UnifiedReal(new BigInteger(b.toString())), exp - places);
    }
    /** Times ten to the power of e. */
    private static UnifiedReal ten(UnifiedReal v, int e) {
        if (e == 0) return v;
        UnifiedReal p = new UnifiedReal(BigInteger.TEN.pow(Math.abs(e)));
        return e > 0 ? v.multiply(p) : v.divide(p);
    }

    // ---- showing a number

    private static final int DIGITS = 12;

    /** At most 12 digits, whole numbers up to 15, then 1.234×10¹⁵. */
    static String show(UnifiedReal v, char point, char group) {
        if (v.definitelyZero()) return "0";
        BigInteger w = v.bigIntegerValue();
        if (w != null && w.abs().toString().length() <= 15) return pretty(w.toString(), point, group);
        if (w != null) {   // a huge whole number: only its front is needed
            int len = (int) (w.bitLength() * 0.30103); String f = w.abs().divide(BigInteger.TEN.pow(Math.max(0, len - 20))).toString(); int e = Math.max(0, len - 20) + f.length() - 1;
            BigDecimal m = new BigDecimal(new BigInteger(f), f.length() - 1).setScale(DIGITS - 3, RoundingMode.HALF_UP);
            if (m.compareTo(BigDecimal.TEN) >= 0) { m = m.movePointLeft(1); e++; }
            return front(w.signum() < 0 ? m.negate() : m, e, point, group);
        }
        CR c = v.crValue();
        if (c.get_appr(-3400).signum() == 0) return "0";   // under 10^-1000
        double d = Math.abs(v.doubleValue());
        int e = d > 1e-300 && d < 1e300 ? (int) Math.floor(Math.log10(d)) : c.abs().ln().divide(CR.valueOf(10).ln()).get_appr(-20).shiftRight(20).intValue();
        if (e >= -5 && e < DIGITS) {
            BigDecimal x = round(v, DIGITS - 1 - e);
            return pretty(x.toPlainString(), point, group);
        }
        BigDecimal m = round(ten(v, -e), DIGITS - 3);
        if (m.abs().compareTo(BigDecimal.TEN) >= 0) { m = m.movePointLeft(1); e++; }
        else if (m.abs().compareTo(BigDecimal.ONE) < 0) { e--; m = round(ten(v, -e), DIGITS - 3); }
        return front(m, e, point, group);
    }
    /** A number as something times ten to a power. */
    private static String front(BigDecimal m, int e, char point, char group) {
        StringBuilder up = new StringBuilder();
        for (char ch : String.valueOf(e).toCharArray()) up.append(ch == '-' ? '⁻' : "⁰¹²³⁴⁵⁶⁷⁸⁹".charAt(ch - '0'));
        return pretty(m.stripTrailingZeros().toPlainString(), point, group) + "×10" + up;
    }
    /** Rounds to so many places. */
    private static BigDecimal round(UnifiedReal v, int places) {
        BigDecimal x = new BigDecimal(v.toStringTruncated(places + 4)).setScale(places, RoundingMode.HALF_UP).stripTrailingZeros();
        return x.scale() < 0 ? x.setScale(0) : x;
    }
    /** Puts the point and the group marks in as the language has them. */
    private static String pretty(String s, char point, char group) {
        boolean neg = s.startsWith("-"); if (neg) s = s.substring(1);
        int dot = s.indexOf('.'); String a = dot < 0 ? s : s.substring(0, dot), b = dot < 0 ? "" : s.substring(dot + 1);
        StringBuilder r = new StringBuilder(neg ? "−" : "");
        for (int k = 0; k < a.length(); k++) { if (k > 0 && (a.length() - k) % 3 == 0) r.append(group); r.append(a.charAt(k)); }
        return b.isEmpty() ? r.toString() : r.append(point).append(b).toString();
    }
    /** The exact value when it's short and says more than the digits: 1/3, 2π, √2. Else null. */
    static String exact(UnifiedReal v) {
        if (v.bigIntegerValue() != null || !v.exactlyDisplayable()) return null;
        if (v.boundedRationalValue() != null && v.digitsRequired() < 5000) return null;   // 0.25 says it already
        String s = v.toNiceString();
        return s.length() > 14 ? null : s.replace('-', '−');
    }

    // ---- keeping a number over a restart

    /** A number as text to keep; a fraction stays exact. */
    static String save(UnifiedReal v) {
        BoundedRational r = v.boundedRationalValue();
        if (r != null) { String s = r.toString(); if (s.length() < 400) return s; }
        double d = Math.abs(v.doubleValue());
        return d < 1e30 && d > 1e-30 ? v.toStringTruncated(60) : null;
    }
    /** And back again. */
    static UnifiedReal load(String s) {
        try {
            if (s == null || s.isEmpty()) return UnifiedReal.ZERO;
            int k = s.indexOf('/');
            if (k > 0) return new UnifiedReal(new BoundedRational(new BigInteger(s.substring(0, k).trim()), new BigInteger(s.substring(k + 1).trim())));
            BigDecimal d = new BigDecimal(s.trim());
            return d.scale() <= 0 ? new UnifiedReal(d.toBigIntegerExact()) : new UnifiedReal(new BoundedRational(d.unscaledValue(), BigInteger.TEN.pow(d.scale())));
        } catch (RuntimeException e) { return UnifiedReal.ZERO; }
    }
}
