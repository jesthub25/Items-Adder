package com.jestron.ozelesya.paket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.jestron.ozelesya.blok.MantarDurum;
import com.jestron.ozelesya.icerik.EmojiTanim;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.icerik.Icerik;
import com.jestron.ozelesya.icerik.Materyaller;
import com.jestron.ozelesya.icerik.Rapor;
import com.jestron.ozelesya.util.Dosya;
import com.jestron.ozelesya.util.Surum;
import org.bukkit.Material;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Tek zip'te 1.16 - 26.x istemcilerin hepsinin okuyabildigi kaynak paketini uretir. Bukkit'e dokunmaz,
 * arka planda calisir. Ayni icerik her zaman bayt bayt ayni zip'i verir (istemci onbellegi bosa gitmez).
 */
public final class PaketOlusturucu {

    /** 1.20.2 oncesi istemciler araligi okumaz; 1.21.9+ istemciler 15'ten kucuk ana bicimi reddeder. */
    static final int EN_AZ_BICIM = 15;
    static final int EN_COK_BICIM = 9999;
    private static final long EN_COK_BAYT = 512L * 1024 * 1024;
    private static final Pattern GECERLI = Pattern.compile("[a-z0-9/._-]+");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    /** Uretim sonucu. */
    public static final class Sonuc {
        public final byte[] zip;
        public final byte[] sha1;
        public final Rapor rapor;
        public final int dosyaSayisi;

        Sonuc(byte[] zip, byte[] sha1, Rapor rapor, int dosyaSayisi) {
            this.zip = zip;
            this.sha1 = sha1;
            this.rapor = rapor;
            this.dosyaSayisi = dosyaSayisi;
        }
    }

    private final Icerik icerik;
    private final File icerikKlasoru;
    private final File ekKlasoru;
    private final Surum surum;
    private final String aciklama;
    private final TreeMap<String, byte[]> dosyalar = new TreeMap<>();
    private final Rapor rapor = new Rapor();
    private final TreeSet<String> ekDokular = new TreeSet<>();
    private long okunan;

    public PaketOlusturucu(Icerik icerik, File icerikKlasoru, File ekKlasoru, Surum surum, String aciklama) {
        this.icerik = icerik;
        this.icerikKlasoru = icerikKlasoru;
        this.ekKlasoru = ekKlasoru;
        this.surum = surum;
        this.aciklama = aciklama;
    }

    public Sonuc olustur() throws IOException {
        ekPaketler();
        icerikDosyalari();
        esyaModelleri();
        blokDurumlari();
        yaziTipi();
        atlas();
        mcmeta();
        byte[] zip = zipYaz();
        return new Sonuc(zip, Dosya.sha1(zip), rapor, dosyalar.size());
    }

    // ------------------------------------------------------------------ dis paketler

    private void ekPaketler() throws IOException {
        File[] l = ekKlasoru.listFiles();
        if (l == null) {
            return;
        }
        Arrays.sort(l);
        for (File f : l) {
            Map<String, byte[]> d = new TreeMap<>();
            if (f.isDirectory()) {
                for (File x : Dosya.agac(f)) {
                    d.put(Dosya.goreli(f, x), oku(x));
                }
            } else if (f.getName().toLowerCase(Locale.ROOT).endsWith(".zip")) {
                try (ZipInputStream z = new ZipInputStream(new FileInputStream(f))) {
                    ZipEntry e;
                    while ((e = z.getNextEntry()) != null) {
                        if (!e.isDirectory()) {
                            d.put(e.getName().replace('\\', '/'), sinirliOku(z));
                        }
                    }
                } catch (IOException | IllegalArgumentException e) {
                    rapor.hata("paket-ekle/" + f.getName(), "zip okunamadi: " + e.getMessage());
                    continue;
                }
            } else {
                continue;
            }
            ekle(f.getName(), d);
        }
    }

    private void ekle(String ad, Map<String, byte[]> d) {
        String on = null;
        for (String k : d.keySet()) {
            if (k.equals("pack.mcmeta") || k.endsWith("/pack.mcmeta")) {
                String o = k.substring(0, k.length() - 11);
                on = on == null || o.length() < on.length() ? o : on;
            }
        }
        if (on == null) {
            rapor.hata("paket-ekle/" + ad, "pack.mcmeta bulunamadi, paket eklenmedi");
            return;
        }
        int n = 0;
        for (Map.Entry<String, byte[]> e : d.entrySet()) {
            if (!e.getKey().startsWith(on)) {
                continue;
            }
            String y = e.getKey().substring(on.length());
            if (y.equals("pack.png")) {
                dosyalar.put(y, e.getValue());
            } else if (y.startsWith("assets/")) {
                if (!GECERLI.matcher(y).matches() || y.contains("..")) {
                    rapor.uyari("paket-ekle/" + ad, "gecersiz dosya adi atlandi: " + y);
                    continue;
                }
                koy(y, e.getValue(), "paket-ekle/" + ad);
                n++;
            }
        }
        byte[] meta = d.get(on + "pack.mcmeta");
        if (new String(meta, StandardCharsets.UTF_8).contains("\"overlays\"")) {
            rapor.uyari("paket-ekle/" + ad, "surume ozel katmanlar (overlays) birlestirilmez, yalniz 'assets' alindi");
        }
        if (n == 0) {
            rapor.uyari("paket-ekle/" + ad, "'assets' klasoru bos");
        }
    }

    private byte[] oku(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            return sinirliOku(in);
        }
    }

    private byte[] sinirliOku(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(4096);
        byte[] t = new byte[8192];
        int n;
        while ((n = in.read(t)) > 0) {
            okunan += n;
            if (okunan > EN_COK_BAYT) {
                throw new IOException("paket cok buyuk (" + EN_COK_BAYT / 1048576 + " MB siniri)");
            }
            o.write(t, 0, n);
        }
        return o.toByteArray();
    }

    /** Dosyayi ekler; iki pakette de olan listeleri (yazi tipi, ses, atlas, model) birlestirir. */
    private void koy(String yol, byte[] veri, String kaynak) {
        byte[] eski = dosyalar.get(yol);
        if (eski != null && !Arrays.equals(eski, veri)) {
            byte[] b = birlestir(yol, eski, veri);
            if (b != null) {
                veri = b;
            } else {
                rapor.uyari(kaynak, "ayni dosya iki kaynakta var, bu kullanildi: " + yol);
            }
        }
        dosyalar.put(yol, veri);
    }

    private byte[] birlestir(String yol, byte[] a, byte[] b) {
        String dizi = yol.matches("assets/[^/]+/font/.+\\.json") ? "providers"
                : yol.matches("assets/[^/]+/atlases/.+\\.json") ? "sources"
                : yol.matches("assets/minecraft/models/item/.+\\.json") ? "overrides" : null;
        boolean ses = yol.matches("assets/[^/]+/sounds\\.json");
        if (dizi == null && !ses) {
            return null;
        }
        JsonObject x = json(a);
        JsonObject y = json(b);
        if (x == null || y == null) {
            return null;
        }
        if (dizi != null) {
            JsonArray t = new JsonArray();
            for (JsonObject o : new JsonObject[]{x, y}) {
                if (o.get(dizi) instanceof JsonArray) {
                    t.addAll(o.getAsJsonArray(dizi));
                }
            }
            for (Map.Entry<String, JsonElement> e : y.entrySet()) {
                x.add(e.getKey(), e.getValue());
            }
            x.add(dizi, t);
        } else {
            for (Map.Entry<String, JsonElement> e : y.entrySet()) {
                x.add(e.getKey(), e.getValue());
            }
        }
        return yaz(x);
    }

    @SuppressWarnings("deprecation")
    static JsonObject json(byte[] b) {
        try {
            String s = new String(b, StandardCharsets.UTF_8);
            if (!s.isEmpty() && s.charAt(0) == '\uFEFF') {
                s = s.substring(1);
            }
            JsonElement e = new JsonParser().parse(s);
            return e.isJsonObject() ? e.getAsJsonObject() : null;
        } catch (JsonParseException | IllegalStateException e) {
            return null;
        }
    }

    private static byte[] yaz(JsonElement e) {
        return GSON.toJson(e).getBytes(StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ icerik dosyalari

    private void icerikDosyalari() throws IOException {
        File png = new File(icerikKlasoru, "pack.png");
        if (png.isFile()) {
            dosyalar.put("pack.png", oku(png));
        }
        File[] paketler = icerikKlasoru.listFiles(File::isDirectory);
        if (paketler == null) {
            return;
        }
        Arrays.sort(paketler);
        for (File p : paketler) {
            String ns = p.getName();
            if (!ns.matches("[a-z0-9_]{1,64}") || ns.equals("minecraft")) {
                continue;
            }
            TreeMap<String, String> sesler = new TreeMap<>();
            List<File> modeller = new ArrayList<>();
            for (File f : Dosya.agac(p)) {
                String y = Dosya.goreli(p, f);
                boolean doku = y.startsWith("textures/");
                boolean model = y.startsWith("models/");
                boolean ses = y.startsWith("sounds/");
                if (!doku && !model && !ses) {
                    continue;
                }
                String yer = ns + "/" + y;
                if (!GECERLI.matcher(y).matches()) {
                    rapor.hata(yer, "dosya adinda buyuk harf, bosluk veya Turkce harf var; oyun bunu acamaz");
                } else if (doku && y.endsWith(".png")) {
                    byte[] b = oku(f);
                    if (pngDenetle(yer, b, new File(f.getPath() + ".mcmeta").isFile())) {
                        koy("assets/" + ns + "/" + y, b, yer);
                    }
                } else if (doku && y.endsWith(".png.mcmeta")) {
                    byte[] b = oku(f);
                    if (json(b) == null) {
                        rapor.hata(yer, "gecersiz JSON");
                    } else {
                        koy("assets/" + ns + "/" + y, b, yer);
                    }
                } else if (model && y.endsWith(".json")) {
                    modeller.add(f);
                } else if (ses && y.endsWith(".ogg")) {
                    koy("assets/" + ns + "/" + y, oku(f), yer);
                    String s = y.substring(7, y.length() - 4);
                    sesler.put(s.replace('/', '.'), ns + ":" + s);
                }
            }
            for (File f : modeller) {
                String y = Dosya.goreli(p, f);
                JsonObject m = json(oku(f));
                if (m == null) {
                    rapor.hata(ns + "/" + y, "model JSON'u bozuk");
                    continue;
                }
                modelDuzelt(ns, ns + "/" + y, m);
                koy("assets/" + ns + "/" + y, yaz(m), ns + "/" + y);
            }
            if (!sesler.isEmpty()) {
                JsonObject o = new JsonObject();
                for (Map.Entry<String, String> e : sesler.entrySet()) {
                    JsonObject s = new JsonObject();
                    JsonArray a = new JsonArray();
                    a.add(new JsonPrimitive(e.getValue()));
                    s.add("sounds", a);
                    o.add(e.getKey(), s);
                }
                koy("assets/" + ns + "/sounds.json", yaz(o), ns);
            }
        }
    }

    private boolean pngDenetle(String yer, byte[] b, boolean mcmeta) {
        PngBilgi i = PngBilgi.oku(b);
        if (i == null) {
            rapor.hata(yer, "gecerli bir PNG degil");
            return false;
        }
        if (yer.contains("/textures/item/") || yer.contains("/textures/block/")) {
            if (i.en != i.boy && !mcmeta) {
                rapor.uyari(yer, "kare degil (" + i.en + "x" + i.boy + "); animasyonsa .png.mcmeta dosyasi gerekli");
            } else if (i.en % 16 != 0) {
                rapor.uyari(yer, "genislik 16'nin kati degil (" + i.en + "); uzaktaki bloklar bulaniklasir");
            }
        }
        return true;
    }

    private boolean dokuVar(String kaynak) {
        int i = kaynak.indexOf(':');
        String ns = i < 0 ? "minecraft" : kaynak.substring(0, i);
        return ns.equals("minecraft") || dosyalar.containsKey("assets/" + ns + "/textures/" + kaynak.substring(i + 1) + ".png");
    }

    /** Blockbench ciktilarindaki on eksiz doku yollarini tamamlar, eksikleri bildirir. */
    private void modelDuzelt(String ns, String yer, JsonObject m) {
        if (!(m.get("textures") instanceof JsonObject)) {
            return;
        }
        JsonObject t = m.getAsJsonObject("textures");
        boolean esya = false;
        boolean blok = false;
        for (Map.Entry<String, JsonElement> e : new ArrayList<>(t.entrySet())) {
            if (!e.getValue().isJsonPrimitive()) {
                continue;
            }
            String v = e.getValue().getAsString();
            if (v.startsWith("#")) {
                continue;
            }
            if (v.indexOf(':') < 0 && dosyalar.containsKey("assets/" + ns + "/textures/" + v + ".png")) {
                v = ns + ":" + v;
                t.addProperty(e.getKey(), v);
            }
            if (!dokuVar(v)) {
                rapor.uyari(yer, "doku bulunamadi: " + v);
            }
            String y = v.substring(v.indexOf(':') + 1);
            esya |= y.startsWith("item/");
            blok |= !y.startsWith("item/");
            atlasaEkle(v);
        }
        if (esya && blok) {
            rapor.uyari(yer, "hem 'item/' hem baska klasordeki dokulari kullaniyor; 1.21.11+ istemcide bozuk gorunur, "
                    + "hepsini ayni klasore koyun");
        }
    }

    private void atlasaEkle(String doku) {
        String y = doku.substring(doku.indexOf(':') + 1);
        if (doku.indexOf(':') > 0 && !doku.startsWith("minecraft:") && !y.startsWith("item/") && !y.startsWith("block/")) {
            ekDokular.add(doku);
        }
    }

    // ------------------------------------------------------------------ esyalar

    private void esyaModelleri() {
        Map<Material, List<EsyaTanim>> m = new TreeMap<>();
        for (EsyaTanim e : icerik.esyalar.values()) {
            if (e.blok != null) {
                blokModeli(e);
            }
            if (e.doku != null || e.model != null || e.blok != null) {
                m.computeIfAbsent(e.materyal, k -> new ArrayList<>()).add(e);
            }
        }
        // Dis paketlerde ozel modeli olan materyaller 1.21.4+ bicimine de cevrilir.
        for (Material x : Material.values()) {
            if (Materyaller.destekli(x) && !m.containsKey(x)
                    && dosyalar.containsKey("assets/minecraft/models/item/" + adi(x) + ".json")) {
                m.put(x, new ArrayList<>());
            }
        }
        for (Map.Entry<Material, List<EsyaTanim>> e : m.entrySet()) {
            materyalModeli(e.getKey(), e.getValue());
        }
    }

    private static String adi(Material m) {
        return m.name().toLowerCase(Locale.ROOT);
    }

    private String modelYolu(EsyaTanim e) {
        if (e.model != null) {
            String[] p = e.model.split(":", 2);
            String y = "assets/" + p[0] + "/models/" + p[1] + ".json";
            byte[] b = dosyalar.get(y);
            if (b == null) {
                if (!p[0].equals("minecraft")) {
                    rapor.hata(e.id, "model dosyasi yok: icerik/" + p[0] + "/models/" + p[1] + ".json");
                }
                return e.model;
            }
            if (e.mobilya != null) {
                return mobilyaModeli(e, json(b));
            }
            return e.model;
        }
        if (e.doku != null) {
            if (!dokuVar(e.doku)) {
                dokuYok(e.id, e.doku);
            }
            atlasaEkle(e.doku);
            JsonObject t = new JsonObject();
            t.addProperty("layer0", e.doku);
            JsonObject o = new JsonObject();
            o.addProperty("parent", "minecraft:item/" + (e.elde ? "handheld" : "generated"));
            o.add("textures", t);
            dosyalar.put("assets/ozelesya/models/esya/" + e.ns + "/" + e.ad + ".json", yaz(o));
            return "ozelesya:esya/" + e.ns + "/" + e.ad;
        }
        return "ozelesya:blok/" + e.ns + "/" + e.ad;
    }

    private void dokuYok(String id, String d) {
        String[] p = d.split(":", 2);
        rapor.hata(id, "doku dosyasi yok: icerik/" + p[0] + "/textures/" + p[1] + ".png");
    }

    /** Esya cercevesi (yukari bakan) icindeki modeli gercek boyutunda ve dik gosterir. */
    private String mobilyaModeli(EsyaTanim e, JsonObject m) {
        if (m == null) {
            return e.model;
        }
        JsonObject g = m.get("display") instanceof JsonObject ? m.getAsJsonObject("display") : new JsonObject();
        if (g.has("fixed")) {
            return e.model;
        }
        JsonObject f = new JsonObject();
        f.add("rotation", uclu(-90, 0, 0));
        f.add("translation", uclu(0, 0, -16));
        f.add("scale", uclu(2, 2, 2));
        g.add("fixed", f);
        JsonObject o = new JsonObject();
        o.addProperty("parent", e.model);
        o.add("display", g);
        dosyalar.put("assets/ozelesya/models/mobilya/" + e.ns + "/" + e.ad + ".json", yaz(o));
        return "ozelesya:mobilya/" + e.ns + "/" + e.ad;
    }

    private static JsonArray uclu(Number a, Number b, Number c) {
        JsonArray r = new JsonArray();
        r.add(new JsonPrimitive(a));
        r.add(new JsonPrimitive(b));
        r.add(new JsonPrimitive(c));
        return r;
    }

    private void materyalModeli(Material mat, List<EsyaTanim> l) {
        String ad = adi(mat);
        String vanilla = "minecraft:item/" + ad;
        String eskiYol = "assets/minecraft/models/item/" + ad + ".json";
        String yeniYol = "assets/minecraft/items/" + ad + ".json";

        // numara -> model; dis paketten gelenler korunur
        TreeMap<Integer, JsonElement> eski = new TreeMap<>();
        TreeMap<Integer, JsonElement> yeni = new TreeMap<>();
        JsonArray digerleri = new JsonArray();
        JsonObject taban = dosyalar.containsKey(eskiYol) ? json(dosyalar.get(eskiYol)) : null;
        if (taban == null) {
            taban = new JsonObject();
        }
        if (!taban.has("parent") && !taban.has("elements")) {
            taban.addProperty("parent", "minecraft:item/" + Materyaller.ustModel(mat));
        }
        if (!taban.has("textures") && !taban.has("elements")) {
            JsonObject t = new JsonObject();
            t.addProperty("layer0", vanilla);
            taban.add("textures", t);
        }
        if (taban.get("overrides") instanceof JsonArray) {
            for (JsonElement x : taban.getAsJsonArray("overrides")) {
                Integer no = saltModelNo(x);
                if (no != null) {
                    JsonElement md = x.getAsJsonObject().get("model");
                    eski.put(no, md);
                    yeni.put(no, model(md.getAsString()));
                } else {
                    digerleri.add(x);
                }
            }
        }
        JsonElement yedek = model(vanilla);
        JsonObject yeniDosya = dosyalar.containsKey(yeniYol) ? json(dosyalar.get(yeniYol)) : null;
        JsonObject kok = yeniDosya != null && yeniDosya.get("model") instanceof JsonObject
                ? yeniDosya.getAsJsonObject("model") : null;
        if (kok != null) {
            if (modelNoSecici(kok)) {
                for (JsonElement x : kok.getAsJsonArray("entries")) {
                    JsonObject o = x.getAsJsonObject();
                    yeni.put((int) Math.ceil(o.get("threshold").getAsDouble()), o.get("model"));
                }
                if (kok.has("fallback")) {
                    yedek = kok.get("fallback");
                }
            } else {
                yedek = kok;
            }
        }
        for (EsyaTanim e : l) {
            String m = modelYolu(e);
            if (eski.containsKey(e.modelNo) || yeni.containsKey(e.modelNo)) {
                rapor.uyari(e.id, "model numarasi " + e.modelNo + " dis pakette de kullaniliyor (" + ad
                        + "); config'te kimlik.baslangic-model-no degerini degistirin");
            }
            eski.put(e.modelNo, new JsonPrimitive(m));
            yeni.put(e.modelNo, model(m));
        }
        // Secim "en az" mantigiyla calisir: bizden sonraki bos numara vanilla'ya dondurulur ki
        // baska eklentilerin numaralari bizim modelimizle gorunmesin.
        for (EsyaTanim e : l) {
            if (!eski.containsKey(e.modelNo + 1)) {
                eski.put(e.modelNo + 1, new JsonPrimitive(vanilla));
            }
            if (!yeni.containsKey(e.modelNo + 1)) {
                yeni.put(e.modelNo + 1, yedek);
            }
        }
        if (eski.isEmpty() && yeni.isEmpty()) {
            return;
        }
        JsonArray o = new JsonArray();
        o.addAll(digerleri);
        for (Map.Entry<Integer, JsonElement> e : eski.entrySet()) {
            JsonObject p = new JsonObject();
            p.addProperty("custom_model_data", e.getKey());
            JsonObject x = new JsonObject();
            x.add("predicate", p);
            x.add("model", e.getValue());
            o.add(x);
        }
        taban.add("overrides", o);
        dosyalar.put(eskiYol, yaz(taban));

        JsonArray g = new JsonArray();
        for (Map.Entry<Integer, JsonElement> e : yeni.entrySet()) {
            JsonObject x = new JsonObject();
            x.addProperty("threshold", e.getKey());
            x.add("model", e.getValue());
            g.add(x);
        }
        JsonObject s = new JsonObject();
        s.addProperty("type", "minecraft:range_dispatch");
        s.addProperty("property", "minecraft:custom_model_data");
        s.add("fallback", yedek);
        s.add("entries", g);
        JsonObject d = yeniDosya == null ? new JsonObject() : yeniDosya;
        d.add("model", s);
        dosyalar.put(yeniYol, yaz(d));
    }

    private static JsonObject model(String m) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:model");
        o.addProperty("model", m);
        return o;
    }

    /** Yalniz custom_model_data'ya bakan override ise numarasi. */
    private static Integer saltModelNo(JsonElement x) {
        if (!x.isJsonObject() || !(x.getAsJsonObject().get("predicate") instanceof JsonObject)
                || !(x.getAsJsonObject().get("model") instanceof JsonPrimitive)) {
            return null;
        }
        JsonObject p = x.getAsJsonObject().getAsJsonObject("predicate");
        return p.entrySet().size() == 1 && p.get("custom_model_data") instanceof JsonPrimitive
                ? (Integer) p.get("custom_model_data").getAsInt() : null;
    }

    private static boolean modelNoSecici(JsonObject o) {
        return metin(o, "type").endsWith("range_dispatch") && metin(o, "property").endsWith("custom_model_data")
                && !o.has("scale") && (!o.has("index") || o.get("index").getAsInt() == 0)
                && o.get("entries") instanceof JsonArray;
    }

    private static String metin(JsonObject o, String k) {
        return o.get(k) instanceof JsonPrimitive ? o.get(k).getAsString() : "";
    }

    // ------------------------------------------------------------------ bloklar

    private void blokModeli(EsyaTanim e) {
        JsonObject o = new JsonObject();
        if (e.blok.model != null) {
            String[] p = e.blok.model.split(":", 2);
            if (!p[0].equals("minecraft") && !dosyalar.containsKey("assets/" + p[0] + "/models/" + p[1] + ".json")) {
                rapor.hata(e.id, "blok modeli yok: icerik/" + p[0] + "/models/" + p[1] + ".json");
            }
            o.addProperty("parent", e.blok.model);
        } else {
            JsonObject t = new JsonObject();
            t.addProperty("particle", e.blok.dokular[2]);
            for (int i = 0; i < 6; i++) {
                String d = e.blok.dokular[i];
                t.addProperty(MantarDurum.YUZLER[i], d);
                if (!dokuVar(d) && Arrays.asList(e.blok.dokular).indexOf(d) == i) {
                    dokuYok(e.id, d);
                }
                atlasaEkle(d);
            }
            o.addProperty("parent", "minecraft:block/cube");
            o.add("textures", t);
        }
        dosyalar.put("assets/ozelesya/models/blok/" + e.ns + "/" + e.ad + ".json", yaz(o));
    }

    private void blokDurumlari() {
        Map<Integer, String> kodlar = new HashMap<>();
        for (EsyaTanim e : icerik.esyalar.values()) {
            if (e.blok != null) {
                kodlar.put(e.blok.kod, "ozelesya:blok/" + e.ns + "/" + e.ad);
            }
        }
        for (int t = 0; t < 3; t++) {
            boolean var = false;
            for (int b = 0; b < 64; b++) {
                var |= kodlar.containsKey(t * 64 + b);
            }
            if (!var) {
                continue;
            }
            String tur = MantarDurum.TURLER[t];
            JsonObject v = new JsonObject();
            for (int b = 0; b < 64; b++) {
                String m = kodlar.get(t * 64 + b);
                if (m == null) {
                    // Ozel olmayan her durum vanilla ile birebir ayni gorunur.
                    m = "ozelesya:mantar/" + tur + "_" + b;
                    JsonObject d = new JsonObject();
                    d.addProperty("particle", "minecraft:block/" + tur);
                    for (int i = 0; i < 6; i++) {
                        d.addProperty(MantarDurum.YUZLER[i], (b & (1 << i)) != 0 ? "minecraft:block/" + tur
                                : "minecraft:block/mushroom_block_inside");
                    }
                    JsonObject o = new JsonObject();
                    o.addProperty("parent", "minecraft:block/cube");
                    o.add("textures", d);
                    dosyalar.put("assets/ozelesya/models/mantar/" + tur + "_" + b + ".json", yaz(o));
                }
                JsonObject x = new JsonObject();
                x.addProperty("model", m);
                v.add(MantarDurum.ozellikler(t * 64 + b), x);
            }
            JsonObject o = new JsonObject();
            o.add("variants", v);
            String yol = "assets/minecraft/blockstates/" + tur + ".json";
            if (dosyalar.containsKey(yol)) {
                rapor.uyari("paket-ekle", tur + " blok durumlari dis pakette de var; OzelEsya'ninki kullanildi");
            }
            dosyalar.put(yol, yaz(o));
        }
    }

    // ------------------------------------------------------------------ emoji, atlas, meta

    private void yaziTipi() {
        JsonArray p = new JsonArray();
        for (EmojiTanim e : icerik.emojiler.values()) {
            if (!dokuVar(e.doku)) {
                dokuYok("emoji " + e.id, e.doku);
                continue;
            }
            JsonObject o = new JsonObject();
            o.addProperty("type", "bitmap");
            o.addProperty("file", e.doku + ".png");
            o.addProperty("ascent", e.cikinti);
            o.addProperty("height", e.yukseklik);
            JsonArray c = new JsonArray();
            c.add(new JsonPrimitive(String.valueOf(e.karakter)));
            o.add("chars", c);
            p.add(o);
        }
        if (p.size() > 0) {
            JsonObject o = new JsonObject();
            o.add("providers", p);
            koy("assets/minecraft/font/default.json", yaz(o), "emoji");
        }
    }

    private void atlas() {
        if (ekDokular.isEmpty()) {
            return;
        }
        JsonArray s = new JsonArray();
        for (String d : ekDokular) {
            JsonObject o = new JsonObject();
            o.addProperty("type", "single");
            o.addProperty("resource", d);
            s.add(o);
        }
        JsonObject o = new JsonObject();
        o.add("sources", s);
        koy("assets/minecraft/atlases/blocks.json", yaz(o), "atlas");
    }

    private void mcmeta() {
        JsonObject r = new JsonObject();
        r.addProperty("min_inclusive", EN_AZ_BICIM);
        r.addProperty("max_inclusive", EN_COK_BICIM);
        JsonObject p = new JsonObject();
        p.addProperty("pack_format", Math.max(EN_AZ_BICIM, surum.paketBicimi()));
        p.add("supported_formats", r);
        p.addProperty("min_format", EN_AZ_BICIM);
        p.addProperty("max_format", EN_COK_BICIM);
        p.addProperty("description", aciklama);
        JsonObject o = new JsonObject();
        o.add("pack", p);
        dosyalar.put("pack.mcmeta", yaz(o));
    }

    private byte[] zipYaz() throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(1 << 16);
        try (ZipOutputStream z = new ZipOutputStream(b)) {
            z.setLevel(Deflater.BEST_COMPRESSION);
            for (Map.Entry<String, byte[]> e : dosyalar.entrySet()) {
                ZipEntry x = new ZipEntry(e.getKey());
                x.setTime(1577880000000L);
                z.putNextEntry(x);
                z.write(e.getValue());
                z.closeEntry();
            }
        }
        return b.toByteArray();
    }

    /** Dosyayi diske yazar (harici barindirma icin yuklenecek dosya). */
    public static void kaydet(Sonuc s, File hedef) throws IOException {
        if (hedef.isFile() && Arrays.equals(Dosya.sha1(Files.readAllBytes(hedef.toPath())), s.sha1)) {
            return;
        }
        Dosya.atomikYaz(hedef.toPath(), s.zip);
    }
}
