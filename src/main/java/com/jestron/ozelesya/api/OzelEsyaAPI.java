package com.jestron.ozelesya.api;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EsyaTanim;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.Collections;

/** Diger eklentiler icin sabit arayuz. Yalniz ana thread'den cagirin. */
public final class OzelEsyaAPI {

    private OzelEsyaAPI() {
    }

    public static boolean hazir() {
        return OzelEsya.al() != null;
    }

    /** @return "ns:ad" esyasi ya da null */
    public static ItemStack esya(String id, int adet) {
        OzelEsya p = OzelEsya.al();
        EsyaTanim t = p == null ? null : p.icerik().esya(id);
        return t == null ? null : p.fabrika().ver(t, adet);
    }

    /** @return ozel esyanin kimligi, ozel degilse null */
    public static String kimlik(ItemStack i) {
        OzelEsya p = OzelEsya.al();
        return p == null ? null : p.fabrika().kimlik(i);
    }

    /** @return konumdaki ozel blogun kimligi, ozel degilse null */
    public static String blok(Block b) {
        OzelEsya p = OzelEsya.al();
        return p == null || p.depo() == null ? null : p.depo().blokId(b);
    }

    /** Ozel blok koyar. Koruma kontrolu yapmaz. */
    public static boolean blokKoy(Block b, String id) {
        OzelEsya p = OzelEsya.al();
        EsyaTanim t = p == null || p.depo() == null ? null : p.icerik().esya(id);
        if (t == null || t.blok == null) {
            return false;
        }
        p.depo().yerlestir(b, t);
        return true;
    }

    /** Metindeki :ad: yazimlarini emojiye cevirir (menu basligi, scoreboard, lore...). */
    public static String emoji(String metin) {
        OzelEsya p = OzelEsya.al();
        return p == null || metin == null ? metin : p.emojiler().cevir(metin);
    }

    public static Collection<String> esyalar() {
        OzelEsya p = OzelEsya.al();
        return p == null ? Collections.<String>emptyList()
                : Collections.unmodifiableCollection(p.icerik().esyalar.keySet());
    }
}
