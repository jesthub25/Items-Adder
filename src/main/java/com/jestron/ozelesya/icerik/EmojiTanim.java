package com.jestron.ozelesya.icerik;

/** Yazi tipine eklenen gorsel karakter. */
public final class EmojiTanim {

    public final String id;
    public final String ad;
    public final String doku;
    public final int yukseklik;
    public final int cikinti;
    public final boolean sohbette;
    public final String izin;
    public final char karakter;

    public EmojiTanim(String id, String ad, String doku, int yukseklik, int cikinti, boolean sohbette, String izin,
                      char karakter) {
        this.id = id;
        this.ad = ad;
        this.doku = doku;
        this.yukseklik = yukseklik;
        this.cikinti = cikinti;
        this.sohbette = sohbette;
        this.izin = izin;
        this.karakter = karakter;
    }
}
