package ch.blockcity.activities;

import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.Icons;
import ch.blockcity.world.Adressen;
import ch.blockcity.world.Skybar;
import com.badlogic.gdx.math.Vector3;

/** App ADRESSEN: vier exklusive Orte mit Bild, einem Satz und dem Weg dorthin. */
public final class AdressenApp extends PhoneApp {
    private static final String[] NAME = {"SKYBAR WOLKE 171", "JACHT SEERÖSLI", "TIEFBLAU", "KLUB NUMMER 13"}, TEXT = {"IM GLASLIFT AUF DEN HOCHWIL TOWER. DRINKS, TANZ UND EIN SPRUNGBRETT INS NICHTS.", "WHIRLPOOL, JETSKI, FEUERWERK. DER TENDER FÄHRT AM STEG VOR DEM VILLENHÜGEL AB.", "ESSEN UNTER DEM MEER. HÖFLICH ANS GLAS KLOPFEN UND WARTEN.", "HINTER EINER ALTEN TELEFONKABINE. SPIELTISCH, FLÜSTERER, SCHWARZMARKT. PASSWORT NÖTIG."};
    private static final int[] FARBE = {0x3a4a9a, 0x1f7a9a, 0x14506a, 0x7a1c2c}, BILD = {Icons.ANLASS, Icons.EINSATZ, Icons.RESTAURANT, Icons.CASINO};
    @Override public String title() { return "ADRESSEN"; }
    @Override public boolean gross() { return true; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m; w -= 2 * m; y += m * .8f; h -= m * 1.6f; float g = m * .8f, kw = (w - g) / 2, kh = (h - g) / 2, ic = kh * .5f;
        for (int i = 0; i < 4; i++) { float kx = x + i % 2 * (kw + g), ky = y + h - (i / 2 + 1) * kh - i / 2 * g; int f = FARBE[i]; box(hud, kx, ky, kw, kh, .14f, .18f, .27f, 1); box(hud, kx, ky, kh * .72f, kh, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); float tx = kx + kh * .72f + g, tb = kw - kh * .72f - 2 * g; fit(hud, NAME[i], tx, ky + kh - g * .8f, tb, 1.05f, GOLD, 0); String[] z = ch.blockcity.story.StoryHud.umbruch(hud, TEXT[i], tb, .7f); for (int k = 0; k < z.length && k < 4; k++) hud.drawText(z[k], tx, ky + kh - g * .8f - hud.textHeight(1.05f) * 1.5f - k * hud.textHeight(.7f) * 1.45f, .7f, WHITE, 0); btn(hud, tx, ky + g * .7f, tb, kh * .24f, "ROUTE ZEIGEN", .9f, .18f, .42f, .58f, i); }
        hud.batch.flush(); Icons.start(hud); for (int i = 0; i < 4; i++) Icons.draw(hud.shapes, BILD[i], x + i % 2 * (kw + g) + kh * .36f, y + h - (i / 2 + 1) * kh - i / 2 * g + kh / 2, ic); Icons.ende(hud);
    }
    @Override protected void press(int id) { if (id < 0 || id > 3) return; Vector3 z = id == 0 ? Skybar.get(world).platz(3) : Adressen.get(world).ort(id - 1); Navigator.get(world).setWaypoint(z.x, z.z, NAME[id]); closePhone.run(); }
}
