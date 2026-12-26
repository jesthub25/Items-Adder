package com.jestron.ozelesya.blok;

import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.OzelEsya;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.persistence.PersistentDataType;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ozel blok ve mobilya konumlarinin tek dogru kaynagi. Blogun gorunusu degil bu kayit belirleyicidir:
 * vanilla mantar bloklari asla ozel sayilmaz (esya kopyalama acigi olusmaz).
 * Her degisiklik aninda chunk verisine yazilir; cokmede blok ile kaydi ayni anda kaydedilmis olur.
 */
public final class BlokDeposu {

    /** Kayit on ekleri */
    public static final String BLOK = "b:";
    public static final String MOBILYA = "m:";

    private final OzelEsya p;
    private final NamespacedKey anahtar;
    private final NamespacedKey bozuk;
    private final Map<UUID, Map<Long, ChunkIndeks>> dunyalar = new HashMap<>();
    private int toplam;

    public BlokDeposu(OzelEsya p) {
        this.p = p;
        this.anahtar = new NamespacedKey(p, "bloklar");
        this.bozuk = new NamespacedKey(p, "bloklar_bozuk");
    }

    /** Chunk verisi 1.16.3'te geldi. */
    public static boolean desteklenir() {
        return PersistentDataHolder.class.isAssignableFrom(Chunk.class);
    }

    private static long ck(int cx, int cz) {
        return (long) cx << 32 | cz & 0xffffffffL;
    }

    public boolean bos() {
        return toplam == 0;
    }

    public int toplam() {
        return toplam;
    }

    public void hepsiniYukle() {
        for (World w : Bukkit.getWorlds()) {
            for (Chunk c : w.getLoadedChunks()) {
                yukle(c);
            }
        }
    }

    public void yukle(Chunk c) {
        byte[] v = ((PersistentDataHolder) c).getPersistentDataContainer().get(anahtar, PersistentDataType.BYTE_ARRAY);
        if (v == null) {
            return;
        }
        ChunkIndeks i;
        try {
            i = ChunkIndeks.oku(v);
        } catch (IOException e) {
            // Sonraki bir yazim ustune gelmesin diye bozuk veri ayri anahtarda saklanir.
            ((PersistentDataHolder) c).getPersistentDataContainer().set(bozuk, PersistentDataType.BYTE_ARRAY, v);
            p.getLogger().warning("Chunk kaydi okunamadi (" + c.getWorld().getName() + " " + c.getX() + "," + c.getZ()
                    + "): " + e.getMessage() + ". Veri yedeklendi.");
            return;
        }
        if (i.bos()) {
            return;
        }
        ChunkIndeks eski = dunyalar.computeIfAbsent(c.getWorld().getUID(), k -> new HashMap<>())
                .put(ck(c.getX(), c.getZ()), i);
        toplam += i.boyut() - (eski == null ? 0 : eski.boyut());
    }

    public void bosalt(Chunk c) {
        Map<Long, ChunkIndeks> d = dunyalar.get(c.getWorld().getUID());
        if (d != null) {
            ChunkIndeks i = d.remove(ck(c.getX(), c.getZ()));
            toplam -= i == null ? 0 : i.boyut();
        }
    }

    public void dunyaBosalt(World w) {
        Map<Long, ChunkIndeks> d = dunyalar.remove(w.getUID());
        if (d != null) {
            for (ChunkIndeks i : d.values()) {
                toplam -= i.boyut();
            }
        }
    }

    private ChunkIndeks indeks(Block b) {
        if (toplam == 0) {
            return null;
        }
        Map<Long, ChunkIndeks> d = dunyalar.get(b.getWorld().getUID());
        return d == null ? null : d.get(ck(b.getX() >> 4, b.getZ() >> 4));
    }

    /** Ham kayit; dogrulama yapmaz. */
    public String kayit(Block b) {
        ChunkIndeks i = indeks(b);
        return i == null ? null : i.al(ChunkIndeks.anahtar(b.getX(), b.getY(), b.getZ()));
    }

    /**
     * @return konumdaki ozel blok kimligi ya da null. Blok baska bir yolla (WorldEdit, /setblock, baska eklenti)
     * degistirildiyse bayat kayit o anda silinir.
     */
    public String blokId(Block b) {
        String k = kayit(b);
        if (k == null || !k.startsWith(BLOK)) {
            return null;
        }
        String id = k.substring(BLOK.length());
        Integer kod = p.kimlikler().bloklar().get(id);
        Material m = b.getType();
        if (kod != null && m != MantarDurum.materyal(kod) || kod == null && !MantarDurum.mantarMi(m)) {
            sil(b);
            return null;
        }
        return id;
    }

    public EsyaTanim tanim(Block b) {
        String id = blokId(b);
        return id == null ? null : p.icerik().esya(id);
    }

    public void koy(Block b, String deger) {
        Chunk c = b.getChunk();
        ChunkIndeks i = dunyalar.computeIfAbsent(b.getWorld().getUID(), k -> new HashMap<>())
                .computeIfAbsent(ck(c.getX(), c.getZ()), k -> new ChunkIndeks());
        int once = i.boyut();
        i.koy(ChunkIndeks.anahtar(b.getX(), b.getY(), b.getZ()), deger);
        toplam += i.boyut() - once;
        ((PersistentDataHolder) c).getPersistentDataContainer().set(anahtar, PersistentDataType.BYTE_ARRAY, i.yaz());
    }

    public void sil(Block b) {
        ChunkIndeks i = indeks(b);
        if (i == null || i.sil(ChunkIndeks.anahtar(b.getX(), b.getY(), b.getZ())) == null) {
            return;
        }
        toplam--;
        Chunk c = b.getChunk();
        if (i.bos()) {
            dunyalar.get(b.getWorld().getUID()).remove(ck(c.getX(), c.getZ()));
            ((PersistentDataHolder) c).getPersistentDataContainer().remove(anahtar);
        } else {
            ((PersistentDataHolder) c).getPersistentDataContainer().set(anahtar, PersistentDataType.BYTE_ARRAY, i.yaz());
        }
    }

    /** Ozel blogu fizik tetiklemeden yerlestirir ve kaydeder. */
    public void yerlestir(Block b, EsyaTanim t) {
        b.setBlockData(MantarDurum.veri(t.blok.kod), false);
        koy(b, BLOK + t.id);
    }

    /** @return durum bozulmussa duzeltip true */
    public boolean duzelt(Block b, String id) {
        Integer kod = p.kimlikler().bloklar().get(id);
        if (kod == null || b.getBlockData().equals(MantarDurum.veri(kod))) {
            return false;
        }
        b.setBlockData(MantarDurum.veri(kod), false);
        return true;
    }

    /** Yuklu bir chunk'taki tum ozel bloklarin gorunusunu denetler. */
    public int chunkDuzelt(Chunk c) {
        Map<Long, ChunkIndeks> d = dunyalar.get(c.getWorld().getUID());
        ChunkIndeks i = d == null ? null : d.get(ck(c.getX(), c.getZ()));
        if (i == null) {
            return 0;
        }
        int n = 0;
        for (Map.Entry<Integer, String> e : i.kopya().entrySet()) {
            if (e.getValue().startsWith(BLOK)) {
                Block b = c.getBlock(ChunkIndeks.x(e.getKey()), ChunkIndeks.y(e.getKey()), ChunkIndeks.z(e.getKey()));
                String id = blokId(b);
                if (id != null && duzelt(b, id)) {
                    n++;
                }
            }
        }
        return n;
    }
}
