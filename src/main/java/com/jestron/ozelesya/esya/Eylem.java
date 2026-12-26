package com.jestron.ozelesya.esya;

import com.jestron.ozelesya.util.Renk;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;

/** Tek bir eylem satiri: "tur: deger". Yuklemede cozulur, oyunda yalnizca calistirilir. */
public abstract class Eylem {

    public abstract void calistir(Player p);

    /** @throws IllegalArgumentException anlasilmayan satir */
    public static Eylem coz(String satir) {
        int i = satir.indexOf(':');
        if (i < 0) {
            throw new IllegalArgumentException("eylem 'tur: deger' biciminde olmali: '" + satir + "'");
        }
        String tur = satir.substring(0, i).trim().toLowerCase(Locale.ROOT);
        final String d = satir.substring(i + 1).trim();
        final String[] p = d.split("\\s+");
        switch (tur) {
            case "mesaj":
                return yap(o -> o.sendMessage(Renk.boya(doldur(d, o))));
            case "bar":
                return yap(o -> bar(o, Renk.boya(doldur(d, o))));
            case "baslik": {
                int b = d.indexOf('|');
                final String ust = b < 0 ? d : d.substring(0, b).trim();
                final String alt = b < 0 ? "" : d.substring(b + 1).trim();
                return yap(o -> o.sendTitle(Renk.boya(doldur(ust, o)), Renk.boya(doldur(alt, o)), 5, 40, 10));
            }
            case "komut": {
                final String k = d.startsWith("/") ? d.substring(1) : d;
                return yap(o -> o.performCommand(doldur(k, o)));
            }
            case "konsol": {
                final String k = d.startsWith("/") ? d.substring(1) : d;
                return yap(o -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), doldur(k, o)));
            }
            case "ses": {
                final float ses = sayi(p, 1, 1, 0, 10);
                final float ton = sayi(p, 2, 1, 0, 2);
                return yap(o -> o.getWorld().playSound(o.getLocation(), p[0], ses, ton));
            }
            case "efekt": {
                PotionEffectType t = PotionEffectType.getByName(p[0].toUpperCase(Locale.ROOT));
                if (t == null) {
                    throw new IllegalArgumentException("bilinmeyen efekt '" + p[0] + "'");
                }
                final PotionEffect e = new PotionEffect(t, Math.round(sayi(p, 1, 10, 0.05f, 100000) * 20),
                        Math.round(sayi(p, 2, 1, 1, 128)) - 1);
                return yap(o -> o.addPotionEffect(e));
            }
            case "partikul": {
                final Particle pt;
                try {
                    pt = Particle.valueOf(p[0].toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("bu surumde olmayan partikul '" + p[0] + "'");
                }
                if (pt.getDataType() != Void.class) {
                    throw new IllegalArgumentException("ek veri isteyen partikul desteklenmiyor: '" + p[0] + "'");
                }
                final int adet = Math.round(sayi(p, 1, 10, 1, 500));
                return yap(o -> o.getWorld().spawnParticle(pt, o.getLocation().add(0, 1, 0), adet, 0.4, 0.5, 0.4, 0.02));
            }
            case "can": {
                final float m = sayi(p, 0, 2, -2048, 2048);
                return yap(o -> {
                    if (!o.isDead()) {
                        double son = Math.max(0, Math.min(enCokCan(o), o.getHealth() + m));
                        o.setHealth(son);
                    }
                });
            }
            case "aclik": {
                final int m = Math.round(sayi(p, 0, 2, -20, 20));
                return yap(o -> o.setFoodLevel(Math.max(0, Math.min(20, o.getFoodLevel() + m))));
            }
            default:
                throw new IllegalArgumentException("bilinmeyen eylem '" + tur + "'");
        }
    }

    @SuppressWarnings("deprecation")
    private static double enCokCan(Player o) {
        return o.getMaxHealth();
    }

    private static float sayi(String[] p, int i, float varsayilan, float alt, float ust) {
        if (i >= p.length || p[i].isEmpty()) {
            return varsayilan;
        }
        float v;
        try {
            v = Float.parseFloat(p[i]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("sayi degil: '" + p[i] + "'");
        }
        if (!(v >= alt && v <= ust)) {
            throw new IllegalArgumentException("deger " + alt + " ile " + ust + " arasinda olmali: '" + p[i] + "'");
        }
        return v;
    }

    private static String doldur(String s, Player o) {
        if (s.indexOf('%') < 0) {
            return s;
        }
        Location l = o.getLocation();
        return s.replace("%oyuncu%", o.getName()).replace("%dunya%", o.getWorld().getName())
                .replace("%x%", String.valueOf(l.getBlockX())).replace("%y%", String.valueOf(l.getBlockY()))
                .replace("%z%", String.valueOf(l.getBlockZ()));
    }

    public static void bar(Player o, String s) {
        o.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(s));
    }

    private static Eylem yap(final java.util.function.Consumer<Player> c) {
        return new Eylem() {
            @Override
            public void calistir(Player p) {
                c.accept(p);
            }
        };
    }
}
