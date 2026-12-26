package com.jestron.ozelesya.mobilya;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Oturma. Koltuk varligi diske yazilmaz; sunucu cokse bile dunyada artik kalmaz. */
public final class KoltukYonetici {

    private static final class Oturus {
        final ArmorStand koltuk;
        final Player oyuncu;
        final Location donus;

        Oturus(ArmorStand koltuk, Player oyuncu, Location donus) {
            this.koltuk = koltuk;
            this.oyuncu = oyuncu;
            this.donus = donus;
        }
    }

    private final OzelEsya p;
    private final Map<Block, Oturus> dolu = new HashMap<>();
    private BukkitTask gorev;

    public KoltukYonetici(OzelEsya p) {
        this.p = p;
    }

    public boolean otur(Player o, Block merkez, double yukseklik, int donus) {
        if (o.isInsideVehicle() || o.isSneaking() || o.isDead() || dolu.containsKey(merkez)) {
            return false;
        }
        Location l = merkez.getLocation().add(0.5, yukseklik, 0.5);
        l.setYaw(donus * 45f);
        ArmorStand a = Yansima.dogur(merkez.getWorld(), l, ArmorStand.class, s -> {
            s.setVisible(false);
            s.setMarker(true);
            s.setSmall(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setSilent(true);
            s.setPersistent(false);
        });
        if (a == null || !a.isValid()) {
            return false;
        }
        Location once = o.getLocation();
        if (!a.addPassenger(o)) {
            a.remove();
            return false;
        }
        dolu.put(merkez, new Oturus(a, o, once));
        if (gorev == null) {
            gorev = Bukkit.getScheduler().runTaskTimer(p, this::tick, 4, 4);
        }
        return true;
    }

    private void tick() {
        Iterator<Oturus> i = dolu.values().iterator();
        while (i.hasNext()) {
            Oturus s = i.next();
            if (!s.koltuk.isValid() || !s.oyuncu.isOnline() || !s.koltuk.getPassengers().contains(s.oyuncu)) {
                i.remove();
                kalk(s);
            }
        }
        if (dolu.isEmpty() && gorev != null) {
            gorev.cancel();
            gorev = null;
        }
    }

    /** Oyuncuyu bariyerin icinde birakmamak icin oturdugu yere geri koyar; isinlandiysa dokunmaz. */
    private static void kalk(Oturus s) {
        Location k = s.koltuk.getLocation();
        s.koltuk.eject();
        s.koltuk.remove();
        Player o = s.oyuncu;
        if (o.isOnline() && !o.isDead() && !o.isInsideVehicle() && o.getWorld().equals(k.getWorld())
                && o.getLocation().distanceSquared(k) < 6 && s.donus.getWorld() == k.getWorld()
                && s.donus.distanceSquared(k) < 64) {
            Location d = s.donus.clone();
            d.setYaw(o.getLocation().getYaw());
            d.setPitch(o.getLocation().getPitch());
            o.teleport(d);
        }
    }

    public void bosalt(Block merkez) {
        Oturus s = dolu.remove(merkez);
        if (s != null) {
            kalk(s);
        }
    }

    public void cikis(Player o) {
        Iterator<Oturus> i = dolu.values().iterator();
        while (i.hasNext()) {
            Oturus s = i.next();
            if (s.oyuncu.equals(o)) {
                i.remove();
                kalk(s);
            }
        }
    }

    public void kapat() {
        for (Oturus s : new java.util.ArrayList<>(dolu.values())) {
            kalk(s);
        }
        dolu.clear();
        if (gorev != null) {
            gorev.cancel();
            gorev = null;
        }
    }
}
