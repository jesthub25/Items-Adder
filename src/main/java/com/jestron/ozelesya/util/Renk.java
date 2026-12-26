package com.jestron.ozelesya.util;

import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.List;

/** Renk kodlari: {@code &a}, {@code &#RRGGBB}. */
public final class Renk {

    private Renk() {
    }

    public static String boya(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        if (s.indexOf('&') < 0) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c == '&' && i + 7 < n && s.charAt(i + 1) == '#' && hexMi(s, i + 2)) {
                sb.append(ChatColor.COLOR_CHAR).append('x');
                for (int k = i + 2; k < i + 8; k++) {
                    sb.append(ChatColor.COLOR_CHAR).append(Character.toLowerCase(s.charAt(k)));
                }
                i += 7;
            } else if (c == '&' && i + 1 < n && "0123456789AaBbCcDdEeFfKkLlMmNnOoRr".indexOf(s.charAt(i + 1)) >= 0) {
                sb.append(ChatColor.COLOR_CHAR).append(Character.toLowerCase(s.charAt(i + 1)));
                i++;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static boolean hexMi(String s, int bas) {
        if (bas + 6 > s.length()) {
            return false;
        }
        for (int i = bas; i < bas + 6; i++) {
            if (Character.digit(s.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }

    /** Esya isimleri/aciklamalari varsayilan olarak italik gorunur; renksiz metne taban renk verir. */
    public static String esyaMetni(String s, String taban) {
        String b = boya(s);
        return b.isEmpty() || b.charAt(0) == ChatColor.COLOR_CHAR ? b : boya(taban) + b;
    }

    public static List<String> esyaMetni(List<String> satirlar, String taban) {
        List<String> r = new ArrayList<>(satirlar.size());
        for (String s : satirlar) {
            r.add(esyaMetni(s, taban));
        }
        return r;
    }

    public static String sade(String s) {
        String r = ChatColor.stripColor(s);
        return r == null ? "" : r;
    }
}
