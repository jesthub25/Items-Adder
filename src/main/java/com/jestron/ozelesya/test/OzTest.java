package com.jestron.ozelesya.test;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.blok.MantarDurum;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.util.Dosya;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.ItemFrame;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;

/**
 * Gercek sunucuda kendini sinar: {@code -Dozelesya.selftest=true}. Normal calismada hic yuklenmez.
 * Yalniz bos test sunucusunda kullanin; dogus noktasina gecici blok koyar.
 */
public final class OzTest {

    private final OzelEsya p;
    private int hata;

    public OzTest(OzelEsya p) {
        this.p = p;
    }

    private void bak(boolean dogru, String ad) {
        p.getLogger().info("SELFTEST " + (dogru ? "+ " : "HATA ") + ad);
        hata += dogru ? 0 : 1;
    }

    public void basla() {
        Bukkit.getScheduler().runTaskLater(p, () -> {
            try {
                esya();
                if (p.depo() != null) {
                    blok();
                    mobilya();
                } else {
                    p.getLogger().info("SELFTEST blok ve mobilya bu surumde kapali");
                }
                paket();
            } catch (Throwable t) {
                hata++;
                p.getLogger().log(java.util.logging.Level.SEVERE, "SELFTEST istisna", t);
                bitir();
            }
        }, 100);
    }

    private void esya() {
        bak(!p.icerik().esyalar.isEmpty(), "icerik yuklendi");
        bak(p.depo() == null || p.icerik().rapor.hatalar.isEmpty(), "icerik hatasiz " + p.icerik().rapor.hatalar);
        for (EsyaTanim t : p.icerik().hepsi()) {
            ItemStack i = p.fabrika().ver(t, 1);
            bak(t.id.equals(p.fabrika().kimlik(i)) && i.getItemMeta().hasCustomModelData()
                    && i.getItemMeta().getCustomModelData() == t.modelNo, "esya " + t.id);
        }
        EsyaTanim kilic = p.icerik().esya("ornek:yakut_kilici");
        if (kilic != null) {
            ItemStack i = p.fabrika().ver(kilic, 1);
            bak(i.getItemMeta().hasAttributeModifiers() && i.getItemMeta().getAttributeModifiers().size() == 2, "nitelikler");
            bak(!Bukkit.getRecipesFor(i).isEmpty(), "kilic tarifi kayitli");
        }
        bak(p.fabrika().kimlik(new ItemStack(Material.PAPER)) == null, "vanilla kagit ozel degil");
    }

    private EsyaTanim bul(boolean blok) {
        for (EsyaTanim t : p.icerik().hepsi()) {
            if (blok ? t.blok != null : t.mobilya != null) {
                return t;
            }
        }
        throw new IllegalStateException("ornek icerik eksik");
    }

    private void blok() {
        World w = Bukkit.getWorlds().get(0);
        Location s = w.getSpawnLocation();
        w.getChunkAt(s);
        Block b = w.getBlockAt(s.getBlockX(), Math.min(w.getMaxHeight() - 20, s.getBlockY() + 30), s.getBlockZ());
        EsyaTanim t = bul(true);
        for (int kod : MantarDurum.kullanilabilir()) {
            MultipleFacing f = (MultipleFacing) MantarDurum.veri(kod);
            boolean ayni = f.getMaterial() == MantarDurum.materyal(kod);
            for (int i = 0; i < 6; i++) {
                ayni &= f.hasFace(BlockFace.valueOf(MantarDurum.YUZLER[i].toUpperCase(java.util.Locale.ROOT)))
                        == ((kod & (1 << i)) != 0);
            }
            if (!ayni) {
                bak(false, "durum " + kod);
            }
        }
        p.depo().yerlestir(b, t);
        bak(t.id.equals(p.depo().blokId(b)), "blok kaydi");
        // Komsuya ayni turden vanilla mantar: gorunum ayni tick'te korunmali.
        for (BlockFace y : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.EAST}) {
            b.getRelative(y).setType(b.getType(), true);
        }
        bak(b.getBlockData().equals(MantarDurum.veri(t.blok.kod)), "komsu guncellemesi durumu bozmadi");
        bak(p.depo().blokId(b.getRelative(BlockFace.UP)) == null, "vanilla mantar ozel degil");
        for (BlockFace y : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.EAST}) {
            b.getRelative(y).setType(Material.AIR, true);
        }
        bak(b.getBlockData().equals(MantarDurum.veri(t.blok.kod)), "komsu silinince durum bozulmadi");
        p.depo().bosalt(b.getChunk());
        p.depo().yukle(b.getChunk());
        bak(t.id.equals(p.depo().blokId(b)), "chunk verisinden geri okundu");
        w.createExplosion(b.getLocation().add(0.5, 1.5, 0.5), 4f, false, true);
        bak(p.depo().blokId(b) == null && b.getType() == Material.AIR, "patlama blogu ve kaydini sildi");
        b.setType(Material.AIR, false);
        p.depo().yerlestir(b, t);
        b.setType(Material.STONE, false);
        bak(p.depo().blokId(b) == null && p.depo().kayit(b) == null, "bayat kayit temizlendi");
        b.setType(Material.AIR, false);
    }

    private void mobilya() {
        World w = Bukkit.getWorlds().get(0);
        Location s = w.getSpawnLocation();
        Block b = w.getBlockAt(s.getBlockX() + 2, Math.min(w.getMaxHeight() - 20, s.getBlockY() + 30), s.getBlockZ());
        b.getRelative(BlockFace.DOWN).setType(Material.STONE, false);
        ItemFrame f = Yansima.dogur(w, b.getLocation(), ItemFrame.class, x -> {
            x.setFacingDirection(BlockFace.UP, true);
            x.setVisible(false);
            x.setItem(p.fabrika().gosterim(bul(false)), false);
        });
        bak(f != null && f.isValid() && f.getFacing() == BlockFace.UP && !f.isVisible()
                && f.getLocation().getBlock().equals(b), "cerceve");
        if (f != null) {
            f.remove();
        }
        ArmorStand a = Yansima.dogur(w, b.getLocation().add(0.5, 0, 0.5), ArmorStand.class, x -> {
            x.setMarker(true);
            x.setPersistent(false);
        });
        bak(a != null && a.isValid() && !a.isPersistent(), "koltuk");
        if (a != null) {
            a.remove();
        }
        b.getRelative(BlockFace.DOWN).setType(Material.AIR, false);
    }

    private void paket() {
        bak(p.paket().sonuc() != null, "paket uretildi");
        if (p.paket().sonuc() == null) {
            bitir();
            return;
        }
        bak(p.paket().sonuc().rapor.hatalar.isEmpty(), "paket hatasiz " + p.paket().sonuc().rapor.hatalar);
        final String sha = p.paket().sha1();
        final int port = p.ayarlar().port;
        final byte[] beklenen = p.paket().sonuc().sha1;
        Bukkit.getScheduler().runTaskAsynchronously(p, () -> {
            String sonuc;
            boolean tamam = false;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/" + sha + ".zip")
                        .openConnection();
                c.setConnectTimeout(5000);
                c.setReadTimeout(10000);
                try (InputStream in = c.getInputStream()) {
                    tamam = Arrays.equals(Dosya.sha1(Dosya.oku(in)), beklenen);
                }
                sonuc = "indirildi";
            } catch (IOException e) {
                sonuc = e.toString();
            }
            final boolean t = tamam;
            final String m = sonuc;
            Bukkit.getScheduler().runTask(p, () -> {
                bak(t, "paket HTTP uzerinden " + m);
                bitir();
            });
        });
    }

    private void bitir() {
        p.getLogger().info(hata == 0 ? "OZELESYA-SELFTEST: OK" : "OZELESYA-SELFTEST: HATA " + hata);
        if (Boolean.getBoolean("ozelesya.selftest.shutdown")) {
            Bukkit.shutdown();
        }
    }
}
