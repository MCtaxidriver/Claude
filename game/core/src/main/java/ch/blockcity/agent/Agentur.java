package ch.blockcity.agent;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.entity.Wunderwagen;
import ch.blockcity.input.TouchControls;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.render.RenderContext;
import ch.blockcity.story.StorySystem;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Technik vom Amt für sonderbare Angelegenheiten: den Dienstwagen rufen, der Knopf FLIEGEN, Flügel, Kufen und Düsenfeuer. */
public final class Agentur implements GameSystem {
    private static final Color TUERKIS = new Color(.4f, .95f, .85f, 1), ROT = new Color(1, .5f, .4f, 1);
    private final GameWorld w; private Wunderwagen meiner; private float pause; private ModelInstance fluegelL, fluegelR, leitwerk, feuer, kufe, gischt;
    public static Agentur get(GameWorld w) { return w.system(Agentur.class); }
    public Agentur(GameWorld w) { this.w = w; }
    public boolean habeWagen() { return StorySystem.get(w).agentFertig("a_nass"); }
    public boolean darfFliegen() { return StorySystem.get(w).agentFertig("a_luft"); }
    public int warten() { return Math.max(0, MathUtils.ceil(pause)); }

    /** Der Wagen kommt von selber und parkiert auf der nächsten Strasse, im Boot auf dem Wasser gleich daneben. */
    public String rufen() {
        if (!habeWagen()) return "DAFÜR FEHLT DIR DER FALL NICHT GANZ DICHT"; if (pause > 0) return "KUBUS POLIERT NOCH, " + warten() + " S"; if (w.player.dead || w.city.fremd != null || w.player.vehicle != null) return "HIER GEHT DAS NICHT"; if (w.city.innen != null && w.city.innen.drin(w.player.pos)) return "GEH ZUERST HINAUS";
        if (meiner != null && !meiner.removed && meiner.driver == null) meiner.removed = true; Vector3 p = w.player.pos, q = new Vector3(); float dx = MathUtils.sin(w.player.yaw) * 5, dz = MathUtils.cos(w.player.yaw) * 5; boolean berg = p.y > 12;
        if (berg && Math.abs(w.groundHeight(p.x + dx, p.z + dz, p.y + 1) - p.y) < 1) q.set(p.x + dx, p.y, p.z + dz); else { Places.nearestRoad(w.city, p.x, p.z, q); q.y = w.groundHeight(q.x, q.z, 0); }
        meiner = (Wunderwagen) VehicleSpawner.spawnCar(w, Wunderwagen.TYP, q.x, q.z, berg ? w.player.yaw : Places.roadYaw(w.city, q.x, q.z), null); if (berg) meiner.pos.set(q); pause = 25; AudioSystem.play(w, "nachricht", .7f); var gps = ch.blockcity.nav.Navigator.get(w); if (gps != null && q.dst2(p) > 900) { gps.setWaypoint(q.x, q.z, "Gletscher GT"); }
        return "DER GLETSCHER STEHT " + Math.round(q.dst(p)) + " M ENTFERNT";
    }

    private TouchControls.TouchButton knopf;
    @Override public void update(GameWorld world, float dt) {
        if (pause > 0) pause -= dt; if (!(w.player.vehicle instanceof Wunderwagen a)) return; boolean frei = darfFliegen() || a.flugFrei; var in = com.badlogic.gdx.Gdx.input;
        boolean tipp = knopf != null && knopf.getippt || in != null && in.isKeyJustPressed(com.badlogic.gdx.Input.Keys.K); if (tipp) { if (frei) a.umschalten(w); else w.toast("Fliegen kann er erst nach dem Fall Abheben. Handy, MISSIONEN", 3, ROT); }
        if (a.art == Wunderwagen.FLIEGT && Math.abs(a.speed) > 60) w.camera.fovOffset += Math.min(12, (Math.abs(a.speed) - 60) * .2f);
    }
    public static void install(GameScreen s) {
        Agentur a = get(s.world); if (a == null) return; TouchControls t = s.touch; a.knopf = t.addButton("agentFlug", "FLIEGEN", -.49f, .56f, .068f, TouchControls.VEHICLE); a.knopf.visible = false;
        s.hud.overlays.add(new Hud.Overlay() { @Override public void draw(GameWorld w, Hud hud) {
            Wunderwagen q = w.player.vehicle instanceof Wunderwagen x && !x.exploded ? x : null; a.knopf.visible = q != null && (a.darfFliegen() || q.flugFrei); if (q == null || w.paused || hud.hideHud) return; a.knopf.label = q.art == Wunderwagen.FLIEGT ? "LANDEN" : "FLIEGEN"; if (q.art != Wunderwagen.FLIEGT) return;
            hud.begin(); float s = hud.scale, cx = Math.min(hud.W() / 2, hud.W() - hud.H() * .78f - 90 * s), y = hud.H() * .13f; hud.box(cx - 84 * s, y - 13 * s, 168 * s, 17 * s, .05f, .07f, .1f, .8f); hud.drawText(Math.round(Math.abs(q.speed) * 3.6f) + " KM/H", cx - 78 * s, y, 1, TUERKIS, 0); hud.drawText("HÖHE " + Math.round(q.hoehe) + " M", cx + 78 * s, y, 1, Color.WHITE, 2);
        } });
    }

    private void bauen() {
        int s = 0xbcc6d0, d = 0x2a3038, r = 0xd03038;
        for (int k = -1; k <= 1; k += 2) { Bau b = new Bau(); b.farbe(s); float u = k * 3.1f; b.viereck(0, .06f, 1.1f, u, .03f, -.7f, u, .03f, -1.35f, 0, .06f, -1.3f).viereck(0, .06f, -1.3f, u, .03f, -1.35f, u, .03f, -.7f, 0, .06f, 1.1f).viereck(0, -.05f, -1.3f, u, -.01f, -1.35f, u, -.01f, -.7f, 0, -.05f, 1.1f).viereck(0, -.05f, 1.1f, u, -.01f, -.7f, u, -.01f, -1.35f, 0, -.05f, -1.3f); b.q(r, u, .2f, -1.1f, .06f, .55f, .7f).q(d, k * 1.2f, -.12f, -.7f, .34f, .26f, 1.3f); ModelInstance m = new ModelInstance(b.modell(Bau.matt())); if (k < 0) fluegelR = m; else fluegelL = m; }
        Bau b = new Bau(); for (int k = -1; k <= 1; k += 2) b.q(s, k * .62f, .28f, 0, .05f, .7f, .6f).q(r, k * .62f, .6f, 0, .06f, .12f, .6f); b.q(s, 0, .62f, -.05f, 1.5f, .05f, .42f); leitwerk = new ModelInstance(b.modell(Bau.matt()));
        b = new Bau(); b.q(0xffffff, 0, 0, -.5f, .26f, .26f, 1).q(0xffffff, 0, 0, -1.05f, .15f, .15f, .5f); feuer = new ModelInstance(b.modell(Bau.leuchten(.35f, .75f, 1)));
        b = new Bau(); b.q(0xe8ecf0, 0, 0, 0, .34f, .3f, 3.6f).q(r, 0, .16f, 0, .36f, .06f, 3.4f).farbe(0xe8ecf0).viereck(-.17f, -.15f, 1.8f, .17f, -.15f, 1.8f, .17f, .15f, 2.3f, -.17f, .15f, 2.3f).viereck(-.17f, .15f, 1.8f, .17f, .15f, 1.8f, .17f, .15f, 2.3f, -.17f, .15f, 2.3f); kufe = new ModelInstance(b.modell(Bau.matt()));
        b = new Bau(); b.q(0xf4faff, 0, 0, 0, 1, 1, 1); gischt = new ModelInstance(b.modell(Bau.matt()));
    }
    private final com.badlogic.gdx.math.Matrix4 lage = new com.badlogic.gdx.math.Matrix4();
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i); if (!(v instanceof Car c) || c.type == null || !c.type.id.equals(Wunderwagen.TYP) || c.instance == null || c.exploded || ctx.cam.position.dst2(c.pos) > 260 * 260 || !ctx.cam.frustum.sphereInFrustum(c.pos, 6)) continue;
            float f, k, gas; if (c instanceof Wunderwagen a) { f = a.fluegel; k = a.kufen; gas = a.art == Wunderwagen.FLIEGT ? MathUtils.clamp(Math.abs(a.speed) / 70, .15f, 1.6f) : 0; } else { boolean nass = w.city.tileAt(c.pos.x, c.pos.z) == ch.blockcity.city.CityMap.WATER; f = c.pos.y > (nass ? 0 : w.city.boden(c.pos.x, c.pos.z)) + 1.5f ? 1 : 0; k = nass && f == 0 ? 1 : 0; gas = f; } // beim Freund schliesse ich aus der Höhe auf die Flügel
            if (f <= .01f && k <= .01f) continue; if (fluegelL == null) bauen(); c.karosserie(lage);
            if (f > .01f) {
                fluegelL.transform.set(lage).translate(.84f, .62f, -.25f).rotate(Vector3.Z, 100 * (1 - f)); fluegelR.transform.set(lage).translate(-.84f, .62f, -.25f).rotate(Vector3.Z, -100 * (1 - f)); ctx.batch.render(fluegelL, ctx.env); ctx.batch.render(fluegelR, ctx.env); leitwerk.transform.set(lage).translate(0, .45f + .35f * f, -2); ctx.batch.render(leitwerk, ctx.env);
                if (gas > 0) for (int s = -1; s <= 1; s += 2) { float z = gas * (1 + .2f * MathUtils.random()); feuer.transform.set(lage).translate(s * .52f, .5f, -2.35f).scale(.8f + z * .3f, .8f + z * .3f, .5f + z * 1.5f); ctx.batch.render(feuer, ctx.env); }
            }
            if (k > .01f) {
                for (int s = -1; s <= 1; s += 2) { kufe.transform.set(lage).translate(s * (.75f + .5f * k), .42f, 0); ctx.batch.render(kufe, ctx.env); }
                float t = Math.min(1, Math.abs(c.speed) / 22); if (t > .1f) for (int n = 0; n < 10; n++) { float q = (w.time * 1.9f + n * .1f) % 1, s = n % 2 == 0 ? 1 : -1, g = (.16f + .3f * q) * t; gischt.transform.set(c.instance.transform).translate(s * (1.1f + q * 1.8f * t), .58f + 1.1f * t * q * (1 - q) * 4 * .5f, 1.6f - n * .12f - q * 4.4f).scale(g, g, g); ctx.batch.render(gischt, ctx.env); }
            }
        }
    }
}
