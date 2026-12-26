package com.jestron.ozelesya;

import com.jestron.ozelesya.blok.BlokDeposu;
import com.jestron.ozelesya.blok.BlokDinleyici;
import com.jestron.ozelesya.blok.BlokYardimci;
import com.jestron.ozelesya.blok.CevherUretici;
import com.jestron.ozelesya.blok.Kirma;
import com.jestron.ozelesya.blok.KirmaHesabi;
import com.jestron.ozelesya.emoji.EmojiYonetici;
import com.jestron.ozelesya.esya.EsyaDinleyici;
import com.jestron.ozelesya.esya.EsyaFabrikasi;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.icerik.Icerik;
import com.jestron.ozelesya.icerik.IcerikYukleyici;
import com.jestron.ozelesya.icerik.KimlikDeposu;
import com.jestron.ozelesya.icerik.Materyaller;
import com.jestron.ozelesya.icerik.Rapor;
import com.jestron.ozelesya.komut.AnaKomut;
import com.jestron.ozelesya.komut.Menu;
import com.jestron.ozelesya.mobilya.KoltukYonetici;
import com.jestron.ozelesya.mobilya.MobilyaDinleyici;
import com.jestron.ozelesya.mobilya.MobilyaYonetici;
import com.jestron.ozelesya.paket.PaketOlusturucu;
import com.jestron.ozelesya.paket.PaketYonetici;
import com.jestron.ozelesya.tarif.TarifYonetici;
import com.jestron.ozelesya.test.OzTest;
import com.jestron.ozelesya.util.Surum;
import com.jestron.ozelesya.util.Yansima;
import com.jestron.ozelesya.yetenek.YetenekYonetici;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;

/** OzelEsya: ozel esya, blok, mobilya, emoji ve otomatik kaynak paketi. */
public final class OzelEsya extends JavaPlugin {

    private static OzelEsya ornek;

    private Surum surum;
    private Ayarlar ayarlar;
    private Mesajlar mesajlar;
    private KimlikDeposu kimlikler;
    private Icerik icerik = new Icerik();
    private EsyaFabrikasi fabrika;
    private EsyaDinleyici dinleyici;
    private BlokYardimci blokYardimci;
    private BlokDeposu depo;
    private MobilyaYonetici mobilyalar;
    private KoltukYonetici koltuklar;
    private Kirma kirma;
    private CevherUretici uretici;
    private EmojiYonetici emojiler;
    private TarifYonetici tarifler;
    private PaketYonetici paket;
    private YetenekYonetici yetenekler;

    @Override
    public void onEnable() {
        surum = Surum.coz(Bukkit.getBukkitVersion());
        try {
            baslat();
        } catch (IOException | InvalidConfigurationException | RuntimeException | LinkageError e) {
            getLogger().log(Level.SEVERE, "Baslatilamadi, eklenti kapatiliyor. Dunyaniza ve verilerinize dokunulmadi.", e);
            Bukkit.getPluginManager().disablePlugin(this);
        }
    }

    private void baslat() throws IOException, InvalidConfigurationException {
        try (InputStream in = getResource("materyaller.txt")) {
            Materyaller.yukle(in);
        }
        KirmaHesabi.hazirla();
        saveDefaultConfig();
        if (!new File(getDataFolder(), "mesajlar.yml").exists()) {
            saveResource("mesajlar.yml", false);
        }
        ornekIcerik();
        new File(getDataFolder(), "paket-ekle").mkdirs();

        kimlikler = new KimlikDeposu(new File(getDataFolder(), "veri/kimlikler.txt").toPath());
        try {
            kimlikler.yukle();
        } catch (IOException e) {
            throw new IOException("veri/kimlikler.txt bozuk ve yedegi de okunamadi. Uzerine yazilmadi; "
                    + "yedekten geri yukleyin", e);
        }

        fabrika = new EsyaFabrikasi(this);
        blokYardimci = new BlokYardimci(this);
        dinleyici = new EsyaDinleyici(this);
        emojiler = new EmojiYonetici(this);
        tarifler = new TarifYonetici(this);
        paket = new PaketYonetici(this);
        uretici = new CevherUretici(this);
        kirma = new Kirma(this);
        koltuklar = new KoltukYonetici(this);
        yetenekler = new YetenekYonetici(this);
        if (BlokDeposu.desteklenir()) {
            depo = new BlokDeposu(this);
            mobilyalar = new MobilyaYonetici(this);
        } else {
            getLogger().warning("Bu sunucu surumu ozel blok/mobilya icin eski (1.16.5 gerekli); yalniz esya ve emoji calisacak.");
        }

        ayarlariOku();
        uygula(icerikOku());

        dinle(dinleyici);
        dinle(emojiler);
        dinle(tarifler);
        dinle(paket);
        dinle(new Menu.Dinleyici(this));
        if (depo != null) {
            depo.hepsiniYukle();
            dinle(new BlokDinleyici(this));
            dinle(kirma);
            dinle(new MobilyaDinleyici(this));
        }
        tarifler.ureticiBlogu();

        PluginCommand k = getCommand("ozelesya");
        if (k != null) {
            AnaKomut a = new AnaKomut(this);
            k.setExecutor(a);
            k.setTabCompleter(a);
        }
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                new com.jestron.ozelesya.api.PapiBaglantisi(this).register();
            } catch (RuntimeException | LinkageError e) {
                getLogger().warning("PlaceholderAPI baglantisi kurulamadi: " + e);
            }
        }
        ornek = this;
        ozet(null);
        sunucuPaketiUyarisi();
        paket.uret(icerik, r -> {
            if (r != null) {
                paketRaporla(Bukkit.getConsoleSender(), r);
            }
        });
        if (Boolean.getBoolean("ozelesya.selftest")) {
            new OzTest(this).basla();
        }
    }

    private void dinle(Listener l) {
        Bukkit.getPluginManager().registerEvents(l, this);
    }

    @Override
    public void onDisable() {
        ornek = null;
        if (paket != null) {
            paket.kapat();
        }
        if (kirma != null) {
            kirma.kapat();
        }
        if (yetenekler != null) {
            yetenekler.kapat();
        }
        if (koltuklar != null) {
            koltuklar.kapat();
        }
        if (uretici != null) {
            uretici.kapat();
        }
        if (tarifler != null) {
            tarifler.temizle();
        }
        for (Player o : Bukkit.getOnlinePlayers()) {
            // Acik kalan menuden esya alinmasin.
            if (menuAcik(o)) {
                o.closeInventory();
            }
        }
    }

    /** InventoryView 1.21'de siniftan arayuze dondu; dogrudan cagrilmaz. */
    private static boolean menuAcik(Player o) {
        try {
            Object v = Player.class.getMethod("getOpenInventory").invoke(o);
            if (v == null) {
                return false;
            }
            Object ust = Class.forName("org.bukkit.inventory.InventoryView").getMethod("getTopInventory").invoke(v);
            return ust instanceof org.bukkit.inventory.Inventory
                    && ((org.bukkit.inventory.Inventory) ust).getSize() == 54
                    && ((org.bukkit.inventory.Inventory) ust).getHolder() instanceof Menu;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ yukleme

    private static YamlConfiguration yaml(InputStream in) throws IOException, InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        try (InputStream i = in) {
            y.loadFromString(new String(com.jestron.ozelesya.util.Dosya.oku(i), StandardCharsets.UTF_8));
        }
        return y;
    }

    private void ayarlariOku() throws IOException, InvalidConfigurationException {
        Ayarlar a = new Ayarlar(yaml(new FileInputStream(new File(getDataFolder(), "config.yml"))));
        Mesajlar m = new Mesajlar(yaml(new FileInputStream(new File(getDataFolder(), "mesajlar.yml"))),
                yaml(getResource("mesajlar.yml")));
        ayarlar = a;
        mesajlar = m;
    }

    private Icerik icerikOku() throws IOException {
        Icerik c = new IcerikYukleyici(icerikKlasoru(), kimlikler, ayarlar.modelBaslangic, depo != null).yukle();
        kimlikler.kaydet();
        return c;
    }

    private void uygula(Icerik c) {
        fabrika.hazirla(c);
        icerik = c;
        emojiler.hazirla(c.emojiAdlari);
        tarifler.hazirla(c.tarifler);
        uretici.hazirla();
    }

    /** Yeni ayar ve icerik okunamazsa eskisi calismaya devam eder. */
    public void yenile(CommandSender k) {
        Ayarlar eskiAyar = ayarlar;
        Mesajlar eskiMesaj = mesajlar;
        try {
            ayarlariOku();
            uygula(icerikOku());
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            ayarlar = eskiAyar;
            mesajlar = eskiMesaj;
            getLogger().log(Level.WARNING, "Yenileme basarisiz, onceki icerik kullaniliyor.", e);
            mesajlar.gonder(k, "komut.yenileme-hatasi", "hata", String.valueOf(e.getMessage()).split("\n")[0]);
            return;
        }
        paket.ayarDegisti();
        ozet(k);
        paket.uret(icerik, r -> {
            if (r == null) {
                mesajlar.gonder(k, "paket.uretilemedi");
            } else {
                paketRaporla(k, r);
            }
        });
    }

    private void ozet(CommandSender k) {
        int blok = 0;
        int mob = 0;
        for (EsyaTanim t : icerik.hepsi()) {
            blok += t.blok != null ? 1 : 0;
            mob += t.mobilya != null ? 1 : 0;
        }
        String[] d = {"esya", String.valueOf(icerik.esyalar.size()), "blok", String.valueOf(blok),
                "mobilya", String.valueOf(mob), "emoji", String.valueOf(icerik.emojiler.size()),
                "tarif", String.valueOf(tarifler.sayi()), "hata", String.valueOf(icerik.rapor.hatalar.size())};
        if (k != null) {
            mesajlar.gonder(k, "komut.yenilendi", d);
        }
        getLogger().info(icerik.esyalar.size() + " esya (" + blok + " blok, " + mob + " mobilya), "
                + icerik.emojiler.size() + " emoji, " + tarifler.sayi() + " tarif yuklendi.");
        raporYaz(icerik.rapor);
    }

    private void raporYaz(Rapor r) {
        yazdir(r.hatalar, Level.WARNING, "[HATA] ");
        yazdir(r.uyarilar, Level.WARNING, "[uyari] ");
    }

    private void yazdir(List<String> l, Level s, String on) {
        for (int i = 0; i < Math.min(20, l.size()); i++) {
            getLogger().log(s, on + l.get(i));
        }
        if (l.size() > 20) {
            getLogger().log(s, "... ve " + (l.size() - 20) + " kayit daha: /ozelesya kontrol");
        }
    }

    public void paketRaporla(CommandSender k, PaketOlusturucu.Sonuc r) {
        mesajlar.gonder(k, "paket.hazir", "boyut", String.valueOf(Math.max(1, r.zip.length / 1024)), "dosya",
                String.valueOf(r.dosyaSayisi), "hata", String.valueOf(r.rapor.hatalar.size()));
        raporYaz(r.rapor);
    }

    // ------------------------------------------------------------------ ilk kurulum

    /**
     * Jar'daki hazir paketleri kurar. Her paket yalniz BIR kez kurulur: sahibinin degistirdigi dosyaya dokunulmaz,
     * sildigi paket geri gelmez. Guncellemeyle gelen yeni paketler eski kurulumlara da eklenir.
     */
    private void ornekIcerik() throws IOException {
        File kok = icerikKlasoru();
        File kayit = new File(getDataFolder(), "veri/kurulan-paketler.txt");
        Set<String> kurulu = new TreeSet<>();
        if (kayit.isFile()) {
            kurulu.addAll(Files.readAllLines(kayit.toPath(), StandardCharsets.UTF_8));
        } else if (kok.exists()) {
            kurulu.add("ornek"); // 1.0.0'dan guncelleme
        }
        if (!kok.isDirectory() && !kok.mkdirs()) {
            throw new IOException("klasor olusturulamadi: " + kok);
        }
        Set<String> yeni = new TreeSet<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getResource("varsayilan/liste.txt"),
                StandardCharsets.UTF_8))) {
            String s;
            while ((s = r.readLine()) != null) {
                s = s.trim();
                if (s.isEmpty()) {
                    continue;
                }
                String paketAdi = s.substring(0, s.indexOf('/'));
                if (kurulu.contains(paketAdi) || !yeni.contains(paketAdi) && new File(kok, paketAdi).exists()) {
                    continue;
                }
                yeni.add(paketAdi);
                File f = new File(kok, s);
                f.getParentFile().mkdirs();
                try (InputStream in = getResource("varsayilan/" + s)) {
                    if (in != null) {
                        Files.copy(in, f.toPath());
                    }
                }
            }
        }
        if (!yeni.isEmpty() || !kayit.isFile()) {
            kurulu.addAll(yeni);
            com.jestron.ozelesya.util.Dosya.atomikYaz(kayit.toPath(), String.join("\n", kurulu) + "\n");
        }
    }

    /** 1.20.3 oncesinde istemci tek sunucu paketi tutar: server.properties'teki paket ezilir. */
    private void sunucuPaketiUyarisi() {
        if (ayarlar.mod == Ayarlar.Mod.KAPALI || Yansima.cokluPaketVar()) {
            return;
        }
        Properties o = new Properties();
        File f = new File("server.properties");
        if (!f.isFile()) {
            return;
        }
        try (FileInputStream in = new FileInputStream(f)) {
            o.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return;
        }
        String v = o.getProperty("resource-pack", "").trim();
        if (!v.isEmpty()) {
            getLogger().warning("server.properties'te baska bir resource-pack var. Bu surumde ayni anda tek paket "
                    + "calisir: o paketin zip'ini plugins/OzelEsya/paket-ekle klasorune koyun, otomatik birlestirilir.");
        }
    }

    // ------------------------------------------------------------------ ortak yardimcilar

    /** "ns:ad" ozel esya ya da vanilla materyal; bulunamazsa null. */
    public ItemStack esyaCoz(String s, int adet) {
        if (s.indexOf(':') >= 0) {
            // Tarifler hazirlanirken yeni icerik zaten etkindir.
            EsyaTanim t = icerik.esya(s);
            return t == null ? null : fabrika.ver(t, adet);
        }
        Material m = Material.getMaterial(s);
        return m == null ? null : new ItemStack(m, adet);
    }

    public void oyuncuyaVer(Player o, EsyaTanim t, int adet) {
        int en = Math.max(1, t.materyal.getMaxStackSize());
        while (adet > 0) {
            int n = Math.min(en, adet);
            adet -= n;
            for (ItemStack artan : o.getInventory().addItem(fabrika.ver(t, n)).values()) {
                Location l = o.getLocation();
                o.getWorld().dropItem(l, artan);
            }
        }
    }

    public File icerikKlasoru() {
        return new File(getDataFolder(), "icerik");
    }

    /** @return calisan eklenti ya da null */
    public static OzelEsya al() {
        return ornek;
    }

    public Surum surum() {
        return surum;
    }

    public Ayarlar ayarlar() {
        return ayarlar;
    }

    public Mesajlar mesajlar() {
        return mesajlar;
    }

    public KimlikDeposu kimlikler() {
        return kimlikler;
    }

    public Icerik icerik() {
        return icerik;
    }

    public EsyaFabrikasi fabrika() {
        return fabrika;
    }

    public EsyaDinleyici dinleyici() {
        return dinleyici;
    }

    public BlokYardimci blokYardimci() {
        return blokYardimci;
    }

    /** @return blok destegi yoksa null */
    public BlokDeposu depo() {
        return depo;
    }

    public MobilyaYonetici mobilyalar() {
        return mobilyalar;
    }

    public KoltukYonetici koltuklar() {
        return koltuklar;
    }

    public Kirma kirma() {
        return kirma;
    }

    public CevherUretici uretici() {
        return uretici;
    }

    public EmojiYonetici emojiler() {
        return emojiler;
    }

    public YetenekYonetici yetenekler() {
        return yetenekler;
    }

    public PaketYonetici paket() {
        return paket;
    }
}
