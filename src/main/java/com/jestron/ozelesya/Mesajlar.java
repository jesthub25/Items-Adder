package com.jestron.ozelesya;

import com.jestron.ozelesya.util.Renk;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

/** mesajlar.yml. Eksik mesaj jar icindeki varsayilandan okunur. */
public final class Mesajlar {

    private final FileConfiguration c;
    private final String onEk;

    public Mesajlar(YamlConfiguration c, YamlConfiguration varsayilan) {
        this.c = c;
        c.setDefaults(varsayilan);
        this.onEk = Renk.boya(c.getString("on-ek", ""));
    }

    public String al(String k, String... degisken) {
        String s = c.getString(k);
        if (s == null) {
            return k;
        }
        for (int i = 0; i + 1 < degisken.length; i += 2) {
            s = s.replace("{" + degisken[i] + "}", degisken[i + 1]);
        }
        return Renk.boya(s);
    }

    public void gonder(CommandSender k, String anahtar, String... degisken) {
        String s = al(anahtar, degisken);
        if (!s.isEmpty()) {
            k.sendMessage(onEk + s);
        }
    }
}
