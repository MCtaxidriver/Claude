package ch.blockcity.betrieb;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.activities.PhoneHud;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;

/** App BAUERNHÖFE: links alle Höfe, rechts der gewählte. Kaufen, Leute anstellen, Kessel vergrössern, verkaufen, alles auf einer Seite. */
public final class HofApp extends PhoneApp {
    private static int wahl; private boolean sicher;
    /** Öffnet die Seite zu einem Hof, zum Beispiel an seiner Tür. */
    public static void zeige(int nr) { PhoneHud.openApp("BAUERNHÖFE"); wahl = nr; }
    @Override public String title() { return "BAUERNHÖFE"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); sicher = false; Bauernhof b = world == null ? null : Bauernhof.get(world); if (b != null && b.hier() != null) wahl = b.hier().nr; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m * .8f; w -= m * 1.6f; y += m * .6f; h -= m * 1.2f; Bauernhof bh = Bauernhof.get(world); wahl = Math.min(wahl, bh.hoefe.size - 1); float o = y + h, lw = w * .36f; int alle = bh.proMinute(), n = 0; for (Hof k : bh.hoefe) if (k.mein) n++;
        fit(hud, n == 0 ? "KAUF DEINEN ERSTEN HOF" : (n == 1 ? "1 HOF BRINGT " : n + " HÖFE BRINGEN ") + MenuUi.chf(alle) + " PRO MINUTE", x, o, lw, .8f, GOLD, 0); float zh = (h - m * 1.8f) / bh.hoefe.size, zy = o - m * 1.8f;
        for (Hof k : bh.hoefe) { zy -= zh; boolean an = k.nr == wahl; box(hud, x, zy + zh * .06f, lw, zh * .88f, an ? .32f : .13f, an ? .3f : .17f, an ? .14f : .25f, 1); fit(hud, k.name.toUpperCase(java.util.Locale.ROOT), x + m * .5f, zy + zh / 2 + hud.textHeight(.8f) / 2, lw * .52f, .8f, k.mein ? GREEN : WHITE, 0); fit(hud, k.mein ? "DEINER" : MenuUi.chf(k.preis), x + lw - m * .5f, zy + zh / 2 + hud.textHeight(.72f) / 2, lw * .4f, .72f, k.mein ? GREEN : GRAY, 2); region(x, zy, lw, zh, 100 + k.nr); }
        Hof k = bh.hoefe.get(wahl); float rx = x + lw + m, rw = w - lw - m; boolean da = bh.hier() == k; fit(hud, "BAUERNHOF " + k.name.toUpperCase(java.util.Locale.ROOT), rx, o, rw * .62f, 1.1f, GOLD, 0);
        if (!k.mein) {
            String[] t = {k.kuehe + " KÜHE, EIN TRAKTOR, EIN WEIZENFELD UND EINE KÄSEREI", "SELBER ARBEITEN: MÄHEN, MELKEN, KÄSE MACHEN, VERKAUFEN", "ODER VIER LEUTE ANSTELLEN, DANN LÄUFT DER HOF VON SELBER", "VERKAUFEN KANNST DU IHN JEDERZEIT FÜR 70 PROZENT"}; for (int i = 0; i < t.length; i++) fit(hud, t[i], rx, o - m * (2.6f + i * 1.8f), rw, .82f, i == 0 ? WHITE : GRAY, 0);
            btn(hud, rx, y + m * 4.2f, rw, m * 4, "KAUFEN FÜR " + MenuUi.chf(k.preis), 1.2f, world.money >= k.preis ? .16f : .24f, world.money >= k.preis ? .54f : .26f, .3f, 1); btn(hud, rx, y, rw, m * 3.4f, "ROUTE ZUM HOF", 1, .2f, .42f, .56f, 2); return;
        }
        int g = k.proMinute(); fit(hud, k.streik ? "STREIK: KEIN GELD FÜR DEN LOHN" : (g >= 0 ? "+" : "") + g + " PRO MINUTE", rx + rw, o - m * .1f, rw * .36f, .9f, k.streik || g < 0 ? RED : GREEN, 2); fit(hud, "MILCH " + k.milch + " L   HEU " + k.heu + "   KÄSE " + k.laibe + (k.reift > 0 ? "   REIFT NOCH " + (int) Math.ceil(k.reift) + " S" : "") + "   VERKAUFT " + k.verkauft, rx, o - m * 1.9f, rw, .72f, GRAY, 0);
        float bz = m * 3, unten = 2 * bz + m * .5f, frei = h - m * 3.4f - unten - m * .5f; zh = Math.min(m * 4.6f, frei / 5); zy = o - m * 3.4f;
        for (int i = 0; i < 5; i++) { zy -= zh; boolean an = i < 4 && k.da[i]; box(hud, rx, zy + zh * .05f, rw, zh * .9f, an ? .13f : .13f, an ? .26f : .17f, an ? .18f : .25f, 1); float ty = zy + zh * .84f; fit(hud, i < 4 ? Hof.BERUF[i] : "KÄSEKESSEL  " + k.proKessel() + " LAIBE AUFS MAL", rx + m * .5f, ty, rw * .6f, .82f, an ? GREEN : WHITE, 0); fit(hud, i < 4 ? Hof.ARBEIT[i] + (an ? "" : ", LOHN " + Hof.LOHN + " PRO MINUTE") : k.stufe >= Hof.KESSEL_MAX ? "GRÖSSER GEHT NICHT" : "GRÖSSER HEISST MEHR KÄSE", rx + m * .5f, ty - hud.textHeight(.82f) * 1.35f, rw * .6f, .62f, GRAY, 0);
            if (i < 4) btn(hud, rx + rw * .66f, zy + zh * .14f, rw * .33f, zh * .72f, an ? "ENTLASSEN" : "ANSTELLEN " + MenuUi.chf(Hof.ANSTELLEN), .78f, an ? .4f : .2f, an ? .22f : .45f, an ? .2f : .3f, 10 + i); else if (k.stufe < Hof.KESSEL_MAX) btn(hud, rx + rw * .66f, zy + zh * .14f, rw * .33f, zh * .72f, MenuUi.chf(k.kesselpreis()), .78f, .2f, .35f, .5f, 14); }
        float hw = (rw - m * .5f) / 2; if (da) { btn(hud, rx, y + bz + m * .5f, hw, bz, "TRAKTOR HOLEN", .9f, .18f, .46f, .26f, 3); btn(hud, rx + hw + m * .5f, y + bz + m * .5f, hw, bz, "KÄSE EINPACKEN: " + k.laibe, .9f, k.laibe > 0 ? .6f : .24f, k.laibe > 0 ? .44f : .26f, .14f, 4); } else btn(hud, rx, y + bz + m * .5f, rw, bz, "ROUTE ZUM HOF", 1, .2f, .42f, .56f, 2);
        btn(hud, rx, y, rw, bz, sicher ? "WIRKLICH VERKAUFEN? NOCHMALS TIPPEN" : "HOF VERKAUFEN FÜR " + MenuUi.chf(k.verkaufswert()), .9f, sicher ? .7f : .36f, sicher ? .2f : .2f, .18f, 5);
    }
    @Override protected void press(int id) {
        Bauernhof b = Bauernhof.get(world); Hof k = b.hoefe.get(Math.min(wahl, b.hoefe.size - 1)); boolean war = sicher; sicher = false; if (id >= 100) { wahl = id - 100; AudioSystem.play(world, "klack", .5f); return; }
        switch (id) {
            case 1 -> { if (!b.kaufen(k)) say("ZU WENIG GELD", 2); } case 2 -> { Navigator.get(world).setWaypoint(k.tx, k.tz, k.name); closePhone.run(); } case 3 -> { closePhone.run(); b.traktorHolen(k); } case 4 -> { if (k.laibe == 0) say("NOCH KEIN KÄSE REIF", 2); else { closePhone.run(); b.einpacken(k); } }
            case 5 -> { if (war) b.verkaufen(k); else sicher = true; } case 14 -> { if (!b.kessel(k)) say("ZU WENIG GELD", 2); } default -> { if (id >= 10 && id < 14 && !b.anstellen(k, id - 10)) say("ZU WENIG GELD", 2); }
        }
    }
}
