package com.jestron.ozelesya.blok;

import com.jestron.ozelesya.icerik.BlokTanim;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Vanilla kazma formulu ve alet uygunlugu. */
public final class KirmaHesabi {

    private static final String[] SEVIYE = {"WOODEN_", "GOLDEN_", "STONE_", "COPPER_", "IRON_", "DIAMOND_", "NETHERITE_"};
    private static final int[] GUC = {0, 0, 1, 1, 2, 3, 4};
    private static final float[] HIZ = {2, 12, 4, 5, 6, 8, 9};

    private static Enchantment verim;
    private static Enchantment servet;
    private static Enchantment ipeksi;
    private static PotionEffectType acele;

    private KirmaHesabi() {
    }

    public static void hazirla() {
        verim = Enchantment.getByKey(NamespacedKey.minecraft("efficiency"));
        servet = Enchantment.getByKey(NamespacedKey.minecraft("fortune"));
        ipeksi = Enchantment.getByKey(NamespacedKey.minecraft("silk_touch"));
        acele = Yansima.iksir("FAST_DIGGING", "HASTE");
    }

    private static int seviye(ItemStack i) {
        String n = i.getType().name();
        for (int k = 0; k < SEVIYE.length; k++) {
            if (n.startsWith(SEVIYE[k])) {
                return k;
            }
        }
        return -1;
    }

    static boolean turUygun(BlokTanim b, Material m) {
        return b.alet != null && m.name().endsWith(b.alet.sonEk);
    }

    /** Bu aletle kirilinca esya duser mi? */
    public static boolean duser(BlokTanim b, ItemStack alet) {
        if (b.alet == null) {
            return true;
        }
        if (alet == null || !turUygun(b, alet.getType())) {
            return false;
        }
        int s = seviye(alet);
        return b.aletSeviye == 0 || s >= 0 && GUC[s] >= b.aletSeviye;
    }

    /** Kazma suresi (tick). */
    static int sure(EsyaTanim t, Player o) {
        ItemStack i = o.getInventory().getItemInMainHand();
        float hiz = 1;
        if (i != null && turUygun(t.blok, i.getType())) {
            int s = seviye(i);
            hiz = s < 0 ? 1 : HIZ[s];
            int v = buyu(i, verim);
            if (v > 0) {
                hiz += v * v + 1;
            }
        }
        if (acele != null) {
            PotionEffect e = o.getPotionEffect(acele);
            if (e != null) {
                hiz *= 1 + 0.2f * (e.getAmplifier() + 1);
            }
        }
        double ilerleme = hiz / t.blok.sertlik / (duser(t.blok, i) ? 30 : 100);
        return (int) Math.max(1, Math.min(72000, Math.ceil(1 / ilerleme)));
    }

    static int buyu(ItemStack i, Enchantment b) {
        return i == null || b == null ? 0 : i.getEnchantmentLevel(b);
    }

    static int servet(ItemStack i) {
        return buyu(i, servet);
    }

    static boolean ipeksi(ItemStack i) {
        return buyu(i, ipeksi) > 0;
    }
}
