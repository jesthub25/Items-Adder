package com.jestron.ozelesya.util;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffectType;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Surumler arasinda degisen Bukkit API'sine tek noktadan erisim. NMS / CraftBukkit kullanilmaz;
 * bulunamayan ozellik sessizce guvenli varsayilana duser.
 */
public final class Yansima {

    private static final Method MIN_YUKSEKLIK = metot(World.class, "getMinHeight");
    private static final Method KIRMA = metot(Player.class, "sendBlockDamage", Location.class, float.class, int.class);
    private static final Method PAKET_EKLE = metot(Player.class, "addResourcePack",
            UUID.class, String.class, byte[].class, String.class, boolean.class);
    private static final Method PAKET_AYARLA = metot(Player.class, "setResourcePack",
            String.class, byte[].class, String.class, boolean.class);
    private static final Method SANAL_ADRES = metot(Player.class, "getVirtualHost");
    private static final Method VARLIKLAR_YUKLU = metot(Chunk.class, "isEntitiesLoaded");
    private static final Method DOGUR = dogurMetodu();
    private static final Constructor<?> YENI_NITELIK = yeniNitelik();
    private static final Method SLOT_GRUBU = metot(EquipmentSlot.class, "getGroup");

    private Yansima() {
    }

    private static Method metot(Class<?> c, String ad, Class<?>... p) {
        try {
            return c.getMethod(ad, p);
        } catch (NoSuchMethodException | LinkageError e) {
            return null;
        }
    }

    private static Method dogurMetodu() {
        for (Method m : World.class.getMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getName().equals("spawn") && p.length == 3 && p[0] == Location.class && p[1] == Class.class
                    && p[2].isInterface() && p[2].getSimpleName().equals("Consumer")) {
                return m;
            }
        }
        return null;
    }

    private static Constructor<?> yeniNitelik() {
        try {
            Class<?> grup = Class.forName("org.bukkit.inventory.EquipmentSlotGroup");
            return AttributeModifier.class.getConstructor(NamespacedKey.class, double.class,
                    AttributeModifier.Operation.class, grup);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static Object cagir(Method m, Object hedef, Object... p) {
        if (m == null) {
            return null;
        }
        try {
            return m.invoke(hedef, p);
        } catch (IllegalAccessException | InvocationTargetException | IllegalArgumentException e) {
            return null;
        }
    }

    public static int minYukseklik(World w) {
        Object o = cagir(MIN_YUKSEKLIK, w);
        return o instanceof Integer ? (Integer) o : 0;
    }

    /** 1.17+ varliklar chunk'tan sonra yuklenir; yuklenmeden mobilya aranmamali. */
    public static boolean varliklarYuklu(Chunk c) {
        Object o = cagir(VARLIKLAR_YUKLU, c);
        return !(o instanceof Boolean) || (Boolean) o;
    }

    public static void kirmaAnimasyonu(Player p, Location l, float ilerleme, int kaynakId) {
        cagir(KIRMA, p, l, ilerleme, kaynakId);
    }

    /** Varligi, dunyaya eklenmeden once ayarlayarak olusturur (gorsel titreme olmaz). */
    public static <T extends Entity> T dogur(World w, Location l, Class<T> tur, Consumer<T> ayar) {
        if (DOGUR != null) {
            Class<?> tip = DOGUR.getParameterTypes()[2];
            Object vekil = Proxy.newProxyInstance(tip.getClassLoader() == null ? Yansima.class.getClassLoader()
                    : tip.getClassLoader(), new Class<?>[]{tip}, (px, m, a) -> {
                if (m.getName().equals("accept")) {
                    ayar.accept(tur.cast(a[0]));
                    return null;
                }
                switch (m.getName()) {
                    case "hashCode":
                        return System.identityHashCode(px);
                    case "equals":
                        return px == a[0];
                    case "toString":
                        return "OzelEsyaAyar";
                    default:
                        return px;
                }
            });
            try {
                return tur.cast(DOGUR.invoke(w, l, tur, vekil));
            } catch (InvocationTargetException e) {
                Throwable t = e.getCause();
                throw t instanceof RuntimeException ? (RuntimeException) t : new IllegalStateException(t);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        T v = w.spawn(l, tur);
        ayar.accept(v);
        return v;
    }

    /** Attribute 1.21.3'te enum'dan arayuze dondu ve GENERIC_ on eki kalkti; alan yansima ile okunur. */
    public static Attribute nitelik(String... adlar) {
        for (String a : adlar) {
            for (String aday : new String[]{a, "GENERIC_" + a, "PLAYER_" + a}) {
                try {
                    Object o = Attribute.class.getField(aday).get(null);
                    if (o instanceof Attribute) {
                        return (Attribute) o;
                    }
                } catch (ReflectiveOperationException ignored) {
                    // sonraki aday
                }
            }
        }
        return null;
    }

    public static AttributeModifier degistirici(NamespacedKey anahtar, double deger,
                                                AttributeModifier.Operation islem, EquipmentSlot slot) {
        try {
            if (YENI_NITELIK != null && SLOT_GRUBU != null) {
                return (AttributeModifier) YENI_NITELIK.newInstance(anahtar, deger, islem, SLOT_GRUBU.invoke(slot));
            }
            return AttributeModifier.class.getConstructor(UUID.class, String.class, double.class,
                    AttributeModifier.Operation.class, EquipmentSlot.class)
                    .newInstance(UUID.nameUUIDFromBytes(anahtar.toString().getBytes(StandardCharsets.UTF_8)),
                            anahtar.getKey(), deger, islem, slot);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Nitelik olusturulamadi: " + anahtar, e);
        }
    }

    public static PotionEffectType iksir(String... adlar) {
        for (String a : adlar) {
            PotionEffectType t = PotionEffectType.getByName(a);
            if (t != null) {
                return t;
            }
        }
        return null;
    }

    /** @return paket, server.properties paketini EZMEDEN eklendiyse true (1.20.3+) */
    public static boolean paketGonder(Player p, UUID id, String url, byte[] sha1, String mesaj, boolean zorunlu) {
        try {
            if (PAKET_EKLE != null) {
                PAKET_EKLE.invoke(p, id, url, sha1, mesaj, zorunlu);
                return true;
            }
            if (PAKET_AYARLA != null) {
                PAKET_AYARLA.invoke(p, url, sha1, mesaj, zorunlu);
                return false;
            }
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        p.setResourcePack(url, sha1);
        return false;
    }

    public static boolean cokluPaketVar() {
        return PAKET_EKLE != null;
    }

    /** Oyuncunun baglanirken yazdigi adres (yalniz Paper ve turevleri), yoksa null. */
    public static String baglanilanAdres(Player p) {
        Object o = cagir(SANAL_ADRES, p);
        if (!(o instanceof InetSocketAddress)) {
            return null;
        }
        return adresTemizle(((InetSocketAddress) o).getHostString());
    }

    static String adresTemizle(String h) {
        if (h == null) {
            return null;
        }
        int nul = h.indexOf('\0');
        if (nul >= 0) {
            h = h.substring(0, nul);
        }
        while (h.endsWith(".")) {
            h = h.substring(0, h.length() - 1);
        }
        return h.matches("[A-Za-z0-9.-]{1,253}") ? h : null;
    }
}
