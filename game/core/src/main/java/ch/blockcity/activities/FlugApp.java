package ch.blockcity.activities;

import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.math.Vector3;

/** Reiter FLUGZEUGE: was mir gehört, holen oder zum Händler. Linienflüge stehen in der Karte unter ÖV. */
public final class FlugApp extends PhoneApp {
    @Override public String title() { return "FLUGZEUGE"; }
    @Override public boolean gross() { return true; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.7f) * 1.12f); eigene(hud, x + m, y + m, w - 2 * m, h - 2 * m, m);
    }
    private void eigene(Hud hud, float x, float y, float w, float h, float m) {
        var e = ch.blockcity.economy.EconomySystem.get(world); int n = ch.blockcity.economy.EconomySystem.FLUGZEUGE; float zh = h / n;
        for (int k = 0; k < n; k++) { int i = n - 1 - k; boolean mein = e.hatFlugzeug(i); var v = e.flugzeug(i); float zy = y + h - (k + 1) * zh; box(hud, x, zy + zh * .07f, w, zh * .86f, mein ? .13f : .16f, mein ? .36f : .21f, mein ? .25f : .29f, 1); fit(hud, e.flugzeugName(i).toUpperCase(java.util.Locale.ROOT), x + m, zy + zh * .82f, w * .5f, .95f, WHITE, 0);
            fit(hud, mein ? v == null ? "GEHÖRT DIR, STEHT BEIM HÄNDLER" : "GEHÖRT DIR, " + Math.round(v.pos.dst(world.player.pos)) + " M ENTFERNT" : (i == 5 ? "FESTPREIS, MEISTENS. " : "") + MenuUi.chf(e.flugzeugPreis(i)) + ", BEIM FLUGZEUGHÄNDLER", x + m, zy + zh * .4f, w * .5f, .65f, GRAY, 0);
            float bw = w * .21f, by = zy + zh * .2f, bh = zh * .6f; if (mein) { if (v != null) btn(hud, x + w - bw * 2 - m, by, bw, bh, "ROUTE", .8f, .18f, .46f, .5f, 50 + i); btn(hud, x + w - bw - m * .5f, by, bw, bh, "HOLEN " + MenuUi.chf(ch.blockcity.economy.EconomySystem.flugzeugBringen(i)), .8f, .2f, .58f, .3f, 40 + i); } else btn(hud, x + w - bw * 1.6f - m * .5f, by, bw * 1.6f, bh, "ROUTE ZUM HÄNDLER", .8f, .55f, .42f, .1f, 60 + i); }
    }
    @Override protected void press(int id) {
        if (id >= 40) { var e = ch.blockcity.economy.EconomySystem.get(world); int k = id % 10; if (id < 50) { say(e.flugzeugHolen(k), 4); return; } Vector3 z = id < 60 ? e.flugzeug(k).pos : world.city.nearestPoi("plane_shop", world.player.pos).pos; var g = ch.blockcity.nav.Navigator.get(world); g.setWaypoint(z.x, z.z, e.flugzeugName(k)); g.refresh(world); closePhone.run(); return; }
    }
}
