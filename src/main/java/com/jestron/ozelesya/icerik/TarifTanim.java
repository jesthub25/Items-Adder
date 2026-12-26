package com.jestron.ozelesya.icerik;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tarif tanimi. Malzemeler: "ns:ad" (ozel) ya da "DEMIR|TAS" gibi vanilla materyaller. */
public final class TarifTanim {

    public enum Tur {
        SEKILLI, SEKILSIZ, FIRIN, MADEN_FIRINI, TUTSULEYICI, KAMP_ATESI, TAS_KESICI
    }

    public String id;
    public String ns;
    public String ad;
    public Tur tur;
    public String sonuc;
    public int adet = 1;
    public String[] sekil;
    public final Map<Character, String> anahtar = new LinkedHashMap<>();
    public final List<String> malzemeler = new ArrayList<>();
    public int sure = 200;
    public float xp;
}
