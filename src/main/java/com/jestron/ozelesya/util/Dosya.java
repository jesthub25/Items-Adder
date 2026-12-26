package com.jestron.ozelesya.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Dosya islemleri. Yazimlar atomiktir: yarida kesilen yazim eski dosyayi bozmaz. */
public final class Dosya {

    private Dosya() {
    }

    public static void atomikYaz(Path hedef, byte[] veri) throws IOException {
        Files.createDirectories(hedef.getParent());
        Path gecici = hedef.resolveSibling(hedef.getFileName() + ".tmp");
        Files.write(gecici, veri);
        try {
            Files.move(gecici, hedef, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(gecici, hedef, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static void atomikYaz(Path hedef, String metin) throws IOException {
        atomikYaz(hedef, metin.getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] oku(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] tampon = new byte[8192];
        int n;
        while ((n = in.read(tampon)) > 0) {
            out.write(tampon, 0, n);
        }
        return out.toByteArray();
    }

    /** Klasordeki tum dosyalar (alt klasorler dahil), kararli siralamayla. */
    public static List<File> agac(File kok) {
        List<File> r = new ArrayList<>();
        topla(kok, r, 0);
        Collections.sort(r);
        return r;
    }

    private static void topla(File f, List<File> r, int derinlik) {
        File[] cocuklar = derinlik > 16 ? null : f.listFiles();
        if (cocuklar == null) {
            return;
        }
        for (File c : cocuklar) {
            if (c.isDirectory()) {
                topla(c, r, derinlik + 1);
            } else if (!c.getName().startsWith(".")) {
                r.add(c);
            }
        }
    }

    /** kok'e gore '/' ayracli goreli yol. */
    public static String goreli(File kok, File f) {
        return kok.toPath().relativize(f.toPath()).toString().replace(File.separatorChar, '/');
    }

    public static byte[] sha1(byte[] veri) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(veri);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) {
            sb.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
        }
        return sb.toString();
    }
}
