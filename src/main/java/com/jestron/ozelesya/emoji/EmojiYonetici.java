package com.jestron.ozelesya.emoji;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EmojiTanim;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.Collections;
import java.util.Map;
import java.util.function.Predicate;

/** {@code :ad:} yazimini emojiye cevirir. */
public final class EmojiYonetici implements Listener {

    private final OzelEsya p;
    /** Sohbet olayi baska thread'de calisir: tablo tek seferde degistirilir. */
    private volatile Map<String, EmojiTanim> adlar = Collections.emptyMap();

    public EmojiYonetici(OzelEsya p) {
        this.p = p;
    }

    public void hazirla(Map<String, EmojiTanim> yeni) {
        adlar = Collections.unmodifiableMap(new java.util.HashMap<>(yeni));
    }

    public String cevir(String s) {
        return cevir(s, adlar, e -> true);
    }

    static String cevir(String s, Map<String, EmojiTanim> adlar, Predicate<EmojiTanim> izin) {
        int a = s.indexOf(':');
        if (a < 0 || adlar.isEmpty()) {
            return s;
        }
        StringBuilder sb = null;
        int son = 0;
        while (a >= 0) {
            int b = s.indexOf(':', a + 1);
            if (b < 0) {
                break;
            }
            EmojiTanim e = b - a > 65 ? null : adlar.get(s.substring(a + 1, b));
            if (e != null && izin.test(e)) {
                if (sb == null) {
                    sb = new StringBuilder(s.length());
                }
                sb.append(s, son, a).append(e.karakter);
                son = b + 1;
                a = s.indexOf(':', son);
            } else {
                a = b;
            }
        }
        return sb == null ? s : sb.append(s, son, s.length()).toString();
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void sohbet(AsyncPlayerChatEvent e) {
        if (!p.ayarlar().sohbetEmoji || e.getMessage().indexOf(':') < 0) {
            return;
        }
        Player o = e.getPlayer();
        String y = cevir(e.getMessage(), adlar, x -> x.sohbette && (x.izin == null || x.izin.isEmpty()
                || o.hasPermission(x.izin)));
        if (!y.equals(e.getMessage())) {
            e.setMessage(y);
        }
    }
}
