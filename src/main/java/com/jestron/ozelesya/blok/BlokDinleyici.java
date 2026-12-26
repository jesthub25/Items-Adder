package com.jestron.ozelesya.blok;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.BlokTanim;
import com.jestron.ozelesya.icerik.EsyaTanim;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Ozel bloklarin yerlestirilmesi, kirilmasi ve korunmasi. */
public final class BlokDinleyici implements Listener {

    private final OzelEsya p;
    private BlockBreakEvent bekleyen;
    private boolean dusur;

    public BlokDinleyici(OzelEsya p) {
        this.p = p;
    }

    // ------------------------------------------------------------------ chunk kayitlari

    @EventHandler(priority = EventPriority.LOWEST)
    public void yuklendi(ChunkLoadEvent e) {
        p.depo().yukle(e.getChunk());
        if (e.isNewChunk()) {
            p.uretici().sirala(e.getChunk());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void bosaldi(ChunkUnloadEvent e) {
        p.depo().bosalt(e.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void dunyaBosaldi(WorldUnloadEvent e) {
        p.depo().dunyaBosalt(e.getWorld());
    }

    // ------------------------------------------------------------------ koyma

    @EventHandler(priority = EventPriority.HIGHEST)
    public void koy(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() == null) {
            return;
        }
        Player o = e.getPlayer();
        if (e.getHand() == EquipmentSlot.OFF_HAND && p.blokYardimci().azOnceKoydu(o)) {
            e.setCancelled(true);
            return;
        }
        if (e.useItemInHand() == Event.Result.DENY || o.getGameMode() == GameMode.SPECTATOR
                || o.getGameMode() == GameMode.ADVENTURE) {
            return;
        }
        ItemStack el = e.getItem();
        String id = p.fabrika().kimlik(el);
        EsyaTanim t = p.icerik().esya(id);
        if (t == null || t.blok == null && t.mobilya == null) {
            return;
        }
        Block tik = e.getClickedBlock();
        if (tik == null || !o.isSneaking() && (p.blokYardimci().acilir(tik.getType()) && p.depo().blokId(tik) == null
                || p.mobilyalar().etkilesimli(tik))) {
            return;
        }
        // Temel materyalin (kagit, kurek...) vanilla davranisi calismasin.
        e.setCancelled(true);
        if (!p.dinleyici().izinli(o, t)) {
            return;
        }
        Block h = p.blokYardimci().hedef(tik, e.getBlockFace());
        if (h == null) {
            return;
        }
        boolean oldu = t.blok != null ? blokKoy(o, t, h, tik, el, e.getHand())
                : p.mobilyalar().koy(o, t, h, tik, e.getBlockFace(), el, e.getHand());
        if (oldu) {
            p.blokYardimci().koyduIsaretle(o);
            if (e.getHand() == EquipmentSlot.OFF_HAND) {
                o.swingOffHand();
            } else {
                o.swingMainHand();
            }
        }
    }

    private boolean blokKoy(Player o, EsyaTanim t, Block h, Block dayanak, ItemStack el, EquipmentSlot slot) {
        if (p.blokYardimci().canliVar(h)) {
            return false;
        }
        BlockState once = h.getState();
        h.setBlockData(MantarDurum.veri(t.blok.kod), false);
        if (!p.blokYardimci().koyabilir(o, h, once, dayanak, el.clone(), slot)
                || h.getType() != MantarDurum.materyal(t.blok.kod)) {
            geriAl(h, once, t);
            return false;
        }
        if (o.getGameMode() != GameMode.CREATIVE && !p.dinleyici().eldenAzalt(o, slot, t.id)) {
            geriAl(h, once, t); // olay sirasinda esya elden gitti
            return false;
        }
        p.depo().yerlestir(h, t);
        BlokYardimci.ses(h, t.blok.koymaSesi);
        return true;
    }

    private static void geriAl(Block h, BlockState once, EsyaTanim t) {
        if (h.getType() == MantarDurum.materyal(t.blok.kod)) {
            once.update(true, false);
        }
    }

    /** Ozel kaydi olan konuma baska bir blok konduysa bayat kayit silinir. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void vanillaKondu(BlockPlaceEvent e) {
        if (p.blokYardimci().sahte() || p.depo().bos()) {
            return;
        }
        String k = p.depo().kayit(e.getBlock());
        if (k != null && k.startsWith(BlokDeposu.BLOK)) {
            p.depo().sil(e.getBlock());
        }
    }

    // ------------------------------------------------------------------ kirma

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void kirilacak(BlockBreakEvent e) {
        bekleyen = null;
        if (p.blokYardimci().sahte() || p.depo().bos()) {
            return;
        }
        Block b = e.getBlock();
        String id = p.depo().blokId(b);
        if (id == null) {
            return;
        }
        EsyaTanim t = p.icerik().esya(id);
        boolean yaratici = e.getPlayer().getGameMode() == GameMode.CREATIVE;
        if (t != null && t.blok != null && t.blok.sertlik > 0 && !yaratici && !p.kirma().bitiriliyor(b)) {
            e.setCancelled(true); // istemci erken kirdi; sure dolunca biz kiracagiz
            return;
        }
        bekleyen = e;
        dusur = e.isDropItems() && !yaratici;
        e.setDropItems(false);
        int xp = 0;
        if (dusur && t != null && t.blok != null) {
            ItemStack alet = e.getPlayer().getInventory().getItemInMainHand();
            if (KirmaHesabi.duser(t.blok, alet) && !(t.blok.ipeksi && KirmaHesabi.ipeksi(alet))) {
                xp = t.blok.xp.sec();
            }
        }
        e.setExpToDrop(xp);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void kirildi(BlockBreakEvent e) {
        if (bekleyen != e) {
            return;
        }
        bekleyen = null;
        if (e.isCancelled()) {
            return;
        }
        final Block b = e.getBlock();
        final String id = p.depo().blokId(b);
        if (id == null) {
            return;
        }
        final EsyaTanim t = p.icerik().esya(id);
        final List<ItemStack> esyalar = new ArrayList<>();
        ItemStack alet = e.getPlayer().getInventory().getItemInMainHand();
        if (dusur && t != null && t.blok != null && KirmaHesabi.duser(t.blok, alet)) {
            esyalar.addAll(dusenler(t, KirmaHesabi.servet(alet), t.blok.ipeksi && KirmaHesabi.ipeksi(alet)));
        }
        final Material gorunum = b.getType();
        // Bazi eklentiler bu olayi yalniz "kirabilir mi" diye sormak icin yollar ve blogu kirmaz.
        // Esya ancak blok gercekten yok olduysa duser; boylece kopyalama acigi olusmaz.
        Bukkit.getScheduler().runTask(p, () -> {
            String simdi = p.depo().kayit(b);
            boolean ayni = (BlokDeposu.BLOK + id).equals(simdi);
            if (ayni && b.getType() == gorunum) {
                return;
            }
            if (ayni) {
                p.depo().sil(b);
            }
            if (t != null && t.blok != null) {
                BlokYardimci.ses(b, t.blok.kirmaSesi);
            }
            for (ItemStack i : esyalar) {
                b.getWorld().dropItemNaturally(b.getLocation(), i);
            }
        });
    }

    List<ItemStack> dusenler(EsyaTanim t, int servet, boolean ipeksi) {
        List<ItemStack> r = new ArrayList<>();
        if (t.blok.dusenler == null || ipeksi) {
            r.add(p.fabrika().ver(t, 1));
            return r;
        }
        ThreadLocalRandom z = ThreadLocalRandom.current();
        for (BlokTanim.Dusen d : t.blok.dusenler) {
            if (d.sans < 100 && z.nextDouble(100) >= d.sans) {
                continue;
            }
            int n = d.adet.sec();
            if (d.servet && servet > 0) {
                n *= Math.max(0, z.nextInt(servet + 2) - 1) + 1; // vanilla cevher formulu
            }
            ItemStack ornek = p.esyaCoz(d.esya, 1);
            while (n > 0 && ornek != null) {
                ItemStack i = ornek.clone();
                i.setAmount(Math.min(n, Math.max(1, i.getMaxStackSize())));
                n -= i.getAmount();
                r.add(i);
            }
        }
        return r;
    }

    // ------------------------------------------------------------------ koruma

    @EventHandler(priority = EventPriority.HIGHEST)
    public void fizik(BlockPhysicsEvent e) {
        if (p.depo().bos() || !MantarDurum.mantarMi(e.getChangedType())) {
            return;
        }
        Block b = e.getBlock();
        String id = p.depo().blokId(b);
        if (id != null) {
            // Yanina ayni turden vanilla mantar kondugunda oyun yuzleri degistirir: ayni tick'te geri al.
            p.depo().duzelt(b, id);
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void piston(BlockPistonExtendEvent e) {
        if (ozelVar(e.getBlocks())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void piston(BlockPistonRetractEvent e) {
        if (ozelVar(e.getBlocks())) {
            e.setCancelled(true);
        }
    }

    private boolean ozelVar(List<Block> l) {
        if (!p.depo().bos()) {
            for (Block b : l) {
                if (p.depo().blokId(b) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void patlama(EntityExplodeEvent e) {
        patlat(e.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void patlama(BlockExplodeEvent e) {
        patlat(e.blockList());
    }

    private void patlat(List<Block> l) {
        if (p.depo().bos()) {
            return;
        }
        Iterator<Block> i = l.iterator();
        while (i.hasNext()) {
            Block b = i.next();
            String id = p.depo().blokId(b);
            if (id == null) {
                continue;
            }
            i.remove();
            EsyaTanim t = p.icerik().esya(id);
            if (t == null || t.blok == null || t.blok.patlamayaDayanikli) {
                continue; // icerigi gecici olarak silinmis blok da korunur
            }
            p.depo().sil(b);
            b.setType(Material.AIR, true);
            if (t.blok.alet == null || t.blok.aletSeviye == 0) {
                Location y = b.getLocation();
                for (ItemStack x : dusenler(t, 0, false)) {
                    b.getWorld().dropItemNaturally(y, x);
                }
            }
        }
    }

    /** Wither, enderman, ipekbocegi vb. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void varlikDegistirdi(EntityChangeBlockEvent e) {
        if (!p.depo().bos() && p.depo().blokId(e.getBlock()) != null) {
            e.setCancelled(true);
        }
    }
}
