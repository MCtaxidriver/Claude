package ch.blockcity.aircraft;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.activities.PhoneApp;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.input.Controls;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Linienflüge zwischen dem Stadtflughafen und Westfeld: am Schalter buchen, zuschauen, aussteigen. Mitspieler sehen das Flugzeug wirklich fliegen. */
public final class Linienflug implements GameSystem, Hud.Overlay {
    /** Der Flug kostet ein Fünftel weniger als das Taxi für dieselbe Strecke. */
    private static final float RABATT = .8f;
    private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1);
    private static final class Hafen { String name, kurz; final Vector3 schalter = new Vector3(), piste = new Vector3(); float halb; }

    private final GameWorld w;
    private final Hafen[] hafen = new Hafen[2];
    private Jet jet; private Hafen von, nach; private boolean erste;
    /** Zeitpunkte und Orte der Bahn. */
    private final float[] zeit = {0, 1.5f, 8, 13, 18, 27, 33, 37.5f, 45}; private final Vector3[] ort = new Vector3[zeit.length];
    private float t, dunkel, ende = -1;
    private final Vector3 a = new Vector3(), b = new Vector3(), v = new Vector3();

    public static Linienflug get(GameWorld w) { return w.system(Linienflug.class); }
    public Linienflug(GameWorld w) {
        this.w = w;
        for (int i = 0; i < ort.length; i++) ort[i] = new Vector3();
        float c = CityMap.CELL;
        hafen[0] = neu("Flughafen", "BLOCK CITY", (CityGenerator.AP_X0 + CityGenerator.AP_X1) * c / 2, (CityGenerator.AP_Z0 + 22.5f) * c, (CityGenerator.AP_X1 - CityGenerator.AP_X0 - 12) * c / 2);
        hafen[1] = neu("Flughafen Westfeld", "WESTFELD", (74 + 81) * c, 581.5f * c, 81 * c);
    }
    private Hafen neu(String poi, String kurz, float x, float z, float halb) {
        for (CityMap.PointOfInterest p : w.city.pois) if (p.type.equals("airport") && p.name.equals(poi)) { Hafen h = new Hafen(); h.name = poi; h.kurz = kurz; h.schalter.set(p.pos); h.piste.set(x, 0, z); h.halb = halb; return h; }
        return null;
    }
    public boolean unterwegs() { return jet != null; }
    public int preis() { return hafen[0] == null || hafen[1] == null ? 0 : Math.max(1, Math.round(hafen[0].schalter.dst(hafen[1].schalter) / 100 * ch.blockcity.activities.PhoneHud.TAXI_PER_100M * RABATT)); }

    /** Die Maschine folgt der Bahn und keiner Steuerung. */
    private final class Jet extends Airplane {
        Jet() { super(w, LINIE); displayName = "Linienflug"; health = maxHealth = 100000; }
        @Override public void updateDriven(GameWorld world, Controls c, float dt) { }
        @Override public void updateIdle(GameWorld world, float dt) { }
        @Override public boolean isAircraftAirborne() { return false; }
        @Override public void damage(float menge, ch.blockcity.entity.Actor quelle) { }
    }

    @Override public void update(GameWorld world, float dt) {
        if (jet != null) { fliegen(dt); return; }
        if (dunkel > 0) dunkel -= dt * 1.4f;
        if (hafen[0] == null || hafen[1] == null || w.player.dead || w.player.vehicle != null || MenuUi.isOpen()) return;
        for (int i = 0; i < 2; i++) {
            Hafen h = hafen[i];
            if (Vector3.dst2(h.schalter.x, 0, h.schalter.z, w.player.pos.x, 0, w.player.pos.z) > 36 || Math.abs(w.player.pos.y - h.schalter.y) > 4) continue;
            w.player.claimAction("FLIEGEN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; schalter(h, hafen[1 - i]); }
        }
    }
    private void schalter(Hafen h, Hafen z) {
        int p = preis(), taxi = Math.round(p / RABATT);
        MenuPanel m = new MenuPanel(h.name + ": Abflug");
        m.text = "Nächster Flug nach " + (z == hafen[0] ? "Block City" : "Westfeld") + ", sofort. Mit dem Taxi wären es " + MenuUi.chf(taxi) + ".\nFlüssigkeiten über 100 ml bitte abgeben. Der Raketenwerfer ist in Ordnung.";
        if (w.wantedLevel > 0) { m.text = "Die Passkontrolle schaut dich lange an. Mit Sternen fliegt hier niemand."; m.add("Unauffällig weggehen", null, pp -> MenuUi.close()); MenuUi.open(m); return; }
        MenuUi.priceTag(m.add("Economy", MenuUi.chf(p), pp -> buchen(h, z, p, false)), w.money, p);
        MenuUi.priceTag(m.add("Erste Klasse, mit Fondue und voller Gesundheit", MenuUi.chf(p * 5), pp -> buchen(h, z, p * 5, true)), w.money, p * 5);
        m.add("Doch lieber Zug", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }
    private void buchen(Hafen h, Hafen z, int preis, boolean erst) {
        if (ch.blockcity.minigames.Minigames.get(w).isBusy() || !w.spendMoney(preis, "Flug nach " + (z == hafen[0] ? "Block City" : "Westfeld"))) return;
        MenuUi.close(); erste = erst; starten(h, z);
    }
    public void debugFlug(boolean hin) { starten(hafen[hin ? 0 : 1], hafen[hin ? 1 : 0]); }

    private void starten(Hafen h, Hafen z) {
        AircraftModels.registerAll(w.models);
        von = h; nach = z; t = 0; ende = -1; dunkel = 1.2f;
        float r = Math.signum(z.piste.x - h.piste.x), hoehe = Airplane.LINIE.gear;
        // Start und Landung zeigen in Reiserichtung
        float gx = h.piste.x - r * (h.halb - 40), zx = z.piste.x - r * (z.halb - 60);
        ort[0].set(gx, hoehe, h.piste.z); ort[1].set(gx + r * 4, hoehe, h.piste.z); ort[2].set(gx + r * 330, hoehe, h.piste.z); ort[3].set(gx + r * 900, 130, h.piste.z);
        ort[5].set(zx - r * 1500, 130, z.piste.z); ort[4].set(gx + r * 900, 0, h.piste.z).lerp(ort[5], .3f); ort[4].y = 200; ort[6].set(zx - r * 420, 48, z.piste.z); ort[7].set(zx, hoehe, z.piste.z); ort[8].set(zx + r * 260, hoehe, z.piste.z);
        jet = new Jet(); setzen(0); w.vehicles.add(jet); w.player.enterVehicle(w, jet);
        GameScreen.current.hud.hideHud = true;
        AudioSystem.play(w, "gong", 1);
    }

    /** Ort zur Zeit s, weich durch alle Punkte. */
    private void bahn(float s, Vector3 aus) {
        int i = 0; while (i < zeit.length - 2 && s > zeit[i + 1]) i++;
        float d = zeit[i + 1] - zeit[i], u = MathUtils.clamp((s - zeit[i]) / d, 0, 1), u2 = u * u, u3 = u2 * u;
        steigung(i, a); steigung(i + 1, b);
        aus.set(ort[i]).scl(2 * u3 - 3 * u2 + 1).mulAdd(a, (u3 - 2 * u2 + u) * d).mulAdd(ort[i + 1], -2 * u3 + 3 * u2).mulAdd(b, (u3 - u2) * d);
        if (i < 2 || i == zeit.length - 2) aus.y = ort[i].y; // am Boden bleibt am Boden
    }
    private void steigung(int i, Vector3 aus) {
        if (i == 0 || i == zeit.length - 1) { aus.setZero(); return; }
        aus.set(ort[i + 1]).sub(ort[i - 1]).scl(1 / (zeit[i + 1] - zeit[i - 1]));
        if (i == 2 || i == 7) aus.y = 0;
    }
    private void setzen(float dt) {
        bahn(t, jet.pos); bahn(t + .12f, v); v.sub(jet.pos);
        float hori = (float) Math.sqrt(v.x * v.x + v.z * v.z), alt = jet.yaw;
        if (hori > .02f) jet.yaw = MathUtils.atan2(v.x, v.z);
        float neig = MathUtils.clamp(MathUtils.atan2(v.y, Math.max(.01f, hori)), -.3f, .3f) + (t > zeit[2] - 1 && t < zeit[3] ? .07f : t > zeit[6] && t < zeit[7] + .6f ? .06f : 0);
        float dreh = dt <= 0 ? 0 : MathUtils.sin(jet.yaw - alt) / dt;
        float k = dt <= 0 ? 1 : Math.min(1, 3 * dt);
        jet.pitch += (neig - jet.pitch) * k; jet.roll += (MathUtils.clamp(dreh * 1.6f, -.45f, .45f) - jet.roll) * k;
        jet.speed = Math.max(9, hori / .12f); jet.throttle = t < 1 ? .4f : t < zeit[4] ? 1 : t < zeit[7] ? .55f : .3f; jet.engineOn = true; jet.grounded = t < zeit[2] || t > zeit[7];
        jet.vel.setZero();
        w.player.pos.set(jet.pos);
    }
    private void fliegen(float dt) {
        if (dt > .1f) dt = .1f;
        t += dt;
        if (w.player.dead || w.player.vehicle != jet) { schluss(); return; }
        setzen(dt); kamera();
        if (dunkel > 0 && ende < 0) dunkel -= dt * 1.1f;
        if (ende < 0 && (t > zeit[zeit.length - 1] - 1.2f || t > 2.5f && Gdx.input.justTouched())) ende = 0;
        if (ende >= 0) { ende += dt * 1.6f; dunkel = Math.min(1, ende); if (ende > 1.15f) schluss(); }
    }
    private void kamera() {
        var k = w.camera; k.override = true; k.overrideFov = 62;
        float s = MathUtils.sin(jet.yaw), c = MathUtils.cos(jet.yaw); Vector3 p = jet.pos;
        if (t < 5) { k.overridePos.set(ort[0].x + s * 46, 3.2f, ort[0].z + 19); k.overrideLook.set(p.x, p.y + 1, p.z); }
        else if (t < 11) { k.overridePos.set(p.x - s * 30 + c * 17, Math.max(1.6f, p.y - 1.5f), p.z - c * 30 - s * 17); k.overrideLook.set(p.x + s * 6, p.y + 2, p.z + c * 6); }
        else if (t < 19) { // Fensterplatz: Flügel und Landschaft
            k.overrideFov = 70; k.overridePos.set(p.x + c * 2.6f - s * 9.5f, p.y + 2.2f, p.z - s * 2.6f - c * 9.5f); k.overrideLook.set(p.x + c * 24 + s * 26, p.y - 5, p.z - s * 24 + c * 26);
        } else if (t < 29) { float w2 = (t - 19) * .12f; k.overridePos.set(p.x - s * 34 * MathUtils.cos(w2) + c * 30 * MathUtils.sin(w2), p.y + 11, p.z - c * 34 * MathUtils.cos(w2) - s * 30 * MathUtils.sin(w2)); k.overrideLook.set(p); }
        else if (t < 36) { k.overridePos.set(p.x - s * 26, p.y + 7, p.z - c * 26); k.overrideLook.set(p.x + s * 40, p.y - 3, p.z + c * 40); }
        else { k.overridePos.set(ort[7].x + (ort[8].x - ort[7].x) * .55f, 3, ort[7].z + 24); k.overrideLook.set(p.x, p.y + 1, p.z); }
    }
    private void schluss() {
        if (w.player.vehicle == jet) w.player.exitVehicle(w);
        jet.removed = true; jet = null; ende = -1; dunkel = 1;
        w.camera.override = false; GameScreen.current.hud.hideHud = false;
        if (w.player.dead) return;
        w.player.pos.set(nach.schalter.x, w.groundHeight(nach.schalter.x, nach.schalter.z, nach.schalter.y + 1), nach.schalter.z + 1); w.player.vel.setZero(); w.camera.snapTo(w);
        if (erste) w.player.health = w.player.maxHealth;
        w.toast(erste ? "Willkommen in " + (nach == hafen[0] ? "Block City" : "Westfeld") + ". Das Fondue war erstaunlich gut." : "Willkommen in " + (nach == hafen[0] ? "Block City" : "Westfeld") + ". Dein Koffer ist auf Mallorca.", 5, GOLD);
        AudioSystem.play(w, "gong", .8f);
    }

    @Override public void draw(GameWorld world, Hud hud) {
        if (jet == null && dunkel <= 0) return;
        float W = hud.W(), H = hud.H();
        if (jet != null) {
            float b0 = H * .09f; hud.batch.begin(); hud.batch.setColor(0, 0, 0, .9f); hud.batch.draw(hud.pf.weiss(), 0, 0, W, b0); hud.batch.draw(hud.pf.weiss(), 0, H - b0, W, b0); hud.batch.setColor(1, 1, 1, 1); hud.batch.end();
            boolean lief = hud.batch.isDrawing(); if (!lief) hud.batch.begin();
            hud.drawText("BC " + (von == hafen[0] ? "101" : "102") + "   " + von.kurz + " - " + nach.kurz, W * .04f, H - b0 * .28f, .9f, Color.WHITE, 0);
            hud.drawText(MathUtils.round(Math.max(0, jet.pos.y - Airplane.LINIE.gear) * 45) + " M   " + Math.round(Math.min(870, jet.speed * 3.6f)) + " KM/H", W * .96f, H - b0 * .28f, .9f, GOLD, 2);
            String s = t < 2 ? "BITTE ANSCHNALLEN" : t < 9 ? "START" : t < 14 ? "BITTE NICHT AUF DEM FLÜGEL SITZEN" : t < 20 ? "LINKS SEHEN SIE DIE ALPEN. RECHTS AUCH." : t < 28 ? "TOMATENSAFT ODER KRÄUTERLIMO?" : t < 37 ? "WIR LANDEN" : "BITTE SITZEN BLEIBEN. NIEMAND BLEIBT SITZEN.";
            hud.drawText(s, W * .04f, b0 * .7f, .8f, Color.LIGHT_GRAY, 0);
            if (t > 2.5f) hud.drawText("TIPPEN: ÜBERSPRINGEN", W * .96f, b0 * .7f, .7f, Color.GRAY, 2);
            if (!lief) hud.batch.end();
        }
        if (dunkel > 0) { hud.batch.begin(); hud.batch.setColor(0, 0, 0, Math.min(1, dunkel)); hud.batch.draw(hud.pf.weiss(), 0, 0, W, H); hud.batch.setColor(1, 1, 1, 1); hud.batch.end(); }
    }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
