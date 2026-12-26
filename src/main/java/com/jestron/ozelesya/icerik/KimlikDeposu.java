package com.jestron.ozelesya.icerik;

import com.jestron.ozelesya.blok.MantarDurum;
import com.jestron.ozelesya.util.Dosya;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Kalici kimlikler: bir esyanin model numarasi, blogunun durumu ve emojinin karakteri bir kez verilir,
 * icerik silinse bile asla baskasina verilmez. Boylece eldeki esyalar ve dunyadaki bloklar kaymaz.
 */
public final class KimlikDeposu {

    public static final int EMOJI_ILK = 0xEA00;
    public static final int EMOJI_SON = 0xF8FF;

    private final Path dosya;
    private final Map<String, Integer> model = new TreeMap<>();
    private final Map<String, Integer> blok = new TreeMap<>();
    private final Map<String, Integer> emoji = new TreeMap<>();
    private boolean degisti;

    public KimlikDeposu(Path dosya) {
        this.dosya = dosya;
    }

    /** @throws IOException dosya var ama okunamiyor: bu durumda uzerine yazilmamali */
    public void yukle() throws IOException {
        Path yedek = dosya.resolveSibling(dosya.getFileName() + ".yedek");
        if (!Files.exists(dosya) && !Files.exists(yedek)) {
            return;
        }
        IOException ilk = null;
        for (Path p : new Path[]{dosya, yedek}) {
            if (!Files.exists(p)) {
                continue;
            }
            try {
                oku(Files.readAllLines(p, StandardCharsets.UTF_8));
                return;
            } catch (IOException | RuntimeException e) {
                IOException io = e instanceof IOException ? (IOException) e : new IOException(e);
                if (ilk == null) {
                    ilk = io;
                }
            }
        }
        throw ilk != null ? ilk : new IOException("kimlik dosyasi okunamadi");
    }

    private void oku(List<String> satirlar) throws IOException {
        model.clear();
        blok.clear();
        emoji.clear();
        boolean son = false;
        for (String s : satirlar) {
            if (s.isEmpty() || s.charAt(0) == '#') {
                son |= s.equals("#SON");
                continue;
            }
            String[] p = s.split(" ");
            if (p.length != 3) {
                throw new IOException("bozuk satir: " + s);
            }
            Map<String, Integer> m = p[0].equals("model") ? model : p[0].equals("blok") ? blok
                    : p[0].equals("emoji") ? emoji : null;
            if (m == null) {
                throw new IOException("bozuk satir: " + s);
            }
            m.put(p[1], Integer.parseInt(p[2]));
        }
        if (!son) {
            throw new IOException("dosya yarim kalmis");
        }
    }

    public void kaydet() throws IOException {
        if (!degisti) {
            return;
        }
        StringBuilder sb = new StringBuilder("# OzelEsya kalici kimlikleri. ELLE DEGISTIRMEYIN, SILMEYIN:\n"
                + "# silinirse eldeki esyalarin ve dunyadaki bloklarin gorunumu karisir.\n");
        yaz(sb, "model", model);
        yaz(sb, "blok", blok);
        yaz(sb, "emoji", emoji);
        sb.append("#SON\n");
        String metin = sb.toString();
        Dosya.atomikYaz(dosya, metin);
        Dosya.atomikYaz(dosya.resolveSibling(dosya.getFileName() + ".yedek"), metin);
        degisti = false;
    }

    private static void yaz(StringBuilder sb, String tur, Map<String, Integer> m) {
        for (Map.Entry<String, Integer> e : m.entrySet()) {
            sb.append(tur).append(' ').append(e.getKey()).append(' ').append(e.getValue()).append('\n');
        }
    }

    public int modelNo(String id, int baslangic) {
        Integer v = model.get(id);
        if (v == null) {
            int n = baslangic;
            for (int x : model.values()) {
                n = Math.max(n, x + 1);
            }
            v = n;
            model.put(id, v);
            degisti = true;
        }
        return v;
    }

    /** @return durum kodu; yer kalmadiysa -1 */
    public int blokKodu(String id) {
        Integer v = blok.get(id);
        if (v != null) {
            return v;
        }
        Set<Integer> dolu = new HashSet<>(blok.values());
        for (int k : MantarDurum.kullanilabilir()) {
            if (!dolu.contains(k)) {
                blok.put(id, k);
                degisti = true;
                return k;
            }
        }
        return -1;
    }

    /** @return karakter kodu; yer kalmadiysa -1 */
    public int emojiKodu(String id) {
        Integer v = emoji.get(id);
        if (v != null) {
            return v;
        }
        int n = EMOJI_ILK;
        for (int x : emoji.values()) {
            n = Math.max(n, x + 1);
        }
        if (n > EMOJI_SON) {
            return -1;
        }
        emoji.put(id, n);
        degisti = true;
        return n;
    }

    /** Durumu kayitli blok id'leri (icerigi silinmis olanlar dahil). */
    public Map<String, Integer> bloklar() {
        return blok;
    }
}
