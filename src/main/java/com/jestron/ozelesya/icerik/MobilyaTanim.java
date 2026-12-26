package com.jestron.ozelesya.icerik;

import java.util.ArrayList;
import java.util.List;

/** Ozel mobilya ayarlari. */
public final class MobilyaTanim {

    /** Model koordinatinda (Blockbench, kuzey = on) bariyer konumlari. Bos = carpismasiz */
    public final List<int[]> engeller = new ArrayList<>();
    /** NaN = oturulmaz */
    public double koltuk = Double.NaN;
    public int isik;
    public boolean zemin = true;
    public boolean duvar;
    public boolean tavan;
    /** 1 = 45 derece, 2 = 90 derece, 0 = donmez */
    public int donusAdimi = 1;
    public String koymaSesi = "block.wood.place";
    public String kirmaSesi = "block.wood.break";

    /**
     * Model ofsetini dunyaya cevirir. Cercevenin UP yonu ve {@code fixed} donusumu birlikte modeli
     * 180 derece cevirir; donus indeksi 45 derecelik adimdir ve burada yalniz cift olabilir.
     */
    public static int[] dondur(int[] o, int donus) {
        switch ((donus / 2) & 3) {
            case 0:
                return new int[]{-o[0], o[1], -o[2]};
            case 1:
                return new int[]{o[2], o[1], -o[0]};
            case 2:
                return new int[]{o[0], o[1], o[2]};
            default:
                return new int[]{-o[2], o[1], o[0]};
        }
    }

    /** Modelin onu oyuncuya bakacak sekilde cerceve donusu (0-7). */
    public int donusHesapla(float oyuncuYaw) {
        if (donusAdimi == 0) {
            return 0;
        }
        double aci = ((oyuncuYaw + 180.0) % 360 + 360) % 360;
        return ((int) Math.round(aci / (45.0 * donusAdimi)) * donusAdimi) & 7;
    }
}
