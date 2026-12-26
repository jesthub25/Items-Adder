package com.jestron.ozelesya.mobilya;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.blok.BlokDeposu;
import com.jestron.ozelesya.esya.Etkilesim;
import com.jestron.ozelesya.icerik.EsyaTanim;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Mobilyaya vurma, sag tiklama ve koruma. */
public final class MobilyaDinleyici implements Listener {

    private final OzelEsya p;

    public MobilyaDinleyici(OzelEsya p) {
        this.p = p;
    }

    private void kullan(Player o, ItemFrame f) {
        EsyaTanim t = p.mobilyalar().tanim(f);
        if (t == null || t.mobilya == null) {
            return;
        }
        Etkilesim x = t.etkilesimler.get(EsyaTanim.An.SAG_TIK);
        if (x != null) {
            p.dinleyici().mobilyaCalistir(o, t, x);
        }
        if (!Double.isNaN(t.mobilya.koltuk)) {
            p.koltuklar().otur(o, MobilyaYonetici.merkezi(f), t.mobilya.koltuk, p.mobilyalar().donus(f));
        }
    }

    // ------------------------------------------------------------------ bariyer hucreleri

    @EventHandler(priority = EventPriority.HIGH)
    public void hucre(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || b.getType() != Material.BARRIER || p.depo().bos() || p.mobilyalar().merkez(b) == null) {
            return;
        }
        if (e.useInteractedBlock() == Event.Result.DENY) {
            return; // bolge korumasi engelledi
        }
        Player o = e.getPlayer();
        ItemFrame f = p.mobilyalar().hucredenBul(b);
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            e.setCancelled(true);
            if (f == null) {
                if (p.blokYardimci().kirabilir(o, b)) {
                    p.mobilyalar().bayatsaSil(b);
                }
            } else {
                p.mobilyalar().kir(o, f);
            }
        } else if (e.getAction() == Action.RIGHT_CLICK_BLOCK && !o.isSneaking() && p.mobilyalar().etkilesimli(b)) {
            e.setCancelled(true);
            if (f != null && e.getHand() == EquipmentSlot.HAND) {
                kullan(o, f);
            }
        }
    }

    /** Yaratici modda bariyer dogrudan kirilir. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void hucreKirma(BlockBreakEvent e) {
        if (p.blokYardimci().sahte() || p.depo().bos() || p.mobilyalar().merkez(e.getBlock()) == null) {
            return;
        }
        ItemFrame f = p.mobilyalar().hucredenBul(e.getBlock());
        if (f == null) {
            return;
        }
        if (e.getBlock().getType() != Material.BARRIER) {
            return; // hucreye sonradan baska yolla konmus blok
        }
        e.setCancelled(true);
        p.mobilyalar().kir(e.getPlayer(), f);
    }

    /** Bariyersiz mobilyanin icine blok konmasin. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void hucreyeKoyma(BlockPlaceEvent e) {
        if (p.blokYardimci().sahte() || p.depo().bos()) {
            return;
        }
        String k = p.depo().kayit(e.getBlock());
        if (k == null || !k.startsWith(BlokDeposu.MOBILYA)) {
            return;
        }
        if (p.mobilyalar().hucredenBul(e.getBlock()) != null) {
            e.setCancelled(true);
        } else {
            p.depo().sil(e.getBlock());
        }
    }

    // ------------------------------------------------------------------ cerceve

    @EventHandler(priority = EventPriority.LOWEST)
    public void sagTik(PlayerInteractEntityEvent e) {
        if (p.mobilyalar().id(e.getRightClicked()) == null) {
            return;
        }
        boolean engelli = e.isCancelled();
        e.setCancelled(true); // cerceve donmesin, esyasi degismesin
        if (!engelli && e.getHand() == EquipmentSlot.HAND) {
            kullan(e.getPlayer(), (ItemFrame) e.getRightClicked());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void hasar(EntityDamageEvent e) {
        Entity v = e.getEntity();
        if (p.mobilyalar().id(v) == null) {
            return;
        }
        e.setCancelled(true);
        if (e instanceof EntityDamageByEntityEvent && ((EntityDamageByEntityEvent) e).getDamager() instanceof Player) {
            sonrakiTick((Player) ((EntityDamageByEntityEvent) e).getDamager(), (ItemFrame) v);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void asiliKirilma(HangingBreakEvent e) {
        if (p.mobilyalar().id(e.getEntity()) == null) {
            return;
        }
        e.setCancelled(true);
        if (e instanceof org.bukkit.event.hanging.HangingBreakByEntityEvent) {
            Entity k = ((org.bukkit.event.hanging.HangingBreakByEntityEvent) e).getRemover();
            if (k instanceof Player) {
                sonrakiTick((Player) k, (ItemFrame) e.getEntity());
            }
        }
    }

    /** Varligi kendi hasar olayi icinde silmek guvenli degil. */
    private void sonrakiTick(Player o, ItemFrame f) {
        Bukkit.getScheduler().runTask(p, () -> {
            if (o.isOnline()) {
                p.mobilyalar().kir(o, f);
            }
        });
    }

    @EventHandler
    public void cikis(PlayerQuitEvent e) {
        p.koltuklar().cikis(e.getPlayer());
    }
}
