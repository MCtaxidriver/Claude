package ch.blockcity.activities;

import ch.blockcity.aircraft.Linienflug;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.math.Vector3;

/** Handy-App FLUG: zeigt in drei Schritten, wie ich mit dem Linienflug reise, und bringt mich hin. */
public final class FlugApp extends PhoneApp {
    private boolean eigene;
    @Override public String title() { return "FLUG"; }
    @Override public boolean gross() { return true; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Linienflug f = Linienflug.get(world); m = Math.max(m, hud.textHeight(.7f) * 1.12f); x += m; w -= 2 * m; y += m * 1.4f; h -= m * 2.4f; float o = y + h, th = m * 3;
        for (int i = 0; i < 2; i++) btn(hud, x + i * w / 2, o - th, w / 2 - m * .3f, th, i == 0 ? "LINIENFLUG" : "FLUGZEUGE UND F-35", .9f, eigene == (i == 1) ? .75f : .16f, eigene == (i == 1) ? .5f : .2f, eigene == (i == 1) ? .12f : .28f, 1 + i); h -= th + m * .9f; o = y + h;
        if (eigene) { eigene(hud, x, y, w, h, m); return; }
        int nah = f.naechster(); if (nah < 0) { fit(hud, "HEUTE FLIEGT NICHTS", x, o, w, 1, WHITE, 0); return; }
        fit(hud, "LINIENFLUG BLOCK CITY - WESTFELD", x, o, w * .72f, 1.2f, GOLD, 0); fit(hud, "TICKET " + MenuUi.chf(f.preis()), x + w, o - m * .2f, w * .26f, .95f, GREEN, 2);
        boolean da = f.amSchalter(nah); float kh = h * .27f, ky = o - m * 2.4f; String[] titel = {"1  ZUM FLUGHAFEN", "2  TICKET KAUFEN", "3  ANKOMMEN"}, text = {da ? "DU BIST DA" : "ZUM GELBEN SCHALTER MIT DEM SCHILD ABFLUG", "AM GELBEN SCHALTER ODER AN DER TREPPE VOM FLUGZEUG", "DER FLUG STARTET SOFORT, TIPPEN ÜBERSPRINGT IHN"};
        for (int i = 0; i < 3; i++) { float kx = x + i * w / 3; boolean an = da ? i == 1 : i == 0; box(hud, kx, ky - kh, w / 3 - m * .5f, kh, an ? .5f : .16f, an ? .36f : .21f, an ? .08f : .29f, 1); fit(hud, titel[i], kx + m * .7f, ky - m * .7f, w / 3 - m * 2, .95f, WHITE, 0); String z = ""; float ty = ky - m * 3; for (String s : text[i].split(" ")) { String n = z.isEmpty() ? s : z + " " + s; if (hud.textWidth(n, .75f) > w / 3 - m * 2) { hud.drawText(z, kx + m * .7f, ty, .75f, i == 0 && da ? GREEN : GRAY, 0); ty -= hud.textHeight(.75f) * 1.5f; z = s; } else z = n; } hud.drawText(z, kx + m * .7f, ty, .75f, i == 0 && da ? GREEN : GRAY, 0); }
        float zh = Math.min(m * 6.4f, (ky - kh - m * 1.4f - y) / 2), zy = ky - kh - m;
        for (int k = 0; k < 2; k++) {
            int i = k == 0 ? nah : 1 - nah; zy -= zh; boolean hier = f.amSchalter(i); Vector3 v = f.schalter(i); float d = v.dst(world.player.pos); box(hud, x, zy + m * .3f, w, zh - m * .3f, .16f, .21f, .29f, 1); fit(hud, "VON " + f.stadt(i) + " NACH " + f.stadt(1 - i), x + m, zy + zh * .82f, w * .46f, .95f, WHITE, 0); fit(hud, (k == 0 ? "NÄCHSTER FLUGHAFEN, " : "") + (d < 1000 ? Math.round(d) + " M" : Math.round(d / 100) / 10f + " KM") + " ENTFERNT", x + m, zy + zh * .44f, w * .46f, .7f, GRAY, 0);
            float bh = zh * .6f, by = zy + zh * .24f; if (hier) btn(hud, x + w * .5f, by, w * .485f, bh, "JETZT FLIEGEN", 1, .2f, .58f, .3f, 10 + i); else { btn(hud, x + w * .5f, by, w * .2f, bh, "ROUTE", .85f, .18f, .46f, .5f, 20 + i); btn(hud, x + w * .71f, by, w * .275f, bh, "TAXI HIN " + MenuUi.chf(PhoneHud.taxiPreis(world, v)), .8f, .55f, .42f, .1f, 30 + i); }
        }
    }
    private void eigene(Hud hud, float x, float y, float w, float h, float m) {
        var e = ch.blockcity.economy.EconomySystem.get(world); int n = ch.blockcity.economy.EconomySystem.FLUGZEUGE; float zh = h / n;
        for (int k = 0; k < n; k++) { int i = n - 1 - k; boolean mein = e.hatFlugzeug(i); var v = e.flugzeug(i); float zy = y + h - (k + 1) * zh; box(hud, x, zy + zh * .07f, w, zh * .86f, mein ? .13f : .16f, mein ? .36f : .21f, mein ? .25f : .29f, 1); fit(hud, e.flugzeugName(i).toUpperCase(java.util.Locale.ROOT), x + m, zy + zh * .82f, w * .5f, .95f, WHITE, 0);
            fit(hud, mein ? v == null ? "GEHÖRT DIR, STEHT BEIM HÄNDLER" : "GEHÖRT DIR, " + Math.round(v.pos.dst(world.player.pos)) + " M ENTFERNT" : (i == 5 ? "FESTPREIS, MEISTENS. " : "") + MenuUi.chf(e.flugzeugPreis(i)) + ", BEIM FLUGZEUGHÄNDLER", x + m, zy + zh * .4f, w * .5f, .65f, GRAY, 0);
            float bw = w * .21f, by = zy + zh * .2f, bh = zh * .6f; if (mein) { if (v != null) btn(hud, x + w - bw * 2 - m, by, bw, bh, "ROUTE", .8f, .18f, .46f, .5f, 50 + i); btn(hud, x + w - bw - m * .5f, by, bw, bh, "HERHOLEN", .8f, .2f, .58f, .3f, 40 + i); } else btn(hud, x + w - bw * 1.6f - m * .5f, by, bw * 1.6f, bh, "ROUTE ZUM HÄNDLER", .8f, .55f, .42f, .1f, 60 + i); }
    }
    @Override protected void press(int id) {
        if (id < 3) { eigene = id == 2; return; } if (id >= 40) { var e = ch.blockcity.economy.EconomySystem.get(world); int k = id % 10; if (id < 50) { say(e.flugzeugHolen(k), 4); return; } Vector3 z = id < 60 ? e.flugzeug(k).pos : world.city.nearestPoi("plane_shop", world.player.pos).pos; var g = ch.blockcity.nav.Navigator.get(world); g.setWaypoint(z.x, z.z, e.flugzeugName(k)); g.refresh(world); closePhone.run(); return; }
        Linienflug f = Linienflug.get(world); int i = id % 10; Vector3 v = f.schalter(i);
        if (id < 20) { if (world.player.vehicle != null) { say("STEIG ZUERST AUS", 2); return; } closePhone.run(); f.ticket(i); }
        else if (id < 30) { var g = ch.blockcity.nav.Navigator.get(world); g.setWaypoint(v.x, v.z, "ABFLUG"); g.refresh(world); closePhone.run(); world.toast("Route zum gelben Schalter. Dort Ticket kaufen und einsteigen.", 4, GOLD); }
        else { String s = PhoneHud.taxiNach(world, v); if (s != null) say(s, 3); }
    }
}
