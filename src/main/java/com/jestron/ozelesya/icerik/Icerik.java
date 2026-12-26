package com.jestron.ozelesya.icerik;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

/** Yuklenmis tum icerik. Yenilemede yenisi hazirlanir ve tek seferde degistirilir. */
public final class Icerik {

    public final Map<String, EsyaTanim> esyalar = new LinkedHashMap<>();
    public final Map<String, EmojiTanim> emojiler = new LinkedHashMap<>();
    /** sohbette yazilan ad -> emoji */
    public final Map<String, EmojiTanim> emojiAdlari = new LinkedHashMap<>();
    public final List<TarifTanim> tarifler = new ArrayList<>();
    public final Set<String> kategoriler = new LinkedHashSet<>();
    public final Rapor rapor = new Rapor();

    public EsyaTanim esya(String id) {
        return id == null ? null : esyalar.get(id);
    }

    /** "ns:ad" ya da (tekse) yalniz "ad" ile arama. */
    public EsyaTanim bul(String s) {
        EsyaTanim t = esyalar.get(s);
        if (t != null || s.indexOf(':') >= 0) {
            return t;
        }
        for (EsyaTanim e : esyalar.values()) {
            if (e.ad.equals(s)) {
                if (t != null) {
                    return null;
                }
                t = e;
            }
        }
        return t;
    }

    public Iterable<EsyaTanim> hepsi() {
        return Collections.unmodifiableCollection(esyalar.values());
    }
}
