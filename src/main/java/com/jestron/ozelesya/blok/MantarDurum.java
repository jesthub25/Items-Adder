package com.jestron.ozelesya.blok;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Ozel bloklar, vanilla'nin urettigi dunyalarda gorulmeyen mantar blogu durumlariyla gosterilir.
 * Kod = tur * 64 + yuz bitleri. Kimlik asla bu durumdan okunmaz (bkz. {@link BlokDeposu}); durum yalniz gorseldir.
 */
public final class MantarDurum {

    public static final String[] TURLER = {"mushroom_stem", "brown_mushroom_block", "red_mushroom_block"};
    private static final Material[] MATERYALLER = {
            Material.MUSHROOM_STEM, Material.BROWN_MUSHROOM_BLOCK, Material.RED_MUSHROOM_BLOCK
    };
    /** Bit sirasi: alfabetik (blockstate anahtarlariyla ayni). */
    public static final String[] YUZLER = {"down", "east", "north", "south", "up", "west"};

    private static final int ASAGI = 1;
    private static final int DOGU = 2;
    private static final int KUZEY = 4;
    private static final int GUNEY = 8;
    private static final int YUKARI = 16;
    private static final int BATI = 32;
    private static final int HEPSI = 63;

    private static final List<Integer> SIRA = siraOlustur();
    private static final BlockData[] ONBELLEK = new BlockData[192];

    private MantarDurum() {
    }

    /** Vanilla dunya uretiminde veya tek basina konan mantar blogunda gorulen durum mu? */
    static boolean dogal(int kod) {
        int tur = kod >> 6;
        int b = kod & 63;
        if (b == HEPSI || b == 0) {
            return true;
        }
        if ((b & ASAGI) != 0) {
            return false;
        }
        if (tur == 0) {
            return b == (DOGU | KUZEY | GUNEY | BATI);
        }
        boolean karsilikli = (b & (DOGU | BATI)) == (DOGU | BATI) || (b & (KUZEY | GUNEY)) == (KUZEY | GUNEY);
        return !karsilikli && (tur == 2 || (b & YUKARI) != 0);
    }

    private static List<Integer> siraOlustur() {
        List<Integer> r = new ArrayList<>();
        for (int k = 0; k < 192; k++) {
            if (!dogal(k)) {
                r.add(k);
            }
        }
        // En az "kabuk" yuzlu (insa edenlerin en nadir gorecegi) durumlar once; sap turu once.
        r.sort(Comparator.<Integer>comparingInt(k -> Integer.bitCount(k & 63)).thenComparingInt(k -> k));
        return Collections.unmodifiableList(r);
    }

    public static List<Integer> kullanilabilir() {
        return SIRA;
    }

    public static boolean mantarMi(Material m) {
        return m == Material.MUSHROOM_STEM || m == Material.BROWN_MUSHROOM_BLOCK || m == Material.RED_MUSHROOM_BLOCK;
    }

    public static Material materyal(int kod) {
        return MATERYALLER[kod >> 6];
    }

    /** "down=true,east=false,..." */
    public static String ozellikler(int kod) {
        StringBuilder sb = new StringBuilder(70);
        for (int i = 0; i < 6; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(YUZLER[i]).append('=').append((kod & (1 << i)) != 0);
        }
        return sb.toString();
    }

    /** Donen nesne paylasilir; degistirilmemeli. */
    public static BlockData veri(int kod) {
        BlockData d = ONBELLEK[kod];
        if (d == null) {
            d = Bukkit.createBlockData("minecraft:" + TURLER[kod >> 6] + "[" + ozellikler(kod) + "]");
            ONBELLEK[kod] = d;
        }
        return d;
    }
}
