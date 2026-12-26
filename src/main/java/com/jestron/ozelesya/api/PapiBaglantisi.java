package com.jestron.ozelesya.api;

import com.jestron.ozelesya.OzelEsya;
import com.jestron.ozelesya.icerik.EmojiTanim;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** %ozelesya_emoji_ad% ve %ozelesya_eldeki% */
public final class PapiBaglantisi extends PlaceholderExpansion {

    private final OzelEsya p;

    public PapiBaglantisi(OzelEsya p) {
        this.p = p;
    }

    @Override
    public String getIdentifier() {
        return "ozelesya";
    }

    @Override
    public String getAuthor() {
        return "Jestron";
    }

    @Override
    public String getVersion() {
        return p.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer o, String s) {
        if (s.startsWith("emoji_")) {
            EmojiTanim e = p.icerik().emojiAdlari.get(s.substring(6));
            return e == null ? "" : String.valueOf(e.karakter);
        }
        if (s.equals("eldeki")) {
            Player y = o == null ? null : o.getPlayer();
            String id = y == null ? null : p.fabrika().kimlik(y.getInventory().getItemInMainHand());
            return id == null ? "" : id;
        }
        return null;
    }
}
