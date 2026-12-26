package com.jestron.ozelesya;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** config.yml'nin degismez kopyasi. Hatali deger varsayilana duser. */
public final class Ayarlar {

    public enum Mod {
        DAHILI, HARICI, KAPALI
    }

    public final int modelBaslangic;
    public final String paketAciklama;
    public final Mod mod;
    public final int port;
    public final String arayuz;
    public final String adres;
    public final String hariciUrl;
    public final int girisGecikmesi;
    public final boolean zorunlu;
    public final String istekMesaji;
    public final boolean reddedeniAt;
    public final boolean yenilemedeGonder;
    public final boolean sohbetEmoji;
    public final boolean mobilyaEgilerekKir;
    public final boolean kirmaAnimasyonu;
    public final boolean uretimAcik;
    public final Set<String> uretimDunyalari;
    public final int uretimHizi;

    public Ayarlar(FileConfiguration c) {
        modelBaslangic = sinirla(c.getInt("kimlik.baslangic-model-no", 10000), 1, 8000000);
        paketAciklama = c.getString("paket.aciklama", "OzelEsya");
        Mod m;
        try {
            m = Mod.valueOf(c.getString("gonderim.mod", "DAHILI").trim().toUpperCase(Locale.ENGLISH));
        } catch (IllegalArgumentException e) {
            m = Mod.KAPALI;
        }
        mod = m;
        port = sinirla(c.getInt("gonderim.dahili.port", 8163), 1, 65535);
        arayuz = c.getString("gonderim.dahili.arayuz", "0.0.0.0").trim();
        adres = c.getString("gonderim.dahili.adres", "").trim();
        hariciUrl = c.getString("gonderim.harici.url", "").trim();
        girisGecikmesi = sinirla(c.getInt("gonderim.giris-gecikmesi-tick", 20), 1, 1200);
        zorunlu = c.getBoolean("gonderim.zorunlu", false);
        istekMesaji = c.getString("gonderim.istek-mesaji", "");
        reddedeniAt = c.getBoolean("gonderim.reddedeni-at", false);
        yenilemedeGonder = c.getBoolean("gonderim.yenilemede-gonder", true);
        sohbetEmoji = c.getBoolean("emoji.sohbette", true);
        mobilyaEgilerekKir = c.getBoolean("mobilya.egilerek-kir", false);
        kirmaAnimasyonu = c.getBoolean("blok.kirma-animasyonu", true);
        uretimAcik = c.getBoolean("cevher-uretimi.aktif", false);
        List<String> d = c.getStringList("cevher-uretimi.dunyalar");
        uretimDunyalari = new HashSet<>(d);
        uretimHizi = sinirla(c.getInt("cevher-uretimi.tick-basina-chunk", 1), 1, 20);
    }

    private static int sinirla(int v, int en, int cok) {
        return Math.max(en, Math.min(cok, v));
    }
}
