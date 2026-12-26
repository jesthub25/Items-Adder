package com.jestron.ozelesya.komut;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EsyaTanim;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Kategori ve esya gezgini. */
public final class Menu implements InventoryHolder {

    private static final int SAYFA = 45;

    private final OzelEsya p;
    private final Inventory env;
    /** null = kategori listesi */
    private final String kategori;
    private final int sayfa;
    private final int sonSayfa;
    private final List<Object> icerik = new ArrayList<>();

    private Menu(OzelEsya p, String kategori, int sayfa) {
        this.p = p;
        this.kategori = kategori;
        List<Object> l = new ArrayList<>();
        if (kategori == null) {
            l.addAll(p.icerik().kategoriler);
        } else {
            for (EsyaTanim t : p.icerik().hepsi()) {
                if (!t.gizli && t.kategori.equals(kategori)) {
                    l.add(t);
                }
            }
        }
        this.sonSayfa = Math.max(0, (l.size() - 1) / SAYFA);
        this.sayfa = Math.max(0, Math.min(sonSayfa, sayfa));
        this.env = Bukkit.createInventory(this, 54, p.mesajlar().al(kategori == null ? "menu.baslik" : "menu.kategori-baslik",
                "kategori", kategori == null ? "" : kategori, "sayfa", String.valueOf(this.sayfa + 1),
                "toplam", String.valueOf(sonSayfa + 1)));
        for (int i = this.sayfa * SAYFA; i < Math.min(l.size(), (this.sayfa + 1) * SAYFA); i++) {
            Object o = l.get(i);
            icerik.add(o);
            env.setItem(icerik.size() - 1, o instanceof EsyaTanim ? p.fabrika().ver((EsyaTanim) o, 1) : simge((String) o));
        }
        if (this.sayfa > 0) {
            env.setItem(45, dugme(Material.ARROW, "menu.onceki"));
        }
        if (kategori != null) {
            env.setItem(49, dugme(Material.BARRIER, "menu.geri"));
        }
        if (this.sayfa < sonSayfa) {
            env.setItem(53, dugme(Material.ARROW, "menu.sonraki"));
        }
    }

    public static void ac(OzelEsya p, Player o, String kategori, int sayfa) {
        o.openInventory(new Menu(p, kategori, sayfa).env);
    }

    /** Kategorinin ilk esyasini simge yapar; simge gercek esya degildir. */
    private ItemStack simge(String k) {
        int n = 0;
        EsyaTanim ilk = null;
        for (EsyaTanim t : p.icerik().hepsi()) {
            if (!t.gizli && t.kategori.equals(k)) {
                n++;
                ilk = ilk == null ? t : ilk;
            }
        }
        ItemStack i = ilk == null ? new ItemStack(Material.PAPER) : p.fabrika().gosterim(ilk);
        ItemMeta m = i.getItemMeta();
        m.setDisplayName(p.mesajlar().al("menu.kategori", "kategori", k));
        m.setLore(Collections.singletonList(p.mesajlar().al("menu.kategori-sayi", "sayi", String.valueOf(n))));
        i.setItemMeta(m);
        return i;
    }

    private ItemStack dugme(Material mt, String k) {
        ItemStack i = new ItemStack(mt);
        ItemMeta m = i.getItemMeta();
        m.setDisplayName(p.mesajlar().al(k));
        i.setItemMeta(m);
        return i;
    }

    @Override
    public Inventory getInventory() {
        return env;
    }

    private void tikla(Player o, int s, ClickType t) {
        if (s == 45 && sayfa > 0) {
            ac(p, o, kategori, sayfa - 1);
        } else if (s == 53 && sayfa < sonSayfa) {
            ac(p, o, kategori, sayfa + 1);
        } else if (s == 49 && kategori != null) {
            ac(p, o, null, 0);
        } else if (s >= 0 && s < icerik.size()) {
            Object x = icerik.get(s);
            if (x instanceof String) {
                ac(p, o, (String) x, 0);
            } else if (o.hasPermission("ozelesya.ver")) {
                EsyaTanim e = p.icerik().esya(((EsyaTanim) x).id);
                if (e != null) {
                    p.oyuncuyaVer(o, e, t.isShiftClick() ? Math.max(1, e.materyal.getMaxStackSize()) : 1);
                }
            }
        }
    }

    /** Menudeki tiklamalar. */
    public static final class Dinleyici implements Listener {

        private final OzelEsya p;

        public Dinleyici(OzelEsya p) {
            this.p = p;
        }

        @EventHandler(priority = EventPriority.HIGHEST)
        public void tikla(InventoryClickEvent e) {
            if (e.getInventory().getSize() != 54 || !(e.getInventory().getHolder() instanceof Menu)) {
                return;
            }
            e.setCancelled(true);
            final Menu m = (Menu) e.getInventory().getHolder();
            final int s = e.getRawSlot();
            final ClickType t = e.getClick();
            if (s >= 0 && s < 54 && e.getWhoClicked() instanceof Player && (t == ClickType.LEFT || t == ClickType.RIGHT
                    || t == ClickType.SHIFT_LEFT || t == ClickType.SHIFT_RIGHT)) {
                final Player o = (Player) e.getWhoClicked();
                // Tiklama olayi icinde envanter acmak hayalet esya olusturabilir.
                Bukkit.getScheduler().runTask(p, () -> {
                    if (o.isOnline()) {
                        m.tikla(o, s, t);
                    }
                });
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST)
        public void surukle(InventoryDragEvent e) {
            if (e.getInventory().getSize() == 54 && e.getInventory().getHolder() instanceof Menu) {
                e.setCancelled(true);
            }
        }
    }
}
