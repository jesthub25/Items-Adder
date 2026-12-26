package com.jestron.ozelesya.icerik;

import org.bukkit.Material;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Temel materyal olarak kullanilabilen, vanilla modeli sade esyalar. */
public final class Materyaller {

    private static final Map<Material, String> USTMODEL = new EnumMap<>(Material.class);

    private Materyaller() {
    }

    public static synchronized void yukle(InputStream in) throws IOException {
        if (!USTMODEL.isEmpty()) {
            in.close();
            return;
        }
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String s;
            while ((s = r.readLine()) != null) {
                int e = s.indexOf('=');
                if (e <= 0 || s.charAt(0) == '#') {
                    continue;
                }
                Material m = Material.getMaterial(s.substring(0, e).toUpperCase(Locale.ROOT));
                if (m != null) {
                    USTMODEL.put(m, s.substring(e + 1).trim());
                }
            }
        }
    }

    public static boolean destekli(Material m) {
        return USTMODEL.containsKey(m);
    }

    /** "generated" ya da "handheld" */
    public static String ustModel(Material m) {
        return USTMODEL.get(m);
    }
}
