package ch.blockcity.betrieb;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;

import static ch.blockcity.betrieb.Hinterzimmer.*;

/** App SCHWARZMARKT: links der Keller mit Lager und Polizei, rechts drei Kunden. Mehr Geld heisst mehr Risiko. */
public final class SchwarzApp extends PhoneApp {
    @Override public String title() { return "SCHWARZMARKT"; }
    @Override public boolean gross() { return true; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Hinterzimmer k = Hinterzimmer.get(world); m = Math.max(m, hud.textHeight(.8f)); x += m; w -= 2 * m; y += m * .8f; h -= m * 1.6f; float o = y + h, cx = x + w / 2, t = hud.textHeight(1);
        if (!k.mein) {
            fit(hud, "EIN KELLER MIT HINTERAUSGANG", cx, o - h * .04f, w, 1.9f, GOLD, 1); fit(hud, "UNTEN ENTSTEHEN PLASTIKUHREN, DIE FAST ECHT AUSSEHEN.", cx, o - h * .24f, w, .95f, WHITE, 1); fit(hud, "DU BRINGST SIE ZU DEN KUNDEN. WER MEHR ZAHLT, IST GEFÄHRLICHER.", cx, o - h * .34f, w, .95f, WHITE, 1); fit(hud, "NICHT LEGAL. BRINGT CHF 400 BIS 700 PRO MINUTE, WENN DU SELBER VERKAUFST.", cx, o - h * .47f, w, .85f, GRAY, 1);
            boolean geht = world.money >= KAUF; float bh = h * .27f, by = y + h * .12f; box(hud, x + w * .14f, by, w * .72f, bh, geht ? .5f : .22f, geht ? .22f : .26f, geht ? .5f : .33f, 1); region(x + w * .14f, by, w * .72f, bh, 1); fit(hud, "KAUFEN   " + MenuUi.chf(KAUF), cx, by + bh * .66f + t / 2, w * .66f, 1.5f, WHITE, 1); fit(hud, geht ? "DIE ERSTE KISTE STEHT SCHON BEREIT" : "DIR FEHLEN NOCH " + MenuUi.chf(KAUF - world.money), cx, by + bh * .3f, w * .66f, .85f, WHITE, 1); return;
        }
        float lw = w * .4f, kh = h * .17f, g = m * .6f, u = y + kh + g, rx = x + lw + m, rw = w - lw - m;
        box(hud, x, u, lw, o - u, .14f, .18f, .27f, 1); fit(hud, WARE[k.stufe].toUpperCase(java.util.Locale.ROOT), x + lw / 2, o - g, lw - 2 * g, 1.2f, GOLD, 1); float ih = o - u; fit(hud, k.zu > 0 ? "RAZZIA! NOCH " + (int) k.zu + " SEKUNDEN" : "WARE FÜR " + MenuUi.chf(k.ware()), x + lw / 2, o - ih * .26f, lw - 2 * g, 1.3f, k.zu > 0 ? RED : WHITE, 1);
        balken(hud, x + g, o - ih * .52f, lw - 2 * g, ih * .1f, k.ware() / (float) Math.max(1, k.voll()), .3f, .75f, .4f); fit(hud, k.ware() >= k.voll() ? "LAGER VOLL, JETZT VERKAUFEN" : k.proMinute() > 0 ? "KURIER BRINGT +" + k.proMinute() + " PRO MINUTE" : "FÜLLT SICH VON SELBER", x + lw / 2, o - ih * .55f, lw - 2 * g, .75f, GRAY, 1);
        float q = k.hitze; balken(hud, x + g, o - ih * .82f, lw - 2 * g, ih * .1f, q, .9f, .75f - .5f * q, .2f); fit(hud, "POLIZEI: " + (q < .25f ? "AHNT NICHTS" : q < .5f ? "WIRD NEUGIERIG" : q < .8f ? "FRAGT HERUM" : "STEHT FAST VOR DER TÜR"), x + lw / 2, o - ih * .85f, lw - 2 * g, .75f, q > .6f ? RED : GRAY, 1);
        float zh = (o - u - 2 * g) / 3; boolean bereit = k.ware() >= 100 && k.kunde < 0 && k.zu <= 0;
        for (int i = 0; i < 3; i++) { float zy = o - (i + 1) * zh - i * g; int r = Math.round(k.risiko(i) * 100); box(hud, rx, zy, rw, zh, bereit ? .16f : .14f, bereit ? .42f : .18f, bereit ? .3f : .26f, 1); region(rx, zy, rw, zh, 10 + i); fit(hud, KUNDE[i], rx + g, zy + zh * .82f, rw * .56f, 1.05f, WHITE, 0); fit(hud, "RISIKO " + r + " %", rx + g, zy + zh * .38f, rw * .5f, .85f, r > 25 ? RED : r > 10 ? GOLD : GREEN, 0); fit(hud, MenuUi.chf(k.zahlt(i)), rx + rw - g, zy + zh / 2 + hud.textHeight(1.4f) / 2, rw * .4f, 1.4f, bereit ? WHITE : GRAY, 2); }
        int a = k.ausbauPreis(), kp = k.kurierPreis(), sp = k.schmierPreis(); int n = (k.kurier ? 0 : 1) + (a > 0 ? 1 : 0) + 1; float kw = (w - (n - 1) * g) / n, kx = x;
        if (a > 0) { knopf(hud, kx, y, kw, kh, "AUSBAUEN " + MenuUi.chf(a), "WARE FÜR " + k.nachher() + " PRO MINUTE", world.money >= a, 2); kx += kw + g; } if (!k.kurier) { knopf(hud, kx, y, kw, kh, "KURIER " + MenuUi.chf(kp), "VERKAUFT AUCH OHNE DICH", world.money >= kp, 3); kx += kw + g; } knopf(hud, kx, y, kw, kh, q < .05f ? "POLIZEI IST RUHIG" : "SCHMIEREN " + MenuUi.chf(sp), "POLIZEI VERGISST ALLES", q >= .05f && world.money >= sp, 4);
    }
    private void knopf(Hud hud, float x, float y, float w, float h, String a, String b, boolean geht, int id) { box(hud, x, y, w, h, geht ? .5f : .22f, geht ? .22f : .26f, geht ? .5f : .33f, 1); region(x, y, w, h, id); fit(hud, a, x + w / 2, y + h * .82f, w - 10, .95f, WHITE, 1); fit(hud, b, x + w / 2, y + h * .36f, w - 10, .68f, GRAY, 1); }
    static void balken(Hud hud, float x, float y, float w, float h, float v, float r, float g, float b) { box(hud, x, y, w, h, .07f, .09f, .13f, 1); if (v > .02f) box(hud, x, y, w * Math.min(1, v), h, r, g, b, 1); }
    @Override protected void press(int id) {
        Hinterzimmer k = Hinterzimmer.get(world);
        switch (id) { case 1 -> { if (!k.kaufen()) say("ZU WENIG GELD", 2); } case 2 -> { if (!k.ausbauen()) say("ZU WENIG GELD", 2); } case 3 -> { if (!k.anstellen()) say("ZU WENIG GELD", 2); } case 4 -> { if (!k.schmieren()) say(k.hitze < .05f ? "NICHT NÖTIG" : "ZU WENIG GELD", 2); }
            default -> { if (id >= 10 && id < 13) { String s = k.verkaufen(id - 10); if (s == null) closePhone.run(); else say(s.toUpperCase(java.util.Locale.ROOT), 3); } } }
    }
}
