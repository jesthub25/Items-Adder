package com.jestron.ozelesya.icerik;

import com.jestron.ozelesya.esya.Etkilesim;
import com.jestron.ozelesya.esya.Eylem;
import com.jestron.ozelesya.util.Aralik;
import com.jestron.ozelesya.util.Dosya;
import com.jestron.ozelesya.yetenek.Yetenek;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** {@code icerik/<paket>/*.yml} dosyalarini okur. Hatali kayit atlanir ve rapora yazilir; digerleri yuklenir. */
public final class IcerikYukleyici {

    private static final Pattern AD = Pattern.compile("[a-z0-9_]{1,64}");
    private static final Pattern YOL = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");

    private final File kok;
    private final KimlikDeposu kimlik;
    private final int modelBaslangic;
    private final boolean bloklarAcik;
    private final Icerik c = new Icerik();

    public IcerikYukleyici(File kok, KimlikDeposu kimlik, int modelBaslangic, boolean bloklarAcik) {
        this.kok = kok;
        this.kimlik = kimlik;
        this.modelBaslangic = modelBaslangic;
        this.bloklarAcik = bloklarAcik;
    }

    public Icerik yukle() {
        File[] paketler = kok.listFiles(File::isDirectory);
        if (paketler == null) {
            return c;
        }
        Arrays.sort(paketler);
        List<Object[]> tarifler = new ArrayList<>();
        for (File p : paketler) {
            String ns = p.getName();
            if (!AD.matcher(ns).matches() || ns.equals("minecraft")) {
                c.rapor.hata(ns, "klasor adi yalniz kucuk harf, rakam ve _ icerebilir ('minecraft' olamaz)");
                continue;
            }
            for (File f : Dosya.agac(p)) {
                String ad = f.getName();
                if (!ad.endsWith(".yml") && !ad.endsWith(".yaml")) {
                    continue;
                }
                String yer = ns + "/" + Dosya.goreli(p, f);
                YamlConfiguration y = new YamlConfiguration();
                try {
                    y.loadFromString(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
                } catch (IOException | InvalidConfigurationException e) {
                    c.rapor.hata(yer, "dosya okunamadi: " + String.valueOf(e.getMessage()).split("\n")[0]);
                    continue;
                }
                bolum(y, "esyalar", yer, ns, (k, s, konum) -> esya(ns, k, s, konum));
                bolum(y, "emojiler", yer, ns, (k, s, konum) -> emoji(ns, k, s, konum));
                bolum(y, "tarifler", yer, ns, (k, s, konum) -> tarifler.add(new Object[]{ns, k, s, konum}));
            }
        }
        // Tarifler baska paketin esyasini kullanabilir: en son cozulur.
        for (Object[] t : tarifler) {
            dene((String) t[3], () -> tarif((String) t[0], (String) t[1], (ConfigurationSection) t[2]));
        }
        for (EsyaTanim e : c.esyalar.values()) {
            dusenleriDenetle(e);
        }
        return c;
    }

    private interface Isleyici {
        void isle(String ad, ConfigurationSection s, String konum);
    }

    private void bolum(YamlConfiguration y, String bolum, String yer, String ns, Isleyici is) {
        if (!y.contains(bolum)) {
            return;
        }
        ConfigurationSection b = y.getConfigurationSection(bolum);
        if (b == null) {
            c.rapor.hata(yer, "'" + bolum + "' bir bolum olmali");
            return;
        }
        for (String k : b.getKeys(false)) {
            String konum = yer + " > " + k;
            ConfigurationSection s = b.getConfigurationSection(k);
            if (!AD.matcher(k).matches()) {
                c.rapor.hata(konum, "ad yalniz kucuk harf, rakam ve _ icerebilir (Turkce harf olmaz)");
            } else if (s == null) {
                c.rapor.hata(konum, "ayarlar eksik");
            } else {
                dene(konum, () -> is.isle(k, s, konum));
            }
        }
    }

    private void dene(String konum, Runnable r) {
        try {
            r.run();
        } catch (IllegalArgumentException | ClassCastException | IllegalStateException e) {
            c.rapor.hata(konum, e.getMessage());
        }
    }

    private static IllegalArgumentException yanlis(String m) {
        return new IllegalArgumentException(m);
    }

    // ------------------------------------------------------------------ esya

    private void esya(String ns, String ad, ConfigurationSection s, String konum) {
        EsyaTanim t = new EsyaTanim();
        t.ns = ns;
        t.ad = ad;
        t.id = ns + ":" + ad;
        if (c.esyalar.containsKey(t.id)) {
            throw yanlis("bu ad zaten kullanilmis: " + t.id);
        }
        t.isim = s.getString("isim", ad);
        t.materyal = materyal(s.getString("materyal", "PAPER"));
        if (!Materyaller.destekli(t.materyal)) {
            throw yanlis(t.materyal + " temel materyal olarak kullanilamaz (vanilla modeli ozel). "
                    + "PAPER veya bir alet/kilic secin");
        }
        t.kategori = s.getString("kategori", ns);
        t.aciklama.addAll(s.getStringList("aciklama"));
        t.elde = s.getBoolean("elde", "handheld".equals(Materyaller.ustModel(t.materyal)));
        t.parlak = s.getBoolean("parlak");
        t.kirilmaz = s.getBoolean("kirilmaz");
        t.izin = s.getString("izin");
        t.vanillaTarif = s.getBoolean("vanilla-tarif");
        t.gizli = s.getBoolean("gizli");
        t.dayaniklilik = s.getInt("dayaniklilik");
        if (t.dayaniklilik < 0) {
            throw yanlis("dayaniklilik eksi olamaz");
        }
        if (t.dayaniklilik > 0 && t.materyal.getMaxDurability() <= 0) {
            throw yanlis("dayaniklilik icin materyal alet veya kilic olmali (orn. DIAMOND_SWORD)");
        }
        buyuler(t, s);
        nitelikler(t, s);
        for (String g : s.getStringList("gizle")) {
            try {
                t.gizle.add(ItemFlag.valueOf(g.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                c.rapor.uyari(konum, "bu surumde olmayan gizleme: " + g);
            }
        }
        etkilesimler(t, s, konum);
        if (s.isConfigurationSection("blok") && s.isConfigurationSection("mobilya")) {
            throw yanlis("bir esya hem blok hem mobilya olamaz");
        }
        if (s.contains("model")) {
            t.model = yol(ns, s.getString("model"), "");
        } else if (s.contains("doku")) {
            t.doku = yol(ns, s.getString("doku"), "item/");
        }
        if (s.isConfigurationSection("blok")) {
            if (!bloklarAcik) {
                throw yanlis("ozel blok icin sunucu 1.16.5 veya ustu olmali");
            }
            if (t.materyal.isBlock()) {
                throw yanlis("blok esyasinin materyali vanilla blok olamaz, PAPER kullanin");
            }
            t.blok = blok(ns, t, s.getConfigurationSection("blok"), konum);
        } else if (s.isConfigurationSection("mobilya")) {
            if (!bloklarAcik) {
                throw yanlis("mobilya icin sunucu 1.16.5 veya ustu olmali");
            }
            if (t.model == null) {
                throw yanlis("mobilya icin 'model' gerekli");
            }
            t.mobilya = mobilya(s.getConfigurationSection("mobilya"), konum);
        }
        if (t.model == null && t.doku == null && t.blok == null) {
            c.rapor.uyari(konum, "'doku' veya 'model' yok, vanilla gorunumu kullanilacak");
        }
        // Kalici kimlikler en sonda: hatali kayitlar numara harcamaz.
        if (t.blok != null) {
            t.blok.kod = kimlik.blokKodu(t.id);
            if (t.blok.kod < 0) {
                throw yanlis("blok siniri doldu (en fazla " + com.jestron.ozelesya.blok.MantarDurum.kullanilabilir().size() + ")");
            }
        }
        t.modelNo = kimlik.modelNo(t.id, modelBaslangic);
        c.esyalar.put(t.id, t);
        if (!t.gizli) {
            c.kategoriler.add(t.kategori);
        }
    }

    static Material materyal(String s) {
        Material m = s == null ? null : Material.getMaterial(s.trim().toUpperCase(Locale.ROOT));
        if (m == null) {
            throw yanlis("bilinmeyen materyal '" + s + "'");
        }
        return m;
    }

    /** Kisa doku/model adini "ns:yol" yapar. */
    private static String yol(String ns, String s, String varsayilanKlasor) {
        String v = s == null ? "" : s.trim();
        if (v.endsWith(".png")) {
            v = v.substring(0, v.length() - 4);
        } else if (v.endsWith(".json")) {
            v = v.substring(0, v.length() - 5);
        }
        if (!YOL.matcher(v).matches() || v.contains("..")) {
            throw yanlis("gecersiz dosya yolu '" + s + "' (kucuk harf, rakam, _ ve / kullanin)");
        }
        if (v.indexOf(':') >= 0) {
            return v;
        }
        return ns + ":" + (v.indexOf('/') >= 0 ? "" : varsayilanKlasor) + v;
    }

    @SuppressWarnings("deprecation")
    private void buyuler(EsyaTanim t, ConfigurationSection s) {
        ConfigurationSection b = s.getConfigurationSection("buyuler");
        if (b == null) {
            return;
        }
        for (String k : b.getKeys(false)) {
            Enchantment e = null;
            String kk = k.toLowerCase(Locale.ROOT);
            if (kk.matches("[a-z0-9_]+")) {
                e = Enchantment.getByKey(NamespacedKey.minecraft(kk));
            }
            if (e == null) {
                throw yanlis("bilinmeyen buyu '" + k + "' (orn. sharpness, efficiency)");
            }
            int sv = b.getInt(k);
            if (sv < 1 || sv > 255) {
                throw yanlis("buyu seviyesi 1-255 olmali: " + k);
            }
            t.buyuler.put(e, sv);
        }
    }

    private void nitelikler(EsyaTanim t, ConfigurationSection s) {
        ConfigurationSection b = s.getConfigurationSection("nitelikler");
        if (b == null) {
            return;
        }
        EquipmentSlot slot;
        switch (b.getString("slot", "el").toLowerCase(Locale.ROOT)) {
            case "el":
                slot = EquipmentSlot.HAND;
                break;
            case "yan-el":
                slot = EquipmentSlot.OFF_HAND;
                break;
            default:
                throw yanlis("nitelik slotu 'el' ya da 'yan-el' olmali");
        }
        for (String k : b.getKeys(false)) {
            if (k.equals("slot")) {
                continue;
            }
            double d = b.getDouble(k);
            switch (k) {
                // Oyuncunun taban degeri dusulur: yazilan sayi oyunda gorulen toplam olur.
                case "saldiri-hasari":
                    t.nitelikler.add(new EsyaTanim.Nitelik("ATTACK_DAMAGE", d - 1, false, slot));
                    break;
                case "saldiri-hizi":
                    t.nitelikler.add(new EsyaTanim.Nitelik("ATTACK_SPEED", d - 4, false, slot));
                    break;
                case "can":
                    t.nitelikler.add(new EsyaTanim.Nitelik("MAX_HEALTH", d, false, slot));
                    break;
                case "hiz-yuzde":
                    t.nitelikler.add(new EsyaTanim.Nitelik("MOVEMENT_SPEED", d / 100, true, slot));
                    break;
                case "zirh":
                    t.nitelikler.add(new EsyaTanim.Nitelik("ARMOR", d, false, slot));
                    break;
                case "zirh-sertligi":
                    t.nitelikler.add(new EsyaTanim.Nitelik("ARMOR_TOUGHNESS", d, false, slot));
                    break;
                case "savrulma-direnci":
                    t.nitelikler.add(new EsyaTanim.Nitelik("KNOCKBACK_RESISTANCE", d, false, slot));
                    break;
                case "sans":
                    t.nitelikler.add(new EsyaTanim.Nitelik("LUCK", d, false, slot));
                    break;
                default:
                    throw yanlis("bilinmeyen nitelik '" + k + "'");
            }
        }
    }

    private void etkilesimler(EsyaTanim t, ConfigurationSection s, String konum) {
        ConfigurationSection b = s.getConfigurationSection("etkilesim");
        if (b == null) {
            return;
        }
        for (String k : b.getKeys(false)) {
            EsyaTanim.An an;
            try {
                an = EsyaTanim.An.valueOf(k.toUpperCase(Locale.ROOT).replace('-', '_'));
            } catch (IllegalArgumentException e) {
                throw yanlis("bilinmeyen etkilesim '" + k + "' (sag-tik, sol-tik, vurus, yeme)");
            }
            if (an == EsyaTanim.An.YEME && !t.materyal.isEdible()) {
                throw yanlis("'yeme' icin materyal yenebilir olmali (orn. APPLE)");
            }
            ConfigurationSection e = b.getConfigurationSection(k);
            if (e == null) {
                throw yanlis("'" + k + "' bir bolum olmali");
            }
            List<Eylem> l = new ArrayList<>();
            for (String satir : e.getStringList("eylemler")) {
                try {
                    l.add(Eylem.coz(satir));
                } catch (IllegalArgumentException x) {
                    c.rapor.uyari(konum, "eylem atlandi: " + x.getMessage());
                }
            }
            double bekle = e.getDouble("bekleme");
            if (!(bekle >= 0 && bekle <= 31536000)) {
                throw yanlis("bekleme saniye olarak 0 veya ustu olmali");
            }
            double sans = e.getDouble("sans", 100);
            if (!(sans > 0 && sans <= 100)) {
                throw yanlis("sans 0-100 olmali");
            }
            Yetenek y = null;
            if (e.contains("yetenek")) {
                try {
                    y = Yetenek.valueOf(e.getString("yetenek", "").toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException x) {
                    throw yanlis("bilinmeyen yetenek '" + e.getString("yetenek") + "' " + Arrays.toString(Yetenek.values()));
                }
                if (an != EsyaTanim.An.VURUS) {
                    throw yanlis("yetenek yalniz 'vurus' altinda calisir");
                }
            }
            double hasar = e.getDouble("hasar", y == null ? 0 : y.hasar);
            if (!(hasar >= 0 && hasar <= 1000)) {
                throw yanlis("hasar 0-1000 olmali");
            }
            t.etkilesimler.put(an, new Etkilesim(l, Math.round(bekle * 1000), e.getBoolean("tuket"), sans, y, hasar));
        }
    }

    // ------------------------------------------------------------------ blok

    private BlokTanim blok(String ns, EsyaTanim t, ConfigurationSection s, String konum) {
        BlokTanim b = new BlokTanim();
        if (s.contains("model")) {
            b.model = yol(ns, s.getString("model"), "");
        } else if (s.isConfigurationSection("dokular")) {
            ConfigurationSection d = s.getConfigurationSection("dokular");
            String yan = d.getString("yan", d.getString("ust"));
            if (yan == null) {
                throw yanlis("'dokular' icinde en az 'yan' gerekli");
            }
            String[] adlar = {"alt", "dogu", "kuzey", "guney", "ust", "bati"};
            b.dokular = new String[6];
            for (int i = 0; i < 6; i++) {
                String v = d.getString(adlar[i]);
                if (v == null && i == 0) {
                    v = d.getString("ust");
                }
                b.dokular[i] = yol(ns, v == null ? yan : v, "block/");
            }
        } else if (s.contains("doku")) {
            b.dokular = new String[6];
            Arrays.fill(b.dokular, yol(ns, s.getString("doku"), "block/"));
        } else {
            throw yanlis("blok icin 'doku', 'dokular' veya 'model' gerekli");
        }
        b.sertlik = s.getDouble("sertlik");
        if (!(b.sertlik >= 0 && b.sertlik <= 100)) {
            throw yanlis("sertlik 0-100 olmali (orn. tas 1.5, demir cevheri 3)");
        }
        if (s.contains("alet")) {
            try {
                b.alet = BlokTanim.Alet.valueOf(s.getString("alet", "").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw yanlis("bilinmeyen alet (KAZMA, BALTA, KUREK, CAPA, KILIC)");
            }
        }
        List<String> sv = Arrays.asList("herhangi", "tas", "demir", "elmas", "netherit");
        b.aletSeviye = sv.indexOf(s.getString("alet-seviye", "herhangi").toLowerCase(Locale.ROOT));
        if (b.aletSeviye < 0) {
            throw yanlis("alet-seviye su degerlerden biri olmali: " + sv);
        }
        if (b.aletSeviye > 0 && b.alet == null) {
            throw yanlis("alet-seviye icin 'alet' de gerekli");
        }
        b.ipeksi = s.getBoolean("ipeksi", true);
        b.patlamayaDayanikli = s.getBoolean("patlamaya-dayanikli");
        if (s.contains("xp")) {
            b.xp = Aralik.coz(s.get("xp"), 0, 10000);
        }
        b.koymaSesi = s.getString("sesler.koy", b.koymaSesi);
        b.kirmaSesi = s.getString("sesler.kir", b.kirmaSesi);
        if (s.contains("dusenler")) {
            b.dusenler = new ArrayList<>();
            for (java.util.Map<?, ?> m : s.getMapList("dusenler")) {
                Object e = m.get("esya");
                if (e == null) {
                    throw yanlis("dusenler icinde 'esya' eksik");
                }
                Object adet = m.get("adet");
                Object sans = m.get("sans");
                double sn = sans instanceof Number ? ((Number) sans).doubleValue() : 100;
                if (!(sn > 0 && sn <= 100)) {
                    throw yanlis("sans 0-100 olmali");
                }
                b.dusenler.add(new BlokTanim.Dusen(kaynak(ns, e.toString()), adet == null ? Aralik.BIR
                        : Aralik.coz(adet, 0, 64), sn, Boolean.TRUE.equals(m.get("servet"))));
            }
        }
        ConfigurationSection u = s.getConfigurationSection("uretim");
        if (u != null) {
            b.damarSayisi = u.getInt("chunk-basina", 4);
            if (b.damarSayisi < 0 || b.damarSayisi > 64) {
                throw yanlis("uretim.chunk-basina 0-64 olmali");
            }
            b.damarBoyu = Aralik.coz(u.get("damar", "2-5"), 1, 32);
            b.uretimMinY = u.getInt("min-y", 5);
            b.uretimMaxY = u.getInt("max-y", 30);
            if (b.uretimMinY > b.uretimMaxY) {
                throw yanlis("uretim.min-y, max-y'den buyuk olamaz");
            }
            for (String m : u.getStringList("yerine")) {
                Material mm = Material.getMaterial(m.toUpperCase(Locale.ROOT));
                if (mm != null) {
                    b.yerine.add(mm.name()); // DEEPSLATE gibi yeni bloklar eski surumde sessizce atlanir
                }
            }
            if (b.yerine.isEmpty()) {
                b.yerine.add(Material.STONE.name());
                if (u.contains("yerine")) {
                    c.rapor.uyari(konum, "uretim.yerine icinde bu surumde gecerli blok yok, STONE kullanildi");
                }
            }
        }
        return b;
    }

    /** Malzeme/dusen adini normallestirir: "yakut" ayni paketteyse "ns:yakut", degilse materyal. */
    private String kaynak(String ns, String s) {
        s = s.trim();
        if (s.indexOf(':') >= 0) {
            return s.startsWith("minecraft:") ? s.substring(10).toUpperCase(Locale.ROOT) : s;
        }
        boolean kucuk = s.equals(s.toLowerCase(Locale.ROOT));
        boolean vanilla = Material.getMaterial(s.toUpperCase(Locale.ROOT)) != null;
        if (kucuk && (!vanilla || c.esyalar.containsKey(ns + ":" + s))) {
            return ns + ":" + s;
        }
        return s.toUpperCase(Locale.ROOT);
    }

    private void dusenleriDenetle(EsyaTanim e) {
        if (e.blok == null || e.blok.dusenler == null) {
            return;
        }
        e.blok.dusenler.removeIf(d -> {
            boolean var = kaynakVar(d.esya);
            if (!var) {
                c.rapor.hata(e.id, "dusenler: boyle bir esya yok: " + d.esya);
            }
            return !var;
        });
    }

    private boolean kaynakVar(String k) {
        if (k.indexOf(':') >= 0) {
            return c.esyalar.containsKey(k);
        }
        Material m = Material.getMaterial(k);
        return m != null && m.isItem() && m != Material.AIR;
    }

    // ------------------------------------------------------------------ mobilya

    private MobilyaTanim mobilya(ConfigurationSection s, String konum) {
        MobilyaTanim m = new MobilyaTanim();
        if (s.isBoolean("engel")) {
            if (s.getBoolean("engel")) {
                m.engeller.add(new int[]{0, 0, 0});
            }
        } else {
            for (String o : s.getStringList("engel")) {
                String[] p = o.split(",");
                if (p.length != 3 || m.engeller.size() >= 64) {
                    throw yanlis("engel satirlari 'x,y,z' olmali (en fazla 64)");
                }
                int[] v = new int[3];
                for (int i = 0; i < 3; i++) {
                    try {
                        v[i] = Integer.parseInt(p[i].trim());
                    } catch (NumberFormatException e) {
                        throw yanlis("engel sayisi hatali: " + o);
                    }
                    if (Math.abs(v[i]) > 4) {
                        throw yanlis("engel en fazla 4 blok uzakta olabilir: " + o);
                    }
                }
                m.engeller.add(v);
            }
        }
        if (s.contains("koltuk")) {
            m.koltuk = s.getDouble("koltuk");
            if (!(m.koltuk >= -2 && m.koltuk <= 4)) {
                throw yanlis("koltuk yuksekligi -2 ile 4 arasi olmali");
            }
        }
        m.isik = s.getInt("isik");
        if (m.isik < 0 || m.isik > 15) {
            throw yanlis("isik 0-15 olmali");
        }
        for (int[] e : m.engeller) {
            if (m.isik > 0 && e[0] == 0 && e[1] == 0 && e[2] == 0) {
                c.rapor.uyari(konum, "isik, merkezinde engel olan mobilyada calismaz");
                m.isik = 0;
            }
        }
        List<String> yer = s.contains("yer") ? s.getStringList("yer") : java.util.Collections.singletonList("zemin");
        m.zemin = yer.contains("zemin");
        m.duvar = yer.contains("duvar");
        m.tavan = yer.contains("tavan");
        if (!m.zemin && !m.duvar && !m.tavan) {
            throw yanlis("yer: zemin, duvar veya tavan icermeli");
        }
        int don = s.getInt("donus", 45);
        if (don != 0 && don != 45 && don != 90) {
            throw yanlis("donus 0, 45 veya 90 olmali");
        }
        m.donusAdimi = don / 45;
        if (m.donusAdimi == 1) {
            for (int[] e : m.engeller) {
                if (e[0] != 0 || e[2] != 0) {
                    m.donusAdimi = 2;
                }
            }
        }
        m.koymaSesi = s.getString("sesler.koy", m.koymaSesi);
        m.kirmaSesi = s.getString("sesler.kir", m.kirmaSesi);
        return m;
    }

    // ------------------------------------------------------------------ emoji

    private void emoji(String ns, String ad, ConfigurationSection s, String konum) {
        String id = ns + ":" + ad;
        if (c.emojiler.containsKey(id)) {
            throw yanlis("bu emoji zaten var");
        }
        String doku = yol(ns, s.getString("doku", ad), "font/");
        int yuk = s.getInt("yukseklik", 9);
        int cik = s.getInt("konum", Math.min(8, yuk));
        if (yuk < 1 || yuk > 256) {
            throw yanlis("yukseklik 1-256 olmali");
        }
        if (cik > yuk) {
            throw yanlis("konum, yukseklikten buyuk olamaz (oyun yazi tipini tumden bozar)");
        }
        int kod = kimlik.emojiKodu(id);
        if (kod < 0) {
            throw yanlis("emoji siniri doldu");
        }
        EmojiTanim e = new EmojiTanim(id, ad, doku, yuk, cik, s.getBoolean("sohbet", true), s.getString("izin"),
                (char) kod);
        c.emojiler.put(id, e);
        if (c.emojiAdlari.containsKey(ad)) {
            c.rapor.uyari(konum, "':" + ad + ":' adini baska paket de kullaniyor, ilki gecerli");
        } else {
            c.emojiAdlari.put(ad, e);
        }
    }

    // ------------------------------------------------------------------ tarif

    private void tarif(String ns, String ad, ConfigurationSection s) {
        TarifTanim t = new TarifTanim();
        t.ns = ns;
        t.ad = ad;
        t.id = ns + "_" + ad;
        for (TarifTanim o : c.tarifler) {
            if (o.id.equals(t.id)) {
                throw yanlis("ayni tarif adi iki kez kullanilmis");
            }
        }
        try {
            t.tur = TarifTanim.Tur.valueOf(s.getString("tur", "SEKILLI").toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            throw yanlis("bilinmeyen tarif turu (sekilli, sekilsiz, firin, maden-firini, tutsuleyici, kamp-atesi, tas-kesici)");
        }
        t.sonuc = kaynak(ns, s.getString("sonuc", ""));
        if (!kaynakVar(t.sonuc)) {
            throw yanlis("sonuc esyasi yok: '" + s.getString("sonuc") + "'");
        }
        t.adet = s.getInt("adet", 1);
        if (t.adet < 1 || t.adet > 64) {
            throw yanlis("adet 1-64 olmali");
        }
        if (t.tur == TarifTanim.Tur.SEKILLI) {
            List<String> sk = s.getStringList("sekil");
            if (sk.isEmpty() || sk.size() > 3) {
                throw yanlis("sekil 1-3 satir olmali");
            }
            int g = sk.get(0).length();
            for (String x : sk) {
                if (x.length() != g || g < 1 || g > 3) {
                    throw yanlis("sekil satirlari esit ve 1-3 karakter olmali");
                }
            }
            t.sekil = sk.toArray(new String[0]);
            ConfigurationSection a = s.getConfigurationSection("malzemeler");
            if (a == null) {
                throw yanlis("'malzemeler' eksik");
            }
            String hepsi = String.join("", sk);
            for (String k : a.getKeys(false)) {
                if (k.length() != 1 || k.equals(" ")) {
                    throw yanlis("malzeme harfi tek karakter olmali: '" + k + "'");
                }
                if (hepsi.indexOf(k.charAt(0)) >= 0) {
                    t.anahtar.put(k.charAt(0), malzeme(ns, a.getString(k)));
                }
            }
            for (char ch : hepsi.toCharArray()) {
                if (ch != ' ' && !t.anahtar.containsKey(ch)) {
                    throw yanlis("sekildeki '" + ch + "' icin malzeme yok");
                }
            }
            if (t.anahtar.isEmpty()) {
                throw yanlis("sekil bos");
            }
        } else if (t.tur == TarifTanim.Tur.SEKILSIZ) {
            for (String m : s.getStringList("malzemeler")) {
                t.malzemeler.add(malzeme(ns, m));
            }
            if (t.malzemeler.isEmpty() || t.malzemeler.size() > 9) {
                throw yanlis("sekilsiz tarifte 1-9 malzeme olmali");
            }
        } else {
            t.malzemeler.add(malzeme(ns, s.getString("malzeme")));
            t.sure = s.getInt("sure", t.tur == TarifTanim.Tur.FIRIN ? 200 : t.tur == TarifTanim.Tur.KAMP_ATESI ? 600 : 100);
            if (t.sure < 1 || t.sure > 32000) {
                throw yanlis("sure (tick) 1-32000 olmali");
            }
            t.xp = (float) Math.max(0, s.getDouble("xp"));
        }
        c.tarifler.add(t);
    }

    private String malzeme(String ns, String s) {
        if (s == null) {
            throw yanlis("malzeme eksik");
        }
        StringBuilder sb = new StringBuilder();
        for (String p : s.split("\\|")) {
            String k = kaynak(ns, p);
            if (!kaynakVar(k)) {
                throw yanlis("malzeme yok: '" + p.trim() + "'");
            }
            if (sb.length() > 0) {
                sb.append('|');
            }
            sb.append(k);
        }
        return sb.toString();
    }
}
