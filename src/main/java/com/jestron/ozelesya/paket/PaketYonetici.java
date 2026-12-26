package com.jestron.ozelesya.paket;

import com.jestron.ozelesya.Ayarlar;
import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.Icerik;
import com.jestron.ozelesya.util.Dosya;
import com.jestron.ozelesya.util.Surum;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.IllegalPluginAccessException;

import java.io.File;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;

/** Paketi arka planda uretir, dagitir ve oyunculara gonderir. */
public final class PaketYonetici implements Listener {

    private static final UUID PAKET_ID = UUID.nameUUIDFromBytes(new byte[]{'o', 'z', 'e', 'l', 'e', 's', 'y', 'a'});

    private final OzelEsya p;
    private PaketSunucu sunucu;
    private String sunucuAnahtari = "";
    private PaketOlusturucu.Sonuc sonuc;
    private String sha1 = "";
    private int sira;
    private boolean uyarildi;
    /** Bu oturumda paketi gonderilmis oyuncular. */
    private final Set<UUID> gonderilen = ConcurrentHashMap.newKeySet();

    public PaketYonetici(OzelEsya p) {
        this.p = p;
    }

    public PaketOlusturucu.Sonuc sonuc() {
        return sonuc;
    }

    public String sha1() {
        return sha1;
    }

    public File dosya() {
        return new File(p.getDataFolder(), "cikti/paket.zip");
    }

    /** Ana thread'den cagrilir. bitince ana thread'de calisir; hata olursa null verilir. */
    public void uret(final Icerik icerik, final Consumer<PaketOlusturucu.Sonuc> bitince) {
        final int no = ++sira;
        final Surum surum = p.surum();
        final String aciklama = p.ayarlar().paketAciklama;
        final File kok = p.icerikKlasoru();
        final File ek = new File(p.getDataFolder(), "paket-ekle");
        final File hedef = dosya();
        Bukkit.getScheduler().runTaskAsynchronously(p, () -> {
            PaketOlusturucu.Sonuc s = null;
            Throwable hata = null;
            try {
                s = new PaketOlusturucu(icerik, kok, ek, surum, aciklama).olustur();
                synchronized (PaketYonetici.class) {
                    PaketOlusturucu.kaydet(s, hedef);
                }
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                hata = e;
            }
            final PaketOlusturucu.Sonuc son = s;
            final Throwable h = hata;
            if (!p.isEnabled()) {
                return;
            }
            teslim(() -> {
                if (h != null) {
                    p.getLogger().log(Level.SEVERE, "Paket uretilemedi; onceki paket kullanilmaya devam ediyor.", h);
                }
                if (no != sira) {
                    return; // bu sirada daha yeni bir uretim basladi
                }
                if (son != null) {
                    yayinla(son);
                }
                if (bitince != null) {
                    bitince.accept(h == null ? son : null);
                }
            });
        });
    }

    private void teslim(Runnable r) {
        try {
            Bukkit.getScheduler().runTask(p, r);
        } catch (IllegalPluginAccessException e) {
            // eklenti bu arada kapatildi; sonuc artik gereksiz
        }
    }

    private void yayinla(PaketOlusturucu.Sonuc s) {
        sonuc = s;
        String yeni = Dosya.hex(s.sha1);
        boolean degisti = !yeni.equals(sha1);
        sha1 = yeni;
        sunucuyuHazirla();
        if (sunucu != null) {
            sunucu.yayinla(sha1, s.zip);
        }
        if (degisti && p.ayarlar().yenilemedeGonder) {
            for (Player o : Bukkit.getOnlinePlayers()) {
                gonder(o);
            }
        }
    }

    private void sunucuyuHazirla() {
        Ayarlar a = p.ayarlar();
        String k = a.mod == Ayarlar.Mod.DAHILI ? a.arayuz + ":" + a.port : "";
        if (k.equals(sunucuAnahtari) && (sunucu != null || k.isEmpty())) {
            return;
        }
        if (sunucu != null) {
            sunucu.kapat();
            sunucu = null;
        }
        sunucuAnahtari = k;
        if (k.isEmpty()) {
            return;
        }
        try {
            sunucu = new PaketSunucu(a.arayuz, a.port);
            p.getLogger().info("Paket sunucusu acildi: port " + a.port + " (bu portun disariya acik oldugundan emin olun)");
        } catch (IOException | IllegalArgumentException e) {
            p.getLogger().warning("Paket sunucusu " + a.port + " portunda acilamadi (" + e.getMessage()
                    + "). config.yml > gonderim.dahili.port degerini degistirin veya mod: HARICI kullanin. "
                    + "Eklentinin geri kalani calismaya devam ediyor.");
        }
    }

    /** @return oyuncuya gonderilecek adres, gonderilemeyecekse null */
    public String url(Player o) {
        Ayarlar a = p.ayarlar();
        if (sonuc == null || a.mod == Ayarlar.Mod.KAPALI) {
            return null;
        }
        if (a.mod == Ayarlar.Mod.HARICI) {
            if (!a.hariciUrl.startsWith("http://") && !a.hariciUrl.startsWith("https://")) {
                uyar("gonderim.mod HARICI ama gonderim.harici.url bos ya da gecersiz.");
                return null;
            }
            return a.hariciUrl;
        }
        if (sunucu == null) {
            return null;
        }
        String h = a.adres;
        if (h.isEmpty()) {
            h = Yansima.baglanilanAdres(o);
        }
        if (h == null || h.isEmpty()) {
            h = Bukkit.getIp();
        }
        if (h == null || h.isEmpty() || h.equals("0.0.0.0")) {
            uyar("Sunucu adresi bulunamadi. config.yml > gonderim.dahili.adres satirina sunucu IP'nizi yazin.");
            return null;
        }
        if (h.startsWith("http://") || h.startsWith("https://")) {
            return (h.endsWith("/") ? h : h + "/") + sha1 + ".zip";
        }
        return "http://" + h + ":" + sunucu.port() + "/" + sha1 + ".zip";
    }

    private void uyar(String m) {
        if (!uyarildi) {
            uyarildi = true;
            p.getLogger().warning(m);
        }
    }

    public boolean gonder(Player o) {
        String u = url(o);
        if (u == null) {
            return false;
        }
        String m = p.ayarlar().istekMesaji.isEmpty() ? null
                : com.jestron.ozelesya.util.Renk.boya(p.ayarlar().istekMesaji);
        try {
            Yansima.paketGonder(o, PAKET_ID, u, sonuc.sha1, m, p.ayarlar().zorunlu);
            gonderilen.add(o.getUniqueId());
            return true;
        } catch (RuntimeException e) {
            p.getLogger().log(Level.WARNING, "Paket gonderilemedi: " + o.getName(), e);
            return false;
        }
    }

    public void ayarDegisti() {
        uyarildi = false;
    }

    public void kapat() {
        sira++;
        if (sunucu != null) {
            sunucu.kapat();
            sunucu = null;
        }
        sunucuAnahtari = "";
    }

    @EventHandler
    public void giris(PlayerJoinEvent e) {
        final Player o = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(p, () -> {
            // Paket bu arada uretilip herkese gonderildiyse ikinci kez gonderilmez.
            if (o.isOnline() && !gonderilen.contains(o.getUniqueId())) {
                gonder(o);
            }
        }, p.ayarlar().girisGecikmesi);
    }

    @EventHandler
    public void cikis(PlayerQuitEvent e) {
        gonderilen.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void durum(PlayerResourcePackStatusEvent e) {
        final Player o = e.getPlayer();
        String d = e.getStatus().name();
        if (!gonderilen.contains(o.getUniqueId()) || !p.ayarlar().reddedeniAt || !bizim(e)) {
            return;
        }
        if (d.equals("DECLINED") || d.equals("FAILED_DOWNLOAD")) {
            final String m = p.mesajlar().al(d.equals("DECLINED") ? "paket.reddetti" : "paket.indirilemedi");
            Bukkit.getScheduler().runTask(p, () -> {
                if (o.isOnline()) {
                    o.kickPlayer(m);
                }
            });
        }
    }

    /** 1.20.3+ her paketin kendi kimligi var; eski surumde tek paket olabilir. */
    private static boolean bizim(PlayerResourcePackStatusEvent e) {
        try {
            return PAKET_ID.equals(e.getClass().getMethod("getID").invoke(e));
        } catch (NoSuchMethodException x) {
            return true;
        } catch (ReflectiveOperationException x) {
            return false;
        }
    }
}
