package com.jestron.ozelesya.blok;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Yalniz YENI olusan chunk'lara cevher ekler; mevcut araziye dokunmaz. Varsayilan olarak kapalidir. */
public final class CevherUretici {

    private static final int EN_COK_SIRA = 4096;

    private static final class Is {
        final World dunya;
        final int x;
        final int z;

        Is(World dunya, int x, int z) {
            this.dunya = dunya;
            this.x = x;
            this.z = z;
        }
    }

    private final OzelEsya p;
    private final ArrayDeque<Is> sira = new ArrayDeque<>();
    private List<EsyaTanim> cevherler = new ArrayList<>();
    private BukkitTask gorev;

    public CevherUretici(OzelEsya p) {
        this.p = p;
    }

    public void hazirla() {
        List<EsyaTanim> l = new ArrayList<>();
        if (p.ayarlar().uretimAcik) {
            for (EsyaTanim t : p.icerik().hepsi()) {
                if (t.blok != null && t.blok.damarSayisi > 0) {
                    l.add(t);
                }
            }
        }
        cevherler = l;
    }

    void sirala(Chunk c) {
        if (cevherler.isEmpty() || !p.ayarlar().uretimDunyalari.contains(c.getWorld().getName())
                || sira.size() >= EN_COK_SIRA) {
            return;
        }
        sira.add(new Is(c.getWorld(), c.getX(), c.getZ()));
        if (gorev == null) {
            gorev = Bukkit.getScheduler().runTaskTimer(p, this::tick, 5, 1);
        }
    }

    private void tick() {
        for (int i = 0; i < p.ayarlar().uretimHizi && !sira.isEmpty(); i++) {
            Is s = sira.poll();
            if (s.dunya.isChunkLoaded(s.x, s.z)) {
                uret(s.dunya.getChunkAt(s.x, s.z), new Random(s.dunya.getSeed() ^ s.x * 341873128712L ^ s.z * 132897987541L));
            }
        }
        if (sira.isEmpty() && gorev != null) {
            gorev.cancel();
            gorev = null;
        }
    }

    /** Komsu chunk'a tasmaz; boylece zincirleme chunk yuklenmez. */
    void uret(Chunk c, Random r) {
        int alt = Yansima.minYukseklik(c.getWorld());
        int ust = c.getWorld().getMaxHeight() - 1;
        for (EsyaTanim t : cevherler) {
            int enAz = Math.max(alt, t.blok.uretimMinY);
            int enCok = Math.min(ust, t.blok.uretimMaxY);
            if (enAz > enCok) {
                continue;
            }
            for (int d = 0; d < t.blok.damarSayisi; d++) {
                int x = r.nextInt(16);
                int y = enAz + r.nextInt(enCok - enAz + 1);
                int z = r.nextInt(16);
                int boy = t.blok.damarBoyu.en + r.nextInt(t.blok.damarBoyu.cok - t.blok.damarBoyu.en + 1);
                for (int k = 0; k < boy; k++) {
                    Block b = c.getBlock(x, y, z);
                    if (t.blok.yerine.contains(b.getType().name())) {
                        p.depo().yerlestir(b, t);
                    }
                    switch (r.nextInt(6)) {
                        case 0:
                            x = Math.min(15, x + 1);
                            break;
                        case 1:
                            x = Math.max(0, x - 1);
                            break;
                        case 2:
                            z = Math.min(15, z + 1);
                            break;
                        case 3:
                            z = Math.max(0, z - 1);
                            break;
                        case 4:
                            y = Math.min(enCok, y + 1);
                            break;
                        default:
                            y = Math.max(enAz, y - 1);
                    }
                }
            }
        }
    }

    public void kapat() {
        sira.clear();
        if (gorev != null) {
            gorev.cancel();
            gorev = null;
        }
    }
}
