package ch.blockcity.betrieb;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.activities.PhoneHud;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;

/** App BAUERNHÖFE: ein Hof auf einmal, mit Pfeilen zum nächsten. Der grosse Knopf ist immer der nächste Schritt: kaufen, Leute anstellen, Käsekessel vergrössern. */
public final class HofApp extends PhoneApp {
    private static int wahl; private boolean sicher;
    /** Öffnet die Seite zu einem Hof, zum Beispiel an seiner Tür. */
    public static void zeige(int nr) { PhoneHud.openApp("BAUERNHÖFE"); wahl = nr; gezielt = true; }
    private static boolean gezielt; private boolean neu;
    @Override public String title() { return "BAUERNHÖFE"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); sicher = false; neu = true; gezielt = false; }
    /** Zuerst der Hof, auf dem ich stehe, sonst mein eigener, sonst der nächste. */
    private void waehle(Bauernhof b) {
        neu = false; if (gezielt) return; if (b.hier() != null) { wahl = b.hier().nr; return; } var p = world.player.pos; float bd = 1e18f; for (Hof h : b.hoefe) { float d = (h.X - p.x) * (h.X - p.x) + (h.Z - p.z) * (h.Z - p.z) - (h.mein ? 1e12f : 0); if (d < bd) { bd = d; wahl = h.nr; } }
    }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Bauernhof b = Bauernhof.get(world); if (neu) waehle(b); Hof k = b.hoefe.get(Math.min(wahl, b.hoefe.size - 1)); m = Math.max(m, hud.textHeight(.8f)); x += m; w -= m * 2; y += m * .8f; h -= m * 1.6f; float o = y + h, cx = x + w / 2, pf = h * .2f; boolean da = b.hier() == k; int leute = k.angestellte(), alle = b.proMinute();
        btn(hud, x, o - pf, pf * 1.2f, pf, "<", 2, .2f, .28f, .42f, 20); btn(hud, x + w - pf * 1.2f, o - pf, pf * 1.2f, pf, ">", 2, .2f, .28f, .42f, 21);
        fit(hud, k.name.toUpperCase(java.util.Locale.ROOT), cx, o - pf * .08f, w - pf * 3, 1.9f, GOLD, 1); fit(hud, "HOF " + (k.nr + 1) + " VON " + b.hoefe.size + (alle != 0 && alle != k.proMinute() ? ", ALLE DEINE HÖFE: +" + alle + " PRO MINUTE" : ""), cx, o - pf * .72f, w - pf * 3, .75f, GRAY, 1);
        int g = k.proMinute(); String gross = !k.mein ? "ZU VERKAUFEN" : k.streik ? "STREIK! KEIN GELD FÜR DEN LOHN" : leute > 0 ? (g >= 0 ? "+" : "") + g + " PRO MINUTE" : "GEHÖRT DIR", klein = !k.mein ? "MIT KÜHEN, WEIZENFELD, TRAKTOR UND KÄSEREI" : leute == 4 ? "DEINE LEUTE ARBEITEN, AUCH WENN DU WEG BIST" : "ARBEITE SELBER ODER STELL LEUTE AN";
        fit(hud, gross, cx, o - h * .27f, w, 1.7f, k.streik || g < 0 ? RED : k.mein ? GREEN : WHITE, 1); fit(hud, klein, cx, o - h * .4f, w, .85f, GRAY, 1);
        // Der nächste Schritt
        int preis = !k.mein ? k.preis : leute < 4 ? (4 - leute) * Hof.ANSTELLEN : k.stufe < Hof.KESSEL_MAX ? k.kesselpreis() : 0; String t = !k.mein ? "KAUFEN" : leute < 4 ? "LEUTE ANSTELLEN" : preis > 0 ? "MEHR KÄSE MACHEN" : "ALLES AUSGEBAUT", unter = !k.mein ? "" : leute < 4 ? "DANN +" + k.mitAllen() + " PRO MINUTE" : preis > 0 ? "DANN +" + (g + Hof.PRO_LAIB) + " PRO MINUTE" : ""; float bh = h * .27f, by = y + h * .22f; boolean geht = preis > 0 && world.money >= preis; if (preis > 0 && !geht) unter = "DIR FEHLEN NOCH " + MenuUi.chf(preis - world.money);
        box(hud, x + w * .12f, by, w * .76f, bh, geht ? .14f : .22f, geht ? .52f : .26f, geht ? .28f : .33f, 1); if (preis > 0) region(x + w * .12f, by, w * .76f, bh, 1); fit(hud, preis > 0 ? t + "   " + MenuUi.chf(preis) : t, cx, by + bh * (unter.isEmpty() ? .5f : .68f) + hud.textHeight(1.4f) / 2, w * .7f, 1.4f, WHITE, 1); if (!unter.isEmpty()) fit(hud, unter, cx, by + bh * .32f, w * .7f, .85f, WHITE, 1);
        // Unten kleine Knöpfe: nur was hier gerade geht
        float kh = h * .16f, l = m * .6f; if (!k.mein) { if (!da) btn(hud, x + w * .3f, y, w * .4f, kh, "HINFAHREN", .8f, .2f, .42f, .56f, 2); return; }
        boolean selber = da && leute < 4; int n = selber ? 3 : da ? 1 : 2; float kw = (w * .76f - (n - 1) * l) / n, kx = x + w * .12f; if (selber) { btn(hud, kx, y, kw, kh, "TRAKTOR", .8f, .2f, .42f, .56f, 3); btn(hud, kx + kw + l, y, kw, kh, "KÄSE HOLEN: " + k.laibe, .8f, k.laibe > 0 ? .6f : .22f, k.laibe > 0 ? .44f : .26f, k.laibe > 0 ? .14f : .33f, 4); } else if (!da) btn(hud, kx, y, kw, kh, "HINFAHREN", .8f, .2f, .42f, .56f, 2);
        btn(hud, kx + (n - 1) * (kw + l), y, kw, kh, sicher ? "SICHER? NOCHMALS TIPPEN" : "VERKAUFEN " + MenuUi.chf(k.verkaufswert()), .8f, sicher ? .75f : .36f, .2f, .18f, 5);
    }
    @Override protected void press(int id) {
        Bauernhof b = Bauernhof.get(world); int n = b.hoefe.size; Hof k = b.hoefe.get(Math.min(wahl, n - 1)); boolean war = sicher; sicher = false;
        switch (id) {
            case 1 -> { if (!(!k.mein ? b.kaufen(k) : k.angestellte() < 4 ? b.alleAnstellen(k) : b.kessel(k))) say("ZU WENIG GELD", 2); }
            case 2 -> { Navigator.get(world).setWaypoint(k.tx, k.tz, k.name); closePhone.run(); } case 3 -> { closePhone.run(); b.traktorHolen(k); } case 4 -> { if (k.laibe == 0) say("NOCH KEIN KÄSE REIF", 2); else { closePhone.run(); b.einpacken(k); } } case 5 -> { if (war) b.verkaufen(k); else sicher = true; }
            case 20 -> { wahl = (wahl + n - 1) % n; AudioSystem.play(world, "klack", .5f); } case 21 -> { wahl = (wahl + 1) % n; AudioSystem.play(world, "klack", .5f); } default -> { }
        }
    }
}
