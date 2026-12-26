package com.jestron.ozelesya.blok;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * "sertlik" verilen bloklarin kazma suresi. Oyuncu kazarken kisa sureli kazma yorgunlugu ile istemcinin kendi
 * kirmasi durdurulur, sure sunucuda sayilir. Kimse kazmiyorken hicbir gorev calismaz.
 */
public final class Kirma implements Listener {

    private static final int YORGUNLUK = 4;
    private static final int EFEKT_TICK = 30;

    private static final class Kazi {
        final Player oyuncu;
        final Block blok;
        final String id;
        final int animasyonId;
        double ilerleme;
        int hareketsiz;
        int asama = -1;

        Kazi(Player oyuncu, Block blok, String id) {
            this.oyuncu = oyuncu;
            this.blok = blok;
            this.id = id;
            this.animasyonId = -1_000_000 - oyuncu.getEntityId();
        }
    }

    private final OzelEsya p;
    private final Map<UUID, Kazi> kazilar = new HashMap<>();
    private final PotionEffectType yorgunluk = Yansima.iksir("SLOW_DIGGING", "MINING_FATIGUE");
    private BukkitTask gorev;
    private Block bitirilen;

    public Kirma(OzelEsya p) {
        this.p = p;
    }

    /** Bu kirma olayi sureyi doldurmus bir kazidan mi geliyor? */
    boolean bitiriliyor(Block b) {
        return b.equals(bitirilen);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void basla(BlockDamageEvent e) {
        Player o = e.getPlayer();
        Kazi eski = kazilar.get(o.getUniqueId());
        if (eski != null && eski.blok.equals(e.getBlock())) {
            eski.hareketsiz = 0;
            return;
        }
        if (eski != null) {
            bitir(eski);
            kazilar.remove(o.getUniqueId());
        }
        if (o.getGameMode() != GameMode.SURVIVAL || !MantarDurum.mantarMi(e.getBlock().getType())) {
            return;
        }
        EsyaTanim t = p.depo().tanim(e.getBlock());
        if (t == null || t.blok == null || t.blok.sertlik <= 0) {
            return;
        }
        kazilar.put(o.getUniqueId(), new Kazi(o, e.getBlock(), t.id));
        yor(o);
        if (gorev == null) {
            gorev = Bukkit.getScheduler().runTaskTimer(p, this::tick, 1, 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void salla(PlayerAnimationEvent e) {
        if (!kazilar.isEmpty()) {
            Kazi k = kazilar.get(e.getPlayer().getUniqueId());
            if (k != null) {
                k.hareketsiz = 0;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void elDegisti(PlayerItemHeldEvent e) {
        birak(e.getPlayer());
    }

    @EventHandler
    public void cikis(PlayerQuitEvent e) {
        birak(e.getPlayer());
        p.blokYardimci().unut(e.getPlayer());
    }

    private void birak(Player o) {
        Kazi k = kazilar.remove(o.getUniqueId());
        if (k != null) {
            bitir(k);
        }
    }

    private void yor(Player o) {
        if (yorgunluk == null) {
            return;
        }
        PotionEffect v = o.getPotionEffect(yorgunluk);
        if (v == null || v.getAmplifier() == YORGUNLUK && v.getDuration() < EFEKT_TICK / 2) {
            o.addPotionEffect(new PotionEffect(yorgunluk, EFEKT_TICK, YORGUNLUK, false, false, false));
        }
    }

    private void bitir(Kazi k) {
        if (k.oyuncu.isOnline()) {
            PotionEffect v = yorgunluk == null ? null : k.oyuncu.getPotionEffect(yorgunluk);
            if (v != null && v.getAmplifier() == YORGUNLUK && v.getDuration() <= EFEKT_TICK) {
                k.oyuncu.removePotionEffect(yorgunluk);
            }
        }
        animasyon(k, 0);
    }

    private void animasyon(Kazi k, double oran) {
        int a = oran <= 0 ? -1 : (int) Math.min(9, oran * 10);
        if (a == k.asama || !p.ayarlar().kirmaAnimasyonu) {
            return;
        }
        k.asama = a;
        Location l = k.blok.getLocation();
        for (Player o : k.blok.getWorld().getPlayers()) {
            if (o.getLocation().distanceSquared(l) < 1024) {
                Yansima.kirmaAnimasyonu(o, l, oran <= 0 ? 0f : (float) Math.min(1, oran), k.animasyonId);
            }
        }
    }

    private void tick() {
        // Kirma olayi baska eklentilerde oyuncuyu isinlayabilir/atabilir: once topla, sonra kir.
        java.util.List<Kazi> biten = null;
        Iterator<Kazi> i = kazilar.values().iterator();
        while (i.hasNext()) {
            Kazi k = i.next();
            Player o = k.oyuncu;
            EsyaTanim t = p.icerik().esya(k.id);
            if (!o.isOnline() || o.isDead() || o.getGameMode() != GameMode.SURVIVAL || ++k.hareketsiz > 8 || t == null
                    || t.blok == null || !o.getWorld().equals(k.blok.getWorld())
                    || o.getEyeLocation().distanceSquared(k.blok.getLocation().add(0.5, 0.5, 0.5)) > 64
                    || !k.id.equals(p.depo().blokId(k.blok))) {
                i.remove();
                bitir(k);
                continue;
            }
            k.ilerleme += 1.0 / KirmaHesabi.sure(t, o);
            if (k.ilerleme >= 0.99999) {
                i.remove();
                bitir(k);
                if (biten == null) {
                    biten = new java.util.ArrayList<>(2);
                }
                biten.add(k);
                continue;
            }
            animasyon(k, k.ilerleme);
            yor(o);
        }
        if (biten != null) {
            for (Kazi k : biten) {
                kir(k);
            }
        }
        if (kazilar.isEmpty() && gorev != null) {
            gorev.cancel();
            gorev = null;
        }
    }

    private void kir(Kazi k) {
        Block b = k.blok;
        if (!k.id.equals(p.depo().blokId(b))) {
            return;
        }
        BlockBreakEvent e = new BlockBreakEvent(b, k.oyuncu);
        bitirilen = b;
        try {
            Bukkit.getPluginManager().callEvent(e);
        } finally {
            bitirilen = null;
        }
        if (e.isCancelled()) {
            return;
        }
        if (MantarDurum.mantarMi(b.getType())) {
            b.setType(Material.AIR, true);
        }
        if (e.getExpToDrop() > 0) {
            final int xp = e.getExpToDrop();
            b.getWorld().spawn(b.getLocation().add(0.5, 0.5, 0.5), org.bukkit.entity.ExperienceOrb.class)
                    .setExperience(xp);
        }
        asindir(k.oyuncu);
    }

    /** Aletin bir kullanimlik asinmasi (kirilmazlik buyusu ve diger eklentilerle uyumlu). */
    private void asindir(Player o) {
        ItemStack i = o.getInventory().getItemInMainHand();
        int en = i.getType().getMaxDurability();
        if (en <= 0) {
            return;
        }
        ItemMeta m = i.getItemMeta();
        if (!(m instanceof Damageable) || m.isUnbreakable()) {
            return;
        }
        int kir = KirmaHesabi.buyu(i, Enchantment.getByKey(NamespacedKey.minecraft("unbreaking")));
        if (kir > 0 && ThreadLocalRandom.current().nextInt(kir + 1) > 0) {
            return;
        }
        PlayerItemDamageEvent e = new PlayerItemDamageEvent(o, i, 1);
        Bukkit.getPluginManager().callEvent(e);
        if (e.isCancelled()) {
            o.getInventory().setItemInMainHand(e.getItem());
            return;
        }
        i = e.getItem();
        m = i.getItemMeta();
        int d = ((Damageable) m).getDamage() + e.getDamage();
        if (d >= en) {
            o.getInventory().setItemInMainHand(null);
            o.getWorld().playSound(o.getLocation(), "entity.item.break", 1f, 1f);
        } else {
            ((Damageable) m).setDamage(d);
            i.setItemMeta(m);
            o.getInventory().setItemInMainHand(i);
        }
    }

    public void kapat() {
        for (Kazi k : kazilar.values()) {
            bitir(k);
        }
        kazilar.clear();
        if (gorev != null) {
            gorev.cancel();
            gorev = null;
        }
    }
}
