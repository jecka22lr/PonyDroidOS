package junit.framework;

/** PonyDroidOS: the one JUnit call the wallpaper picker makes. */
public final class Assert {
    public static void assertTrue(boolean c) { if (!c) throw new AssertionError(); }
    public static void assertTrue(String m, boolean c) { if (!c) throw new AssertionError(m); }
}
