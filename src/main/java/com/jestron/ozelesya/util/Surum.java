package com.jestron.ozelesya.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Minecraft surum karsilastirmasi. "1.21.4-R0.1-SNAPSHOT" ve "26.4.1" bicimlerini anlar. */
public final class Surum implements Comparable<Surum> {

    private static final Pattern P = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    /** {ana, alt, yama, kaynak paketi bicimi} */
    private static final int[][] BICIMLER = {
            {1, 16, 2, 6}, {1, 17, 0, 7}, {1, 18, 0, 8}, {1, 19, 0, 9}, {1, 19, 3, 12}, {1, 19, 4, 13},
            {1, 20, 0, 15}, {1, 20, 2, 18}, {1, 20, 3, 22}, {1, 20, 5, 32}, {1, 21, 0, 34}, {1, 21, 2, 42},
            {1, 21, 4, 46}, {1, 21, 5, 55}, {1, 21, 6, 63}, {1, 21, 7, 64}, {1, 21, 9, 69}, {1, 21, 11, 75}
    };

    private final int ana;
    private final int alt;
    private final int yama;

    public Surum(int ana, int alt, int yama) {
        this.ana = ana;
        this.alt = alt;
        this.yama = yama;
    }

    public static Surum coz(String s) {
        Matcher m = P.matcher(s == null ? "" : s);
        if (!m.find()) {
            return new Surum(1, 16, 5);
        }
        return new Surum(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                m.group(3) == null ? 0 : Integer.parseInt(m.group(3)));
    }

    public boolean enAz(int a, int b, int c) {
        return compareTo(new Surum(a, b, c)) >= 0;
    }

    public int paketBicimi() {
        int r = 6;
        for (int[] b : BICIMLER) {
            if (enAz(b[0], b[1], b[2])) {
                r = b[3];
            }
        }
        return r;
    }

    @Override
    public int compareTo(Surum o) {
        if (ana != o.ana) {
            return Integer.compare(ana, o.ana);
        }
        return alt != o.alt ? Integer.compare(alt, o.alt) : Integer.compare(yama, o.yama);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Surum && compareTo((Surum) o) == 0;
    }

    @Override
    public int hashCode() {
        return ana * 10000 + alt * 100 + yama;
    }

    @Override
    public String toString() {
        return ana + "." + alt + (yama == 0 ? "" : "." + yama);
    }
}
