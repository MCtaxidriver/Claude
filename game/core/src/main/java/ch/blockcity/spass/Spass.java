package ch.blockcity.spass;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.PhoneApp;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;

/** Was alle Spiele dieses Ordners gemeinsam haben: dieselbe Tafel oben in der Mitte. */
public final class Spass {
    private Spass() { }
    /** Zwei Zeilen oben in der Mitte: gross, was gerade läuft, klein, was zu tun ist. */
    public static void tafel(Hud hud, String a, String b, Color farbe) {
        float s = hud.scale, W = hud.W(), bw = Math.max(hud.textWidth(a, 1.1f), b == null ? 0 : hud.textWidth(b, .7f)) + 24 * s, bh = (b == null ? 30 : 46) * s, x = W / 2 - bw / 2, y = 14 * s;
        PhoneApp.box(hud, x, y, bw, bh, .05f, .07f, .1f, .8f); hud.drawText(a, W / 2, y + bh - 8 * s, 1.1f, farbe, 1); if (b != null) hud.drawText(b, W / 2, y + 15 * s, .7f, Color.WHITE, 1);
    }
}
