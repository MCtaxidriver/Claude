package ch.blockcity.activities.spiele;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Ich lasse jedes Handyspiel vom Selbstspieler über Berührungen spielen und prüfe einzelne Regeln nach. */
class HandyspieleTest {
    private static final float DT = 1 / 120f;

    static Spiel[] alle() {
        return new Spiel[]{new Tram(), new Lagerhaus(), new Abriss(), new Geldstapel(), new Blindgaenger(), new Stadttaube(), new Hochhaus(), new Viererreihe(), new EggRace(), new GrueziLauf()};
    }

    static Selbstspieler spieler(Spiel s) {
        return new Selbstspieler(s, new Selbstspieler.Hand() {
            @Override public void runter(float x, float y) { drauf(s, x, y); s.runter(x, y, 0); }
            @Override public void zieh(float x, float y) { s.gezogen(x, y, 0); }
            @Override public void los(float x, float y) { s.los(x, y, 0); }
        });
    }
    static void drauf(Spiel s, float x, float y) { assertTrue(x >= 0 && x <= s.breite && y >= 0 && y <= 100, s.titel() + " tippt daneben: " + x + "," + y + " Breite " + s.breite); }

    /** Bildrate 60: zwei Schritte pro Bild, einmal pro Bild fasst der Spieler an. */
    static float spiele(Spiel s, Selbstspieler p, float sekunden) {
        float t = 0;
        while (t < sekunden && !s.aus) { p.zug(1 / 60f); s.schritt(DT); if (!s.aus) s.schritt(DT); t += 1 / 60f; }
        return t;
    }

    /** Die Breite entspricht 4:3, 16:9 und 20:9 abzüglich Seitenleiste. */
    @ParameterizedTest
    @ValueSource(floats = {109, 160, 211})
    void selbstspielerHoltPunkteUndVerliert(float breite) {
        for (int i = 0; i < alle().length; i++) {
            int gut = 0; StringBuilder log = new StringBuilder();
            for (int seed = 0; seed < 5; seed++) {
                Spiel s = alle()[i];
                s.z.setSeed(seed);
                s.masse(breite); s.neu();
                assertFalse(s.aus, s.titel());
                Selbstspieler p = spieler(s);
                float t = spiele(s, p, 60);
                log.append(' ').append(s.punkte).append('/').append((int) t).append("s/St").append(s.stufe());
                if (s.punkte > 0 && t > 12) gut++;
                p.verlieren = true;
                spiele(s, p, 240);
                assertTrue(s.aus, s.titel() + " endet nie, Breite " + breite);
                assertFalse(s.grund.isEmpty());
                s.neu();
                assertEquals(0, s.punkte, s.titel());
                assertFalse(s.aus, s.titel() + " startet nicht neu");
            }
            System.out.println("[HANDY] " + alle()[i].titel() + " Breite " + breite + ":" + log);
            assertTrue(gut >= 4, alle()[i].titel() + " Breite " + breite + ":" + log);
        }
    }

    @ParameterizedTest
    @ValueSource(floats = {109, 160, 211})
    void tastenLiegenImFeld(float breite) {
        Lagerhaus l = new Lagerhaus(); l.masse(breite);
        for (float[] r : new float[][]{l.links, l.rechts, l.drehen, l.fallen, l.vorschau}) {
            assertTrue(r[0] >= l.ox + 10 * l.c && r[0] + r[2] <= breite + 0.01f && r[1] >= 0 && r[1] + r[3] <= 100);
            assertTrue(r[2] >= 19, "Taste zu schmal: " + r[2]);
        }
        Blindgaenger b = new Blindgaenger(); b.masse(breite);
        assertTrue(b.c >= 9.4f, "Feld zu klein " + b.c);
        for (float[] r : new float[][]{b.graben, b.markieren}) assertTrue(r[0] >= 0 && r[0] + r[2] <= breite + 0.01f && r[2] >= 20 && r[3] >= 12);
        Viererreihe v = new Viererreihe(); v.masse(breite);
        assertTrue(v.ox >= 0 && v.oy >= 0 && v.oy + 7 * v.c <= 100.01f);
        Tram t = new Tram(); t.masse(breite);
        assertTrue(t.ox >= 0 && t.oy >= 0);
    }

    @org.junit.jupiter.api.RepeatedTest(60) void notenVerschmelzenNurEinmalProZug() {
        Geldstapel g = new Geldstapel(); g.masse(160); g.neu();
        java.util.Arrays.fill(g.feld, 0);
        g.feld[0] = 1; g.feld[1] = 1; g.feld[2] = 2; g.feld[3] = 2;
        assertTrue(g.ziehe(2));
        assertEquals(2, g.feld[0]); assertEquals(3, g.feld[1]);
        assertEquals(30, g.punkte);
        // Eine Rechnung verschmilzt nicht, verstellt den Weg und läuft ab
        java.util.Arrays.fill(g.feld, 0);
        g.feld[0] = 4; g.feld[1] = -2; g.feld[2] = 4;
        assertTrue(g.ziehe(0));
        assertEquals(4, g.feld[3]); assertEquals(-1, g.feld[2]); assertEquals(4, g.feld[1]);
        for (int i = 0; i < 16; i++) if (i < 1 || i > 3) g.feld[i] = 0; // Liegt die neue Note zufällig ganz links, wäre der nächste Zug nicht möglich
        assertTrue(g.ziehe(2));
        for (int v : g.feld) assertNotEquals(-1, v);
    }

    @Test void vollesBrettOhnePaarIstDasEnde() {
        Geldstapel g = new Geldstapel(); g.neu();
        for (int i = 0; i < 16; i++) g.feld[i] = 1 + (i + i / 4) % 2;
        assertFalse(g.kannZiehen());
        g.feld[0] = 2; g.feld[1] = 2;
        assertTrue(g.kannZiehen());
    }

    @Test void volleReiheVerschwindet() {
        Lagerhaus l = new Lagerhaus(); l.masse(160); l.neu();
        for (int x = 0; x < 10; x++) for (int y = 0; y < 2; y++) if (x < l.px || x >= l.px + 4) l.regal[y][x] = 1;
        l.art = 0; l.zellen = 4; System.arraycopy(Lagerhaus.FORM[0], 0, l.stein, 0, 8); l.px = 3; l.py = 10;
        for (int y = 0; y < 2; y++) for (int x = 0; x < 10; x++) l.regal[y][x] = (byte) (x < 3 || x > 6 ? 1 : 0);
        l.wirfAb();
        assertEquals(1, l.reihen);
        for (int i = 0; i < 60; i++) l.schritt(DT);
        assertEquals(0, l.regal[1][0]); assertEquals(1, l.regal[0][0]); assertEquals(0, l.regal[0][3]);
    }

    @Test void jedeKisteDrehtVierMalImKreis() {
        for (int a = 0; a < 8; a++) {
            Lagerhaus l = new Lagerhaus(); l.masse(160); l.neu();
            l.art = a; l.zellen = Lagerhaus.FORM[a].length / 2; System.arraycopy(Lagerhaus.FORM[a], 0, l.stein, 0, l.zellen * 2); l.px = 3; l.py = 8;
            int[] vor = l.stein.clone();
            for (int i = 0; i < 4; i++) assertTrue(l.drehe());
            for (int i = 0; i < l.zellen * 2; i++) assertEquals(vor[i], l.stein[i]);
            assertEquals(3, l.px); assertEquals(8, l.py);
        }
    }

    @Test void erstesFeldIstNieEineBombe() {
        for (int n = 0; n < 300; n++) {
            Blindgaenger b = new Blindgaenger(); b.z.setSeed(n); b.masse(160); b.neu(); b.level = 7;
            int i = b.z.nextInt(Blindgaenger.N);
            b.tippe(i);
            assertFalse(b.aus); assertTrue(b.offen[i]); assertEquals(0, b.zahl[i]);
        }
    }

    @Test void langesDruckenSetztEineFlagge() {
        Blindgaenger b = new Blindgaenger(); b.masse(160); b.neu(); b.tippe(0);
        int zu = -1;
        for (int i = 0; i < Blindgaenger.N; i++) if (!b.offen[i]) zu = i;
        float x = b.ox + (zu % 11 + 0.5f) * b.c, y = b.oy + (zu / 11 + 0.5f) * b.c;
        b.runter(x, y, 0);
        for (int i = 0; i < 60; i++) b.schritt(DT);
        b.los(x, y, 0);
        assertTrue(b.flagge[zu]); assertFalse(b.offen[zu]); assertFalse(b.aus);
        b.runter(x, y, 0); b.los(x, y, 0);
        assertFalse(b.offen[zu], "Ein Tipp gräbt keine Flagge auf");
    }

    @Test void vierInEinerLinieErkannt() {
        Viererreihe v = new Viererreihe(); v.masse(160); v.neu();
        for (int k = 0; k < 4; k++) v.feld[(k) * 7 + 6 - k] = 1;
        assertTrue(v.gewonnen(1)); assertFalse(v.gewonnen(2)); assertTrue(v.vier(4, 2, 1));
        java.util.Arrays.fill(v.feld, (byte) 0);
        v.feld[5] = v.feld[6] = v.feld[7] = v.feld[8] = 1; // über den Rand zählt nicht
        assertFalse(v.gewonnen(1));
    }

    @Test void computerVerhindertUndNutztDenSieg() {
        Viererreihe v = new Viererreihe(); v.masse(160); v.neu(); v.level = 3;
        v.feld[0] = v.feld[1] = v.feld[2] = 1; v.feld[7] = v.feld[8] = 2;
        assertEquals(3, v.waehle());
        v.feld[7 + 2] = 2; v.feld[3] = 1; // jetzt gewinnt er selber über meiner Reihe
        assertEquals(3, v.waehle());
    }

    @Test void computerRechnetSchnellGenug() {
        Viererreihe v = new Viererreihe(); v.masse(160); v.neu(); v.level = 9;
        long t = System.nanoTime();
        v.waehle(); v.waehle();
        long ms = (System.nanoTime() - t) / 2000000;
        System.out.println("[HANDY] Computerzug mit Tiefe 7: " + ms + " ms");
        assertTrue(ms < 1500);
    }

    @Test void tramWendetNichtAufDerStelle() {
        Tram t = new Tram(); t.masse(160); t.neu();
        t.lenke(2);
        for (int i = 0; i < 60; i++) t.schritt(DT);
        assertEquals(0, t.richtung); assertFalse(t.aus);
        t.lenke(1); t.lenke(2);
        for (int i = 0; i < 70; i++) t.schritt(DT);
        assertEquals(2, t.richtung);
    }

    @Test void genauGesetzteStockwerkeWerdenWiederBreiter() {
        Hochhaus h = new Hochhaus(); h.masse(160); h.neu();
        h.sw[0] = 20; h.w = 20;
        for (int n = 0; n < 3; n++) {
            while (Math.abs(h.x) > 1) h.schritt(DT);
            h.loslassen();
            while (h.faellt) h.schritt(DT);
        }
        assertEquals(24, h.sw[3], 0.01f);
    }
}
