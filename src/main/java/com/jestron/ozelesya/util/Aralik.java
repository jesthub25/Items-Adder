package com.jestron.ozelesya.util;

import java.util.concurrent.ThreadLocalRandom;

/** "3" ya da "1-4" bicimindeki tam sayi araligi. */
public final class Aralik {

    public static final Aralik SIFIR = new Aralik(0, 0);
    public static final Aralik BIR = new Aralik(1, 1);

    public final int en;
    public final int cok;

    private Aralik(int en, int cok) {
        this.en = en;
        this.cok = cok;
    }

    /** @throws IllegalArgumentException bicim hatasi */
    public static Aralik coz(Object o, int altSinir, int ustSinir) {
        String s = String.valueOf(o).trim();
        int t = s.indexOf('-', 1);
        int a;
        int b;
        try {
            a = Integer.parseInt((t < 0 ? s : s.substring(0, t)).trim());
            b = t < 0 ? a : Integer.parseInt(s.substring(t + 1).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("gecersiz aralik '" + s + "' (ornek: 2 veya 1-3)");
        }
        if (a > b || a < altSinir || b > ustSinir) {
            throw new IllegalArgumentException("aralik " + altSinir + "-" + ustSinir + " icinde olmali: '" + s + "'");
        }
        return new Aralik(a, b);
    }

    public int sec() {
        return en == cok ? en : ThreadLocalRandom.current().nextInt(en, cok + 1);
    }
}
