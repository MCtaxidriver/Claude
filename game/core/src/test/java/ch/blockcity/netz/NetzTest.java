package ch.blockcity.netz;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Öffnet eine Stadt auf diesem Rechner und verbindet zwei Spieler damit. */
class NetzTest {
    private static String warte(Leitung l, String anfang) throws InterruptedException {
        for (int i = 0; i < 400; i++) { for (String z; (z = l.holen()) != null; ) if (z.startsWith(anfang)) return z; Thread.sleep(10); }
        return null;
    }

    @Test void zweiSpielerHoerenEinander() throws Exception {
        WlanLeitung stadt = new WlanLeitung(p -> null), a = new WlanLeitung(p -> null), b = new WlanLeitung(p -> null);
        try {
            stadt.oeffnen();
            assertEquals("0|I|1", warte(stadt, "0|I"));
            String wo = stadt.adresse().substring(7);
            a.beitreten(wo);
            assertEquals("0|I|2", warte(a, "0|I"));
            b.beitreten(wo);
            assertEquals("0|I|3", warte(b, "0|I"));
            a.senden("E|Grüezi");
            assertEquals("2|E|Grüezi", warte(stadt, "2|"));
            assertEquals("2|E|Grüezi", warte(b, "2|"));
            stadt.senden("T|12.5");
            assertEquals("1|T|12.5", warte(a, "1|"));
            String lang = "S|" + "x".repeat(500);
            b.senden(lang);
            assertEquals("3|" + lang, warte(stadt, "3|"));
            b.schliessen();
            assertEquals("0|X|3", warte(a, "0|X"));
            stadt.schliessen();
            assertEquals("0|W", warte(a, "0|W"));
            assertEquals(Leitung.ZU, a.lage());
        } finally { stadt.schliessen(); a.schliessen(); b.schliessen(); }
    }

    /** Der Server für den Raspberry Pi muss sich gleich verhalten wie ein Handy, das die Stadt öffnet. */
    @Test void eigenerServerVermittelt() throws Exception {
        java.io.File py = new java.io.File("../server/stadt_server.py");
        if (!py.exists()) py = new java.io.File("server/stadt_server.py");
        Process server;
        try { server = new ProcessBuilder("python3", py.getPath(), "--port", "18377", "--plaetze", "2").redirectErrorStream(true).start(); }
        catch (java.io.IOException e) { org.junit.jupiter.api.Assumptions.abort("ohne Python"); return; }
        WlanLeitung a = new WlanLeitung(p -> null), b = new WlanLeitung(p -> null), c = new WlanLeitung(p -> null);
        try {
            new java.io.BufferedReader(new java.io.InputStreamReader(server.getInputStream())).readLine(); // "Die Stadt ist offen"
            a.beitreten("127.0.0.1:18377");
            assertEquals("0|I|1", warte(a, "0|I"));
            Thread.sleep(16500);
            assertEquals(Leitung.OFFEN, a.lage(), "Allein auf jemanden warten darf nicht zum Abbruch führen");
            b.beitreten("127.0.0.1:18377");
            assertEquals("0|I|2", warte(b, "0|I"));
            String lang = "N|" + "ü".repeat(1500);
            a.senden(lang);
            assertEquals("1|" + lang, warte(b, "1|"));
            c.beitreten("127.0.0.1:18377");
            assertEquals("0|V", warte(c, "0|V"), "Die Stadt ist voll");
            a.schliessen();
            assertEquals("0|X|1", warte(b, "0|X"));
            a.beitreten("127.0.0.1:18377");
            assertEquals("0|I|3", warte(a, "0|I"), "Wer neu kommt, bekommt die höhere Nummer, damit die Uhr der anderen bleibt");
        } finally { a.schliessen(); b.schliessen(); c.schliessen(); server.destroy(); }
    }

    @Test void nameOhneSonderzeichen() {
        assertEquals("FIONN", Netz.saeubern(" fionn|\n"));
        assertEquals("ÄÖÜ 12-ABCDE", Netz.saeubern("äöü 12-abcdefgh"));
    }

    /** Die drei Ecken und die Taktlinie müssen stehen, sonst findet keine Kamera den Code. */
    @Test void qrCodeHatEcken() {
        QrCode q = new QrCode("http://192.168.100.200:8080");
        List<String> z = new ArrayList<>();
        for (int y = 0; y < QrCode.N; y++) { StringBuilder b = new StringBuilder(); for (int x = 0; x < QrCode.N; x++) b.append(q.dunkel(x, y) ? '#' : '.'); z.add(b.toString()); }
        assertTrue(z.get(0).startsWith("#######.") && z.get(0).endsWith(".#######"));
        assertTrue(z.get(28).startsWith("#######."));
        assertTrue(z.get(6).startsWith("#######.#.#.#.#.#.#.#"));
        if (System.getenv("QR_AUS") != null) try { java.nio.file.Files.write(java.nio.file.Path.of(System.getenv("QR_AUS")), z); } catch (java.io.IOException e) { fail(e); }
    }
}
