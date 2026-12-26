package com.jestron.ozelesya.mobilya;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.blok.BlokDeposu;
import com.jestron.ozelesya.blok.BlokYardimci;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.icerik.MobilyaTanim;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Rotation;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Mobilya = gorunmez, sabit esya cercevesi (gorunum) + istege bagli bariyerler (carpisma).
 * Cerceve tick basina is yapmaz; model tum surumlerde ayni sekilde gorunur.
 */
public final class MobilyaYonetici {

    private final OzelEsya p;
    private final NamespacedKey kimlik;
    private final NamespacedKey donus;
    private final NamespacedKey hucreler;
    private final Material isikBlogu = Material.getMaterial("LIGHT");

    public MobilyaYonetici(OzelEsya p) {
        this.p = p;
        this.kimlik = new NamespacedKey(p, "mobilya");
        this.donus = new NamespacedKey(p, "donus");
        this.hucreler = new NamespacedKey(p, "hucreler");
    }

    public String id(Entity e) {
        return e instanceof ItemFrame ? e.getPersistentDataContainer().get(kimlik, PersistentDataType.STRING) : null;
    }

    // ------------------------------------------------------------------ koyma

    public boolean koy(Player o, EsyaTanim t, Block merkez, Block dayanak, BlockFace yuz, ItemStack el,
                       EquipmentSlot slot) {
        MobilyaTanim m = t.mobilya;
        boolean uygun = yuz == BlockFace.UP ? m.zemin : yuz == BlockFace.DOWN ? m.tavan : m.duvar;
        if (!uygun) {
            p.mesajlar().gonder(o, "mobilya.yer-uygun-degil");
            return false;
        }
        float yaw = o.getLocation().getYaw();
        if (yuz != BlockFace.UP && yuz != BlockFace.DOWN) {
            // Duvarda sirti duvara, onu disari bakar.
            yaw = yuz == BlockFace.SOUTH ? 180 : yuz == BlockFace.WEST ? 270 : yuz == BlockFace.NORTH ? 0 : 90;
        }
        int d = m.donusHesapla(yaw);

        List<Block> engel = new ArrayList<>();
        for (int[] x : m.engeller) {
            int[] w = MobilyaTanim.dondur(x, d);
            Block b = merkez.getRelative(w[0], w[1], w[2]);
            if (!yuklu(b) || b.getY() < Yansima.minYukseklik(b.getWorld()) || b.getY() >= b.getWorld().getMaxHeight()
                    || !p.blokYardimci().ustuneKonur(b) || p.blokYardimci().canliVar(b)) {
                p.mesajlar().gonder(o, "mobilya.yer-yok");
                return false;
            }
            if (!engel.contains(b)) {
                engel.add(b);
            }
        }
        if (cerceveBul(merkez) != null) {
            p.mesajlar().gonder(o, "mobilya.yer-yok");
            return false;
        }

        List<Block> hepsi = new ArrayList<>(engel);
        if (!hepsi.contains(merkez)) {
            hepsi.add(merkez);
        }
        List<BlockState> once = new ArrayList<>();
        for (Block b : hepsi) {
            once.add(b.getState());
        }
        for (Block b : engel) {
            b.setType(Material.BARRIER, false);
        }
        ItemFrame f = null;
        boolean tamam = false;
        try {
            // Her hucre ayri sorulur: mobilya komsu arsaya tasamaz.
            boolean izin = true;
            for (int i = 0; i < hepsi.size() && izin; i++) {
                izin = p.blokYardimci().koyabilir(o, hepsi.get(i), once.get(i), dayanak, el.clone(), slot);
            }
            if (izin) {
                // 1.16 dolu bloga cerceve koydurmaz: merkez bir an bosaltilir (ayni tick, oyuncu gormez).
                boolean bariyerli = engel.contains(merkez);
                if (bariyerli) {
                    once.get(hepsi.indexOf(merkez)).update(true, false);
                }
                f = dogur(merkez, t, d, hepsi, bariyerli);
                if (bariyerli) {
                    merkez.setType(Material.BARRIER, false);
                }
                tamam = f != null && f.isValid()
                        && (o.getGameMode() == GameMode.CREATIVE || p.dinleyici().eldenAzalt(o, slot, t.id));
            }
        } catch (RuntimeException e) {
            p.getLogger().log(Level.WARNING, "Mobilya konamadi: " + t.id, e);
            p.mesajlar().gonder(o, "mobilya.yer-yok");
        } finally {
            if (!tamam) {
                if (f != null) {
                    f.remove();
                }
                for (int i = 0; i < hepsi.size(); i++) {
                    if (hepsi.get(i).getType() == Material.BARRIER) {
                        once.get(i).update(true, false);
                    }
                }
            }
        }
        if (!tamam) {
            return false;
        }
        for (Block b : hepsi) {
            p.depo().koy(b, BlokDeposu.MOBILYA + (merkez.getX() - b.getX()) + "," + (merkez.getY() - b.getY()) + ","
                    + (merkez.getZ() - b.getZ()));
        }
        if (m.isik > 0 && isikBlogu != null && !engel.contains(merkez)) {
            merkez.setBlockData(Bukkit.createBlockData("minecraft:light[level=" + m.isik + "]"), true);
        }
        BlokYardimci.ses(merkez, m.koymaSesi);
        return true;
    }

    private static boolean yuklu(Block b) {
        return b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4);
    }

    private ItemFrame dogur(Block merkez, EsyaTanim t, int d, List<Block> hepsi, boolean bariyerli) {
        StringBuilder sb = new StringBuilder();
        for (Block b : hepsi) {
            sb.append(sb.length() == 0 ? "" : ";").append(b.getX() - merkez.getX()).append(',')
                    .append(b.getY() - merkez.getY()).append(',').append(b.getZ() - merkez.getZ());
        }
        final String h = sb.toString();
        return Yansima.dogur(merkez.getWorld(), merkez.getLocation(), ItemFrame.class, f -> {
            f.setFacingDirection(BlockFace.UP, true);
            f.setVisible(false);
            // Bariyer icindeki cerceveye vurulamaz: sabitlenir. Aciktaki sabitlenirse oyun vurma olayini
            // yollamaz ve mobilya sokulemez; onu MobilyaDinleyici korur.
            f.setFixed(bariyerli);
            f.setInvulnerable(bariyerli);
            f.setSilent(true);
            f.setItemDropChance(0f);
            f.setItem(p.fabrika().gosterim(t), false);
            f.setRotation(Rotation.values()[d]);
            PersistentDataContainer v = f.getPersistentDataContainer();
            v.set(kimlik, PersistentDataType.STRING, t.id);
            v.set(donus, PersistentDataType.INTEGER, d);
            v.set(hucreler, PersistentDataType.STRING, h);
        });
    }

    // ------------------------------------------------------------------ bulma

    public ItemFrame cerceveBul(Block merkez) {
        Location o = merkez.getLocation().add(0.5, 0.5, 0.5);
        for (Entity e : merkez.getWorld().getNearbyEntities(o, 0.6, 0.6, 0.6)) {
            if (id(e) != null && e.isValid() && merkezi((ItemFrame) e).equals(merkez)) {
                return (ItemFrame) e;
            }
        }
        return null;
    }

    static Block merkezi(ItemFrame f) {
        return f.getLocation().getBlock();
    }

    /** @return hucrenin bagli oldugu merkez blok ya da null */
    public Block merkez(Block hucre) {
        String k = p.depo().kayit(hucre);
        if (k == null || !k.startsWith(BlokDeposu.MOBILYA)) {
            return null;
        }
        String[] s = k.substring(BlokDeposu.MOBILYA.length()).split(",");
        return hucre.getRelative(Integer.parseInt(s[0]), Integer.parseInt(s[1]), Integer.parseInt(s[2]));
    }

    public ItemFrame hucredenBul(Block hucre) {
        Block m = merkez(hucre);
        return m == null || !yuklu(m) ? null : cerceveBul(m);
    }

    /** Varliklar henuz yuklenmediyse kesin konusulamaz. */
    private boolean kesin(Block hucre) {
        Block m = merkez(hucre);
        return m != null && yuklu(m) && Yansima.varliklarYuklu(m.getChunk());
    }

    /**
     * Cercevesi baska yolla silinmis (/kill, WorldEdit) mobilyanin artigini temizler.
     *
     * @return hucre artik bossa true
     */
    public boolean bayatsaSil(Block hucre) {
        if (merkez(hucre) == null) {
            return true;
        }
        if (!kesin(hucre) || hucredenBul(hucre) != null) {
            return false;
        }
        hucreTemizle(hucre);
        return true;
    }

    private void hucreTemizle(Block b) {
        p.depo().sil(b);
        if (b.getType() == Material.BARRIER || isikBlogu != null && b.getType() == isikBlogu) {
            b.setType(Material.AIR, true);
        }
    }

    public EsyaTanim tanim(ItemFrame f) {
        return p.icerik().esya(id(f));
    }

    /** Egilmeden sag tiklayinca bir sey yapan mobilya mi? */
    public boolean etkilesimli(Block b) {
        if (p.depo().bos() || merkez(b) == null) {
            return false;
        }
        ItemFrame f = hucredenBul(b);
        EsyaTanim t = f == null ? null : tanim(f);
        return t != null && (t.etkilesimler.containsKey(EsyaTanim.An.SAG_TIK)
                || t.mobilya != null && !Double.isNaN(t.mobilya.koltuk));
    }

    // ------------------------------------------------------------------ kirma

    /** @return kirildiysa true */
    public boolean kir(Player o, ItemFrame f) {
        if (!f.isValid() || o.getGameMode() == GameMode.ADVENTURE || o.getGameMode() == GameMode.SPECTATOR
                || p.ayarlar().mobilyaEgilerekKir && !o.isSneaking()) {
            return false;
        }
        Block m = merkezi(f);
        if (!p.blokYardimci().kirabilir(o, m) || !f.isValid()) {
            return false;
        }
        String id = id(f);
        kaldir(f);
        EsyaTanim t = p.icerik().esya(id);
        if (t != null) {
            BlokYardimci.ses(m, t.mobilya == null ? null : t.mobilya.kirmaSesi);
            if (o.getGameMode() != GameMode.CREATIVE) {
                m.getWorld().dropItemNaturally(m.getLocation(), p.fabrika().ver(t, 1));
            }
        }
        return true;
    }

    public void kaldir(ItemFrame f) {
        Block m = merkezi(f);
        String h = f.getPersistentDataContainer().get(hucreler, PersistentDataType.STRING);
        f.remove();
        p.koltuklar().bosalt(m);
        if (h == null) {
            return;
        }
        for (String s : h.split(";")) {
            String[] x = s.split(",");
            Block b = m.getRelative(Integer.parseInt(x[0]), Integer.parseInt(x[1]), Integer.parseInt(x[2]));
            if (m.equals(merkez(b))) {
                hucreTemizle(b);
            }
        }
    }

    public int donus(ItemFrame f) {
        Integer d = f.getPersistentDataContainer().get(donus, PersistentDataType.INTEGER);
        return d == null ? 0 : d;
    }
}
