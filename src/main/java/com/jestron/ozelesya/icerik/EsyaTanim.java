package com.jestron.ozelesya.icerik;

import com.jestron.ozelesya.esya.Etkilesim;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Bir ozel esyanin tanimi. Yuklendikten sonra degistirilmez. */
public final class EsyaTanim {

    /** Esyanin kullanildigi an. */
    public enum An {
        SAG_TIK, SOL_TIK, VURUS, YEME
    }

    /** nitelik adi adaylari ve deger */
    public static final class Nitelik {
        public final String ad;
        public final double deger;
        public final boolean yuzde;
        public final EquipmentSlot slot;

        public Nitelik(String ad, double deger, boolean yuzde, EquipmentSlot slot) {
            this.ad = ad;
            this.deger = deger;
            this.yuzde = yuzde;
            this.slot = slot;
        }
    }

    public String id;
    public String ns;
    public String ad;
    public String isim;
    public Material materyal;
    public String kategori;
    public List<String> aciklama = new ArrayList<>();
    public int modelNo;
    /** "ns:item/x" biciminde doku; model verilmisse null */
    public String doku;
    /** "ns:x" biciminde hazir model; doku verilmisse null */
    public String model;
    public boolean elde;
    public boolean parlak;
    public boolean kirilmaz;
    public int dayaniklilik;
    public String izin;
    public boolean vanillaTarif;
    /** Menude ve listede gorunmez (yetenek modelleri) */
    public boolean gizli;
    public final Map<Enchantment, Integer> buyuler = new LinkedHashMap<>();
    public final Set<ItemFlag> gizle = EnumSet.noneOf(ItemFlag.class);
    public final List<Nitelik> nitelikler = new ArrayList<>();
    public final Map<An, Etkilesim> etkilesimler = new EnumMap<>(An.class);
    public BlokTanim blok;
    public MobilyaTanim mobilya;
    /** EsyaFabrikasi tarafindan hazirlanan ornek; kopyalanarak verilir. */
    public ItemStack ornek;
}
