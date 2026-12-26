package com.jestron.ozelesya.paket;

/** PNG basligindan boyut okur; resmi acmaz. */
final class PngBilgi {

    private static final byte[] IMZA = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    final int en;
    final int boy;

    private PngBilgi(int en, int boy) {
        this.en = en;
        this.boy = boy;
    }

    /** @return gecerli bir PNG degilse null */
    static PngBilgi oku(byte[] b) {
        if (b.length < 33) {
            return null;
        }
        for (int i = 0; i < 8; i++) {
            if (b[i] != IMZA[i]) {
                return null;
            }
        }
        int w = sayi(b, 16);
        int h = sayi(b, 20);
        return w > 0 && h > 0 && w <= 16384 && h <= 16384 ? new PngBilgi(w, h) : null;
    }

    private static int sayi(byte[] b, int i) {
        return (b[i] & 255) << 24 | (b[i + 1] & 255) << 16 | (b[i + 2] & 255) << 8 | b[i + 3] & 255;
    }
}
