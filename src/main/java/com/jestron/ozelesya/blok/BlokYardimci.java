package com.jestron.ozelesya.blok;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Yerlestirme kurallari ve bolge korumasi eklentileriyle uyum (WorldGuard, Arsa, GriefPrevention...). */
public final class BlokYardimci {

    private static final Set<String> USTUNE_KONUR = new HashSet<>(Arrays.asList(
            "AIR", "CAVE_AIR", "VOID_AIR", "WATER", "LAVA", "GRASS", "SHORT_GRASS", "TALL_GRASS", "FERN", "LARGE_FERN",
            "DEAD_BUSH", "SEAGRASS", "TALL_SEAGRASS", "FIRE", "SOUL_FIRE", "VINE", "GLOW_LICHEN", "WARPED_ROOTS",
            "CRIMSON_ROOTS", "NETHER_SPROUTS", "HANGING_ROOTS", "LIGHT", "STRUCTURE_VOID", "BUBBLE_COLUMN",
            "BUSH", "SHORT_DRY_GRASS", "TALL_DRY_GRASS"));
    private static final Set<String> ACILIR_ADLAR = new HashSet<>(Arrays.asList(
            "CHEST", "TRAPPED_CHEST", "ENDER_CHEST", "BARREL", "CRAFTING_TABLE", "FURNACE", "BLAST_FURNACE", "SMOKER",
            "BREWING_STAND", "DISPENSER", "DROPPER", "HOPPER", "LEVER", "REPEATER", "COMPARATOR", "DAYLIGHT_DETECTOR",
            "NOTE_BLOCK", "JUKEBOX", "BEACON", "ENCHANTING_TABLE", "ANVIL", "CHIPPED_ANVIL", "DAMAGED_ANVIL",
            "GRINDSTONE", "CARTOGRAPHY_TABLE", "LOOM", "SMITHING_TABLE", "STONECUTTER", "LECTERN", "BELL", "CAKE",
            "RESPAWN_ANCHOR", "COMMAND_BLOCK", "CHAIN_COMMAND_BLOCK", "REPEATING_COMMAND_BLOCK", "STRUCTURE_BLOCK",
            "JIGSAW", "DRAGON_EGG", "CRAFTER", "CHISELED_BOOKSHELF", "DECORATED_POT", "FLOWER_POT", "COMPOSTER"));
    private static final String[] ACILIR_SON = {"_DOOR", "_TRAPDOOR", "_FENCE_GATE", "_BUTTON", "_BED", "SHULKER_BOX",
            "_SIGN", "_SHELF", "COPPER_CHEST", "CANDLE_CAKE"};

    private final OzelEsya p;
    private final Set<Material> acilir = EnumSet.noneOf(Material.class);
    private final Set<Material> ustune = EnumSet.noneOf(Material.class);
    private final Map<UUID, Long> sonKoyma = new HashMap<>();
    private boolean sahte;

    public BlokYardimci(OzelEsya p) {
        this.p = p;
        for (Material m : Material.values()) {
            String n = m.name();
            if (n.startsWith("LEGACY_")) {
                continue;
            }
            if (USTUNE_KONUR.contains(n)) {
                ustune.add(m);
            }
            boolean a = ACILIR_ADLAR.contains(n);
            for (String s : ACILIR_SON) {
                a |= n.endsWith(s);
            }
            if (a && !n.equals("IRON_DOOR") && !n.equals("IRON_TRAPDOOR")) {
                acilir.add(m);
            }
        }
    }

    /** Sag tiklaninca bir islev calistiran vanilla blok mu? */
    public boolean acilir(Material m) {
        return acilir.contains(m);
    }

    public boolean ustuneKonur(Block b) {
        if (ustune.contains(b.getType())) {
            // Mobilyanin merkez/isik hucresi bos gorunse de doludur.
            return p.depo() == null || p.depo().kayit(b) == null || p.mobilyalar().bayatsaSil(b);
        }
        return b.getType() == Material.SNOW && b.getBlockData() instanceof org.bukkit.block.data.type.Snow
                && ((org.bukkit.block.data.type.Snow) b.getBlockData()).getLayers() == 1;
    }

    /** @return yerlestirmenin yapilacagi blok ya da null */
    public Block hedef(Block tiklanan, BlockFace yuz) {
        Block h = ustuneKonur(tiklanan) ? tiklanan : tiklanan.getRelative(yuz);
        World w = h.getWorld();
        if (h.getY() < Yansima.minYukseklik(w) || h.getY() >= w.getMaxHeight() || !ustuneKonur(h)
                || !w.getWorldBorder().isInside(h.getLocation().add(0.5, 0, 0.5))) {
            return null;
        }
        return h;
    }

    /** Dolu blok konacak yerde canli var mi? */
    public boolean canliVar(Block b) {
        Location o = b.getLocation().add(0.5, 0.5, 0.5);
        for (Entity e : b.getWorld().getNearbyEntities(o, 0.499, 0.499, 0.499)) {
            if (e instanceof LivingEntity && !(e instanceof Player && ((Player) e).getGameMode() == GameMode.SPECTATOR)
                    && !e.isDead()) {
                return true;
            }
        }
        return false;
    }

    /** Vanilla dogus korumasi. */
    private static boolean dogusSerbest(Player o, Block b) {
        int r = Bukkit.getSpawnRadius();
        if (r <= 0 || o.isOp() || Bukkit.getOperators().isEmpty() || !b.getWorld().equals(Bukkit.getWorlds().get(0))) {
            return true;
        }
        Location s = b.getWorld().getSpawnLocation();
        return Math.max(Math.abs(b.getX() - s.getBlockX()), Math.abs(b.getZ() - s.getBlockZ())) > r;
    }

    /** Eklentinin kendi gonderdigi koruma sorgusu suruyor mu? */
    public boolean sahte() {
        return sahte;
    }

    /** Diger eklentilere "bu oyuncu buraya blok koyabilir mi" diye sorar. */
    public boolean koyabilir(Player o, Block b, BlockState onceki, Block dayanak, ItemStack el, EquipmentSlot slot) {
        boolean izin = dogusSerbest(o, b);
        BlockPlaceEvent e = new BlockPlaceEvent(b, onceki, dayanak, el, o, izin, slot);
        boolean eski = sahte;
        sahte = true;
        try {
            Bukkit.getPluginManager().callEvent(e);
        } finally {
            sahte = eski;
        }
        return !e.isCancelled() && e.canBuild();
    }

    /** Diger eklentilere "bu oyuncu burayi kirabilir mi" diye sorar. */
    public boolean kirabilir(Player o, Block b) {
        if (!dogusSerbest(o, b)) {
            return false;
        }
        BlockBreakEvent e = new BlockBreakEvent(b, o);
        e.setDropItems(false);
        boolean eski = sahte;
        sahte = true;
        try {
            Bukkit.getPluginManager().callEvent(e);
        } finally {
            sahte = eski;
        }
        return !e.isCancelled();
    }

    public void koyduIsaretle(Player o) {
        sonKoyma.put(o.getUniqueId(), System.nanoTime());
    }

    /** Ana elle koyma aninda istemci yan el icin de istek yollar; o istek yok sayilir. */
    public boolean azOnceKoydu(Player o) {
        Long t = sonKoyma.get(o.getUniqueId());
        return t != null && System.nanoTime() - t < 100_000_000L;
    }

    public void unut(Player o) {
        sonKoyma.remove(o.getUniqueId());
    }

    public static void ses(Block b, String ses) {
        if (ses != null && !ses.isEmpty()) {
            b.getWorld().playSound(b.getLocation().add(0.5, 0.5, 0.5), ses, org.bukkit.SoundCategory.BLOCKS, 1f, 0.9f);
        }
    }
}
