package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.minigames.Minigames;
import ch.blockcity.nav.Navigator;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;

/**
 * Eine Nummer, die in keiner Liste steht. Wer sie wählt, wird Erbe, aber die Tante hat Bedingungen:
 * zuerst einmal ganz um die Karte fahren (grosse Inselrunde), danach einmal sterben. Dann wird ausbezahlt.
 * Einmal pro Spieltag und Spieler, auch in Welten ohne Cheats.
 */
public final class Erbe {
    private static final int NUMMER = 242424;
    /** 0 = nichts, 1 = Nummer gewählt, 2 = Runde gefahren, jetzt fehlt nur noch der Todesfall. */
    private static int stufe;
    /** Gespielte Zeit seit dem letzten Anruf. Ein Spieltag dauert 20 Minuten. */
    private static float warten;
    private static final float TAG = 20 * 60;
    private static final Color GOLD = new Color(1f, 0.85f, 0.25f, 1);
    private static final Vector3 ort = new Vector3();
    private Erbe() { }

    public static int stufe() { return stufe; }
    public static void tick(float dt) { if (warten > 0) warten -= dt; }
    public static void lesen(Preferences p) { stufe = p.getInteger("erbe", 0); warten = p.getFloat("erbeT", 0); }
    public static void schreiben(Preferences p) { p.putInteger("erbe", stufe); p.putFloat("erbeT", Math.max(0, warten)); }
    public static void neu() { stufe = 0; warten = 0; }

    /** Antwort am Telefon, oder null, wenn es eine andere Nummer ist. */
    static String anruf(GameWorld w, String nummer) {
        if (!nummer.equals(String.valueOf(NUMMER))) return null;
        if (stufe == 1) { route(w); return "Notariat: Zuerst die grosse Inselrunde, dann reden wir weiter."; }
        if (stufe == 2) return "Notariat: Die Runde stimmt. Jetzt fehlt nur noch ein Todesfall.";
        if (warten > 0) return "Notariat: Heute nicht mehr. Morgen wieder.";
        stufe = 1; warten = TAG;
        route(w);
        return "Notariat: Fahr einmal ganz um die Karte. Den Rest regelt das Schicksal.";
    }

    private static void route(GameWorld w) {
        Minigames mg = Minigames.get(w);
        Navigator nv = Navigator.get(w);
        if (mg == null || nv == null) return;
        mg.inselStart(ort);
        nv.setWaypoint(ort.x, ort.z, "Grosse Inselrunde");
    }

    public static void rundeGefahren(GameWorld w) {
        if (stufe != 1) return;
        stufe = 2;
        w.toast("Notariat: Die Runde ist bestätigt. Jetzt fehlt nur noch ein Todesfall.", 7f, GOLD);
    }

    /** Nach dem Aufwachen im Spital. */
    public static void gestorben(GameWorld w) {
        if (stufe != 2) return;
        stufe = 0;
        long neu = Math.min(GameWorld.MAX_GELD, (long) Math.max(1, w.money) * NUMMER);
        w.addMoney((int) (neu - w.money), "Erbe");
        w.toast("Erbe: Eine unbekannte Grosstante hat dich als Alleinerben eingesetzt.", 8f, GOLD);
        ch.blockcity.economy.SaveSystem s = ch.blockcity.economy.SaveSystem.get(w);
        if (s != null) s.save();
    }
}
