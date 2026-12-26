package com.jestron.ozelesya.esya;

import java.util.List;

/** Bir kullanim aninda yapilacaklar. */
public final class Etkilesim {

    public final List<Eylem> eylemler;
    public final long beklemeMs;
    public final boolean tuket;

    public Etkilesim(List<Eylem> eylemler, long beklemeMs, boolean tuket) {
        this.eylemler = eylemler;
        this.beklemeMs = beklemeMs;
        this.tuket = tuket;
    }
}
