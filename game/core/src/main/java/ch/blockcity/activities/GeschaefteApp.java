package ch.blockcity.activities;

import ch.blockcity.betrieb.Bauernhof;
import ch.blockcity.betrieb.Hinterzimmer;
import ch.blockcity.betrieb.Hof;
import ch.blockcity.betrieb.Restaurant;
import ch.blockcity.economy.Grundbuch;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.firma.Firma;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.Icons;

/** App GESCHÄFTE: alles, was von selber Geld bringt, auf einer Seite. Billig steht links, oben die Summe. Ein Tipp öffnet das Geschäft. */
public final class GeschaefteApp extends PhoneApp {
    private static final String[] NAME = {"SCHWARZMARKT", "FIRMA", "BAUERNHOF", "HÄUSER", "RESTAURANT"}, APP = {"SCHWARZMARKT", "FIRMA", "BAUERNHÖFE", "IMMOBILIEN", "RESTAURANT"}, TEXT = {"FAST ECHTE WARE, ECHTE POLIZEI", "LÄUFT VON SELBST, AUCH AUF KREDIT", "KÜHE, KÄSE, ANGESTELLTE", "FREUNDE ZAHLEN DIR MIETE", "KOCHEN ODER KOCHEN LASSEN"};
    private static final int[] BILD = {Icons.AGENT, Icons.FIRMA, Icons.HAUSTIER, Icons.IMMO, Icons.RESTAURANT}, FARBE = {0x7a2a6a, 0x2f62a8, 0x8a6a1c, 0x3a7a78, 0xa84a1c};
    @Override public String title() { return "GESCHÄFTE"; }
    @Override public boolean gross() { return true; }
    /** Was alle Geschäfte zusammen in jeder Minute bringen. */
    static int summe(ch.blockcity.GameWorld w) { int s = 0; for (int i = 0; i < 5; i++) s += bringt(w, i); return s; }
    private static int bringt(ch.blockcity.GameWorld w, int i) {
        return switch (i) { case 0 -> Hinterzimmer.get(w).proMinute(); case 1 -> { Firma f = Firma.get(w); int s = 0; if (f != null) for (Firma q : f.konzern) if (q.da) s += q.gewinn(); yield s; } case 2 -> Bauernhof.get(w).proMinute(); case 3 -> Grundbuch.get(w).proMinute(); default -> Restaurant.get(w).umsatz(); };
    }
    private boolean mein(int i) { return switch (i) { case 0 -> Hinterzimmer.get(world).mein; case 1 -> { Firma f = Firma.get(world); yield f != null && f.meineFirmen() > 0; } case 2 -> { boolean b = false; for (Hof h : Bauernhof.get(world).hoefe) b |= h.mein; yield b; } case 3 -> Grundbuch.get(world).anzahl() > 0; default -> Restaurant.get(world).mein; }; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m; w -= 2 * m; y += m * .8f; h -= m * 1.6f; float o = y + h, g = m * .8f; int s = summe(world); fit(hud, s > 0 ? "DEINE GESCHÄFTE BRINGEN" : "HIER VERDIENST DU, OHNE DAFÜR ZU ARBEITEN", x, o, w * .62f, 1, GRAY, 0); fit(hud, s > 0 ? "+" + s + " PRO MINUTE" : "DU HAST " + MenuUi.chf(world.money), x + w, o, w * .36f, 1.3f, GREEN, 2);
        float oben = o - hud.textHeight(1.3f) - m, kw = (w - 4 * g) / 5, kh = oben - y, ic = Math.min(kw * .5f, kh * .3f); int[] preis = {Hinterzimmer.KAUF, Firma.GRUENDUNG, 60000, 1500, Restaurant.PREIS};
        for (int i = 0; i < 5; i++) {
            float kx = x + i * (kw + g); int f = FARBE[i]; boolean da = mein(i), geht = da || world.money >= preis[i] || i == 1; float r = (f >> 16 & 255) / 255f, gr = (f >> 8 & 255) / 255f, b = (f & 255) / 255f; box(hud, kx, y, kw, kh, .14f, .18f, .27f, 1); box(hud, kx, y + kh * .56f, kw, kh * .44f, r, gr, b, 1); region(kx, y, kw, kh, i);
            fit(hud, NAME[i], kx + kw / 2, y + kh * .53f, kw * .92f, 1.05f, WHITE, 1); String[] z = ch.blockcity.story.StoryHud.umbruch(hud, TEXT[i], kw * .9f, .65f); for (int k = 0; k < z.length && k < 3; k++) fit(hud, z[k], kx + kw / 2, y + kh * .43f - k * hud.textHeight(.65f) * 1.5f, kw * .92f, .65f, GRAY, 1);
            float bh = kh * .19f; box(hud, kx + g * .5f, y + g * .5f, kw - g, bh, geht ? .16f : .22f, geht ? .5f : .26f, geht ? .3f : .33f, 1); int n = bringt(world, i); fit(hud, da ? n > 0 ? "+" + n + " / MIN" : "ÖFFNEN" : "AB " + MenuUi.chf(preis[i]), kx + kw / 2, y + g * .5f + bh / 2 + hud.textHeight(.95f) / 2, kw - 1.6f * g, .95f, da || geht ? WHITE : GRAY, 1);
        }
        hud.batch.flush(); Icons.start(hud); for (int i = 0; i < 5; i++) Icons.draw(hud.shapes, BILD[i], x + i * (kw + g) + kw / 2, y + kh * .78f, ic); Icons.ende(hud);
    }
    @Override protected void press(int id) { if (id >= 0 && id < 5) PhoneHud.openApp(APP[id]); }
}
