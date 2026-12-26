package com.jestron.ozelesya.icerik;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IcerikTest {

    @TempDir
    Path klasor;

    @Test
    void kimliklerKalici() throws Exception {
        Path f = klasor.resolve("veri/k.txt");
        KimlikDeposu a = new KimlikDeposu(f);
        a.yukle();
        int m1 = a.modelNo("x:a", 10000);
        int m2 = a.modelNo("x:b", 10000);
        int b1 = a.blokKodu("x:a");
        assertEquals(10000, m1);
        assertEquals(10001, m2);
        assertNotEquals(b1, a.blokKodu("x:b"));
        a.kaydet();

        KimlikDeposu b = new KimlikDeposu(f);
        b.yukle();
        assertEquals(m2, b.modelNo("x:b", 5));
        assertEquals(b1, b.blokKodu("x:a"));
        assertEquals(10002, b.modelNo("x:c", 5));

        // Yarim kalan dosya yedekten okunur, yedek de bozuksa hata verir
        Files.write(f, "model x:a 1\n".getBytes());
        KimlikDeposu c = new KimlikDeposu(f);
        c.yukle();
        assertEquals(m1, c.modelNo("x:a", 5));
        Files.write(f.resolveSibling("k.txt.yedek"), new byte[0]);
        assertThrows(IOException.class, () -> new KimlikDeposu(f).yukle());
    }

    @Test
    void blokSiniri() {
        KimlikDeposu a = new KimlikDeposu(klasor.resolve("k"));
        for (int i = 0; i < 159; i++) {
            assertNotEquals(-1, a.blokKodu("x:b" + i));
        }
        assertEquals(-1, a.blokKodu("x:fazla"));
    }

    @Test
    void mobilyaYonleri() {
        MobilyaTanim m = new MobilyaTanim();
        assertEquals(4, m.donusHesapla(0));
        assertEquals(0, m.donusHesapla(180));
        assertEquals(6, m.donusHesapla(90));
        assertEquals(6, m.donusHesapla(-270));
        assertEquals(5, m.donusHesapla(44));
        m.donusAdimi = 2;
        assertEquals(4, m.donusHesapla(30));
        int[] o = {1, 2, 3};
        assertArrayEquals(new int[]{-1, 2, -3}, MobilyaTanim.dondur(o, 0));
        assertArrayEquals(o, MobilyaTanim.dondur(o, 4));
    }
}
