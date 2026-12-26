package com.jestron.ozelesya.komut;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EmojiTanim;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.icerik.Rapor;
import com.jestron.ozelesya.Mesajlar;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** /ozelesya */
public final class AnaKomut implements CommandExecutor, TabCompleter {

    private static final List<String> ALT = Arrays.asList(
            "menu", "ver", "liste", "bilgi", "emoji", "paket", "yenile", "kontrol", "onar");

    private final OzelEsya p;

    public AnaKomut(OzelEsya p) {
        this.p = p;
    }

    private static String izin(String alt) {
        switch (alt) {
            case "yenile":
            case "kontrol":
            case "onar":
                return "ozelesya.yonetim";
            case "bilgi":
            case "liste":
                return "ozelesya.menu";
            case "paket":
                return "ozelesya.paket";
            default:
                return "ozelesya." + alt;
        }
    }

    @Override
    public boolean onCommand(CommandSender k, Command c, String etiket, String[] a) {
        Mesajlar m = p.mesajlar();
        String alt = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        if (!ALT.contains(alt)) {
            for (String s : m.al("komut.yardim", "komut", etiket).split("\n")) {
                k.sendMessage(s);
            }
            return true;
        }
        if (!k.hasPermission(izin(alt))) {
            m.gonder(k, "komut.izin-yok");
            return true;
        }
        switch (alt) {
            case "menu":
                if (!(k instanceof Player)) {
                    m.gonder(k, "komut.yalniz-oyuncu");
                } else if (p.icerik().esyalar.isEmpty()) {
                    m.gonder(k, "komut.icerik-bos");
                } else {
                    Menu.ac(p, (Player) k, a.length > 1 && p.icerik().kategoriler.contains(a[1]) ? a[1] : null, 0);
                }
                break;
            case "ver":
                ver(k, a, etiket);
                break;
            case "liste":
                liste(k, a);
                break;
            case "bilgi":
                bilgi(k);
                break;
            case "emoji":
                emoji(k);
                break;
            case "paket":
                paket(k, a, etiket);
                break;
            case "yenile":
                m.gonder(k, "komut.yenileniyor");
                p.yenile(k);
                break;
            case "kontrol":
                kontrol(k);
                break;
            default:
                onar(k);
        }
        return true;
    }

    private void ver(CommandSender k, String[] a, String etiket) {
        Mesajlar m = p.mesajlar();
        if (a.length < 3) {
            m.gonder(k, "komut.ver-kullanim", "komut", etiket);
            return;
        }
        Player o = Bukkit.getPlayerExact(a[1]);
        if (o == null) {
            m.gonder(k, "komut.oyuncu-yok", "oyuncu", a[1]);
            return;
        }
        EsyaTanim t = p.icerik().bul(a[2].toLowerCase(Locale.ROOT));
        if (t == null) {
            m.gonder(k, "komut.esya-yok", "esya", a[2]);
            return;
        }
        int n = 1;
        if (a.length > 3) {
            try {
                n = Integer.parseInt(a[3]);
            } catch (NumberFormatException e) {
                n = 0;
            }
            if (n < 1 || n > 36 * Math.max(1, t.materyal.getMaxStackSize())) {
                m.gonder(k, "komut.adet-hatali");
                return;
            }
        }
        p.oyuncuyaVer(o, t, n);
        m.gonder(k, "komut.verildi", "oyuncu", o.getName(), "esya", t.id, "adet", String.valueOf(n));
    }

    private void liste(CommandSender k, String[] a) {
        List<String> l = new ArrayList<>(p.icerik().esyalar.keySet());
        int son = Math.max(1, (l.size() + 14) / 15);
        int s = 1;
        if (a.length > 1) {
            try {
                s = Math.max(1, Math.min(son, Integer.parseInt(a[1])));
            } catch (NumberFormatException ignored) {
                // ilk sayfa
            }
        }
        p.mesajlar().gonder(k, "komut.liste-baslik", "sayi", String.valueOf(l.size()), "sayfa", String.valueOf(s),
                "toplam", String.valueOf(son));
        for (String x : l.subList((s - 1) * 15, Math.min(l.size(), s * 15))) {
            EsyaTanim t = p.icerik().esya(x);
            k.sendMessage(p.mesajlar().al("komut.liste-satir", "esya", x, "tur", t.blok != null ? "blok"
                    : t.mobilya != null ? "mobilya" : "esya", "materyal", t.materyal.name()));
        }
    }

    private void bilgi(CommandSender k) {
        if (!(k instanceof Player)) {
            p.mesajlar().gonder(k, "komut.yalniz-oyuncu");
            return;
        }
        String id = p.fabrika().kimlik(((Player) k).getInventory().getItemInMainHand());
        EsyaTanim t = p.icerik().esya(id);
        if (id == null) {
            p.mesajlar().gonder(k, "komut.ozel-degil");
        } else if (t == null) {
            p.mesajlar().gonder(k, "komut.esya-yok", "esya", id);
        } else {
            p.mesajlar().gonder(k, "komut.bilgi", "esya", id, "materyal", t.materyal.name(),
                    "model", String.valueOf(t.modelNo));
        }
    }

    private void emoji(CommandSender k) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (EmojiTanim e : p.icerik().emojiAdlari.values()) {
            if (e.sohbette && (e.izin == null || e.izin.isEmpty() || k.hasPermission(e.izin))) {
                sb.append(n == 0 ? "" : "  ").append("\u00a7f").append(e.karakter).append(" \u00a77:").append(e.ad).append(':');
                n++;
            }
        }
        p.mesajlar().gonder(k, "komut.emoji-baslik", "sayi", String.valueOf(n));
        if (n > 0) {
            k.sendMessage(sb.toString());
        }
    }

    private void paket(CommandSender k, String[] a, String etiket) {
        Mesajlar m = p.mesajlar();
        String s = a.length < 2 ? "" : a[1].toLowerCase(Locale.ROOT);
        switch (s) {
            case "olustur":
                m.gonder(k, "paket.uretiliyor");
                p.paket().uret(p.icerik(), r -> {
                    if (r == null) {
                        m.gonder(k, "paket.uretilemedi");
                    } else {
                        p.paketRaporla(k, r);
                    }
                });
                break;
            case "gonder": {
                List<Player> l = new ArrayList<>();
                if (a.length > 2 && a[2].equalsIgnoreCase("hepsi")) {
                    l.addAll(Bukkit.getOnlinePlayers());
                } else if (a.length > 2) {
                    Player o = Bukkit.getPlayerExact(a[2]);
                    if (o == null) {
                        m.gonder(k, "komut.oyuncu-yok", "oyuncu", a[2]);
                        return;
                    }
                    l.add(o);
                } else if (k instanceof Player) {
                    l.add((Player) k);
                }
                int n = 0;
                for (Player o : l) {
                    n += p.paket().gonder(o) ? 1 : 0;
                }
                m.gonder(k, n == 0 ? "paket.gonderilemedi" : "paket.gonderildi", "sayi", String.valueOf(n));
                break;
            }
            case "durum":
                if (p.paket().sonuc() == null) {
                    m.gonder(k, "paket.yok");
                } else {
                    p.paketRaporla(k, p.paket().sonuc());
                    if (k instanceof Player) {
                        String u = p.paket().url((Player) k);
                        k.sendMessage("\u00a77" + (u == null ? "-" : u));
                    }
                }
                break;
            default:
                m.gonder(k, "paket.kullanim", "komut", etiket);
        }
    }

    private void kontrol(CommandSender k) {
        List<String> h = new ArrayList<>();
        List<String> u = new ArrayList<>();
        for (Rapor r : new Rapor[]{p.icerik().rapor, p.paket().sonuc() == null ? null : p.paket().sonuc().rapor}) {
            if (r != null) {
                h.addAll(r.hatalar);
                u.addAll(r.uyarilar);
            }
        }
        p.mesajlar().gonder(k, "komut.kontrol-baslik", "hata", String.valueOf(h.size()), "uyari", String.valueOf(u.size()));
        int n = 0;
        for (String x : h) {
            if (n++ < 30) {
                k.sendMessage("\u00a7c\u2716 " + x);
            }
        }
        for (String x : u) {
            if (n++ < 30) {
                k.sendMessage("\u00a7e! " + x);
            }
        }
        if (n > 30) {
            p.mesajlar().gonder(k, "komut.kontrol-devam", "sayi", String.valueOf(n - 30));
        }
    }

    private void onar(CommandSender k) {
        if (!(k instanceof Player)) {
            p.mesajlar().gonder(k, "komut.yalniz-oyuncu");
            return;
        }
        if (p.depo() == null) {
            p.mesajlar().gonder(k, "komut.onarildi", "sayi", "0");
            return;
        }
        Player o = (Player) k;
        Chunk c = o.getLocation().getChunk();
        int n = 0;
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (o.getWorld().isChunkLoaded(c.getX() + x, c.getZ() + z)) {
                    n += p.depo().chunkDuzelt(o.getWorld().getChunkAt(c.getX() + x, c.getZ() + z));
                }
            }
        }
        p.mesajlar().gonder(k, "komut.onarildi", "sayi", String.valueOf(n));
    }

    @Override
    public List<String> onTabComplete(CommandSender k, Command c, String etiket, String[] a) {
        List<String> l = new ArrayList<>();
        if (a.length == 1) {
            for (String s : ALT) {
                if (k.hasPermission(izin(s))) {
                    l.add(s);
                }
            }
        } else if (!k.hasPermission(izin(a[0].toLowerCase(Locale.ROOT)))) {
            return Collections.emptyList();
        } else if (a[0].equalsIgnoreCase("ver")) {
            if (a.length == 2) {
                return null; // oyuncu adlari
            }
            if (a.length == 3) {
                l.addAll(p.icerik().esyalar.keySet());
            } else if (a.length == 4) {
                l.addAll(Arrays.asList("1", "16", "64"));
            }
        } else if (a[0].equalsIgnoreCase("menu") && a.length == 2) {
            l.addAll(p.icerik().kategoriler);
        } else if (a[0].equalsIgnoreCase("paket")) {
            if (a.length == 2) {
                l.addAll(Arrays.asList("olustur", "gonder", "durum"));
            } else if (a.length == 3 && a[1].equalsIgnoreCase("gonder")) {
                l.add("hepsi");
                for (Player o : Bukkit.getOnlinePlayers()) {
                    l.add(o.getName());
                }
            }
        }
        String y = a[a.length - 1].toLowerCase(Locale.ROOT);
        l.removeIf(s -> {
            String t = s.toLowerCase(Locale.ROOT);
            return !t.startsWith(y) && !(t.indexOf(':') >= 0 && t.substring(t.indexOf(':') + 1).startsWith(y));
        });
        return l;
    }
}
