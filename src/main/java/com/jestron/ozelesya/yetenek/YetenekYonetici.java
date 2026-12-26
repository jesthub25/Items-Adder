package com.jestron.ozelesya.yetenek;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EsyaTanim;
import com.jestron.ozelesya.util.Yansima;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Yetenekler tek ortak gorevde canlandirilir; hicbiri surmuyorken gorev calismaz.
 * Etki, ancak hasar olayi diger eklentilerce (guvenli bolge, klan, arena) iptal edilmezse uygulanir.
 * Dunyadaki bloklara dokunulmaz.
 */
public final class YetenekYonetici {

    private static final int EN_COK = 64;

    /** Bir yetenegin suren canlandirmasi. */
    private abstract static class Sahne {
        final Player o;
        final LivingEntity h;
        final World w;
        final List<ArmorStand> govdeler = new ArrayList<>();
        int t;

        Sahne(Player o, LivingEntity h) {
            this.o = o;
            this.h = h;
            this.w = h.getWorld();
        }

        /** @return bittiyse true */
        abstract boolean kare();
    }

    private final OzelEsya p;
    private final List<Sahne> sahneler = new ArrayList<>();
    private BukkitTask gorev;
    private boolean vuruyor;
    private boolean gecti;

    private final Particle su = partikul("WATER_SPLASH", "SPLASH");
    private final Particle duman = partikul("SMOKE_LARGE", "LARGE_SMOKE");
    private final Particle cadi = partikul("SPELL_WITCH", "WITCH");
    private final Particle kirik = partikul("BLOCK_CRACK", "BLOCK");
    private final Particle toz = partikul("REDSTONE", "DUST");
    private final PotionEffectType zehir = Yansima.iksir("POISON");
    private final PotionEffectType yavas = Yansima.iksir("SLOW", "SLOWNESS");
    private final PotionEffectType kor = Yansima.iksir("BLINDNESS");
    private final PotionEffectType bas = Yansima.iksir("CONFUSION", "NAUSEA");
    private final PotionEffectType guc = Yansima.iksir("INCREASE_DAMAGE", "STRENGTH");

    public YetenekYonetici(OzelEsya p) {
        this.p = p;
    }

    private static Particle partikul(String... adlar) {
        for (String a : adlar) {
            try {
                return Particle.valueOf(a);
            } catch (IllegalArgumentException ignored) {
                // sonraki aday
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ hasar

    /** Su anki hasar olayi yetenekten mi geliyor? Oyleyse yeni yetenek tetiklemez. */
    public boolean vuruyor() {
        return vuruyor;
    }

    /** Hasar olayi iptal edilmeden sona ulasti. */
    public void hasarGecti() {
        gecti = true;
    }

    private boolean vur(Player o, LivingEntity h, double d) {
        if (!uygun(o, h)) {
            return false;
        }
        boolean eski = vuruyor;
        vuruyor = true;
        gecti = false;
        try {
            h.setNoDamageTicks(0);
            h.damage(d, o);
        } finally {
            vuruyor = eski;
        }
        return gecti && !h.isDead() && h.isValid();
    }

    private static boolean uygun(Player o, LivingEntity h) {
        return o.isOnline() && h.isValid() && !h.isDead() && o.getWorld().equals(h.getWorld());
    }

    private static void etki(LivingEntity h, PotionEffectType t, int tick, int seviye) {
        if (t != null) {
            h.addPotionEffect(new PotionEffect(t, tick, seviye - 1));
        }
    }

    // ------------------------------------------------------------------ gorsel

    private void renk(Location l, int r, int g, int b, float boy) {
        if (toz != null) {
            l.getWorld().spawnParticle(toz, l, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(r, g, b), boy));
        }
    }

    private static void sac(Particle p, Location l, int n, double yayil, double hiz) {
        if (p != null) {
            l.getWorld().spawnParticle(p, l, n, yayil, yayil, yayil, hiz);
        }
    }

    private void kir(Location l, Material m, int n, double yayil) {
        if (kirik != null) {
            l.getWorld().spawnParticle(kirik, l, n, yayil, 0.1, yayil, 0, m.createBlockData());
        }
    }

    private static Location orta(LivingEntity h) {
        return h.getLocation().add(0, h.getHeight() / 2, 0);
    }

    private static void ses(Location l, String s, float ton) {
        l.getWorld().playSound(l, s, 1f, ton);
    }

    /** Zirh askisinin basindaki model zeminde dursun diye askinin kendisi asagi alinir. */
    private static Location govdeYeri(Location l) {
        return l.clone().subtract(0, 1.19, 0);
    }

    private ArmorStand govde(Location l, String model) {
        EsyaTanim t = p.icerik().esya(model);
        if (t == null) {
            return null;
        }
        final ItemStack i = p.fabrika().gosterim(t);
        return Yansima.dogur(l.getWorld(), govdeYeri(l), ArmorStand.class, s -> {
            s.setVisible(false);
            s.setMarker(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setSilent(true);
            s.setPersistent(false);
            if (s.getEquipment() != null) {
                s.getEquipment().setHelmet(i);
            }
        });
    }

    private static void tasi(ArmorStand s, Location l) {
        if (s != null && s.isValid()) {
            s.teleport(govdeYeri(l));
        }
    }

    // ------------------------------------------------------------------ akis

    public void baslat(Yetenek y, double hasar, Player o, LivingEntity h) {
        if (sahneler.size() >= EN_COK || !uygun(o, h)) {
            return;
        }
        Sahne s;
        switch (y) {
            case ODIN:
                s = odin(o, h, hasar);
                break;
            case LOKI:
                s = loki(o, h, hasar);
                break;
            case KRATOS:
                s = kratos(o, h, hasar);
                break;
            case POSEIDON:
                s = poseidon(o, h, hasar);
                break;
            case MEDUSA:
                s = medusa(o, h, hasar);
                break;
            case MINOTOR:
                s = minotor(o, h, hasar);
                break;
            case ZEUS:
                s = zeus(o, h, hasar);
                break;
            default:
                s = ares(o, h, hasar);
        }
        sahneler.add(s);
        if (gorev == null) {
            gorev = Bukkit.getScheduler().runTaskTimer(p, this::tick, 1, 1);
        }
    }

    private void tick() {
        // Hasar baska eklentide yeni sahne baslatabilir: kopya uzerinde gezilir.
        for (Sahne s : new ArrayList<>(sahneler)) {
            boolean bitti;
            try {
                bitti = !s.o.isOnline() || !s.h.getWorld().equals(s.w) || s.t > 100 || s.kare();
            } catch (RuntimeException e) {
                p.getLogger().log(java.util.logging.Level.WARNING, "Yetenek yarida kesildi", e);
                bitti = true;
            }
            s.t++;
            if (bitti) {
                temizle(s);
                sahneler.remove(s);
            }
        }
        if (sahneler.isEmpty() && gorev != null) {
            gorev.cancel();
            gorev = null;
        }
    }

    private static void temizle(Sahne s) {
        for (ArmorStand a : s.govdeler) {
            if (a != null) {
                a.remove();
            }
        }
        s.govdeler.clear();
    }

    public int suren() {
        return sahneler.size();
    }

    public void kapat() {
        for (Iterator<Sahne> i = sahneler.iterator(); i.hasNext(); ) {
            temizle(i.next());
            i.remove();
        }
        if (gorev != null) {
            gorev.cancel();
            gorev = null;
        }
    }

    // ------------------------------------------------------------------ yetenekler

    /** Gokten yildirim iner. Yalniz gorsel yildirimdir: yangin cikarmaz, cevredekine vurmaz. */
    private Sahne zeus(Player o, LivingEntity h, final double d) {
        return new Sahne(o, h) {
            @Override
            boolean kare() {
                Location l = h.getLocation();
                if (t < 8) { // bulut toplanir, halka daralir
                    sac(Particle.CLOUD, l.clone().add(0, 5, 0), 6, 0.7, 0.01);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4 + t * 0.35;
                        double r = 2.2 - t * 0.25;
                        renk(l.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 255, 225, 60, 1.2f);
                    }
                    if (t == 0) {
                        ses(l, "block.beacon.power_select", 1.8f);
                    }
                    return !uygun(o, h);
                }
                w.strikeLightningEffect(l);
                sac(Particle.END_ROD, orta(h), 25, 0.3, 0.15);
                vur(o, h, d);
                return true;
            }
        };
    }

    /** Uc yilan saldirandan suzulup hedefi isirir, sonra yere girip kaybolur. */
    private Sahne medusa(Player o, LivingEntity h, final double d) {
        return new Sahne(o, h) {
            private final Location[] yer = new Location[3];
            private boolean isirdi;
            private int son;

            @Override
            boolean kare() {
                if (t == 0) {
                    ses(o.getLocation(), "entity.cat.hiss", 0.6f);
                    for (int i = 0; i < 3; i++) {
                        double a = Math.toRadians(o.getLocation().getYaw()) + (i - 1) * 1.1;
                        yer[i] = o.getLocation().add(-Math.sin(a) * 0.8, 0, Math.cos(a) * 0.8);
                        yer[i].setPitch(0);
                        govdeler.add(govde(yer[i], "tanrilar:yilan"));
                    }
                }
                boolean vardi = false;
                Location hedef = h.getLocation();
                for (int i = 0; i < 3; i++) {
                    Vector v = hedef.toVector().subtract(yer[i].toVector());
                    double uzak = v.length();
                    if (isirdi) { // geri cekilip topraga girer
                        Vector y = yer[i].getDirection().setY(0);
                        yer[i].add(y.multiply(-0.12)).subtract(0, 0.06, 0);
                    } else if (uzak > 0.7) {
                        v.normalize().multiply(Math.min(0.55, uzak - 0.6));
                        Vector yan = new Vector(-v.getZ(), 0, v.getX()).multiply(Math.sin(t * 0.9 + i * 2) * 0.45);
                        Location bak = yer[i].clone();
                        bak.setDirection(v.clone().add(yan));
                        yer[i].add(v).add(yan.multiply(0.6));
                        yer[i].setYaw(bak.getYaw());
                    } else {
                        vardi = true;
                    }
                    tasi(govdeler.get(i), yer[i]);
                    if (t % 2 == 0) {
                        renk(yer[i].clone().add(0, 0.15, 0), 80, 200, 60, 0.8f);
                    }
                }
                if (!isirdi && (vardi || t >= 30)) {
                    if (!vardi) {
                        return true; // hedef kacti
                    }
                    isirdi = true;
                    son = t;
                    ses(hedef, "entity.spider.hurt", 1.6f);
                    if (vur(o, h, d)) {
                        etki(h, zehir, 80, 2);
                        etki(h, yavas, 50, 4); // tas bakisi
                        kir(orta(h), Material.STONE, 30, 0.3);
                    }
                }
                return isirdi ? t - son > 14 : !uygun(o, h);
            }
        };
    }

    /** Iki kuzgun hedefin ustunde doner, sirayla dalar ve goge kacar. */
    private Sahne odin(Player o, LivingEntity h, final double d) {
        return new Sahne(o, h) {
            private boolean dalindi;

            @Override
            boolean kare() {
                Location m = h.getLocation();
                if (t == 0) {
                    ses(m, "entity.phantom.flap", 1.4f);
                    govdeler.add(govde(m.clone().add(2, 3, 0), "tanrilar:kuzgun"));
                    govdeler.add(govde(m.clone().add(-2, 3, 0), "tanrilar:kuzgun"));
                }
                for (int i = 0; i < 2; i++) {
                    double a = t * 0.38 + i * Math.PI;
                    double r = t < 18 ? 2 : t < 24 ? 2 - (t - 18) * 0.3 : 0.4 + (t - 24) * 0.35;
                    double y = t < 18 ? h.getHeight() + 1.1 + Math.sin(t * 0.7 + i) * 0.2
                            : t < 24 ? h.getHeight() + 1.1 - (t - 18) * 0.3 : h.getHeight() - 0.4 + (t - 24) * 0.4;
                    Location l = m.clone().add(Math.cos(a) * r, y, Math.sin(a) * r);
                    l.setDirection(new Vector(-Math.sin(a), 0, Math.cos(a)));
                    tasi(govdeler.get(i), l);
                    if (t % 2 == 0) {
                        renk(l.clone().add(0, 0.5, 0), 25, 30, 50, 1f);
                    }
                }
                if (t == 24 && !dalindi) {
                    dalindi = true;
                    ses(m, "entity.phantom.bite", 1.2f);
                    if (vur(o, h, d)) {
                        etki(h, kor, 60, 1);
                        sac(Particle.CRIT, orta(h), 20, 0.3, 0.2);
                    }
                }
                return t >= 36 || !dalindi && !uygun(o, h);
            }
        };
    }

    /** Yesil duman icinde hedefin yonu ters doner, basi doner. */
    private Sahne loki(Player o, LivingEntity h, final double d) {
        return new Sahne(o, h) {
            @Override
            boolean kare() {
                Location m = h.getLocation();
                for (int i = 0; i < 4; i++) {
                    double a = t * 0.5 + i * Math.PI / 2;
                    Location l = m.clone().add(Math.cos(a) * 1.1, t * 0.16, Math.sin(a) * 1.1);
                    renk(l, i % 2 == 0 ? 70 : 150, i % 2 == 0 ? 220 : 60, i % 2 == 0 ? 90 : 230, 1.2f);
                }
                if (t == 0) {
                    ses(m, "entity.illusioner.prepare_mirror", 1.2f);
                }
                if (t < 13) {
                    return !uygun(o, h);
                }
                if (vur(o, h, d)) {
                    sac(duman, orta(h), 15, 0.4, 0.02);
                    sac(cadi, orta(h), 25, 0.5, 0.1);
                    ses(m, "entity.illusioner.mirror_move", 1f);
                    etki(h, bas, 120, 1);
                    if (h instanceof Player && !h.isInsideVehicle() && !((Player) h).isGliding()) {
                        Location ters = h.getLocation();
                        ters.setYaw(ters.getYaw() + 180);
                        h.teleport(ters);
                    }
                }
                return true;
            }
        };
    }

    /** Kizgin zincir hedefe uzanir ve onu saldirana ceker. */
    private Sahne kratos(Player o, LivingEntity h, final double d) {
        return new Sahne(o, h) {
            @Override
            boolean kare() {
                if (!uygun(o, h)) {
                    return true;
                }
                Location a = o.getEyeLocation().subtract(0, 0.5, 0);
                Vector v = orta(h).toVector().subtract(a.toVector());
                double boy = v.length();
                if (boy > 24) {
                    return true;
                }
                if (t == 0) {
                    ses(a, "block.chain.place", 0.7f);
                }
                double oran = Math.min(1, t / 7.0);
                int n = (int) (boy * oran * 3) + 1;
                for (int i = 0; i < n; i++) {
                    Location l = a.clone().add(v.clone().multiply(i / (boy * 3)));
                    l.add(0, Math.sin(i * 0.8 + t) * 0.08, 0);
                    boolean kor = (i + t) % 4 == 0;
                    renk(l, kor ? 255 : 150, kor ? 110 : 160, kor ? 30 : 175, 0.8f);
                }
                if (t < 9) {
                    return false;
                }
                if (vur(o, h, d)) {
                    Vector c = v.clone().multiply(-1);
                    double guc = Math.min(1.5, 0.35 + boy * 0.22);
                    c = c.lengthSquared() < 0.01 ? new Vector() : c.normalize().multiply(guc);
                    h.setVelocity(c.setY(0.35));
                    etki(h, yavas, 40, 2);
                    sac(Particle.LAVA, orta(h), 8, 0.2, 0);
                    ses(h.getLocation(), "entity.iron_golem.attack", 0.8f);
                }
                return true;
            }
        };
    }

    /** Su halkasi hedefin altinda kabarir ve onu havaya firlatir. */
    private Sahne poseidon(Player o, LivingEntity h, final double d) {
        return new Sahne(o, h) {
            private boolean firladi;

            @Override
            boolean kare() {
                Location m = h.getLocation();
                if (t == 0) {
                    ses(m, "item.trident.riptide_1", 0.8f);
                }
                if (!firladi) {
                    double r = 2.4 - t * 0.2;
                    for (int i = 0; i < 12; i++) {
                        double a = i * Math.PI / 6 + t * 0.4;
                        Location l = m.clone().add(Math.cos(a) * r, 0.1 + t * 0.03, Math.sin(a) * r);
                        sac(su, l, 2, 0.05, 0);
                        renk(l, 50, 150, 240, 1.1f);
                    }
                    if (t < 10) {
                        return !uygun(o, h);
                    }
                    firladi = true;
                    if (!vur(o, h, d)) {
                        return true;
                    }
                    h.setVelocity(new Vector(0, 0.95, 0));
                    ses(m, "entity.generic.splash", 0.8f);
                }
                for (int i = 0; i < 6; i++) { // su hortumu
                    double a = t * 0.8 + i * Math.PI / 3;
                    Location l = m.clone().add(Math.cos(a) * 0.6, -0.4 - i * 0.12, Math.sin(a) * 0.6);
                    renk(l, 120, 215, 255, 1.3f);
                    sac(su, l, 2, 0.1, 0);
                }
                return t >= 20;
            }
        };
    }

    /** Yer yarilir, boynuz darbesi hedefi savurur. */
    private Sahne minotor(Player o, LivingEntity h, final double d) {
        final Vector yon = h.getLocation().toVector().subtract(o.getLocation().toVector()).setY(0);
        if (yon.lengthSquared() < 0.01) {
            yon.copy(o.getLocation().getDirection().setY(0));
        }
        if (yon.lengthSquared() < 0.01) {
            yon.setX(1);
        }
        yon.normalize();
        final Location bas = o.getLocation();
        final double boy = Math.min(12, o.getLocation().distance(h.getLocation()) + 1);
        return new Sahne(o, h) {
            @Override
            boolean kare() {
                if (t == 0) {
                    ses(bas, "entity.ravager.roar", 1.2f);
                }
                double u = boy * Math.min(1, (t + 1) / 8.0);
                Vector yan = new Vector(-yon.getZ(), 0, yon.getX());
                for (int s = -1; s <= 1; s += 2) { // iki boynuz izi
                    Location l = bas.clone().add(yon.clone().multiply(u)).add(yan.clone().multiply(s * (1.1 - 0.09 * t)));
                    kir(l.add(0, 0.15, 0), Material.DIRT, 8, 0.2);
                    renk(l.add(0, 0.4, 0), 200, 40, 40, 1.4f);
                }
                if (t < 8) {
                    return !uygun(o, h);
                }
                if (vur(o, h, d)) {
                    h.setVelocity(yon.clone().multiply(1.35).setY(0.45));
                    etki(h, yavas, 30, 2);
                    sac(Particle.CLOUD, orta(h), 12, 0.3, 0.1);
                    ses(h.getLocation(), "entity.ravager.attack", 0.8f);
                }
                return true;
            }
        };
    }

    /** Alev sarmali hedefi yakar, saldirana kisa sure guc verir. */
    private Sahne ares(Player o, LivingEntity h, final double d) {
        return new Sahne(o, h) {
            @Override
            boolean kare() {
                Location m = h.getLocation();
                if (t == 0) {
                    ses(m, "item.firecharge.use", 0.8f);
                }
                for (int i = 0; i < 3; i++) {
                    double a = t * 0.6 + i * Math.PI * 2 / 3;
                    Location l = m.clone().add(Math.cos(a) * (1.3 - t * 0.06), t * 0.17, Math.sin(a) * (1.3 - t * 0.06));
                    w.spawnParticle(Particle.FLAME, l, 2, 0.03, 0.03, 0.03, 0.005);
                    renk(l, 190, 25, 25, 1.2f);
                }
                if (t < 12) {
                    return !uygun(o, h);
                }
                if (vur(o, h, d)) {
                    h.setFireTicks(Math.max(h.getFireTicks(), 80));
                    etki(o, guc, 100, 1);
                    sac(Particle.LAVA, orta(h), 12, 0.3, 0);
                    ses(m, "entity.blaze.hurt", 0.7f);
                }
                return true;
            }
        };
    }
}
