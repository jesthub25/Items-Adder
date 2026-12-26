package com.jestron.ozelesya.yetenek;

/** Vurusla tetiklenen, canlandirmali ozel saldirilar. */
public enum Yetenek {
    ODIN(5), LOKI(4), KRATOS(5), POSEIDON(5), MEDUSA(4), MINOTOR(6), ZEUS(6), ARES(4);

    /** yml'de 'hasar' yazilmamissa */
    public final double hasar;

    Yetenek(double hasar) {
        this.hasar = hasar;
    }
}
