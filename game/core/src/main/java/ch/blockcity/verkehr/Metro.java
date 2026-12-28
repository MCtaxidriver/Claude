package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Player;
import ch.blockcity.input.TouchControls;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.weltraum.Fremdwelt;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Die Metro: Ring mit acht Stationen unter Block City. Oben stehen Eingänge, unten ein eigener Ort östlich der Karte, in dem alle Stationen in einer
 * Reihe liegen. Hinter der letzten kommt im dunklen Tunnel wieder die erste. Alle Mitspieler sehen dieselben Züge. Wer flüchtet, verliert unten seine Sterne.
 */
public final class Metro implements GameSystem, Hud.Overlay {
    public static final String[] NAME = {"BAHNHOF OST", "KUPFERGASSE", "NORDRING", "PARKTOR", "WESTEND", "ZOLLHAUS", "SÜDPLATZ", "HAUPTBAHNHOF"};
    public static final float[][] EIN = {{2692, 1728}, {2452, 1536}, {2116, 1328}, {1540, 1616}, {1316, 1968}, {1524, 2464}, {2036, 2928}, {2596, 2768}};
    private static final int[] FARBE = {0x2a88c8, 0xc87038, 0x4a9a58, 0x8ab030, 0x9a50b0, 0xc83848, 0xe0a020, 0x30a8a0}; private static final int N = 8, ZUEGE = 4; private static final float L = 240, HALT = 10, FAHRT = 14, T = HALT + FAHRT, RUNDE = N * T, GZ = 7.6f, WL = 17.4f;
    private static final Color GOLD = new Color(1, .85f, .3f, 1), BLAU = new Color(.55f, .9f, 1, 1), ROT = new Color(1, .5f, .4f, 1), GRUEN = new Color(.45f, 1, .6f, 1);
    private final GameWorld w; private final Welt welt = new Welt(); private final Vector3 v = new Vector3(); private final Environment licht = new Environment(), reklame = new Environment();
    private float dunkel, sprung; private Runnable nachher; private int zug = -1, richtung, sicht; private float blick, neig, flucht, zeit; private int tag = -1, letzter = -1, fahrten; private boolean gehalten, gespendet;
    private final Array<Statist> leute = new Array<>(), gaeste = new Array<>(); private int belebt = -1;
    private ModelInstance[] halle = new ModelInstance[N], eingang = new ModelInstance[N]; private Array<ModelInstance>[] schein; private Array<ModelInstance>[] obenLicht; private ModelInstance rohr, wagen, tueren, tueren2, fenster, kopf; private Array<ModelInstance> rohrL, wagenL; private TouchControls.TouchButton bSicht;

    public static Metro get(GameWorld w) { return w.system(Metro.class); }
    public Metro(GameWorld w) { this.w = w; licht.set(new ColorAttribute(ColorAttribute.AmbientLight, .62f, .62f, .66f, 1)); licht.set(new ColorAttribute(ColorAttribute.Fog, .02f, .02f, .03f, 1)); licht.add(new DirectionalLight().set(.38f, .38f, .36f, .2f, -1, .35f)); }
    @Override public boolean auchImAll() { return true; }
    public boolean unten() { return w.city.fremd == welt; }
    public int billett() { return tag == heute() ? 0 : 8; }
    public float bald(int i) { return Math.min(wann(0, i), wann(1, i)); }
    @Override public boolean zeigtImAll() { return true; }
    public boolean faehrt() { return unten() && zug >= 0; }
    /** Rückt einen Eingang so nahe wie möglich an den Bahnhof, ohne etwas zu berühren. */
    private void zum(float[] q, Vector3 b) { for (int r = 12; r < 90; r += 2) for (int k = 0; k < 24; k++) { float a = k * MathUtils.PI2 / 24, x = Math.round(b.x + MathUtils.sin(a) * r), z = Math.round(b.z + MathUtils.cos(a) * r); if (w.city.plaetze.stoert(ch.blockcity.city.Plaetze.platz("", x, z, 0, .4f, 1.6f, 4.6f, 7), null) != null) continue; q[0] = x; q[1] = z; return; } }
    /** Eingänge fest in die Stadt stellen. */
    public void aufstellen() { Bahn ba = Bahn.get(w); zum(EIN[0], ba.halt("BLOCK CITY OST").tief); zum(EIN[7], ba.halt("BLOCK CITY HB").tief); zum(EIN[2], new Vector3(2116, 0, 1400)); zum(EIN[4], new Vector3(1360, 0, 1990)); zum(EIN[6], new Vector3(2030, 0, 2850)); // die übrigen gleich neben ihre Bushaltestelle
         for (float[] q : EIN) { float x = q[0], z = q[1], y = w.city.boden(x, z); w.city.plaetze.roden(x, z, 8, 12); if (System.getenv("BLOCKCITY_SCENARIO") != null) { String s = w.city.plaetze.stoert(ch.blockcity.city.Plaetze.platz("", x, z, 0, .4f, 0, 3.8f, 4.8f), null); if (s != null) System.out.println("[PLATZ] Metro " + x + "," + z + " auf " + s); } w.city.fest(x - 3.2f, y - 1, z - 4.4f, x - 2.6f, y + 1.3f, z + 4.4f); w.city.fest(x + 2.6f, y - 1, z - 4.4f, x + 3.2f, y + 1.3f, z + 4.4f); w.city.fest(x - 3.2f, y - 1, z - 4.4f, x + 3.2f, y + 1.3f, z - 3.8f); w.city.fest(x + 3.4f, y - 1, z + 4.3f, x + 3.9f, y + 6, z + 4.8f); w.city.plaetze.reserviere(ch.blockcity.city.Plaetze.platz("Metro", x, z, 0, .4f, 1.6f, 4, 6.2f)); } }

    /** Alle Stationen in einer Reihe. */
    private final class Welt extends Fremdwelt {
        Welt() { super(CityMap.WORLD_SIZE + 1500, 13000); for (int i = 0; i < N; i++) { float o = i * L; for (int s = -1; s <= 1; s += 2) { fest(o, 2.2f, s * 10.5f, 72, 7, .6f); fest(o + s * 33.4f, 2.2f, 0, 3.4f, 7, 10.6f); fest(o + s * 20, 2.6f, 0, 1.2f, 5.2f, 1.2f); fest(o + s * 8, 2.6f, 0, 1.2f, 5.2f, 1.2f); } fest(o, 5.9f, 0, 72, .6f, 21); fest(o - 14, .6f, 0, 3, 1.2f, 1.1f); fest(o + 14, .6f, 0, 3, 1.2f, 1.1f); fest(o, 1.3f, 0, 4.4f, 2.6f, 2.6f); } }
        @Override public boolean eigen() { return true; }
        @Override public float boden(float x, float z) { return Math.abs(z - mz) < 5.2f ? 0 : -1.2f; }
        @Override public float schwerkraft() { return 25; }
        @Override protected boolean rand(Vector3 p) { if (zug >= 0) return false; int i = MathUtils.clamp(Math.round((p.x - mx) / L), 0, N - 1); p.x = MathUtils.clamp(p.x, mx + i * L - 31, mx + i * L + 31); p.z = MathUtils.clamp(p.z, mz - 4.8f, mz + 4.8f); return false; }
        @Override public void aufwachen(Vector3 aus) { aus.set(mx + station() * L + 4, 0, mz + 2); }
        @Override public void update(GameWorld g, float dt) { }
        @Override public void render(GameWorld g, RenderContext c) { }
        @Override public void szene(GameWorld g, ModelBatch b, RenderContext c) { Gdx.gl.glClearColor(.02f, .02f, .03f, 1); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_STENCIL_BUFFER_BIT); c.cam = g.camera.cam; c.env = licht; c.viewDistance = 190; c.cam.near = .15f; c.cam.far = 260; c.cam.update(); b.begin(c.cam); zeichnen(c); }
    }
    private int heute() { var a = ch.blockcity.activities.Activities.get(w); return a == null ? 0 : a.spieltag; }
    int station() { return Math.floorMod(Math.round((w.player.pos.x - welt.mx) / L), N); }

    // ---------------------------------------------------------------- Fahrplan
    private static double vor; private static double jetzt() { return (System.currentTimeMillis() / 1000.0 + vor) % RUNDE; }
    /** Weg des Zugs k seit Station 0 in Stationen, bei Richtung 1 rückwärts. */
    private static float lage(int d, int k) { float t = (float) ((jetzt() + k * RUNDE / ZUEGE + d * T / 2) % RUNDE); int i = (int) (t / T); float r = t - i * T - HALT, e = r <= 0 ? 0 : sanft(r / FAHRT), q = i + e; return d == 0 ? q : (N - q) % N; }
    private static float sanft(float f) { f = MathUtils.clamp(f, 0, 1); return f < .25f ? f * f * 2.6667f : f > .75f ? 1 - (1 - f) * (1 - f) * 2.6667f : .16667f + (f - .25f) * 1.3333f; }
    private static float seit(int d, int k) { float t = (float) ((jetzt() + k * RUNDE / ZUEGE + d * T / 2) % RUNDE); return t % T; }
    private static boolean steht(int d, int k) { return seit(d, k) < HALT; }
    private static int halt(int d, int k) { return Math.round(lage(d, k)) % N; }
    /** Sekunden bis zum nächsten Zug in Richtung d an Station i. */
    private static float wann(int d, int i) { float b = 999; for (int k = 0; k < ZUEGE; k++) { float t = (float) ((jetzt() + k * RUNDE / ZUEGE + d * T / 2) % RUNDE), z = (d == 0 ? i : (N - i) % N) * T, r = z - t; if (r < -HALT + 1.5f) r += RUNDE; b = Math.min(b, Math.max(0, r)); } return b; }
    /** Mitte des Zugs in Weltkoordinaten, so nahe wie möglich bei x. */
    private float zugX(int d, int k, float x) { float q = welt.mx + lage(d, k) * L; while (q - x > N * L / 2) q -= N * L; while (x - q > N * L / 2) q += N * L; return q; }
    private static float gz(int d) { return d == 0 ? GZ : -GZ; }

    // ---------------------------------------------------------------- Ablauf
    private void blende(Runnable r) { if (sprung != 0) return; nachher = r; dunkel = 0; sprung = 1; }
    public void hinab(int i) { blende(() -> { w.city.fremd = welt; zug = -1; w.player.pos.set(welt.mx + i * L + 22.4f, 0, welt.mz + 2.4f); w.player.vel.setZero(); w.player.yaw = w.camera.yaw = -MathUtils.HALF_PI; w.camera.pitch = .12f; w.player.onGround = true; w.camera.snapTo(w); AudioSystem.play(w, "lift_gong", .6f); if (fahrten == 0) w.toast("Metro Ring: alle 48 Sekunden ein Zug, in beide Richtungen. Billett am Automaten.", 6, BLAU); }); }
    /** Teil einer geplanten Reise: Ich sitze gleich im Zug und steige am Ziel von selbst aus. Allein kommt der Zug sofort. */
    private int bis = -1; public void reise(int von, int nach) { blende(() -> {
        w.city.fremd = welt; bis = nach; int d = Math.floorMod(nach - von, N) <= N / 2 ? 0 : 1, k = 0; float b = 999; for (int q = 0; q < ZUEGE; q++) { float t = (float) ((jetzt() + q * RUNDE / ZUEGE + d * T / 2) % RUNDE), r = (d == 0 ? von : (N - von) % N) * T - t; if (r < -HALT + 1.5f) r += RUNDE; if (r < b) { b = r; k = q; } }
        if (ch.blockcity.netz.Netz.zusammen()) vor = 0; else if (b + HALT - 3 > 0) vor = (vor + b + HALT - 3) % RUNDE; tag = heute(); w.player.pos.set(welt.mx + von * L, 0, welt.mz); w.player.onGround = true; einsteigen(d, k); dauer = 0; w.camera.snapTo(w); }); }
    /** Sitzt im Zug kurz vor der Station nach. Zusammen geht das nicht, dort gilt für alle die gleiche Uhr. */
    boolean ankunft(int nach) { if (ch.blockcity.netz.Netz.zusammen()) return false; w.city.fremd = welt; tag = heute(); bis = nach; vor = (vor + nach * T - 7 - jetzt() + 2 * RUNDE) % RUNDE; w.player.pos.set(welt.mx + nach * L, 0, welt.mz); w.player.onGround = true; einsteigen(0, 0); gehalten = false; sicht = 1; dauer = 99; dunkel = 1; sprung = -1; w.camera.snapTo(w); return true; }
    private float dauer; boolean wechselt() { return sprung != 0; }
    void abbruch() { bis = -1; zug = -1; w.city.fremd = null; w.player.verreist = false; w.camera.override = false; knopf(false); leeren(); nachher = null; sprung = 0; dunkel = 0; }
    private void hinauf(int i) { blende(() -> { w.city.fremd = null; w.player.verreist = false; float x = EIN[i][0], z = EIN[i][1] + 6.4f; w.player.pos.set(x, w.groundHeight(x, z, w.city.boden(x, z) + 1), z); w.player.vel.setZero(); w.player.yaw = w.camera.yaw = 0; w.player.onGround = true; w.camera.snapTo(w); leeren(); }); }
    private void leeren() { for (Statist s : leute) s.removed = true; for (Statist s : gaeste) s.removed = true; leute.clear(); gaeste.clear(); belebt = -1; }
    @Override public void update(GameWorld world, float dt) {
        if (sprung != 0) { dunkel = MathUtils.clamp(dunkel + sprung * dt * 2.2f, 0, 1); if (sprung > 0 && dunkel >= 1) { sprung = -1; Runnable r = nachher; nachher = null; if (r != null) r.run(); } else if (sprung < 0 && dunkel <= 0) sprung = 0; }
        Player p = w.player; if (!unten()) { if (belebt >= 0) leeren(); if (zug >= 0) { zug = -1; p.verreist = false; w.camera.override = false; knopf(false); } if (p.vehicle != null || p.dead || p.verreist || w.city.fremd != null || w.city.keller != null) return; for (int i = 0; i < N; i++) if (Vector3.dst2(p.pos.x, 0, p.pos.z, EIN[i][0], 0, EIN[i][1] + 3.6f) < 3 * 3 && Math.abs(p.pos.y - w.city.boden(EIN[i][0], EIN[i][1])) < 3) { p.claimAction("METRO"); if (w.controls.actionPressed) { w.controls.actionPressed = false; if (ch.blockcity.knast.Gefaengnis.sperre(w) == null) hinab(i); } } return; }
        zeit += dt; if (w.wantedLevel > 0 && !p.dead) { flucht += dt; if (flucht > 11) { flucht = 0; w.wantedLevel--; if (w.wantedLevel == 0) { ch.blockcity.police.WantedSystem.clear(w); w.toast("Hier unten hat dich die Polizei verloren.", 4, GRUEN); Achievements.gib(w, "Untergetaucht"); } } } else flucht = 0;
        beleben(dt); if (zug >= 0) { fahren(dt); return; } if (p.dead || sprung != 0) return; int i = station(); float dx = p.pos.x - welt.mx - i * L, dz = p.pos.z - welt.mz;
        for (int d = 0; d < 2; d++) for (int k = 0; k < ZUEGE; k++) if (steht(d, k) && halt(d, k) == i) { if (seit(d, k) < dt * 1.5f) { AudioSystem.play(w, "lift_tuer", .8f); if (i != letzter) letzter = i; } if (Math.signum(dz) == Math.signum(gz(d)) && Math.abs(dz) > 2.6f && Math.abs(dx) < 27) { p.claimAction("EINSTEIGEN"); if (w.controls.actionPressed && seit(d, k) < HALT - .8f) { w.controls.actionPressed = false; einsteigen(d, k); return; } } }
        float bald = wann(dz >= 0 ? 0 : 1, i); if (bald > 5 && Math.abs(dx) < 23 && !ch.blockcity.netz.Netz.zusammen()) { p.claimAction("ZUG RUFEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; vor = (vor + bald - 2) % RUNDE; AudioSystem.play(w, "lift_gong", .6f); return; } }
        if (Math.abs(dx) > 28.6f) { p.claimAction("NACH OBEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; hinauf(i); } }
        else if (Math.abs(dx) > 23 && Math.abs(dz) < 2.4f && tag != heute()) { p.claimAction("BILLETT"); if (w.controls.actionPressed) { w.controls.actionPressed = false; if (w.spendMoney(8, "Tageskarte Metro")) { tag = heute(); AudioSystem.play(w, "cash", .8f); w.toast("Tageskarte gelöst. Gilt bis Mitternacht.", 3, GRUEN); } } }
        else for (Statist s : leute) if (s.name.equals("musik") && s.pos.dst2(p.pos) < 3 * 3 && Math.abs(dz) < 2.7f) { p.claimAction("SPENDEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; if (w.spendMoney(5, "Strassenmusik")) { AudioSystem.play(w, "jodeln", .9f); w.toast(gespendet ? "Noch einmal fünf? Du bist mein Lieblingsgast." : "Merci! Das nächste Lied ist für dich. Es ist dasselbe.", 3, GOLD); gespendet = true; } } }
    }
    private void einsteigen(int d, int k) { zug = k; richtung = d; gehalten = true; sicht = 0; blick = d == 0 ? MathUtils.HALF_PI : -MathUtils.HALF_PI; neig = .02f; Player p = w.player; p.verreist = true; p.vel.setZero(); knopf(true); fahrten++; if (fahrten == 5) Achievements.gib(w, "Pendler"); if (tag != heute()) w.toast("Ohne Billett? Mutig.", 2.5f, ROT); AudioSystem.play(w, "lift_tuer", .8f); }
    private void knopf(boolean an) { GameScreen g = GameScreen.current; if (g == null) return; if (bSicht == null || g.touch.get("metroSicht") != bSicht) bSicht = g.touch.addButton("metroSicht", "SICHT", -.4f, .16f, .075f, TouchControls.FOOT); bSicht.visible = an; g.touch.fahrt = an; }
    private void fahren(float dt) {
        Player p = w.player; float x = welt.mx + lage(richtung, zug) * L; p.pos.set(x, .02f, welt.mz + gz(richtung)); p.vel.setZero(); p.onGround = true; var c = w.controls; boolean hier = steht(richtung, zug); int i = halt(richtung, zug); if (bSicht != null && bSicht.getippt || c.camPressed) sicht = 1 - sicht;
        if (hier != gehalten) { gehalten = hier; AudioSystem.play(w, hier ? "lift_tuer" : "lift_gong", .7f); if (!hier && tag != heute() && MathUtils.random() < .34f) { int b = Math.min(100, w.money); if (b > 0) w.spendMoney(b, "Schwarzfahren"); w.toast("Billettkontrolle! Das macht hundert Franken. Und einen bösen Blick.", 5, ROT); tag = heute(); } if (!hier) AudioSystem.play(w, "zug_vorbei", .35f); }
        if (bis >= 0) { if (hier && i == bis && sprung == 0) { bis = -1; int z = i; zug = -1; p.verreist = false; w.camera.override = false; knopf(false); p.pos.set(welt.mx + i * L + 22.4f, 0, welt.mz + 2.4f); hinauf(z); return; } if ((dauer += dt) > 6 && dauer < 90) p.claimAction("SCHNELLER"); if (c.actionPressed && dauer > 6 && dauer < 90) { c.actionPressed = false; Netzplan.get(w).ueberspringen(); return; } }
        else p.claimAction(hier ? "AUSSTEIGEN" : "FÄHRT"); if (bis < 0 && c.actionPressed) { c.actionPressed = false; if (hier) { zug = -1; p.verreist = false; w.camera.override = false; knopf(false); p.pos.set(welt.mx + i * L + 2.2f, 0, welt.mz + Math.signum(gz(richtung)) * 4.2f); p.yaw = w.camera.yaw = richtung == 0 ? MathUtils.PI : 0; w.camera.snapTo(w); for (Statist s : gaeste) s.removed = true; gaeste.clear(); return; } }
        blick -= c.lookDX * .006f; neig = MathUtils.clamp(neig + c.lookDY * .004f, -.6f, .5f); var k = w.camera; k.override = true; k.overrideFov = 74; float wackel = hier ? 0 : .012f * MathUtils.sin(zeit * 13) + .008f * MathUtils.sin(zeit * 7.3f);
        if (sicht == 0) { float s = MathUtils.sin(blick), q = MathUtils.cos(blick); k.overridePos.set(p.pos.x - s * 2.2f, 1.75f + wackel, p.pos.z - q * .75f); k.overrideLook.set(k.overridePos.x + s * 10, 1.75f - neig * 10 + wackel, k.overridePos.z + q * 10); } else { float s = richtung == 0 ? 1 : -1; k.overridePos.set(p.pos.x + s * (WL * 1.5f + .9f), 1.7f + wackel, p.pos.z); k.overrideLook.set(p.pos.x + s * 90, 1.1f, p.pos.z); }
    }
    private void beleben(float dt) {
        int i = station(); if (i != belebt) { for (Statist s : leute) s.removed = true; leute.clear(); belebt = i; java.util.Random z = new java.util.Random(i * 31 + heute()); String[] sp = {"Der Zug kommt gleich. Sagt er seit Dienstag.", "Hier unten gibt es keinen Regen. Nur Tropfen.", "Bitte rechts stehen, links gehen, in der Mitte staunen.", "Ich fahre im Kreis. Aus Überzeugung.", "Mein Hund hat ein Halbtax.", "Pünktlich! Ich bin gerührt."};
            for (int k = 0; k < 6; k++) neu(leute, k == 0 ? "musik" : "gast", z, welt.mx + i * L + (k == 0 ? 3.6f : -24 + k * 8.6f + z.nextFloat() * 3), welt.mz + (k == 0 ? 0 : (k % 2 == 0 ? 1 : -1) * (2.4f + z.nextFloat())), k == 0 ? MathUtils.HALF_PI : k % 2 == 0 ? 0 : MathUtils.PI, k == 0 ? Statist.TANZT : Statist.STEHT).sagt(k == 0 ? "Ich spiele nur drei Lieder. Aber lang." : sp[z.nextInt(sp.length)]); }
        if (zug >= 0 && gaeste.size == 0) { java.util.Random z = new java.util.Random(zug * 7 + richtung); for (int k = 0; k < 5; k++) neu(gaeste, "fahrgast", z, w.player.pos.x, w.player.pos.z, k % 2 == 0 ? MathUtils.PI : 0, Statist.SITZT); }
        for (Statist s : leute) s.lauf(w, dt); if (zug >= 0) { float x = welt.mx + lage(richtung, zug) * L; for (int k = 0; k < gaeste.size; k++) { Statist s = gaeste.get(k); s.lauf(w, dt); s.pos.set(x + new float[]{-5.6f, -4.4f, 5.3f, 6.2f, 1.2f}[k], .02f, welt.mz + gz(richtung) + (k % 2 == 0 ? 1 : -1) * .98f); s.vel.setZero(); } }
    }
    private Statist neu(Array<Statist> wo, String n, java.util.Random z, float x, float zz, float yaw, int art) { int[] hemd = {0x3a5a8a, 0x8a3a4a, 0x4a7a5a, 0xc89a40, 0x6a5a8a, 0x2a3038, 0xd8d0c0}; Statist s = new Statist(w, n, hemd[z.nextInt(7)], hemd[z.nextInt(6)], new int[]{0xf0c8a0, 0x8a5a3c, 0xd8a880}[z.nextInt(3)], new int[]{0x2a1c14, 0x9a6a3a, 0x8a8a88, 0xd8b060}[z.nextInt(4)], new int[]{HumanLook.CAP, HumanLook.BUZZ, HumanLook.BALD}[z.nextInt(3)], z.nextInt(3) == 0, z.nextInt(3) == 0, z.nextBoolean(), x, 0, zz, yaw, art); s.ruhe = 0; w.npcs.add(s); wo.add(s); return s; }

    // ---------------------------------------------------------------- Bild
    @SuppressWarnings("unchecked") private void bauenUnten() {
        schein = new Array[N]; Bau b = new Bau(); int grau = 0xb8bcc0, dunkel = 0x3a3e46, hell = 0xe4e6e2;
        for (int i = 0; i < N; i++) { int f = FARBE[i], f2 = Bau.heller(f, .7f); Lichter l = new Lichter(); b.q(0x8a8e94, 0, -.3f, 0, 64, .6f, 10.4f); for (int k = -16; k < 16; k++) for (int m = -2; m <= 2; m++) b.q((k + m & 1) == 0 ? 0xc8c8c4 : 0xb8b8b4, k * 2 + 1, .01f, m * 1.86f, 1.96f, .02f, 1.82f); for (int s = -1; s <= 1; s += 2) { b.q(0xf0d020, 0, .03f, s * 4.6f, 64, .03f, .22f).q(hell, 0, .02f, s * 5.05f, 64, .06f, .3f).q(0x2a2826, 0, -1.3f, s * GZ, 72, .2f, 5).q(0x6a6a70, 0, -1.12f, s * (GZ - .72f), 72, .16f, .1f).q(0x6a6a70, 0, -1.12f, s * (GZ + .72f), 72, .16f, .1f); for (int k = -23; k <= 23; k++) b.q(0x4a4038, k * 1.5f, -1.18f, s * GZ, .3f, .1f, 2.4f);
                b.q(hell, 0, 2, s * 10.2f, 72, 6.6f, .4f).q(f, 0, 1.2f, s * 9.98f, 72, .5f, .06f).q(f2, 0, 4.4f, s * 9.98f, 72, .24f, .06f); for (int k = -4; k <= 4; k++) { b.q(k % 2 == 0 ? f : f2, k * 8, 2.8f, s * 9.95f, 1, 2.4f, .1f); if (k % 2 != 0) { int[] w3 = {0xe8c040, 0x40a0c0, 0xd05060, 0x60b060}; b.q(0x20242a, k * 8 + 4, 2.7f, s * 9.94f, 4.4f, 2.1f, .1f).q(w3[(k + 9 + i) % 4], k * 8 + 4, 2.7f, s * 9.88f, 4.1f, 1.8f, .06f).q(0xffffff, k * 8 + 3, 2.5f, s * 9.83f, 1, 1, .06f); } }
                for (int k = -1; k <= 1; k++) { b.q(0xf4f6f4, k * 22, 3.8f, s * 9.7f, NAME[i].length() * .68f + .8f, 1.3f, .12f); l.schrift(NAME[i], k * 22, 3.4f, s * 9.7f, .16f, 0x182848); }
                b.q(dunkel, s * 36, 2, 0, 8, 6.6f, 10.2f).q(dunkel, s * 36, 4.6f, 0, 8, 1.8f, 21).q(dunkel, s * 36, 2, 10.1f, 8, 6.6f, .7f).q(dunkel, s * 36, 2, -10.1f, 8, 6.6f, .7f); b.q(0x202428, s * 31.9f, 1.5f, 0, .3f, 3, 5.4f).q(f, s * 31.7f, 3.3f, 0, .2f, .7f, 5.4f); for (int k = 0; k < 6; k++) b.q(Bau.heller(0xa0a4a8, .7f + k * .08f), s * (31.7f - k * .02f), .25f + k * .42f, 0, .1f, .3f, 3.6f); l.q(0x60ff90, s * 31.5f, 3.3f, 0, .06f, .4f, 2.4f);
                b.q(0x2a5a8a, s * 25, .95f, 0, 1.1f, 1.9f, .8f).q(0x9aa4ac, s * 25, .06f, 0, 1.3f, .12f, 1); l.q(0x80e0ff, s * 25, 1.4f, .42f, .7f, .5f, .04f); l.q(0x80e0ff, s * 25, 1.4f, -.42f, .7f, .5f, .04f); b.q(0x8a6440, s * 14, .5f, 0, 3, .12f, 1.1f).q(0x8a6440, s * 14, .95f, 0, 3, .6f, .1f).q(dunkel, s * 12.8f, .25f, 0, .12f, .5f, .9f).q(dunkel, s * 15.2f, .25f, 0, .12f, .5f, .9f); for (int k = 0; k < 2; k++) { float x = s * (8 + k * 12); b.q(hell, x, 2.8f, 0, 1.1f, 5.6f, 1.1f).q(f, x, .5f, 0, 1.2f, 1, 1.2f).q(f, x, 4.6f, 0, 1.24f, .5f, 1.24f); } }
            b.q(f, 0, 1.3f, 0, 4.4f, 2.6f, 2.6f).q(f2, 0, 2.75f, 0, 5, .3f, 3.2f).q(0x20242a, 0, 1.6f, 1.31f, 3.6f, 1.2f, .06f).q(0x20242a, 0, 1.6f, -1.31f, 3.6f, 1.2f, .06f); for (int k = 0; k < 10; k++) b.q(new int[]{0xe84040, 0xf0c040, 0x50b060, 0x4080d0, 0xf0f0e0}[k % 5], -1.5f + k % 5 * .75f, 1.35f, k < 5 ? 1.36f : -1.36f, .4f, .5f, .06f); l.schrift("KIOSK", 0, 2.1f, 1.45f, .1f, 0xffffff); l.schrift("KIOSK", 0, 2.1f, -1.45f, .1f, 0xffffff);
            b.q(0x9a9ea4, 0, 5.75f, 0, 72, .3f, 21); for (int k = -8; k <= 8; k++) b.q(0x7a7e84, k * 4.2f, 5.5f, 0, .3f, .3f, 21); for (int k = -7; k <= 7; k++) for (int s = -1; s <= 1; s += 2) l.q(0xfff8e8, k * 4.2f, 5.42f, s * 3, 2.6f, .1f, .5f); halle[i] = new ModelInstance(b.modell(Bau.matt())); halle[i].transform.setToTranslation(welt.mx + i * L, 0, welt.mz); schein[i] = l.fertig(); for (ModelInstance m : schein[i]) m.transform.set(halle[i].transform); }
        Lichter l = new Lichter(); float len = L - 80; for (int s = -1; s <= 1; s += 2) { float z = s * GZ; for (int k = 0; k < 40; k++) { float x = -len / 2 + (k + .5f) * len / 40; int g = k % 2 == 0 ? 0x4a4c50 : 0x424448; b.q(g, x, 1.3f, z + 2.6f, len / 40, 5.2f, .4f).q(g, x, 1.3f, z - 2.6f, len / 40, 5.2f, .4f).q(Bau.heller(g, .8f), x, 3.9f, z, len / 40, .4f, 5.4f); if (k % 2 == 0) b.q(0x5a5e64, x, 1.3f, z + 2.36f, .5f, 5, .16f).q(0x5a5e64, x, 1.3f, z - 2.36f, .5f, 5, .16f).q(0x5a5e64, x, 3.64f, z, .5f, .16f, 5); if (k % 3 == 1) { l.q(0xffd890, x, 2.9f, z + 2.3f, 1.1f, .22f, .12f); l.q(0xffd890, x, 2.9f, z - 2.3f, 1.1f, .22f, .12f); } }
            b.q(0x2a2826, 0, -1.3f, z, len, .2f, 5).q(0x6a6a70, 0, -1.12f, z - .72f, len, .16f, .1f).q(0x6a6a70, 0, -1.12f, z + .72f, len, .16f, .1f).q(0x1a1a1e, 0, 1.9f, z + 2.3f, len, .12f, .12f).q(0x8a3030, 0, 1.6f, z + 2.3f, len, .1f, .1f).q(0x1a1a1e, 0, 1.9f, z - 2.3f, len, .12f, .12f); for (int k = 0; k < 100; k++) b.q(0x4a4038, -len / 2 + k * 1.6f, -1.18f, z, .3f, .1f, 2.4f); b.q(0x1a1c20, s * (len / 2 - 6), 2.4f, z + 2.2f, .3f, 1, .4f); l.q(0x40ff60, s * (len / 2 - 6) - .18f, 2.1f, z + 2.2f, .06f, .3f, .26f); } rohr = new ModelInstance(b.modell(Bau.matt())); rohrL = l.fertig();
        int sil = 0xd8dce0, vio = 0x7a3ab0, sitz = 0x3a5a9a; l = new Lichter(); Bau g = new Bau(), t = new Bau(), t2 = new Bau(); float h = WL / 2 - .15f; b.q(0x4a4e56, 0, -.12f, 0, h * 2, .24f, 2.7f).q(0x5a5e66, 0, .015f, 0, h * 2 - .2f, .03f, 2.5f).q(sil, 0, 2.62f, 0, h * 2, .18f, 2.7f).q(0x8a8e94, 0, 2.78f, 0, h * 1.6f, .16f, 1.6f).q(0x202226, 0, -.6f, 0, h * 1.7f, .7f, 2); float[] tz = {-6, 0, 6};
        for (int s = -1; s <= 1; s += 2) { float z = s * 1.32f; for (int k = 0; k < 4; k++) { float x0 = k == 0 ? -h : tz[k - 1] + .8f, x1 = k == 3 ? h : tz[k] - .8f, x = (x0 + x1) / 2, q = x1 - x0; b.q(sil, x, .5f, z, q, 1, .1f).q(vio, x, .85f, z + s * .02f, q, .22f, .1f).q(sil, x, 2.35f, z, q, .4f, .1f).q(sil, x0 + .1f, 1.6f, z, .2f, 1.2f, .1f).q(sil, x1 - .1f, 1.6f, z, .2f, 1.2f, .1f); g.q(0x506878, x, 1.6f, z, q - .4f, 1.15f, .04f); if (k == 1 || k == 2) { b.q(sitz, x, .46f, s * 1.02f, q - .5f, .12f, .5f).q(sitz, x, .85f, s * 1.24f, q - .5f, .7f, .08f); for (int m = 0; m < 2; m++) b.q(0xe0b020, x - q / 2 + .25f + m * (q - .5f), 1.3f, s * .72f, .06f, 2.6f, .06f); } } for (float x : tz) { b.q(vio, x, 2.42f, z, 1.6f, .3f, .11f); t.q(vio, x - .4f, 1.1f, z, .76f, 2.2f, .08f).q(0x203040, x - .4f, 1.5f, z, .5f, 1, .1f); t2.q(vio, x + .4f, 1.1f, z, .76f, 2.2f, .08f).q(0x203040, x + .4f, 1.5f, z, .5f, 1, .1f); } b.q(0xc8ccd0, 0, 2.1f, s * .5f, h * 1.8f, .05f, .05f); for (int k = -4; k <= 4; k++) if (Math.abs(k) != 1) b.q(0x2a2a2e, k * 1.7f, 1.95f, s * .5f, .03f, .15f, .06f); l.q(0xfffae8, 0, 2.5f, s * .75f, h * 1.8f, .05f, .24f); for (int k = -1; k <= 1; k += 2) b.q(sil, s * h, 1.25f, k * .95f, .1f, 2.6f, .85f).q(sil, s * h, 2.4f, 0, .1f, .4f, 2.7f); }
        wagen = new ModelInstance(b.modell(Bau.matt())); wagenL = l.fertig(); tueren = new ModelInstance(t.modell(Bau.matt())); tueren2 = new ModelInstance(t2.modell(Bau.matt())); fenster = new ModelInstance(g.modell(Bau.glas(.28f))); b.q(vio, .5f, .6f, 0, 1, 1.4f, 2.66f).q(sil, .35f, 2.5f, 0, .8f, .4f, 2.66f).q(sil, .4f, 1.6f, 1.24f, .8f, 1.3f, .16f).q(sil, .4f, 1.6f, -1.24f, .8f, 1.3f, .16f).q(0xfff8d0, 1.02f, .5f, .9f, .06f, .22f, .4f).q(0xfff8d0, 1.02f, .5f, -.9f, .06f, .22f, .4f).q(0x202226, .6f, -.45f, 0, .7f, .7f, 2.3f); kopf = new ModelInstance(b.modell(Bau.matt()));
    }
    private void zeichnen(RenderContext ctx) {
        if (halle[0] == null) bauenUnten(); var b = ctx.batch; Vector3 c = ctx.cam.position; for (int i = -1; i <= N; i++) { int k = Math.floorMod(i, N); float x = welt.mx + i * L; if (Math.abs(x - c.x) < 200) { halle[k].transform.setToTranslation(x, 0, welt.mz); b.render(halle[k], licht); for (ModelInstance m : schein[k]) { m.transform.setToTranslation(x, 0, welt.mz); b.render(m, licht); } b.flush(); } x += L / 2; if (Math.abs(x - c.x) < 260) { rohr.transform.setToTranslation(x, 0, welt.mz); b.render(rohr, licht); for (ModelInstance m : rohrL) { m.transform.set(rohr.transform); b.render(m, licht); } b.flush(); } }
        for (int d = 0; d < 2; d++) for (int k = 0; k < ZUEGE; k++) { float x = zugX(d, k, c.x); if (Math.abs(x - c.x) > 230) continue; float auf = steht(d, k) ? MathUtils.clamp(Math.min(seit(d, k) - .3f, HALT - .5f - seit(d, k)) / .7f, 0, 1) : 0; auf = auf * auf * (3 - 2 * auf) * .72f; float z = welt.mz + gz(d); for (int j = -1; j <= 1; j++) { wagen.transform.setToTranslation(x + j * WL, .02f, z); b.render(wagen, licht); for (ModelInstance m : wagenL) { m.transform.set(wagen.transform); b.render(m, licht); } tueren.transform.set(wagen.transform).translate(-auf, 0, 0); b.render(tueren, licht); tueren2.transform.set(wagen.transform).translate(auf, 0, 0); b.render(tueren2, licht); b.flush(); } for (int s = -1; s <= 1; s += 2) { kopf.transform.setToTranslation(x + s * WL * 1.49f, .02f, z).rotate(Vector3.Y, s > 0 ? 0 : 180); b.render(kopf, licht); b.flush(); } for (int j = -1; j <= 1; j++) { fenster.transform.setToTranslation(x + j * WL, .02f, z); b.render(fenster, licht); b.flush(); } }
    }
    private void bauenOben(int i) {
        Bau b = new Bau(); Lichter l = new Lichter(); int vio = 0x7a3ab0, st = 0xc8ccd0; b.q(0x9a9ea4, 0, .05f, 0, 6.4f, .1f, 8.8f).q(0x0c0e12, 0, .12f, -.2f, 5, .06f, 7.4f); for (int k = 0; k < 9; k++) b.q(Bau.heller(0xb8bcc0, 1 - k * .095f), 0, .17f - k * .004f, 3.2f - k * .72f, 5, .05f, .5f); for (int s = -1; s <= 1; s += 2) b.q(st, s * 2.9f, .6f, 0, .5f, 1.2f, 8.8f).q(vio, s * 2.9f, 1.24f, 0, .56f, .14f, 8.8f).q(0x5a5e66, s * 2.7f, 2.2f, -4, .16f, 3.2f, .16f).q(0x5a5e66, s * 2.7f, 2.2f, 1.6f, .16f, 3.2f, .16f); b.q(st, 0, .6f, -4.1f, 6.2f, 1.2f, .5f).q(vio, 0, 3.9f, -1.2f, 6.6f, .24f, 6.6f).q(vio, 0, 3.6f, 2, 6.6f, 1.3f, .2f).q(0x5a5e66, 3.65f, 2.6f, 4.55f, .2f, 5.2f, .2f).q(vio, 3.65f, 5.6f, 4.55f, 2.6f, 1.5f, .24f); l.schrift("METRO", 0, 3.2f, 2.02f, .17f, 0xffffff); l.schrift("METRO", 3.65f, 5.3f, 4.6f, .12f, 0xffffff); l.q(0xffe8b0, 0, 3.7f, -1, 3, .08f, .6f);
        eingang[i] = ch.blockcity.render.Glanz.draussen(new ModelInstance(b.modell(Bau.matt()))); eingang[i].transform.setToTranslation(EIN[i][0], w.city.boden(EIN[i][0], EIN[i][1]), EIN[i][1]); obenLicht[i] = l.fertig(); for (ModelInstance m : obenLicht[i]) m.transform.set(eingang[i].transform);
    }
    @SuppressWarnings("unchecked") @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.keller != null || w.city.fremd != null && !unten()) return; if (unten()) { if (zug < 0) { float x = welt.mx + station() * L; for (int s = -1; s <= 1; s += 2) MarkerRenderer.get().groundRing(ctx, x + s * 30.4f, .05f, welt.mz, 1.4f, GRUEN); } return; }
        if (obenLicht == null) obenLicht = new Array[N]; for (int i = 0; i < N; i++) { float dx = ctx.cam.position.x - EIN[i][0], dz = ctx.cam.position.z - EIN[i][1]; if (dx * dx + dz * dz > 220 * 220) continue; if (eingang[i] == null) bauenOben(i); ctx.batch.render(eingang[i], ctx.env); for (ModelInstance m : obenLicht[i]) ctx.batch.render(m, ctx.env); }
    }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) {
        float W = hud.W(), H = hud.H(), s = hud.scale; if (unten() && !w.paused && !hud.hideHud) {
            int i = station(); float x0 = W * .3f, x1 = W * .7f, y = H * .845f; hud.box(x0 - 22 * s, y - 24 * s, x1 - x0 + 44 * s, 46 * s, .05f, .07f, .1f, .8f); hud.box(x0, y - 1.5f * s, x1 - x0, 3 * s, .5f, .3f, .7f, 1); for (int k = 0; k < N; k++) { float x = x0 + (x1 - x0) * k / (N - 1), g = k == i ? 11 * s : 7 * s; int f = FARBE[k]; hud.box(x - g / 2, y - g / 2, g, g, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); }
            for (int d = 0; d < 2; d++) for (int k = 0; k < ZUEGE; k++) { float q = lage(d, k); if (q > N - 1) continue; float x = x0 + (x1 - x0) * q / (N - 1); boolean ich = zug == k && richtung == d; hud.box(x - 4 * s, y + (d == 0 ? 6 : -9) * s, 8 * s, 3 * s, 1, ich ? .85f : 1, ich ? .2f : 1, 1); }
            String t; if (zug >= 0) { boolean hier = steht(richtung, zug); int n = hier ? halt(richtung, zug) : richtung == 0 ? ((int) lage(richtung, zug) + 1) % N : (int) lage(richtung, zug) % N; t = hier ? NAME[n] + ": HIER AUSSTEIGEN" : "NÄCHSTER HALT: " + NAME[n]; } else t = NAME[i] + "    RECHTS HERUM " + warte(wann(0, i)) + "    LINKS HERUM " + warte(wann(1, i)); hud.drawText(t, W / 2, y - 12 * s, .6f, GOLD, 1); if (w.wantedLevel > 0) hud.drawText("HIER UNTEN SUCHT DICH NIEMAND", W / 2, H * .74f, .75f, GRUEN, 1);
        }
        if (dunkel > 0) hud.box(0, 0, W, H, 0, 0, 0, dunkel);
    }
    private static String warte(float t) { return t < 1 ? "JETZT" : "IN " + MathUtils.ceil(t) + " S"; }
    /** Nur für Tests: hinab,i / ein,d / aus / oben,i. */
    public String debug(String a, float x) { switch (a) { case "ab" -> hinab((int) x); case "ein" -> { for (int k = 0; k < ZUEGE; k++) if (halt((int) x, k) == station() || k == ZUEGE - 1) { einsteigen((int) x, k); break; } } case "sicht" -> sicht = (int) x; case "blick" -> blick = x; case "oben" -> { hinauf((int) x); } case "vor" -> { w.player.pos.set(EIN[(int) x][0] - 5, w.groundHeight(EIN[(int) x][0] - 5, EIN[(int) x][1] + 13, 40), EIN[(int) x][1] + 13); w.player.yaw = w.camera.yaw = 2.75f; w.camera.snapTo(w); } case "warte" -> w.wantedLevel = (int) x; default -> { } } return String.format("[METRO] %s unten=%b zug=%d station=%d sterne=%d wann %.0f/%.0f", a, unten(), zug, unten() ? station() : -1, w.wantedLevel, wann(0, 0), wann(1, 0)); }
}
