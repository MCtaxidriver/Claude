package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import ch.blockcity.input.TouchControls;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Namen über den Köpfen der Mitspieler, dazu die Zeilen für Fangis und Wettrennen. */
public final class FreundeHud implements Hud.Overlay {
    private final Netz n;
    private final Vector3 v = new Vector3();
    private static final Color ROT = new Color(1, .35f, .3f, 1), GOLD = new Color(1, .85f, .25f, 1);

    private final TouchControls.TouchButton ja, nein;
    private final TouchControls touch;
    private boolean warJa, warNein;

    public FreundeHud(Netz n, TouchControls t) {
        this.n = n; touch = t;
        ja = t.addButton("mit", "", .9f, .66f, .06f, TouchControls.ALWAYS); ja.hw = .15f; ja.hh = .05f; ja.icon = TouchControls.ICON_PANEL; ja.visible = false;
        nein = t.addButton("mitNein", "X", 1.1f, .66f, .045f, TouchControls.ALWAYS); nein.visible = false; n.mehr.knopf(t);
    }

    private String was(Truppe.Angebot a) {
        return switch (a.art) {
            case "M" -> "AUFTRAG: " + a.name; case "Z" -> "ZOMBIES, KOMM HELFEN"; case "R" -> "STRASSENRENNEN, GLEICH GEHT ES LOS";
            case "P" -> a.name + ": DU GEGEN MICH"; default -> a.name + ": WER IST BESSER?";
        };
    }
    /** Angebot eines Mitspielers mit Knopf zum Einsteigen. */
    private void angebot(GameWorld w, Hud hud) {
        Truppe.Angebot a = ch.blockcity.ui.Tutorial.sichtbar ? null : n.truppe.offen();
        Mitspieler m = a == null ? null : n.finde(a.wer);
        ja.visible = nein.visible = m != null;
        boolean j = ja.held && !warJa, k = nein.held && !warNein;
        warJa = ja.held; warNein = nein.held;
        if (m == null) return;
        float mitte = hud.W() / hud.H() / 2;
        touch.moveButton("mit", mitte - .06f, .645f); touch.moveButton("mitNein", mitte + .16f, .645f);
        schild(hud, m.name + "   " + was(a).toUpperCase(java.util.Locale.ROOT), hud.W() / 2, hud.H() * .76f, 1, m.farbe);
        float bw = ja.rw * 2, bh = ja.rh * 2;
        ch.blockcity.activities.PhoneApp.box(hud, ja.x - ja.rw - 2, ja.y - ja.rh - 2, bw + 4, bh + 4, .05f, .07f, .1f, .8f);
        ch.blockcity.activities.PhoneApp.box(hud, ja.x - ja.rw, ja.y - ja.rh, bw, bh, .16f, ja.held ? .4f : .58f, .3f, 1);
        hud.drawText("MITMACHEN", ja.x, ja.y + hud.textHeight(1) / 2, 1, Color.WHITE, 1);
        if (j || Gdx.input.isKeyJustPressed(Input.Keys.J)) { warJa = true; n.truppe.mitmachen(a); }
        else if (k) n.truppe.ablehnen(a);
    }
    /** Zwischenstand, solange wir das gleiche Spiel spielen. */
    private void stand(Hud hud) {
        Truppe t = n.truppe;
        if (t.duell == 0) return;
        float y = hud.H() * .82f, h = hud.textHeight(.7f);
        boolean kopf = false;
        for (Mitspieler m : n.leute) {
            if (m.duell != t.duell) continue;
            if (!kopf) { schildLinks(hud, "DU   " + t.duellText() + (t.duellFertig() ? "   FERTIG" : ""), hud.W() * .03f, y, .7f, Color.WHITE); y -= h * 2.1f; kopf = true; }
            schildLinks(hud, m.name + "   " + m.duellText + (m.duellFertig ? "   FERTIG" : ""), hud.W() * .03f, y, .7f, m.farbe); y -= h * 2.1f;
        }
    }
    private static void schildLinks(Hud hud, String t, float x, float y, float gr, Color c) { schild(hud, t, x + hud.textWidth(t, gr) / 2 + hud.textHeight(gr) * .6f, y, gr, c); }
    @Override public boolean zeigtImAll() { return true; }

    @Override public void draw(GameWorld w, Hud hud) {
        n.mehr.zeichne(hud);
        if (!n.dabei()) { ja.visible = nein.visible = false; return; }
        stand(hud);
        if (hud.hideHud || w.paused) { ja.visible = nein.visible = false; return; }
        angebot(w, hud);
        var cam = w.camera.cam;
        for (Mitspieler m : n.leute) {
            boolean da = w.npcs.contains(m, true);
            if (!da || m.moebel > 0 || w.player.vehicle != null && w.player.vehicle == m.geist) continue;
            v.set(m.pos).add(0, m.vehicle != null ? 2.6f : 2.25f, 0);
            float weit = v.dst(cam.position), tief = (v.x - cam.position.x) * cam.direction.x + (v.y - cam.position.y) * cam.direction.y + (v.z - cam.position.z) * cam.direction.z;
            if (tief < .5f) continue;
            cam.project(v, 0, 0, hud.W(), hud.H());
            float gr = MathUtils.clamp(14f / Math.max(8, weit) + .35f, .5f, 1.1f), h = hud.textHeight(gr);
            String text = weit > 60 ? m.name + "  " + Math.round(weit) + " M" : m.name;
            schild(hud, text, v.x, v.y + h * 1.6f, gr, n.faenger == m.nr ? ROT : m.farbe);
            if (weit < 70) Gemeinsam.leben(hud, m, v.x, v.y - h * .1f, gr); if (m.dead) schild(hud, "BRAUCHT HILFE", v.x, v.y + h * 3.6f, gr, ROT); else if (m.seit > 1.5f) schild(hud, "SCHLECHTE VERBINDUNG", v.x, v.y + h * 3.6f, gr * .8f, ROT);
            if (m.spruchZeit > 0) schild(hud, m.spruch, v.x, v.y + h * 3.6f, gr * 1.15f, Color.WHITE);
        }
        // Was mir jemand auf der Karte zeigt, sehe ich auch in der Stadt
        for (Truppe.Zeichen q : n.truppe.zeichen) {
            float qy = w.groundHeight(q.x, q.z, 0) + 6;
            v.set(q.x, qy, q.z);
            if ((v.x - cam.position.x) * cam.direction.x + (v.y - cam.position.y) * cam.direction.y + (v.z - cam.position.z) * cam.direction.z < 1) continue;
            float weit = (float) Math.hypot(q.x - w.player.pos.x, q.z - w.player.pos.z);
            cam.project(v, 0, 0, hud.W(), hud.H());
            schild(hud, (q.wer == null ? "HIER" : q.wer.name + ": HIER") + "  " + Math.round(weit) + " M", v.x, v.y, .8f, q.wer == null ? Color.WHITE : q.wer.farbe);
        }
        float y = hud.H() * .9f;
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
        ch.blockcity.activities.PhoneApp.box(hud, x - b / 2 - h * .6f, y - h * 1.45f, b + h * 1.2f, h * 1.9f, .05f, .07f, .1f, .8f);
        hud.drawText(t, x, y, gr, c, 1);
    }
}
