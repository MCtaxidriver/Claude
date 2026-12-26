package ch.blockcity.fussball;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.math.Vector3;

/** App FUSSBALL: links die Tabelle, rechts mein Club mit Name, Farbe und Training. */
public final class FussballApp extends PhoneApp {
    private static final String[] NAMEN = {"FC BLOCK CITY", "FC RÖSTI", "SC BRÜDER", "DYNAMO DÖRFLI", "ALPEN UNITED", "FC NACHSPIELZEIT", "RACLETTE SAINT", "FC SCHLUSSPFIFF"}; private static final String[] WAS = {"TEMPO DER MITSPIELER", "TECHNIK, GENAUERE SCHÜSSE", "GOALIE"};
    @Override public String title() { return "FUSSBALL"; }
    @Override public boolean gross() { return true; }
    private int stufe(Stadion s, int i) { return i == 0 ? s.tempo : i == 1 ? s.technik : s.goalie; } private static int preis(int st) { return 4000 * (st + 1) * (st + 1); }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Stadion s = Stadion.get(world); m = Math.max(m, hud.textHeight(.8f)); x += m * .8f; w -= m * 1.6f; y += m * .6f; h -= m * 1.2f; float lw = w * .47f, o = y + h; fit(hud, "TABELLE, SPIELTAG " + (s.spieltag % 7 + 1) + " VON 7", x, o, lw, .9f, GOLD, 0); o -= m * 1.8f; Integer[] r = {0, 1, 2, 3, 4, 5, 6, 7}; java.util.Arrays.sort(r, (a, b) -> s.punkte[b] != s.punkte[a] ? s.punkte[b] - s.punkte[a] : s.tore[b] != s.tore[a] ? s.tore[b] - s.tore[a] : a - b); float zh = (o - y - m * 3.6f) / 8;
        for (int i = 0; i < 8; i++) { int k = r[i], f = k == 0 ? Stadion.FARBE[s.farbe] : Stadion.GEGNER[k]; float zy = o - (i + 1) * zh; box(hud, x, zy + zh * .06f, lw, zh * .88f, k == 0 ? .2f : .13f, k == 0 ? .3f : .17f, k == 0 ? .24f : .25f, 1); fit(hud, String.valueOf(i + 1), x + m * 1.1f, zy + zh * .5f + hud.textHeight(.8f) / 2, m * 1.6f, .8f, GRAY, 1); box(hud, x + m * 2, zy + zh * .24f, m * .9f, zh * .52f, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); fit(hud, k == 0 ? s.club : Stadion.LIGA[k], x + m * 3.4f, zy + zh * .5f + hud.textHeight(.8f) / 2, lw * .52f, .8f, WHITE, 0); fit(hud, (s.tore[k] > 0 ? "+" : "") + s.tore[k], x + lw - m * 3.2f, zy + zh * .5f + hud.textHeight(.7f) / 2, m * 2.4f, .7f, GRAY, 2); fit(hud, String.valueOf(s.punkte[k]), x + lw - m * .6f, zy + zh * .5f + hud.textHeight(.9f) / 2, m * 2, .9f, GOLD, 2); }
        btn(hud, x, y, lw, m * 3, "ROUTE ZUM STADION", 1, .16f, .5f, .3f, 1); float rx = x + lw + m, rw = w - lw - m; o = y + h; fit(hud, s.club + (s.titel > 0 ? ", " + s.titel + " MAL MEISTER" : ""), rx, o, rw, 1, GOLD, 0); o -= m * 2; float bh = m * 2.6f; btn(hud, rx, o - bh, rw, bh, "ANDERER NAME", .85f, .2f, .28f, .4f, 2); o -= bh + m * .7f; float fw = rw / 8; for (int i = 0; i < 8; i++) { int f = Stadion.FARBE[i]; if (i == s.farbe) box(hud, rx + i * fw, o - bh, fw * .94f, bh, 1, 1, 1, 1); box(hud, rx + i * fw + fw * .1f, o - bh * .9f, fw * .74f, bh * .8f, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); region(rx + i * fw, o - bh, fw * .94f, bh, 10 + i); } o -= bh + m * .7f; float th = Math.min(m * 4.4f, (o - y) / 3);
        for (int i = 0; i < 3; i++) { int st = stufe(s, i); float zy = o - (i + 1) * th; box(hud, rx, zy + th * .06f, rw, th * .88f, .13f, .17f, .25f, 1); fit(hud, WAS[i], rx + m * .5f, zy + th * .86f, rw * .62f, .72f, WHITE, 0); for (int k = 0; k < 5; k++) box(hud, rx + m * .5f + k * m * 1.5f, zy + th * .2f, m * 1.2f, th * .26f, k < st ? .3f : .25f, k < st ? .85f : .28f, k < st ? .45f : .34f, 1); if (st < 5) btn(hud, rx + rw * .66f, zy + th * .16f, rw * .32f, th * .68f, MenuUi.chf(preis(st)), .8f, .2f, .45f, .3f, 20 + i); else fit(hud, "VOLL", rx + rw * .82f, zy + th * .6f, rw * .3f, .8f, GREEN, 1); }
    }
    @Override protected void press(int id) {
        Stadion s = Stadion.get(world); if (id == 1) { Vector3 e = s.eingang(); Navigator.get(world).setWaypoint(e.x, e.z, "Stadion Chaletacker"); closePhone.run(); } else if (id == 2) { int k = 0; for (int i = 0; i < NAMEN.length; i++) if (NAMEN[i].equals(s.club)) k = i + 1; s.club = NAMEN[k % NAMEN.length]; s.merke(); } else if (id >= 20) { int i = id - 20, st = stufe(s, i); if (!world.spendMoney(preis(st), "Training")) { say("ZU WENIG GELD", 2); return; } if (i == 0) s.tempo++; else if (i == 1) s.technik++; else s.goalie++; s.merke(); } else { s.farbe = id - 10; s.neuFarbe(); }
    }
}
