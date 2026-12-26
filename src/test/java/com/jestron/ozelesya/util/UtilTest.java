package com.jestron.ozelesya.util;

import com.jestron.ozelesya.esya.EsyaFabrikasi;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UtilTest {

    @Test
    void surumler() {
        assertEquals(6, Surum.coz("1.16.5-R0.1-SNAPSHOT").paketBicimi());
        assertEquals(8, Surum.coz("1.18.2-R0.1-SNAPSHOT").paketBicimi());
        assertEquals(42, Surum.coz("1.21.3-R0.1-SNAPSHOT").paketBicimi());
        assertEquals(75, Surum.coz("26.1.2.build.5-alpha").paketBicimi());
    }

    @Test
    void araliklar() {
        assertEquals(3, Aralik.coz("2-3", 0, 5).cok);
        assertEquals(4, Aralik.coz(4, 0, 5).en);
        assertThrows(IllegalArgumentException.class, () -> Aralik.coz("5-2", 0, 9));
        assertThrows(IllegalArgumentException.class, () -> Aralik.coz("a", 0, 9));
    }

    @Test
    void renkler() {
        assertEquals("\u00a7aA & B", Renk.boya("&aA & B"));
        assertEquals("\u00a7x\u00a7f\u00a7f\u00a70\u00a70\u00a7a\u00a7aX", Renk.boya("&#FF00AAX"));
        assertEquals("\u00a7fsade", Renk.esyaMetni("sade", "&f"));
    }

    @Test
    void baglanilanAdres() {
        assertEquals("play.site.com", Yansima.adresTemizle("play.site.com.\0FML\0"));
        assertNull(Yansima.adresTemizle("a b/../"));
    }

    @Test
    void dayaniklilikCubugu() {
        assertEquals(0, EsyaFabrikasi.cubuk(2500, 2500, 1561));
        assertEquals(1, EsyaFabrikasi.cubuk(2499, 2500, 1561));
        assertEquals(1560, EsyaFabrikasi.cubuk(1, 2500, 1561));
    }
}
