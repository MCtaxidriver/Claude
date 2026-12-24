package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Namen über den Köpfen der Mitspieler, dazu die Zeilen für Fangis und Wettrennen. */
public final class FreundeHud implements Hud.Overlay {
    private final Netz n;
    private final Vector3 v = new Vector3();
    private static final Color ROT = new Color(1, .35f, .3f, 1), GOLD = new Color(1, .85f, .25f, 1);

    public FreundeHud(Netz n) { this.n = n; }
    @Override public boolean zeigtImAll() { return true; }

    @Override public void draw(GameWorld w, Hud hud) {
        if (!n.dabei() || hud.hideHud || w.paused) return;
        var cam = w.camera.cam;
        for (Mitspieler m : n.leute) {
            boolean da = w.npcs.contains(m, true);
            if (!da || w.player.vehicle != null && w.player.vehicle == m.geist) continue;
            v.set(m.pos).add(0, m.vehicle != null ? 2.6f : 2.25f, 0);
            float weit = v.dst(cam.position), tief = (v.x - cam.position.x) * cam.direction.x + (v.y - cam.position.y) * cam.direction.y + (v.z - cam.position.z) * cam.direction.z;
            if (tief < .5f) continue;
            cam.project(v, 0, 0, hud.W(), hud.H());
            float gr = MathUtils.clamp(14f / Math.max(8, weit) + .35f, .5f, 1.1f), h = hud.textHeight(gr);
            String text = weit > 60 ? m.name + "  " + Math.round(weit) + " M" : m.name;
            schild(hud, text, v.x, v.y + h * 1.6f, gr, n.faenger == m.nr ? ROT : m.farbe);
            if (m.spruchZeit > 0) schild(hud, m.spruch, v.x, v.y + h * 3.6f, gr * 1.15f, Color.WHITE);
        }
        float y = hud.H() * .8f;
        if (n.faenger != 0) {
            Mitspieler f = n.finde(n.faenger);
            int s = Math.max(0, MathUtils.ceil(n.fangZeit));
            schild(hud, (n.faenger == n.ich ? "DU BIST DER FÄNGER" : "LAUF WEG VON " + (f == null ? "" : f.name)) + "   " + s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60, hud.W() / 2, y, 1, n.faenger == n.ich ? ROT : GOLD);
            y -= hud.textHeight(1) * 2.4f;
        }
        if (n.rennen) {
            if (n.rennStart > 0) hud.drawText(String.valueOf(MathUtils.ceil(n.rennStart)), hud.W() / 2, hud.H() * .62f, 4, GOLD, 1);
            else if (n.rennStart > -1.2f) hud.drawText("LOS!", hud.W() / 2, hud.H() * .62f, 4, GOLD, 1);
            float dx = w.player.pos.x - n.rennX, dz = w.player.pos.z - n.rennZ;
            schild(hud, "RENNEN ZU " + n.rennZiel.toUpperCase(java.util.Locale.ROOT) + "   " + Math.round(Math.sqrt(dx * dx + dz * dz)) + " M", hud.W() / 2, y, .9f, GOLD);
        }
    }

    private static void schild(Hud hud, String t, float x, float y, float gr, Color c) {
        float b = hud.textWidth(t, gr), h = hud.textHeight(gr);
        ch.blockcity.activities.PhoneApp.box(hud, x - b / 2 - h * .6f, y - h * 1.45f, b + h * 1.2f, h * 1.9f, 0, 0, 0, .5f);
        hud.drawText(t, x, y, gr, c, 1);
    }
}
