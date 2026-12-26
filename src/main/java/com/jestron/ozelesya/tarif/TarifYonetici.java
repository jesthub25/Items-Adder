package com.jestron.ozelesya.tarif;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.TarifTanim;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.BlockEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmokingRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tarifleri kaydeder ve ozel esyalarin vanilla tariflerde harcanmasini onler. */
public final class TarifYonetici implements Listener {

    private final OzelEsya p;
    private final List<NamespacedKey> kayitli = new ArrayList<>();
    /** tarif anahtari -> icinde gecebilecek ozel esyalar */
    private final Map<NamespacedKey, Set<String>> ozelMalzemeler = new HashMap<>();
    /** pisirilebilen ozel esyalar */
    private final Set<String> pisen = new HashSet<>();

    public TarifYonetici(OzelEsya p) {
        this.p = p;
    }

    public void hazirla(List<TarifTanim> l) {
        temizle();
        for (TarifTanim t : l) {
            NamespacedKey k = new NamespacedKey(p, t.id);
            try {
                Recipe r = olustur(t, k);
                Bukkit.removeRecipe(k);
                if (Bukkit.addRecipe(r)) {
                    kayitli.add(k);
                    Set<String> s = new HashSet<>();
                    for (String m : t.anahtar.isEmpty() ? t.malzemeler : t.anahtar.values()) {
                        for (String x : m.split("\\|")) {
                            if (x.indexOf(':') >= 0) {
                                s.add(x);
                            }
                        }
                    }
                    ozelMalzemeler.put(k, s);
                    if (t.tur != TarifTanim.Tur.SEKILLI && t.tur != TarifTanim.Tur.SEKILSIZ
                            && t.tur != TarifTanim.Tur.TAS_KESICI) {
                        pisen.addAll(s);
                    }
                } else {
                    p.icerik().rapor.hata("tarif " + t.id, "sunucu tarifi kabul etmedi");
                }
            } catch (RuntimeException e) {
                p.icerik().rapor.hata("tarif " + t.id, String.valueOf(e.getMessage()));
            }
        }
    }

    public int sayi() {
        return kayitli.size();
    }

    public void temizle() {
        for (NamespacedKey k : kayitli) {
            Bukkit.removeRecipe(k);
        }
        kayitli.clear();
        ozelMalzemeler.clear();
        pisen.clear();
    }

    private RecipeChoice secenek(String m) {
        List<ItemStack> ozel = new ArrayList<>();
        List<Material> vanilla = new ArrayList<>();
        for (String x : m.split("\\|")) {
            if (x.indexOf(':') >= 0) {
                ozel.add(p.esyaCoz(x, 1));
            } else {
                vanilla.add(Material.valueOf(x));
            }
        }
        if (ozel.isEmpty()) {
            return new RecipeChoice.MaterialChoice(vanilla);
        }
        for (Material v : vanilla) {
            ozel.add(new ItemStack(v));
        }
        return new RecipeChoice.ExactChoice(ozel);
    }

    private Recipe olustur(TarifTanim t, NamespacedKey k) {
        ItemStack s = p.esyaCoz(t.sonuc, t.adet);
        switch (t.tur) {
            case SEKILLI: {
                ShapedRecipe r = new ShapedRecipe(k, s);
                r.shape(t.sekil);
                for (Map.Entry<Character, String> e : t.anahtar.entrySet()) {
                    r.setIngredient(e.getKey(), secenek(e.getValue()));
                }
                return r;
            }
            case SEKILSIZ: {
                ShapelessRecipe r = new ShapelessRecipe(k, s);
                for (String m : t.malzemeler) {
                    r.addIngredient(secenek(m));
                }
                return r;
            }
            case FIRIN:
                return new FurnaceRecipe(k, s, secenek(t.malzemeler.get(0)), t.xp, t.sure);
            case MADEN_FIRINI:
                return new BlastingRecipe(k, s, secenek(t.malzemeler.get(0)), t.xp, t.sure);
            case TUTSULEYICI:
                return new SmokingRecipe(k, s, secenek(t.malzemeler.get(0)), t.xp, t.sure);
            case KAMP_ATESI:
                return new CampfireRecipe(k, s, secenek(t.malzemeler.get(0)), t.xp, t.sure);
            default:
                return new StonecuttingRecipe(k, s, secenek(t.malzemeler.get(0)));
        }
    }

    // ------------------------------------------------------------------ koruma

    /** @return bu malzemelerle bu tarif yapilabilir mi? */
    private boolean uygun(Object tarif, Iterable<ItemStack> malzemeler) {
        NamespacedKey k = tarif instanceof Keyed ? ((Keyed) tarif).getKey() : null;
        Set<String> izinli = k == null ? null : ozelMalzemeler.get(k);
        for (ItemStack i : malzemeler) {
            String id = p.fabrika().kimlik(i);
            if (id == null) {
                continue;
            }
            if (izinli != null) {
                if (!izinli.contains(id)) {
                    return false;
                }
            } else if (!p.dinleyici().vanillaSerbest(id)
                    && (k == null || k.getNamespace().equals(NamespacedKey.MINECRAFT))) {
                return false; // baska eklentilerin kendi tariflerine karisilmaz
            }
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void uretim(PrepareItemCraftEvent e) {
        ItemStack[] m = e.getInventory().getMatrix();
        if (e.getInventory().getResult() != null && !uygun(e.getRecipe(), Arrays.asList(m))) {
            e.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void pisme(BlockCookEvent e) {
        String id = p.fabrika().kimlik(e.getSource());
        if (id != null && !pisen.contains(id) && !p.dinleyici().vanillaSerbest(id)) {
            e.setCancelled(true);
        }
    }

    /** 1.21 uretici blogu (Crafter). Olay eski surumlerde olmadigindan yansima ile baglanir. */
    public void ureticiBlogu() {
        Class<?> c;
        try {
            c = Class.forName("org.bukkit.event.block.CrafterCraftEvent");
        } catch (ClassNotFoundException e) {
            return;
        }
        Bukkit.getPluginManager().registerEvent(c.asSubclass(Event.class), this, EventPriority.HIGH, (l, e) -> {
            if (!c.isInstance(e)) {
                return;
            }
            Block b = ((BlockEvent) e).getBlock();
            BlockState s = b.getState();
            Object tarif;
            try {
                tarif = c.getMethod("getRecipe").invoke(e);
            } catch (ReflectiveOperationException x) {
                tarif = null;
            }
            if (s instanceof InventoryHolder
                    && !uygun(tarif, Arrays.asList(((InventoryHolder) s).getInventory().getContents()))) {
                ((Cancellable) e).setCancelled(true);
            }
        }, p, true);
    }
}
