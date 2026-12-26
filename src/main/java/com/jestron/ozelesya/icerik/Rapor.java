package com.jestron.ozelesya.icerik;

import java.util.ArrayList;
import java.util.List;

/** Icerik yuklenirken bulunan sorunlar. Bir esyadaki hata digerlerini etkilemez. */
public final class Rapor {

    public final List<String> hatalar = new ArrayList<>();
    public final List<String> uyarilar = new ArrayList<>();

    public void hata(String yer, String m) {
        hatalar.add(yer + ": " + m);
    }

    public void uyari(String yer, String m) {
        uyarilar.add(yer + ": " + m);
    }
}
