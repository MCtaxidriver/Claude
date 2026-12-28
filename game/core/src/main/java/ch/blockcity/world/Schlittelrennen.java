package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.Gelaende;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import java.util.Locale;

/** Schlittelrennen vom Tannhorn auf dem Gipfelweg ins Tal, auf Zeit. */
public final class Schlittelrennen {
    private static final int[] GELD = {60, 200, 400, 800};
    private static final String[] PLATZ = {"KEINE MEDAILLE", "BRONZE", "SILBER", "GOLD"};
    private static final Color BLAU = new Color(.3f, .75f, 1, .5f), HELL = new Color(.8f, .95f, 1, .3f);
    private static final Color GOLD = new Color(1, .82f, .2f, 1);
    private float[] tor; // x, z der Tore vom Gipfel ins Tal
    private float startX, startZ, startYaw, laenge;
    private Car schlitten;
    public boolean aktiv;
    public int naechstes;
    public float zeit, start, besteZeit = -1;
    private String anzeige = "", unten = "";
    private int alt = -1;

    public float ziel(int medaille) { return laenge / (medaille == 3 ? 16.5f : medaille == 2 ? 13 : 9.5f); }
    public Car schlitten() { return schlitten; }
    public float[] tore() { return tor; }
    public float startX() { return startX; }
    public float startZ() { return startZ; }

    private static Preferences prefs() {
        try { return Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(Gipfel.PREFS)); } catch (RuntimeException e) { return null; }
    }

    private void anlegen(GameWorld w) {
        if (w.city.gelaende.linien.isEmpty()) { tor = new float[0]; return; }
        float[] l = w.city.gelaende.linien.get(0); // läuft vom Tal zum Gipfel
        int n = l.length / 2, i0 = n - 10;
        startX = l[i0 * 2]; startZ = l[i0 * 2 + 1];
        startYaw = MathUtils.atan2(l[(i0 - 4) * 2] - startX, l[(i0 - 4) * 2 + 1] - startZ);
        var t = new com.badlogic.gdx.utils.FloatArray();
        float weg = 0;
        for (int i = i0 - 1; i >= 6; i--) {
            float d = (float) Math.hypot(l[i * 2] - l[i * 2 + 2], l[i * 2 + 1] - l[i * 2 + 3]);
            weg += d; laenge += d;
            if (weg > 38 || i == 6) { weg = 0; t.add(l[i * 2]); t.add(l[i * 2 + 1]); }
        }
        tor = t.toArray();
        Preferences p = prefs();
        besteZeit = p == null ? 0 : p.getFloat("schlitteln", 0);
    }

    /** true, solange das Rennen läuft und der Gipfel nichts anderes anbieten soll. */
    boolean update(GameWorld w, float dt) {
        if (tor == null) anlegen(w);
        Player p = w.player;
        if (!aktiv) {
            if (tor.length == 0 || p.dead || p.vehicle != null || !p.onGround) return false;
            float dx = p.pos.x - startX, dz = p.pos.z - startZ;
            if (dx * dx + dz * dz > 16 || Math.abs(p.pos.y - w.city.boden(startX, startZ)) > 4) return false;
            p.claimAction("SCHLITTELN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; los(w); }
            return true;
        }
        if (p.vehicle != schlitten || schlitten.dead) { ende(w); w.toast("Schlittelrennen abgebrochen", 2); return false; }
        if (start > 0) {
            int vor = (int) Math.ceil(start);
            start -= dt;
            schlitten.speed = 0;
            schlitten.pos.x = startX; schlitten.pos.z = startZ; schlitten.yaw = startYaw;
            if ((int) Math.ceil(start) != vor) AudioSystem.play(w, "click", .8f);
            return true;
        }
        zeit += dt;
        float dx = p.pos.x - tor[naechstes * 2], dz = p.pos.z - tor[naechstes * 2 + 1], d = dx * dx + dz * dz;
        if (d < 100) {
            naechstes++;
            AudioSystem.play(w, "click", .8f);
            if (naechstes * 2 >= tor.length) fertig(w);
        } else if (d > 120 * 120) { ende(w); w.toast("Zu weit vom Weg weg. Rennen abgebrochen.", 3); }
        return aktiv;
    }

    public void los(GameWorld w) {
        schlitten = VehicleFactory.create(w, "schlitten", startX, startZ, startYaw);
        schlitten.trafficOwned = false;
        w.player.enterVehicle(w, schlitten);
        w.camera.yaw = startYaw;
        aktiv = true; naechstes = 0; zeit = 0; start = 3; alt = -1;
        w.toast("Alle Tore bis ins Tal!", 3);
    }

    private void fertig(GameWorld w) {
        int m = zeit <= ziel(3) ? 3 : zeit <= ziel(2) ? 2 : zeit <= ziel(1) ? 1 : 0;
        // Volles Geld gibt es nur für eine bessere Medaille als bisher, sonst einen kleinen Betrag
        Preferences p = prefs();
        int vorher = p == null ? -1 : p.getInteger("schlittelmedaille", -1), geld = m > vorher ? GELD[m] : 60;
        if (p != null && m > vorher) { p.putInteger("schlittelmedaille", m); p.flush(); }
        boolean rekord = besteZeit <= 0 || zeit < besteZeit;
        w.addMoney(geld, null);
        w.toast("IM TAL! " + s(zeit) + "  " + PLATZ[m] + "  +CHF " + geld + (rekord ? "  NEUE BESTZEIT" : ""), 6, new Color(1, .85f, .2f, 1));
        AudioSystem.play(w, "mission", .8f);
        if (rekord) {
            besteZeit = zeit;
            if (p != null) { p.putFloat("schlitteln", zeit); p.flush(); }
        }
        ende(w);
    }

    /** Der Schlitten bleibt stehen, bis ich absteige und weggehe. Nach dem Rennen räume ich ihn weg, sobald niemand mehr darauf sitzt. */
    private void ende(GameWorld w) {
        aktiv = false;
        if (w.player.vehicle == schlitten && !w.player.dead) w.player.exitVehicle(w);
        schlitten.removed = true;
    }

    private static String s(float t) { return String.format(Locale.ROOT, "%d:%04.1f", (int) (t / 60), t % 60); }

    void render3d(GameWorld w, RenderContext ctx) {
        if (tor == null || tor.length == 0) return;
        MarkerRenderer mr = MarkerRenderer.get();
        if (!aktiv) {
            float y = w.city.boden(startX, startZ);
            if (ctx.cam.position.dst2(startX, y, startZ) < 200 * 200) mr.pillar(ctx, startX, y, startZ, 1.2f, 12, BLAU);
            return;
        }
        for (int k = 0; k < 2 && (naechstes + k) * 2 < tor.length; k++) {
            float x = tor[(naechstes + k) * 2], z = tor[(naechstes + k) * 2 + 1], y = w.city.boden(x, z);
            mr.pillar(ctx, x, y, z, k == 0 ? 3.5f : 2.5f, k == 0 ? 30 : 18, k == 0 ? BLAU : HELL);
            if (k == 0) mr.arrow(ctx, x, y + 7, z, 1.8f, BLAU);
        }
    }

    public void drawHud(GameWorld w, Hud hud) {
        if (!aktiv) return;
        float W = hud.W(), H = hud.H();
        hud.box(W / 2 - H * .34f, H * .86f, H * .68f, H * .12f, .05f, .07f, .1f, .8f);
        int z = (int) (zeit * 10) * 100 + naechstes;
        if (z != alt) {
            alt = z;
            anzeige = "ZEIT " + s(zeit);
            int m = zeit <= ziel(3) ? 3 : zeit <= ziel(2) ? 2 : zeit <= ziel(1) ? 1 : 0;
            unten = "TOR " + (naechstes + 1) + "/" + tor.length / 2 + (m > 0 ? "   " + PLATZ[m] + " BIS " + s(ziel(m)) : "");
        }
        hud.drawText(anzeige, W / 2, H * .965f, 1.2f, Color.WHITE, 1);
        hud.drawText(unten, W / 2, H * .905f, .75f, GOLD, 1);
        if (start > 0) hud.drawText("" + (int) Math.ceil(start), W / 2, H * .62f, 3, GOLD, 1);
    }
}
