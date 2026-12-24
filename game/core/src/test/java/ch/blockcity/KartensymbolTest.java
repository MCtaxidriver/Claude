package ch.blockcity;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

class KartensymbolTest {
    /** Jede Ortsart braucht Name, Buchstabe, Farbe und Gruppe, sonst stürzt die Zielliste ab. */
    @Test void alleListenSindGleichLang() throws Exception {
        Class<?> k = Class.forName("ch.blockcity.nav.MapScreen");
        int n = ch.blockcity.nav.MapScreen.NAMES.length;
        for (String s : new String[]{"LET", "COL", "GRP"}) { Field f = k.getDeclaredField(s); f.setAccessible(true); assertEquals(n, Array.getLength(f.get(null)), s); }
    }
}
