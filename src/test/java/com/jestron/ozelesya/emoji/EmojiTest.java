package com.jestron.ozelesya.emoji;

import com.jestron.ozelesya.icerik.EmojiTanim;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmojiTest {

    private final Map<String, EmojiTanim> m = Collections.singletonMap("kalp",
            new EmojiTanim("o:kalp", "kalp", "o:font/kalp", 9, 8, true, null, '\uEA00'));

    private String c(String s) {
        return EmojiYonetici.cevir(s, m, e -> true);
    }

    @Test
    void cevirir() {
        assertEquals("\uEA00", c(":kalp:"));
        assertEquals("a\uEA00\uEA00b", c("a:kalp::kalp:b"));
        assertEquals("12:30:\uEA00", c("12:30::kalp:"));
        assertEquals("saat 12:30:45", c("saat 12:30:45"));
        assertEquals(":yok: :", c(":yok: :"));
        assertEquals(":kalp:", EmojiYonetici.cevir(":kalp:", m, e -> false));
    }
}
