package com.jestron.ozelesya.blok;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlokTest {

    @Test
    void dogalDurumlarKullanilmaz() {
        List<Integer> l = MantarDurum.kullanilabilir();
        assertEquals(159, l.size());
        assertEquals(l.size(), new HashSet<>(l).size());
        for (int t = 0; t < 3; t++) {
            assertTrue(MantarDurum.dogal(t * 64 + 63), "tek basina konan");
            assertTrue(MantarDurum.dogal(t * 64), "eski dunya, tamami gozenek");
        }
        assertTrue(MantarDurum.dogal(2 + 4 + 8 + 32), "dogal sap");
        // Dev kirmizi ve kahverengi mantarin sapkasindaki tum parcalar
        for (int yukari = 0; yukari < 2; yukari++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    int b = (x > 0 ? 2 : 0) | (x < 0 ? 32 : 0) | (z > 0 ? 8 : 0) | (z < 0 ? 4 : 0) | (yukari * 16);
                    assertTrue(MantarDurum.dogal(128 + b), "kirmizi " + b);
                    if (yukari == 1) {
                        assertTrue(MantarDurum.dogal(64 + b), "kahverengi " + b);
                    }
                }
            }
        }
    }

    @Test
    void chunkVerisiAyniOkunur() throws Exception {
        ChunkIndeks a = new ChunkIndeks();
        int[][] k = {{0, 0, 0}, {15, 255, 15}, {-1, -64, -17}, {33, 319, 8}};
        for (int[] x : k) {
            a.koy(ChunkIndeks.anahtar(x[0], x[1], x[2]), "b:ornek:e" + x[1]);
        }
        ChunkIndeks b = ChunkIndeks.oku(a.yaz());
        assertEquals(4, b.boyut());
        for (int[] x : k) {
            int n = ChunkIndeks.anahtar(x[0], x[1], x[2]);
            assertEquals("b:ornek:e" + x[1], b.al(n));
            assertEquals(x[1], ChunkIndeks.y(n));
            assertEquals(x[0] & 15, ChunkIndeks.x(n));
            assertEquals(x[2] & 15, ChunkIndeks.z(n));
        }
        assertNull(b.al(ChunkIndeks.anahtar(1, 0, 0)));
    }
}
