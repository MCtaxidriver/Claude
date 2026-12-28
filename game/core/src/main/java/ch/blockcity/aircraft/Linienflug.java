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
import ch.blockcity.entity.HumanLook;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.math.Vector3;

/** Linienflüge zwischen dem Stadtflughafen und Westfeld: am Schalter buchen, zuschauen, aussteigen. Mitspieler sehen das Flugzeug wirklich fliegen. */
public final class Linienflug implements GameSystem, Hud.Overlay {
    /** Der Flug kostet ein Fünftel weniger als das Taxi für dieselbe Strecke. */
    private static final float RABATT = .8f;
    private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1), DUNKELBLAU = new Color(.06f, .1f, .2f, 1);
    private static final class Hafen { String name, kurz; final Vector3 schalter = new Vector3(), piste = new Vector3(); float halb;
        /** Abflugschalter mit Blickrichtung (1 Norden, -1 Süden), Parkplatz des Jets, Seite der Tür, Fuss der Treppe und Tür. */
        final Vector3 stand = new Vector3(), jet = new Vector3(), fuss = new Vector3(), tuer = new Vector3(); float blick, yaw, seite; float[] linie; String stadt;
        ModelInstance bau, glas, treppe, wartet, strahl; final Array<ModelInstance> licht = new Array<>(); final Array<Statist> leute = new Array<>(); }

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
        for (CityMap.PointOfInterest p : w.city.pois) if (p.type.equals("airport") && p.name.equals(poi)) {
            Hafen h = new Hafen(); boolean bc = kurz.startsWith("B"); h.name = poi; h.kurz = kurz; h.stadt = bc ? "Block City" : "Westfeld"; h.piste.set(x, 0, z); h.halb = halb; Fluglotse.piste(bc ? 0 : 1, x, z, halb);
            // In der Stadt steht der Schalter vor dem Terminal zur Piste hin, in Westfeld auf der Strassenseite
            if (bc) { h.stand.set(3306, 0, 523); h.blick = 1; h.jet.set(3348, 0, 476); h.yaw = -MathUtils.HALF_PI; h.seite = 1; h.linie = new float[]{3306, 515, 3330, 505, 3336.1f, 498, 3336.1f, 485.4f}; }
            else { h.stand.set(1206, 0, 4907); h.blick = -1; h.jet.set(1238, 0, 4812); h.yaw = 0; h.seite = -1; h.linie = new float[]{1206, 4915, 1222, 4915, 1234, 4904, 1234, 4846, 1228.6f, 4834, 1228.6f, 4824}; }
            h.tuer.set(aussen(h, 1.9f)); h.tuer.y = 2.35f; h.fuss.set(aussen(h, 8.4f)); h.schalter.set(h.stand.x, 0, h.stand.z - h.blick * 5.5f); p.pos.set(h.schalter); p.name = poi + ", Linienflug nach " + (bc ? "Westfeld" : "Block City");
            w.city.plaetze.reserviere(ch.blockcity.city.Plaetze.platz("Abflug " + kurz, h.stand.x, h.stand.z, 0, 0, -h.blick * 1.5f, 11.6f, 6)); float s = h.stand.x, q = h.stand.z; w.city.fest(s - 10.6f, 0, Math.min(q + h.blick * 2.8f, q + h.blick * 3.2f), s + 10.6f, 5, Math.max(q + h.blick * 2.8f, q + h.blick * 3.2f)); w.city.fest(s - 4, 0, q - .5f, s + 4, 1.1f, q + .5f);
            for (int k = -1; k <= 1; k += 2) w.city.fest(s + k * 10.4f - .2f, 0, q - h.blick * 3.4f - .2f, s + k * 10.4f + .2f, 5, q - h.blick * 3.4f + .2f);
            float sn = MathUtils.sin(h.yaw), cs = MathUtils.cos(h.yaw), ax = Math.abs(sn) * 15.5f + Math.abs(cs) * 1.7f, az = Math.abs(cs) * 15.5f + Math.abs(sn) * 1.7f; w.city.fest(h.jet.x - ax, 1, h.jet.z - az, h.jet.x + ax, 5, h.jet.z + az);
            Vector3 a1 = aussen(h, 2).cpy(), a2 = aussen(h, 7.6f); w.city.fest(Math.min(a1.x, a2.x) - .9f, 0, Math.min(a1.z, a2.z) - .9f, Math.max(a1.x, a2.x) + .9f, 1.6f, Math.max(a1.z, a2.z) + .9f); return h;
        }
        return null;
    }
    /** Punkt neben der Tür des geparkten Jets, d Meter von der Rumpfmitte weg. */
    private Vector3 aussen(Hafen h, float d) { float sn = MathUtils.sin(h.yaw), cs = MathUtils.cos(h.yaw); return v.set(h.jet.x + sn * 11.9f + cs * d * h.seite, 0, h.jet.z + cs * 11.9f - sn * d * h.seite); }
    /** Nächster Flughafen und das Ziel von dort, für die App. */
    public int naechster() { return hafen[0] == null || hafen[1] == null ? -1 : hafen[0].schalter.dst2(w.player.pos) <= hafen[1].schalter.dst2(w.player.pos) ? 0 : 1; }
    public String stadt(int i) { return hafen[i].stadt; } public Vector3 schalter(int i) { return hafen[i].schalter; }
    public boolean amSchalter(int i) { return hafen[i] != null && Math.min(hafen[i].schalter.dst(w.player.pos), hafen[i].fuss.dst(w.player.pos)) < 75; }
    /** Teil einer geplanten Reise, das Billett ist schon bezahlt. */
    public void fliege(int i) { erste = false; einsteigen(hafen[i], hafen[1 - i], true); }
    public void ticket(int i) { schalter(hafen[i], hafen[1 - i]); }
    public boolean unterwegs() { return jet != null || steigt >= 0; }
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
        uhr += dt; if (steigt >= 0) { treppe(dt); return; }
        if (dunkel > 0) dunkel -= dt * 1.4f;
        if (hafen[0] == null || hafen[1] == null) return; hinweis = null;
        for (int i = 0; i < 2; i++) {
            Hafen h = hafen[i], z = hafen[1 - i]; Vector3 p = w.player.pos; float d = h.schalter.dst(p), f = h.fuss.dst(p); belebe(h, Math.min(d, f) < 110); for (Statist s : h.leute) s.lauf(w, dt); if (w.player.dead || MenuUi.isOpen()) continue;
            if (Math.min(d, f) < 95 && p.y < 30) hinweis = "LINIENFLUG NACH " + z.kurz + ": " + (w.player.vehicle != null ? Math.min(d, f) < 22 ? "STEIG AUS" : "FAHR ZUM GELBEN SCHALTER" : d < 6 || f < 3.4f ? "TIPPE AUF TICKET" : "GEH ZUM GELBEN SCHALTER") + (d < 6 || f < 3.4f ? "" : ", " + Math.round(Math.min(d, f)) + " M");
            if (w.player.vehicle != null || Math.abs(p.y - h.schalter.y) > 4 || d > 6 && f > 3.4f) continue;
            w.player.claimAction("TICKET"); if (w.controls.actionPressed) { w.controls.actionPressed = false; schalter(h, z); }
        }
    }
    private void schalter(Hafen h, Hafen z) {
        int p = preis(), taxi = Math.round(p / RABATT);
        MenuPanel m = new MenuPanel(h.name + ": Abflug");
        m.text = "Flug nach " + z.stadt + ", Abflug sofort. Du steigst hier ein und in " + z.stadt + " wieder aus. Der Flug dauert 45 Sekunden, Tippen bringt dich zur Landung. Das Taxi kostet " + MenuUi.chf(taxi) + ".";
        if (w.wantedLevel > 0) { m.text = "Die Passkontrolle schaut dich lange an. Mit Sternen fliegt hier niemand."; m.add("Unauffällig weggehen", null, pp -> MenuUi.close()); MenuUi.open(m); return; }
        MenuUi.priceTag(m.add("Ticket nach " + z.stadt, MenuUi.chf(p), pp -> buchen(h, z, p, false)), w.money, p);
        MenuUi.priceTag(m.add("Erste Klasse, mit Fondue", MenuUi.chf(p * 5), pp -> buchen(h, z, p * 5, true)), w.money, p * 5);
        m.add("Doch lieber Zug", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }
    private void buchen(Hafen h, Hafen z, int preis, boolean erst) {
        if (ch.blockcity.minigames.Minigames.get(w).isBusy() || !w.spendMoney(preis, "Flug nach " + (z == hafen[0] ? "Block City" : "Westfeld"))) return;
        MenuUi.close(); erste = erst; einsteigen(h, z, true); AudioSystem.play(w, "cash", .7f);
    }
    public void debugFlug(boolean hin) { if (hafen[0] == null) return; einsteigen(hafen[hin ? 0 : 1], hafen[hin ? 1 : 0], true); }
    private void debugAlt(boolean hin) { starten(hafen[hin ? 0 : 1], hafen[hin ? 1 : 0]); }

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

    // ---------------------------------------------------------------- Treppe hinauf und hinunter
    private float steigt = -1, uhr; private boolean rauf; private String hinweis; private Hafen hier;
    private void einsteigen(Hafen h, Hafen z, boolean hinauf) { von = hinauf ? h : von; nach = hinauf ? z : nach; hier = h; rauf = hinauf; steigt = 0; dunkel = 1; GameScreen.current.hud.hideHud = true; if (w.player.vehicle != null) w.player.exitVehicle(w); }
    private void treppe(float dt) {
        steigt += Math.min(dt, .1f) / (rauf ? 4.2f : 3.4f); if (dunkel > 0) dunkel -= dt * 1.4f; var p = w.player; var c = w.controls; c.moveX = c.moveY = 0; c.jump = c.fire = c.actionPressed = false; Hafen h = hier; if (p.dead) { steigt = -1; w.camera.override = false; GameScreen.current.hud.hideHud = false; return; }
        float k = MathUtils.clamp(steigt, 0, 1), q = rauf ? k : 1 - k, d = MathUtils.lerp(9.6f, 1.7f, q), auf = MathUtils.clamp((7.6f - d) / 5, 0, 1); Vector3 o = aussen(h, d); p.pos.set(o.x, auf * 2.35f, o.z); p.onGround = true; float sn = MathUtils.sin(h.yaw), cs = MathUtils.cos(h.yaw), rx = -cs * h.seite, rz = sn * h.seite; if (!rauf) { rx = -rx; rz = -rz; } p.yaw = MathUtils.atan2(rx, rz); p.vel.set(rx * 2, 0, rz * 2);
        var ka = w.camera; ka.override = true; ka.overrideFov = 58; Vector3 m = aussen(h, 15); ka.overridePos.set(m.x + sn * 11, 3.4f, m.z + cs * 11); aussen(h, 4); ka.overrideLook.set(v.x - sn * 3, 2.1f, v.z - cs * 3);
        if (steigt < 1) { if (rauf && steigt > .82f) dunkel = Math.min(1, (steigt - .82f) * 6); return; }
        steigt = -1; p.vel.setZero(); if (rauf) { starten(von, nach); return; }
        ka.override = false; GameScreen.current.hud.hideHud = false; o = aussen(h, 9.4f); p.pos.set(o.x, w.groundHeight(o.x, o.z, 1), o.z); ka.yaw = p.yaw; ka.snapTo(w);
        if (erste) p.health = p.maxHealth; w.toast("Angekommen in " + h.stadt + (erste ? ". Das Fondue war erstaunlich gut." : ". Dein Koffer ist auf Mallorca.") + " Zurück geht es an dieser Treppe oder am gelben Schalter.", 7, GOLD);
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
        if (ende < 0 && (t > zeit[zeit.length - 1] - 1.2f || t > LANDUNG + 3 && Gdx.input.justTouched())) ende = 0; else if (ende < 0 && t > 5 && t < LANDUNG - 1 && Gdx.input.justTouched()) landen();
        if (ende >= 0) { ende += dt * 1.6f; dunkel = Math.min(1, ende); if (ende > 1.15f) schluss(); }
    }
    private static final float LANDUNG = 31; private void landen() { t = LANDUNG; dunkel = 1.1f; setzen(0); if (!ch.blockcity.netz.Netz.zusammen()) w.zeitVor(.3f); }
    /** Sitzt im Flugzeug ab i, die Landung beginnt gerade. */
    public void ankunft(int i) { starten(hafen[i], hafen[1 - i]); landen(); }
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
        einsteigen(nach, null, false);
        AudioSystem.play(w, "gong", .8f);
    }

    @Override public void draw(GameWorld world, Hud hud) {
        float W = hud.W(), H = hud.H();
        if (jet == null && steigt < 0 && hinweis != null && !hud.hideHud && !w.paused && !ch.blockcity.activities.PhoneHud.istOffen()) { float s = hud.scale, tw = hud.textWidth(hinweis, .9f) + 16 * s, ty = H * (w.player.vehicle != null ? .6f : .69f); hud.box(W / 2 - tw / 2, ty - 13 * s, tw, 18 * s, .95f, .76f, .1f, .95f); hud.drawText(hinweis, W / 2, ty, .9f, DUNKELBLAU, 1); }
        if (steigt >= 0) { float s = hud.scale; hud.begin(); hud.drawText(rauf ? "EINSTEIGEN NACH " + nach.kurz : "WILLKOMMEN IN " + hier.kurz, W / 2, H * .9f, 1.3f, GOLD, 1); }
        if (jet == null && dunkel <= 0) return;
        if (jet != null) {
            float b0 = H * .09f; hud.batch.begin(); hud.batch.setColor(0, 0, 0, .9f); hud.batch.draw(hud.pf.weiss(), 0, 0, W, b0); hud.batch.draw(hud.pf.weiss(), 0, H - b0, W, b0); hud.batch.setColor(1, 1, 1, 1); hud.batch.end();
            boolean lief = hud.batch.isDrawing(); if (!lief) hud.batch.begin();
            hud.drawText("BC " + (von == hafen[0] ? "101" : "102") + "   " + von.kurz + " - " + nach.kurz, W * .04f, H - b0 * .28f, .9f, Color.WHITE, 0);
            hud.drawText(MathUtils.round(Math.max(0, jet.pos.y - Airplane.LINIE.gear) * 45) + " M   " + Math.round(Math.min(870, jet.speed * 3.6f)) + " KM/H", W * .96f, H - b0 * .28f, .9f, GOLD, 2);
            String s = t < 2 ? "BITTE ANSCHNALLEN" : t < 9 ? "START" : t < 14 ? "BITTE NICHT AUF DEM FLÜGEL SITZEN" : t < 20 ? "LINKS SEHEN SIE DIE ALPEN. RECHTS AUCH." : t < 28 ? "TOMATENSAFT ODER KRÄUTERLIMO?" : t < 37 ? "WIR LANDEN" : "BITTE SITZEN BLEIBEN. NIEMAND BLEIBT SITZEN.";
            hud.drawText(s, W * .04f, b0 * .7f, .8f, Color.LIGHT_GRAY, 0);
            if (t > 5 && t < LANDUNG - 1 || t > LANDUNG + 3) hud.drawText(t > LANDUNG ? "TIPPEN: AUSSTEIGEN" : "TIPPEN: ZUR LANDUNG", W * .96f, b0 * .7f, .85f, GOLD, 2);
            if (!lief) hud.batch.end();
            // Streckenbalken: wo bin ich gerade?
            float g = MathUtils.clamp(t / zeit[zeit.length - 1], 0, 1), bw = W * .4f, bx = W / 2 - bw / 2, by = b0 + H * .05f, d = H * .008f, k = H * .018f; hud.box(bx, by - d / 2, bw, d, .25f, .3f, .38f, .9f); hud.box(bx, by - d / 2, bw * g, d, 1, .85f, .3f, 1); hud.box(bx - k / 2, by - k / 2, k, k, 1, .85f, .3f, 1); hud.box(bx + bw - k / 2, by - k / 2, k, k, 1, 1, 1, 1); hud.box(bx + bw * g - k, by - k * .3f, k * 2, k * .6f, 1, 1, 1, 1); hud.box(bx + bw * g - k * .3f, by - k, k * .6f, k * 2, 1, 1, 1, 1);
            hud.drawText(von.kurz, bx - k, by + hud.textHeight(.8f) / 2, .8f, Color.WHITE, 2); hud.drawText(nach.kurz, bx + bw + k, by + hud.textHeight(.8f) / 2, .8f, Color.WHITE, 0);
        }
        if (dunkel > 0) { hud.batch.begin(); hud.batch.setColor(0, 0, 0, Math.min(1, dunkel)); hud.batch.draw(hud.pf.weiss(), 0, 0, W, H); hud.batch.setColor(1, 1, 1, 1); hud.batch.end(); }
    }
    // ---------------------------------------------------------------- Schalter, Treppe, Jet und gelbe Linie
    private void belebe(Hafen h, boolean ja) {
        if (!ja) { if (h.leute.size > 0) { for (Statist s : h.leute) s.removed = true; h.leute.clear(); } return; } if (h.leute.size > 0) return; float b = h.blick; String zu = h == hafen[0] ? "Westfeld" : "Block City", id = h == hafen[0] ? "a" : "b"; float r = b > 0 ? MathUtils.PI : 0;
        neu(h, id + "Rita", 0xf0b820, 0x1c2a48, 0xf0c8a0, 0x6a3420, HumanLook.DUTT, false, true, -1.6f, 1.4f, r, Statist.BEDIENT).sagt("Nach " + zu + "? Hier sind Sie richtig.", "Ticket kaufen, Treppe hoch, fertig.", "Fensterplatz? Alle sitzen am Fenster. Es sind nur Fenster."); neu(h, id + "Marco", 0xf0b820, 0x1c2a48, 0xc89068, 0x181412, HumanLook.SHORT, false, false, 1.8f, 1.4f, r, Statist.BEDIENT).sagt("Der Flug geht, wenn Sie da sind.", "Bitte keine Raketenwerfer ins Handgepäck.");
        neu(h, id + "Oma", 0x9a5a8a, 0x4a4050, 0xf0c8a0, 0xe0e0e4, HumanLook.DUTT, true, true, 6.4f, .9f, r, Statist.SITZT).sagt("Ich fliege nur wegen dem Tomatensaft."); neu(h, id + "Tourist", 0x40a070, 0xc8b080, 0xe8b890, 0xb87030, HumanLook.CAP, false, false, 8, .9f, r, Statist.SITZT).sagt("Folge einfach der gelben Linie!");
        Vector3 q = aussen(h, 8.6f); Statist s = new Statist(w, "lf_" + id + "Steward", 0x1c2a48, 0x1c2a48, 0xf0c8a0, 0x2a1c14, HumanLook.SHORT, false, false, false, q.x + MathUtils.sin(h.yaw) * 2, 0, q.z + MathUtils.cos(h.yaw) * 2, MathUtils.atan2(h.stand.x - q.x, h.stand.z - q.z), Statist.STEHT); s.sagt("Einsteigen bitte! Tickets gibt es auch direkt bei mir."); w.npcs.add(s); h.leute.add(s);
    }
    private Statist neu(Hafen h, String n, int hemd, int hose, int haut, int haar, int art, boolean brille, boolean frau, float dx, float dz, float yaw, int was) { Statist s = new Statist(w, "lf_" + n, hemd, hose, haut, haar, art, false, brille, frau, h.stand.x + dx, was == Statist.SITZT ? .1f : .05f, h.stand.z + dz * h.blick, yaw, was); w.npcs.add(s); h.leute.add(s); return s; }
    private void bauen(Hafen h) {
        AircraftModels.registerAll(w.models); Hafen z = h == hafen[0] ? hafen[1] : hafen[0]; Bau b = new Bau(), g = new Bau(); Lichter l = new Lichter(); int gelb = 0xf2c018, blau = 0x182848, weiss = 0xf2f4f6, stahl = 0xa8b0b8;
        // Halle, vorne ist kleineres z
        b.q(0xd4d8dc, 0, .03f, -1, 23, .05f, 10).q(blau, 0, 2.5f, 3, 21.2f, 5, .3f).q(weiss, 0, 5.2f, -.6f, 23, .4f, 9).q(gelb, 0, 5.2f, -5.15f, 23.1f, .5f, .14f); for (int s = -1; s <= 1; s += 2) { b.q(stahl, s * 10.4f, 2.5f, -3.4f, .35f, 5, .35f); g.q(0xa8d8f0, s * 10.6f, 2.5f, 0, .1f, 4.6f, 5.8f); }
        b.q(gelb, 0, .5f, 0, 8, 1, .9f).q(weiss, 0, 1.04f, 0, 8.3f, .1f, 1.2f).q(blau, 0, .5f, -.47f, 7.6f, .7f, .06f); for (int s = -1; s <= 1; s += 2) b.q(0x20262e, s * 1.7f, 1.35f, .1f, .7f, .5f, .08f); l.tafel("TICKETS", 0, .3f, -.52f, .085f, 0xffffff);
        // Grosses Schild auf dem Dach, von beiden Seiten lesbar
        l.q(gelb, 0, 7.3f, -4.4f, 19, 3.6f, .5f); for (int s = -1; s <= 1; s += 2) b.q(stahl, s * 7, 5.7f, -4.4f, .3f, 1, .3f); l.tafel("ABFLUG", 2.2f, 7.2f, -4.68f, .3f, 0x101c3a); l.tafel("NACH " + z.kurz, 0, 5.95f, -4.68f, .15f, 0x101c3a); flugzeug(l.von(blau), blau, -6.6f, 8, -4.7f, .9f);
        // Abflugtafel, Bänke, Koffer
        b.q(0x101418, -7, 3.1f, 2.7f, 6, 2.6f, .2f); l.tafel("ABFLUG", -7, 3.8f, 2.55f, .1f, 0xffffff); l.tafel(z.kurz, -7, 3, 2.55f, .085f, 0xffd040); l.tafel("JETZT", -7, 2.2f, 2.55f, .1f, 0x40ff80); b.q(0x34508a, 7.2f, .45f, 1.1f, 4.4f, .1f, .6f).q(0x34508a, 7.2f, .85f, 1.42f, 4.4f, .7f, .08f).q(stahl, 5.4f, .22f, 1.1f, .1f, .44f, .5f).q(stahl, 9, .22f, 1.1f, .1f, .44f, .5f); int[] kf = {0xc04030, 0x3080a0, 0x50a050, 0xe08030}; for (int i = 0; i < 4; i++) b.q(kf[i], 5.2f + i * 1.3f, .4f + i % 2 * .1f, -1.3f + i % 3 * .3f, .55f, .7f + i % 2 * .2f, .32f).q(0x20242a, 5.2f + i * 1.3f, .85f + i % 2 * .2f, -1.3f + i % 3 * .3f, .2f, .14f, .06f);
        h.bau = new ModelInstance(b.modell(Bau.glatt())); h.glas = new ModelInstance(g.modell(Bau.glas(.35f))); h.licht.addAll(l.fertig()); float dreh = h.blick > 0 ? 0 : 180; h.bau.transform.setToTranslation(h.stand).rotate(Vector3.Y, dreh); h.glas.transform.set(h.bau.transform); for (ModelInstance m : h.licht) m.transform.set(h.bau.transform);
        // Gelbe Linie auf dem Boden mit Pfeilen und die Treppe
        Bau s = new Bau(); for (int i = 0; i + 3 < h.linie.length; i += 2) { float ax = h.linie[i], az = h.linie[i + 1], dx = h.linie[i + 2] - ax, dz = h.linie[i + 3] - az, q = (float) Math.sqrt(dx * dx + dz * dz); dx /= q; dz /= q; for (float m = 0; m < q; m += 2.4f) { float px = ax + dx * m, pz = az + dz * m, ex = px + dx * 1.1f, ez = pz + dz * 1.1f; s.farbe(gelb).dreieck(px - dz * .55f, .13f, pz + dx * .55f, ex + dx * .7f, .13f, ez + dz * .7f, px + dz * .55f, .13f, pz - dx * .55f).dreieck(px + dz * .55f, .13f, pz - dx * .55f, ex + dx * .7f, .13f, ez + dz * .7f, px - dz * .55f, .13f, pz + dx * .55f); } }
        float sn = MathUtils.sin(h.yaw), cs = MathUtils.cos(h.yaw); boolean quer = Math.abs(cs) > .5f; for (int i = 0; i < 9; i++) { Vector3 o = aussen(h, 2.5f + i * .6f); float hoch = 2.35f * (1 - i / 9f); s.q(i % 2 == 0 ? weiss : stahl, o.x, hoch / 2, o.z, quer ? .62f : 1.7f, hoch, quer ? 1.7f : .62f); for (int k = -1; k <= 1; k += 2) s.q(gelb, o.x + sn * .85f * k, hoch + .95f, o.z + cs * .85f * k, quer ? .62f : .07f, .08f, quer ? .07f : .62f).q(stahl, o.x + sn * .85f * k, hoch + .45f, o.z + cs * .85f * k, .06f, .95f, .06f); }
        h.treppe = new ModelInstance(s.modell(Bau.glatt())); h.wartet = new ModelInstance(w.models.get("ac_linie")); h.wartet.transform.setToTranslation(h.jet.x, Airplane.LINIE.gear, h.jet.z).rotateRad(Vector3.Y, h.yaw);
        Bau k = new Bau(); k.q(0xffd830, 0, 34, 0, 1.4f, 50, 1.4f); h.strahl = new ModelInstance(k.modell(Bau.glas(.4f))); h.strahl.transform.setToTranslation(h.stand.x, 0, h.stand.z);
    }
    private static void flugzeug(Bau b, int f, float x, float y, float z, float g) { b.q(f, x, y, z, .34f * g, 2.4f * g, .08f).q(f, x, y + .1f * g, z, 2.6f * g, .36f * g, .08f).q(f, x, y - .95f * g, z, 1.1f * g, .24f * g, .08f); }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) {
        if (w.city.fremd != null) return; for (Hafen h : hafen) { if (h == null) continue; float d = ctx.cam.position.dst2(h.stand), weit = ctx.viewDistance + 60; if (d > weit * weit) continue; if (h.bau == null) bauen(h);
            ctx.batch.render(h.bau, ctx.env); ctx.batch.render(h.treppe, ctx.env); if (jet == null || t > 6 && h != nach) ctx.batch.render(h.wartet, ctx.env); for (ModelInstance m : h.licht) ctx.batch.render(m, ctx.env); ctx.batch.render(h.glas, ctx.env); if (jet == null && steigt < 0 && h.stand.dst2(w.player.pos) > 30 * 30) ctx.batch.render(h.strahl, ctx.env); }
    }
}
