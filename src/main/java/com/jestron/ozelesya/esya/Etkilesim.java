package com.jestron.ozelesya.esya;

import com.jestron.ozelesya.yetenek.Yetenek;

import java.util.List;

/** Bir kullanim aninda yapilacaklar. */
public final class Etkilesim {

    public final List<Eylem> eylemler;
    public final long beklemeMs;
    public final boolean tuket;

    /** Yuzde; 100 = her zaman */
    public final double sans;
    /** Yalniz vurusta; yoksa null */
    public final Yetenek yetenek;
    public final double hasar;

    public Etkilesim(List<Eylem> eylemler, long beklemeMs, boolean tuket, double sans, Yetenek yetenek, double hasar) {
        this.sans = sans;
        this.yetenek = yetenek;
        this.hasar = hasar;
        this.eylemler = eylemler;
        this.beklemeMs = beklemeMs;
        this.tuket = tuket;
    }
}
