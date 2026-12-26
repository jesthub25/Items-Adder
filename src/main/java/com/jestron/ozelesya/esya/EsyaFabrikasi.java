package com.jestron.ozelesya.esya;

import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.icerik.Icerik;
import com.jestron.ozelesya.util.Renk;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Ozel esya uretir ve tanir. Tanima yalniz gorunmez kimlikle yapilir: isim/lore taklidi ise yaramaz. */
public final class EsyaFabrikasi {

    private final Plugin plugin;
    private final NamespacedKey kimlik;
    private final NamespacedKey omur;
    /** Ozel esyasi olan materyaller: digerleri icin ItemMeta hic okunmaz. */
    private Set<Material> materyaller = EnumSet.noneOf(Material.class);

    public EsyaFabrikasi(Plugin plugin) {
        this.plugin = plugin;
        this.kimlik = new NamespacedKey(plugin, "id");
        this.omur = new NamespacedKey(plugin, "omur");
    }

    public void hazirla(Icerik c) {
        // Onceki materyaller de kalir: icerikten silinen esyalar taninmaya devam eder.
        Set<Material> m = EnumSet.noneOf(Material.class);
        m.addAll(materyaller);
        for (EsyaTanim t : c.hepsi()) {
            t.ornek = olustur(t);
            m.add(t.materyal);
        }
        materyaller = m;
    }

    private ItemStack olustur(EsyaTanim t) {
        ItemStack i = new ItemStack(t.materyal);
        ItemMeta m = i.getItemMeta();
        m.setDisplayName(Renk.esyaMetni(t.isim, "&f"));
        if (!t.aciklama.isEmpty()) {
            m.setLore(Renk.esyaMetni(t.aciklama, "&7"));
        }
        if (t.doku != null || t.model != null || t.blok != null) {
            m.setCustomModelData(t.modelNo);
        }
        for (Map.Entry<Enchantment, Integer> e : t.buyuler.entrySet()) {
            m.addEnchant(e.getKey(), e.getValue(), true);
        }
        if (t.parlak && t.buyuler.isEmpty()) {
            Enchantment l = Enchantment.getByKey(NamespacedKey.minecraft("luck_of_the_sea"));
            if (l != null) {
                m.addEnchant(l, 1, true);
                m.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
        }
        m.setUnbreakable(t.kirilmaz);
        for (ItemFlag f : t.gizle) {
            m.addItemFlags(f);
        }
        for (EsyaTanim.Nitelik n : t.nitelikler) {
            Attribute a = Yansima.nitelik(n.ad);
            if (a != null) {
                NamespacedKey k = new NamespacedKey(plugin, t.ns + "_" + t.ad + "_" + n.ad.toLowerCase(java.util.Locale.ROOT));
                m.addAttributeModifier(a, Yansima.degistirici(k, n.deger, n.yuzde
                        ? AttributeModifier.Operation.ADD_SCALAR : AttributeModifier.Operation.ADD_NUMBER, n.slot));
            }
        }
        m.getPersistentDataContainer().set(kimlik, PersistentDataType.STRING, t.id);
        i.setItemMeta(m);
        return i;
    }

    public ItemStack ver(EsyaTanim t, int adet) {
        ItemStack i = t.ornek.clone();
        i.setAmount(adet);
        return i;
    }

    /** Mobilya cercevesinde gosterilen esya: isimsizdir, boylece bakinca ustunde yazi cikmaz. */
    public ItemStack gosterim(EsyaTanim t) {
        ItemStack i = new ItemStack(t.materyal);
        ItemMeta m = i.getItemMeta();
        m.setCustomModelData(t.modelNo);
        i.setItemMeta(m);
        return i;
    }

    /** @return ozel esya kimligi ya da null */
    public String kimlik(ItemStack i) {
        if (i == null || !materyaller.contains(i.getType()) || !i.hasItemMeta()) {
            return null;
        }
        ItemMeta m = i.getItemMeta();
        return m == null ? null : m.getPersistentDataContainer().get(kimlik, PersistentDataType.STRING);
    }

    // ------------------------------------------------------------------ ozel dayaniklilik

    /** @return kalan kullanim */
    public int kalan(ItemMeta m, EsyaTanim t) {
        Integer v = m.getPersistentDataContainer().get(omur, PersistentDataType.INTEGER);
        return v == null ? t.dayaniklilik : Math.max(0, Math.min(t.dayaniklilik, v));
    }

    public void kalanYaz(ItemMeta m, int v) {
        m.getPersistentDataContainer().set(omur, PersistentDataType.INTEGER, v);
    }

    /** Ozel omru vanilla cubuguna olcekler; son kullanima kadar esya kirilmaz. */
    public static int cubuk(int kalan, int toplam, int vanilla) {
        if (kalan >= toplam) {
            return 0;
        }
        int d = (int) Math.ceil(vanilla * (1.0 - (double) kalan / toplam));
        return Math.max(1, Math.min(vanilla - 1, d));
    }
}
