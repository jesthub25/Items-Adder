package com.jestron.ozelesya.blok;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bir chunk'taki ozel konumlar. Chunk'in kendi verisinde saklanir; dunya kopyalansa da birlikte gider. */
final class ChunkIndeks {

    private static final int BICIM = 1;

    private final Map<Integer, String> kayit = new HashMap<>();

    static int anahtar(int x, int y, int z) {
        return y << 8 | (z & 15) << 4 | x & 15;
    }

    static int y(int k) {
        return k >> 8;
    }

    static int z(int k) {
        return k >> 4 & 15;
    }

    static int x(int k) {
        return k & 15;
    }

    String al(int k) {
        return kayit.get(k);
    }

    void koy(int k, String v) {
        kayit.put(k, v);
    }

    String sil(int k) {
        return kayit.remove(k);
    }

    boolean bos() {
        return kayit.isEmpty();
    }

    int boyut() {
        return kayit.size();
    }

    Map<Integer, String> kopya() {
        return new HashMap<>(kayit);
    }

    byte[] yaz() {
        Map<String, Integer> palet = new LinkedHashMap<>();
        for (String s : kayit.values()) {
            palet.putIfAbsent(s, palet.size());
        }
        ByteArrayOutputStream b = new ByteArrayOutputStream(64 + kayit.size() * 6);
        try (DataOutputStream o = new DataOutputStream(b)) {
            o.writeByte(BICIM);
            o.writeInt(palet.size());
            for (String s : palet.keySet()) {
                o.writeUTF(s);
            }
            o.writeInt(kayit.size());
            for (Map.Entry<Integer, String> e : kayit.entrySet()) {
                o.writeInt(e.getKey());
                o.writeShort(palet.get(e.getValue()));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return b.toByteArray();
    }

    /** @throws IOException veri bozuk */
    static ChunkIndeks oku(byte[] veri) throws IOException {
        ChunkIndeks c = new ChunkIndeks();
        try (DataInputStream i = new DataInputStream(new ByteArrayInputStream(veri))) {
            int bicim = i.readUnsignedByte();
            if (bicim != BICIM) {
                throw new IOException("bilinmeyen bicim " + bicim);
            }
            int n = i.readInt();
            if (n < 0 || n > 65535) {
                throw new IOException("bozuk palet");
            }
            List<String> palet = new ArrayList<>();
            for (int k = 0; k < n; k++) {
                palet.add(i.readUTF());
            }
            int m = i.readInt();
            for (int k = 0; k < m; k++) {
                int a = i.readInt();
                int p = i.readUnsignedShort();
                if (p >= n) {
                    throw new IOException("bozuk kayit");
                }
                c.kayit.put(a, palet.get(p));
            }
        }
        return c;
    }
}
