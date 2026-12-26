package dev.virtualclient.update;

final class Versions {
    /** True if a (like "v1.2.0") is newer than b (like "1.1"). */
    static boolean newer(String a, String b) {
        String[] x = clean(a), y = clean(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? number(x[i]) : 0, q = i < y.length ? number(y[i]) : 0;
            if (p != q) return p > q;
        }
        return false;
    }

    private static String[] clean(String v) { return v.replaceFirst("^[vV]", "").split("[-+]")[0].split("\\."); }

    private static int number(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }
}
