package ch.blockcity.ui;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Die englische Version: Wörterbuch lesen, Zahlen und Namen einsetzen, Unbekanntes stehen lassen. */
class SpracheTest {
    @BeforeAll static void laden() throws Exception {
        Path p = Path.of("assets/sprache/en.txt"); if (!Files.exists(p)) p = Path.of("../assets/sprache/en.txt");
        Sprache.lade(Files.readString(p)); Sprache.setze(Sprache.ENGLISCH); assertTrue(Sprache.englisch());
    }
    @AfterAll static void zurueck() { Sprache.setze(Sprache.DEUTSCH); assertEquals("ZURÜCK", Sprache.t("ZURÜCK")); }
    private static void gleich(String soll, String de) { assertTrue(soll.equalsIgnoreCase(Sprache.t(de)), de + " => " + Sprache.t(de)); }

    @Test void ganzeTexte() { gleich("Back", "ZURÜCK"); gleich("Settings", "EINSTELLUNGEN"); gleich("Volume: 80%", "LAUTSTÄRKE: 80%"); gleich("Music: On", "MUSIK: AN"); }
    @Test void zahlenBleiben() { gleich("Wanted: 3 of 5 stars", "FAHNDUNG: 3 VON 5 STERNEN"); gleich("17 zombies killed, 900 CHF earned", "17 Zombies erledigt, 900 CHF verdient"); gleich("Checkpoint 2 / 12", "Kontrollpunkt 2 / 12"); }
    @Test void namenBleiben() { gleich("Your Föhn Orkan R is on the apron!", "Dein Föhn Orkan R steht auf dem Vorfeld!"); gleich("- First theft", "- Erster Diebstahl"); gleich("Meeting room, floor 11", "Sitzungszimmer, 11. Stock"); gleich("Ticket to Hochwil", "Billett nach Hochwil"); gleich("Restaurant Alpenblick", "Restaurant Alpenblick"); }
    @Test void probe() throws Exception { String f = System.getenv("SPRACHPROBE"); if (f == null) return; StringBuilder b = new StringBuilder(); for (String z : new java.util.TreeSet<>(Files.readAllLines(Path.of(f)))) { String d = z.split("\t")[0].replace("\\n", "\n"); String e = Sprache.t(d); b.append(d.replace("\n", "\\n")).append("\t").append(e.equals(d) ? "-" : e.replace("\n", "\\n")).append("\n"); } Files.writeString(Path.of(f + ".neu"), b.toString()); }
    @Test void raender() { assertEquals(" ", Sprache.t(" ")); assertEquals("X", Sprache.t("X")); assertEquals("qwertz uiopü", Sprache.t("qwertz uiopü")); assertTrue(Sprache.t("  ZURÜCK ").startsWith("  ")); }
    @Test void umgebrocheneZeilen() { String[] z = Sprache.fertig(new String[]{"Tag"}); assertEquals("Tag", Sprache.t(z[0])); }
    /** Jeder Eintrag muss ohne Absturz durchlaufen und darf keine Platzhalter übrig lassen. */
    @Test void alleEintraege() throws Exception {
        Path p = Path.of("assets/sprache/en.txt"); if (!Files.exists(p)) p = Path.of("../assets/sprache/en.txt"); int n = 0;
        for (String z : Files.readAllLines(p)) {
            String[] a = z.split("\t"); String de = a[0].replace("\\n", "\n"), en = a[1].replace("\\n", "\n"); String t = Sprache.t(de.replace("{}", "Xaver"));
            for (int i = 0; i < t.length(); i++) assertFalse(t.charAt(i) >= '\uE000' && t.charAt(i) < '\uF000', de); assertFalse(t.contains("{}"), de);
            if (!de.contains("{}") && !t.equalsIgnoreCase(en) && ++n < 40) System.out.println("ANDERS " + de + " => " + t + " statt " + en);
        }
        assertTrue(n < 40, n + " Einträge überschreiben sich");
    }
}
