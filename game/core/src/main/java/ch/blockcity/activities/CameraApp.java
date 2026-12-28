package ch.blockcity.activities;

import ch.blockcity.spass.Fotojagd;
import ch.blockcity.spass.Wiederholung;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;

/** Handy-App KAMERA: Fotomodus, die drei Motive von heute und die letzten zehn Sekunden als Zeitlupe. */
public class CameraApp extends PhoneApp {
    @Override public String title() { return "KAMERA"; }
    @Override public boolean gross() { return true; }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m; w -= 2 * m; y += m * .8f; h -= m * 1.6f; Fotojagd f = Fotojagd.get(world); float bh = h * .24f, th = hud.textHeight(.95f), oben = y + h;
        fit(hud, "FOTOJAGD, DIE MOTIVE VON HEUTE", x, oben, w, 1.05f, GOLD, 0); float zh = (h - bh - th * 3) / 3, zy = oben - th * 2;
        for (int i = 0; i < 3; i++) { boolean da = f.da(i); float ky = zy - (i + 1) * zh; box(hud, x, ky + m * .2f, w, zh - m * .3f, da ? .12f : .13f, da ? .34f : .16f, da ? .2f : .24f, 1); fit(hud, f.motiv(i), x + m * .6f, ky + zh - m * .55f, w * .66f, 1, da ? GREEN : WHITE, 0); fit(hud, f.tipp(i), x + m * .6f, ky + zh - m * .55f - th * 1.5f, w * .66f, .68f, GRAY, 0); fit(hud, da ? "GEFUNDEN" : "+" + Fotojagd.LOHN + " CHF", x + w - m * .6f, ky + zh * .62f, w * .28f, .95f, da ? GREEN : GOLD, 2); }
        btn(hud, x, y, w * .58f, bh, "FOTO MACHEN", 1.25f, .15f, .5f, .3f, 1); btn(hud, x + w * .6f, y, w * .4f, bh, "LETZTE 10 SEKUNDEN", .95f, .45f, .3f, .12f, 2);
    }

    /** Fotomodus aktiv: BACK schliesst nur die Kamera, nicht das Pausemenü. */
    public static boolean photoMode;
    /** Zaehlt gemachte Fotos (Fotoauftraege aus der App AUFTRÄGE). */
    public static int shots;

    @Override
    protected void press(int id) {
        ch.blockcity.GameScreen gs = ch.blockcity.GameScreen.current; if (gs == null) return;
        if (id == 2) { if (!gs.film.bereit() || world.city.fremd != null || world.city.keller != null) { say("HIER GIBT ES KEINE WIEDERHOLUNG", 2.5f); return; } if (closePhone != null) closePhone.run(); gs.film.oeffnen(); return; }
        if (closePhone != null) closePhone.run(); gs.foto.oeffnen();
    }
}
