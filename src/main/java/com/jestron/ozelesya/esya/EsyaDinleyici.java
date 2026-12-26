package com.jestron.ozelesya.esya;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EsyaTanim;
import org.bukkit.GameMode;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerItemMendEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Ozel esyalarin kullanimi, dayanikliligi ve vanilla sistemlerde kotuye kullaniminin engellenmesi. */
public final class EsyaDinleyici implements Listener {

    private final OzelEsya p;
    private final Map<UUID, Map<String, Long>> beklemeler = new HashMap<>();

    public EsyaDinleyici(OzelEsya p) {
        this.p = p;
    }

    private EsyaTanim tanim(ItemStack i) {
        String id = p.fabrika().kimlik(i);
        return id == null ? null : p.icerik().esya(id);
    }

    // ------------------------------------------------------------------ kullanim

    @EventHandler(priority = EventPriority.HIGH)
    public void etkilesim(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (e.getHand() != EquipmentSlot.HAND || a == Action.PHYSICAL || e.useItemInHand() == Event.Result.DENY) {
            return;
        }
        EsyaTanim t = tanim(e.getItem());
        if (t == null || t.blok != null || t.mobilya != null) {
            return;
        }
        boolean sag = a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK;
        if (sag && a == Action.RIGHT_CLICK_BLOCK && !e.getPlayer().isSneaking()
                && p.blokYardimci().acilir(e.getClickedBlock().getType())) {
            return; // sandik, kapi vb. acilirken esya kullanilmaz
        }
        calistir(e.getPlayer(), t, sag ? EsyaTanim.An.SAG_TIK : EsyaTanim.An.SOL_TIK);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void vurus(EntityDamageByEntityEvent e) {
        if (p.yetenekler().vuruyor()) {
            p.yetenekler().hasarGecti();
            return; // yetenegin kendi hasari yeni yetenek tetiklemez
        }
        if (e.getDamager() instanceof Player && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            Player o = (Player) e.getDamager();
            EsyaTanim t = tanim(o.getInventory().getItemInMainHand());
            if (t != null) {
                vurusYap(o, t, e.getEntity());
            }
        }
    }

    private void vurusYap(Player o, EsyaTanim t, Entity h) {
        Etkilesim x = t.etkilesimler.get(EsyaTanim.An.VURUS);
        // Bekleme suresince sessizdir: her vurusta mesaj cikmaz, sans atilmaz.
        if (x == null || suruyor(o, t, EsyaTanim.An.VURUS)
                || x.sans < 100 && ThreadLocalRandom.current().nextDouble(100) >= x.sans) {
            return;
        }
        if (x.yetenek != null && (!(h instanceof LivingEntity) || h instanceof ArmorStand)) {
            return;
        }
        if (t.izin != null && !t.izin.isEmpty() && !o.hasPermission(t.izin)) {
            return;
        }
        if (calistir(o, t, EsyaTanim.An.VURUS) && x.yetenek != null) {
            p.yetenekler().baslat(x.yetenek, x.hasar, o, (LivingEntity) h);
        }
    }

    private boolean suruyor(Player o, EsyaTanim t, EsyaTanim.An an) {
        Map<String, Long> m = beklemeler.get(o.getUniqueId());
        Long son = m == null ? null : m.get(t.id + '#' + an);
        return son != null && son > System.currentTimeMillis();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void yeme(PlayerItemConsumeEvent e) {
        EsyaTanim t = tanim(e.getItem());
        if (t == null) {
            return;
        }
        if (!izinli(e.getPlayer(), t)) {
            e.setCancelled(true);
            return;
        }
        Etkilesim x = t.etkilesimler.get(EsyaTanim.An.YEME);
        if (x == null) {
            return;
        }
        if (beklemede(e.getPlayer(), t, EsyaTanim.An.YEME, x)) {
            e.setCancelled(true);
            return;
        }
        eylemler(e.getPlayer(), t, x);
    }

    public boolean izinli(Player o, EsyaTanim t) {
        if (t.izin == null || t.izin.isEmpty() || o.hasPermission(t.izin)) {
            return true;
        }
        p.mesajlar().gonder(o, "esya.izin-yok");
        return false;
    }

    /** @return calistiysa true */
    private boolean calistir(Player o, EsyaTanim t, EsyaTanim.An an) {
        Etkilesim x = t.etkilesimler.get(an);
        if (x == null || o.getGameMode() == GameMode.SPECTATOR || !izinli(o, t) || beklemede(o, t, an, x)) {
            return false;
        }
        if (x.tuket && o.getGameMode() != GameMode.CREATIVE && !eldenAzalt(o, EquipmentSlot.HAND, t.id)) {
            return false;
        }
        eylemler(o, t, x);
        return true;
    }

    public void mobilyaCalistir(Player o, EsyaTanim t, Etkilesim x) {
        if (izinli(o, t) && !beklemede(o, t, EsyaTanim.An.SAG_TIK, x)) {
            eylemler(o, t, x);
        }
    }

    private void eylemler(Player o, EsyaTanim t, Etkilesim x) {
        for (Eylem y : x.eylemler) {
            try {
                y.calistir(o);
            } catch (RuntimeException h) {
                p.getLogger().warning(t.id + " eylemi calismadi: " + h);
            }
        }
    }

    /** Suruyorsa oyuncuya kalani gosterir; surmuyorsa yeni beklemeyi baslatir. */
    private boolean beklemede(Player o, EsyaTanim t, EsyaTanim.An an, Etkilesim x) {
        if (x.beklemeMs <= 0) {
            return false;
        }
        long simdi = System.currentTimeMillis();
        Map<String, Long> m = beklemeler.computeIfAbsent(o.getUniqueId(), k -> new HashMap<>());
        String k = t.id + '#' + an;
        Long son = m.get(k);
        if (son != null && son > simdi) {
            String b = p.mesajlar().al("esya.beklemede", "sure",
                    String.format(java.util.Locale.ROOT, "%.1f", (son - simdi) / 1000.0));
            if (!b.isEmpty()) {
                Eylem.bar(o, b);
            }
            return true;
        }
        m.put(k, simdi + x.beklemeMs);
        return false;
    }

    /** Eldeki esya hala beklenen esyaysa bir eksiltir. */
    public boolean eldenAzalt(Player o, EquipmentSlot el, String id) {
        ItemStack i = el == EquipmentSlot.OFF_HAND ? o.getInventory().getItemInOffHand()
                : o.getInventory().getItemInMainHand();
        if (!id.equals(p.fabrika().kimlik(i))) {
            return false;
        }
        ItemStack y = i.clone();
        y.setAmount(i.getAmount() - 1);
        if (y.getAmount() <= 0) {
            y = null;
        }
        if (el == EquipmentSlot.OFF_HAND) {
            o.getInventory().setItemInOffHand(y);
        } else {
            o.getInventory().setItemInMainHand(y);
        }
        return true;
    }

    /** Bekleme oyuncu cikinca silinmez (cik-gir ile sifirlanmasin); yalniz bitmis olanlar temizlenir. */
    @EventHandler
    public void cikis(PlayerQuitEvent e) {
        final long simdi = System.currentTimeMillis();
        beklemeler.values().removeIf(m -> {
            m.values().removeIf(v -> v <= simdi);
            return m.isEmpty();
        });
    }

    // ------------------------------------------------------------------ dayaniklilik

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void asinma(PlayerItemDamageEvent e) {
        EsyaTanim t = tanim(e.getItem());
        if (t == null || t.dayaniklilik <= 0) {
            return;
        }
        ItemStack i = e.getItem();
        ItemMeta m = i.getItemMeta();
        if (!(m instanceof Damageable)) {
            return;
        }
        int kalan = p.fabrika().kalan(m, t) - e.getDamage();
        int vanilla = i.getType().getMaxDurability();
        if (kalan <= 0) {
            e.setDamage(vanilla + 1); // vanilla kirilma: ses, istatistik ve diger eklentiler calissin
            return;
        }
        p.fabrika().kalanYaz(m, kalan);
        ((Damageable) m).setDamage(EsyaFabrikasi.cubuk(kalan, t.dayaniklilik, vanilla));
        i.setItemMeta(m);
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onarimBuyusu(PlayerItemMendEvent e) {
        EsyaTanim t = tanim(e.getItem());
        if (t == null || t.dayaniklilik <= 0) {
            return;
        }
        ItemStack i = e.getItem();
        ItemMeta m = i.getItemMeta();
        // Vanilla cubuktan bu olaydan sonra ayni miktari duser; ozel omur orantili artar.
        int vanilla = Math.max(1, i.getType().getMaxDurability());
        long ek = Math.max(1, Math.round((double) e.getRepairAmount() * t.dayaniklilik / vanilla));
        p.fabrika().kalanYaz(m, (int) Math.min(t.dayaniklilik, p.fabrika().kalan(m, t) + ek));
        i.setItemMeta(m);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void ors(PrepareAnvilEvent e) {
        ItemStack a = e.getInventory().getItem(0);
        ItemStack b = e.getInventory().getItem(1);
        String ia = p.fabrika().kimlik(a);
        String ib = p.fabrika().kimlik(b);
        if (ia == null && ib == null) {
            return;
        }
        // Ozel esya ile vanilla esya (ya da iki farkli ozel esya) birlestirilemez; ayni tur, kitap ve onarim serbest.
        if (ib != null && !ib.equals(ia) || ib == null && b != null && a != null && b.getType() == a.getType()) {
            e.setResult(null);
            return;
        }
        ItemStack s = e.getResult();
        EsyaTanim t = tanim(s);
        if (t == null || t.dayaniklilik <= 0 || s == null) {
            return;
        }
        ItemMeta m = s.getItemMeta();
        ItemMeta once = a == null ? null : a.getItemMeta();
        if (m instanceof Damageable && once instanceof Damageable) {
            int d = ((Damageable) m).getDamage();
            if (d < ((Damageable) once).getDamage()) {
                int vanilla = Math.max(1, s.getType().getMaxDurability());
                int k = (int) Math.round(t.dayaniklilik * (1.0 - (double) d / vanilla));
                p.fabrika().kalanYaz(m, Math.max(p.fabrika().kalan(m, t), Math.min(t.dayaniklilik, k)));
                s.setItemMeta(m);
                e.setResult(s);
            }
        }
    }

    // ------------------------------------------------------------------ vanilla sistemlerin korunmasi

    /** Temel materyali blok olan ozel esya vanilla blok olarak konamaz (tohum, kizil tas tozu, ip...). */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void koyma(BlockPlaceEvent e) {
        if (!p.blokYardimci().sahte() && p.fabrika().kimlik(e.getItemInHand()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void yakit(FurnaceBurnEvent e) {
        String id = p.fabrika().kimlik(e.getFuel());
        if (id != null && !vanillaSerbest(id)) {
            e.setCancelled(true);
        }
    }

    public boolean vanillaSerbest(String id) {
        EsyaTanim t = p.icerik().esya(id);
        return t != null && t.vanillaTarif;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void envanter(InventoryClickEvent e) {
        InventoryType tur = e.getInventory().getType();
        if (e.getRawSlot() != 2 || tur != InventoryType.MERCHANT && tur != InventoryType.GRINDSTONE) {
            return;
        }
        Inventory v = e.getInventory();
        String a = p.fabrika().kimlik(v.getItem(0));
        String b = p.fabrika().kimlik(v.getItem(1));
        if (a == null && b == null) {
            return;
        }
        if (tur == InventoryType.GRINDSTONE) {
            // Parlaklik icin eklenen buyu XP'ye cevrilemez; iki esya birlestirilip kimlik kaybedilemez.
            boolean parlak = false;
            for (String id : new String[]{a, b}) {
                EsyaTanim t = p.icerik().esya(id);
                parlak |= t != null && t.parlak && t.buyuler.isEmpty();
            }
            if (parlak || v.getItem(0) != null && v.getItem(1) != null && (a == null || !a.equals(b))) {
                e.setCancelled(true);
            }
            return;
        }
        // Koylu, gorunuste ayni materyal olan ozel esyayi vanilla malzeme sayabilir.
        MerchantRecipe r = v instanceof MerchantInventory ? ((MerchantInventory) v).getSelectedRecipe() : null;
        if (r != null) {
            for (ItemStack i : r.getIngredients()) {
                String id = p.fabrika().kimlik(i);
                if (id != null && (id.equals(a) || id.equals(b))) {
                    return; // ticaret zaten ozel esya istiyor
                }
            }
        }
        if (a != null && !vanillaSerbest(a) || b != null && !vanillaSerbest(b)) {
            e.setCancelled(true);
        }
    }
}
