package ch.blockcity.activities;

import ch.blockcity.economy.MenuUi;
import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;
import ch.blockcity.verkehr.Taxi;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** App TAXI: oben die Firma der Insel, in der Mitte die Reise zum Wegpunkt mit allen Umstiegen, unten nur bis zur Nachbarinsel. */
public final class TaxiApp extends PhoneApp {
    private final Vector3 v = new Vector3(); private Array<Taxi.Etappe> plan = new Array<>(); private final Array<Taxi.Etappe> nachbarn = new Array<>(); private boolean ziel;
    @Override public String title() { return "TAXI"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); rechne(); }
    private void rechne() {
        Taxi t = Taxi.get(world); Navigator n = Navigator.get(world); Vector3 p = world.player.pos; ziel = n != null && n.hasWp; plan = ziel ? t.plan(p, v.set(n.wpX, 0, n.wpZ), n.wpName) : new Array<>(); nachbarn.clear(); Taxi.Firma f = t.hier(p.x, p.z); if (f == null) return; for (Taxi.Punkt q : f.punkte) for (Taxi.Punkt r : q.nach.punkte) if (r.nach == f) { Array<Taxi.Etappe> l = t.plan(p, r.ort, ""); if (l.size > 0) nachbarn.add(l.first()); break; }
    }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m; w -= 2 * m; y += m * .6f; h -= m * 1.3f; Taxi t = Taxi.get(world); Taxi.Firma f = t.hier(world.player.pos.x, world.player.pos.z); float o = y + h; if (f == null) { fit(hud, "HIER FÄHRT KEIN TAXI", x + w / 2, y + h * .6f, w, 1.2f, WHITE, 1); return; }
        float kh = m * 3.4f; box(hud, x, o - kh, w, kh, (f.farbe >> 16 & 255) / 340f, (f.farbe >> 8 & 255) / 340f, (f.farbe & 255) / 340f, 1); fit(hud, f.name, x + m * .7f, o - m * .5f, w * .55f, 1.25f, WHITE, 0); fit(hud, "FÄHRT NUR AUF " + f.insel, x + m * .7f, o - m * 2.1f, w * .55f, .75f, WHITE, 0); fit(hud, t.zuschlaege(), x + w - m * .7f, o - m * 1.2f, w * .4f, .75f, WHITE, 2); o -= kh + m * .8f;
        if (t.wartet >= 0) { fit(hud, "DEIN TAXI KOMMT IN " + (int) Math.ceil(t.wartet) + " S", x + w / 2, o - h * .2f, w, 1.3f, GOLD, 1); btn(hud, x + w * .28f, y + h * .16f, w * .44f, m * 3, "ABBESTELLEN, CHF 10", .95f, .55f, .22f, .22f, 90); return; }
        float lw = w * .58f; fit(hud, "ZU DEINEM ZIEL", x, o, lw, .85f, GOLD, 0); fit(hud, "NUR AUF DIE NACHBARINSEL", x + lw + m, o, w - lw - m, .85f, GOLD, 0); o -= m * 1.7f; int n = plan.size;
        if (!ziel) { String[] z = {"SETZ ZUERST EIN ZIEL: MINIKARTE ANTIPPEN,", "ORT AUF DER KARTE WÄHLEN.", "AUF DIESER INSEL FAHRE ICH DICH GENAU HIN."}; for (int i = 0; i < 3; i++) fit(hud, z[i], x, o - i * m * 1.7f, lw, .78f, WHITE, 0); } else if (n == 0) fit(hud, "DORTHIN FÄHRT KEIN TAXI. NIMM ZUG, FÄHRE ODER FLUG.", x, o, lw, .8f, WHITE, 0);
        else {
            int summe = 0; float zh = Math.min(m * 2.7f, (o - y - m * 4.6f) / Math.max(1, Math.min(5, n))); for (int i = 0; i < n; i++) { Taxi.Etappe e = plan.get(i); summe += e.preis; if (i > 4) continue; float zy = o - (i + 1) * zh; box(hud, x, zy + zh * .06f, lw, zh * .88f, i == 0 ? .3f : .16f, i == 0 ? .26f : .21f, i == 0 ? .1f : .29f, 1); int c = e.firma.farbe; box(hud, x + m * .3f, zy + zh * .2f, m * .5f, zh * .6f, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1); fit(hud, (i + 1) + "  " + e.nach.toUpperCase(java.util.Locale.ROOT), x + m * 1.2f, zy + zh * .84f, lw * .7f, .85f, WHITE, 0); fit(hud, e.firma.name, x + m * 1.2f, zy + zh * .4f, lw * .7f, .6f, GRAY, 0); fit(hud, MenuUi.chf(e.preis), x + lw - m * .5f, zy + zh * .65f, lw * .24f, .85f, GREEN, 2); }
            fit(hud, n == 1 ? "DIREKT BIS ANS ZIEL" : (n - 1) + (n == 2 ? " MAL" : " MAL") + " UMSTEIGEN, ZUSAMMEN " + MenuUi.chf(summe), x, y + m * 4.1f, lw, .75f, GRAY, 0); btn(hud, x, y, lw, m * 2.9f, n == 1 ? "TAXI BESTELLEN" : "ETAPPE 1 BESTELLEN", 1.05f, .18f, .56f, .28f, 1);
        }
        float rx = x + lw + m, rw = w - lw - m, zh = Math.min(m * 3, (o - y) / Math.max(1, nachbarn.size)); for (int i = 0; i < nachbarn.size; i++) { Taxi.Etappe e = nachbarn.get(i); btn(hud, rx, o - (i + 1) * zh + zh * .08f, rw, zh * .84f, e.nach.replace("TAXIPUNKT ", "") + "   " + MenuUi.chf(e.preis), .85f, .2f, .3f, .44f, 10 + i); }
    }
    @Override protected void press(int id) {
        Taxi t = Taxi.get(world); if (id == 90) { t.abbestellen(); return; } Taxi.Etappe e = id == 1 ? plan.size > 0 ? plan.first() : null : id - 10 < nachbarn.size ? nachbarn.get(id - 10) : null; if (e == null) return; String s = t.bestelle(e); if (s != null) say(s.toUpperCase(java.util.Locale.ROOT), 3); else closePhone.run();
    }
}
