package ch.blockcity.spass;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.TouchControls;
import ch.blockcity.npc.Leib;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;

/**
 * Die letzten zehn Sekunden als Zeitlupe. Ich merke mir fünfzehnmal pro Sekunde, wo jedes Auto und jeder Mensch in der Nähe steht, samt Armen und Beinen.
 * Beim Abspielen steht die Welt still und eine Filmkamera zeigt dieselbe Szene aus drei Blickwinkeln.
 */
public final class Wiederholung implements Hud.Overlay, TouchControls.MenuTouchHandler {
    private static final int BILDER = 150, HOECHSTENS = 90; private static final float TAKT = 1 / 15f, TEMPO = .5f; private static final Color GOLD = new Color(1, .85f, .3f, 1);
    static final class Bild { final Array<ModelInstance> wer = new Array<>(false, HOECHSTENS); final IntArray ab = new IntArray(HOECHSTENS); final FloatArray daten = new FloatArray(4096); final Vector3 ich = new Vector3(); float yaw, tempo, zeit; boolean auto; }
    private final GameScreen gs; private final GameWorld w; private final Bild[] ring = new Bild[BILDER]; private int kopf, voll; private float takt, uhr; private boolean nimmt; private static Wiederholung inst;
    private boolean spielt; private float zeit, dauer, angebot, luft, tipp; private boolean ersatz; private final Vector3 altPos = new Vector3(), altBlick = new Vector3(), kam = new Vector3(), ziel = new Vector3(), v = new Vector3(), v2 = new Vector3(), fest = new Vector3(); private float altFov; private int szene = -1; private TouchControls.TouchButton knopf; private float altLeben = 1;

    public Wiederholung(GameScreen gs) { this.gs = gs; w = gs.world; inst = this; for (int i = 0; i < BILDER; i++) ring[i] = new Bild(); }
    public static Wiederholung get() { return inst; }
    private Clip clip, wartet; private float teilen; private TouchControls.TouchButton teilKnopf; private boolean aufnahme; private final float[] knipsen = new float[4];
    /** Von vorne abspielen und dabei als Video festhalten. Das Tempo ist dann fest, egal wie schnell das Gerät zeichnet. */
    public void filmen() { if (!spielt || aufnahme || Clip.geraet == null) return; try { clip = new Clip("BlockCity-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date()) + ".mp4"); aufnahme = true; zeit = 0; szene = -1; } catch (java.io.IOException | RuntimeException e) { w.toast("CLIP NICHT GESPEICHERT", 3); } }
    public boolean aufnahme() { return aufnahme; }
    /** Nach dem Zeichnen der Welt. */
    public void nachWelt() { if (aufnahme && spielt && clip != null) clip.aufnehmen(gs.hud); }
    public static boolean spielt() { return inst != null && inst.spielt; }
    /** Ein Modell wird freigegeben und darf in keinem Bild mehr vorkommen. */
    public static void vergiss(Model m) { if (inst != null) for (Bild b : inst.ring) for (int i = 0; i < b.wer.size; i++) if (b.wer.get(i) != null && b.wer.get(i).model == m) b.wer.set(i, null); }
    public static void leeren() { if (inst != null) { inst.voll = 0; if (inst.spielt) inst.schliessen(); } }
    public boolean bereit() { return voll > 30; }

    // ---------------------------------------------------------------- Aufnehmen
    /** Vor dem Zeichnen: Wird dieses Bild aufgenommen? */
    public void beginn(float dt) { nimmt = false; if (spielt || w.paused) return; uhr += dt; if ((takt -= dt) > 0) return; takt = Math.max(0, takt + TAKT); Bild b = ring[kopf]; b.wer.clear(); b.ab.clear(); b.daten.clear(); Vehicle f = w.player.vehicle; b.ich.set(f != null ? f.pos : w.player.pos); b.yaw = f != null ? f.yaw : w.player.yaw; b.tempo = f != null ? Math.abs(f.speed) : w.player.vel.len(); b.auto = f != null; b.zeit = uhr; nimmt = true; }
    public void ende() { if (!nimmt) return; nimmt = false; kopf = (kopf + 1) % BILDER; voll = Math.min(BILDER, voll + 1); }
    /** Aus dem Zeichner, für jedes bewegliche Teil. */
    public static void merke(ModelInstance m) { Wiederholung q = inst; if (q == null || !q.nimmt) return; Bild b = q.ring[q.kopf]; if (b.wer.size >= HOECHSTENS) return; m.transform.getTranslation(q.v2); if (q.v2.dst2(b.ich) > 95 * 95) return; int n = m instanceof Leib l ? l.teil.bones.length : zahl(m.nodes); if (n > 80) return; b.wer.add(m); b.ab.add(b.daten.size); schreib(b.daten, m.transform); if (m instanceof Leib l) for (Matrix4 x : l.teil.bones) schreib(b.daten, x); else knoten(m.nodes, b.daten); }
    private static int zahl(Iterable<Node> a) { int n = 0; for (Node k : a) n += 1 + zahl(k.getChildren()); return n; }
    private static void schreib(FloatArray d, Matrix4 m) { float[] q = m.val; for (int s = 0; s < 4; s++) d.add(q[s * 4], q[s * 4 + 1], q[s * 4 + 2]); }
    private static void knoten(Iterable<Node> a, FloatArray d) { for (Node k : a) { schreib(d, k.globalTransform); if (k.hasChildren()) knoten(k.getChildren(), d); } }

    // ---------------------------------------------------------------- Abspielen
    private int lese, lese2; private float misch; private FloatArray da, db;
    private void lies(Matrix4 m) { float[] q = m.val, a = da.items, b = db == null ? null : db.items; for (int s = 0; s < 4; s++) for (int z = 0; z < 3; z++) { float x = a[lese++]; if (b != null) x += (b[lese2++] - x) * misch; q[s * 4 + z] = x; } }
    private void stelle(Iterable<Node> a) { for (Node k : a) { lies(k.globalTransform); if (k.hasChildren()) stelle(k.getChildren()); } }
    private final FloatArray vorher = new FloatArray(1024);
    private Bild bild(int i) { return ring[(kopf - voll + i + BILDER * 2) % BILDER]; }
    /** Zeichnet die Aufnahme an der Stelle, wo der Film gerade ist. Danach stehen alle Teile wieder so wie vorher. */
    public void zeichnen(ModelBatch batch, Environment env) {
        float s = zeit / TAKT; int i = MathUtils.clamp((int) s, 0, voll - 1), j = Math.min(voll - 1, i + 1); Bild a = bild(i), b = bild(j); misch = MathUtils.clamp(s - i, 0, 1);
        for (int k = 0; k < a.wer.size; k++) {
            ModelInstance m = a.wer.get(k); if (m == null) continue; int o = -1; for (int q = 0; q < b.wer.size; q++) { int e = (k + q) % b.wer.size; if (b.wer.get(e) == m) { o = e; break; } } da = a.daten; lese = a.ab.get(k); db = o < 0 ? null : b.daten; lese2 = o < 0 ? 0 : b.ab.get(o); if (db != null) { float x = da.get(lese + 9) - db.get(lese2 + 9), z = da.get(lese + 11) - db.get(lese2 + 11); if (x * x + z * z > 400) db = null; }
            vorher.clear(); schreib(vorher, m.transform); if (m instanceof Leib l) for (Matrix4 x : l.teil.bones) schreib(vorher, x); else knoten(m.nodes, vorher);
            lies(m.transform); if (m instanceof Leib l) for (Matrix4 x : l.teil.bones) lies(x); else stelle(m.nodes); batch.render(m, env); batch.flush();
            da = vorher; db = null; lese = 0; lies(m.transform); if (m instanceof Leib l) for (Matrix4 x : l.teil.bones) lies(x); else stelle(m.nodes);
        }
    }
    public void oeffnen() {
        if (spielt || !bereit() || w.paused || w.player.dead && voll < 60 || w.city.fremd != null || w.city.keller != null) return; spielt = true; w.paused = true; zeit = 0; dauer = (voll - 1) * TAKT; szene = -1; angebot = 0; var c = w.camera; ersatz = c.override; altPos.set(c.overridePos); altBlick.set(c.overrideLook); altFov = c.overrideFov; c.override = true; ch.blockcity.activities.CameraApp.photoMode = true; gs.hud.hideHud = true; gs.touch.menuHandler = this; AudioSystem.play("foto", .6f, .7f); ch.blockcity.missions.Achievements.gib(w, "Nochmal!"); filmen(0);
    }
    public void schliessen() { if (!spielt) return; spielt = false; w.paused = false; if (aufnahme) { aufnahme = false; clip.schluss(); wartet = clip; clip = null; w.toast("CLIP WIRD GEPACKT ...", 4); } var c = w.camera; c.override = ersatz; c.overridePos.set(altPos); c.overrideLook.set(altBlick); c.overrideFov = altFov; ch.blockcity.activities.CameraApp.photoMode = false; gs.hud.hideHud = false; if (gs.touch.menuHandler == this) gs.touch.menuHandler = null; if (!ersatz) c.snapTo(w); }
    private void ort(float t, Vector3 aus) { float s = t / TAKT; int i = MathUtils.clamp((int) s, 0, voll - 1), j = Math.min(voll - 1, i + 1); aus.set(bild(i).ich).lerp(bild(j).ich, MathUtils.clamp(s - i, 0, 1)); }
    /** Drei Einstellungen: tief daneben mitfahren, fest am Rand stehen und nachschwenken, zum Schluss im Kreis von oben. */
    private void filmen(float dt) {
        float teil = zeit / Math.max(.1f, dauer); int s = teil < .36f ? 0 : teil < .7f ? 1 : 2; ort(zeit, ziel); ziel.y += 1.1f; Bild b = bild(MathUtils.clamp((int) (zeit / TAKT), 0, voll - 1)); boolean schnitt = s != szene; if (schnitt) { szene = s; if (s == 1) { ort(Math.min(dauer, zeit + dauer * .2f), fest); int k = MathUtils.clamp((int) ((zeit + dauer * .2f) / TAKT), 0, voll - 1); float g = bild(k).yaw; float seite = 7.5f; v.set(MathUtils.cos(g), 0, -MathUtils.sin(g)); v2.set(fest).add(0, 1.4f, 0); if (w.city.raycastKamera(v2, v, 9) < w.city.raycastKamera(v2, v.scl(-1), 9) - .5f) seite = -seite; fest.add(MathUtils.cos(g) * seite, 0, -MathUtils.sin(g) * seite); fest.y = Math.max(fest.y + .9f, w.city.boden(fest.x, fest.z) + .9f); } }
        float fov; if (s == 0) { float g = b.yaw + 2.5f - teil * 1.6f, r = b.auto ? 6.6f : 3.6f; v.set(ziel.x + MathUtils.sin(g) * r, ziel.y + .1f, ziel.z + MathUtils.cos(g) * r); fov = 52; } else if (s == 1) { v.set(fest); float d = v.dst(ziel); fov = MathUtils.clamp(620 / Math.max(8, d) + 10, 20, 62); } else { float g = teil * 7, r = b.auto ? 11 : 6; v.set(ziel.x + MathUtils.sin(g) * r, ziel.y + (b.auto ? 5.5f : 3), ziel.z + MathUtils.cos(g) * r); fov = 50; }
        // Keine Wand zwischen Kamera und Ziel
        v2.set(v).sub(ziel); float l = v2.len(); v2.scl(1 / Math.max(.01f, l)); float frei = w.city.raycastKamera(ziel, v2, l + .4f) - .4f; if (frei < l) v.set(ziel).mulAdd(v2, Math.max(1.2f, frei)); v.y = Math.max(v.y, w.city.boden(v.x, v.z) + .4f); if (schnitt) kam.set(v); else kam.lerp(v, s == 1 ? 1 : Math.min(1, dt * 7)); var c = w.camera; c.overridePos.set(kam); if (schnitt) c.overrideLook.set(ziel); else c.overrideLook.lerp(ziel, Math.min(1, dt * 9)); c.overrideUp.set(0, 1, 0); c.overrideFov = aufnahme ? Math.min(80, fov * 1.35f) : fov;
    }
    /** Vor dem Welt-Update. Nach einem Sprung, einer Explosion oder einem Unfall biete ich die Wiederholung an. */
    public void update(float dt) {
        if (wartet != null && wartet.meldung() != null) { w.toast(wartet.meldung(), 5, GOLD); if (wartet.galerie) teilen = 14; wartet = null; }
        if (teilen > 0) teilen -= dt; TouchControls tc = gs.touch; if (teilKnopf == null || tc.get("teilen") != teilKnopf) teilKnopf = tc.addButton("teilen", "TEILEN", .5f, .72f, .065f, TouchControls.ALWAYS); teilKnopf.visible = teilen > 0 && !spielt && !w.paused; if (teilKnopf.visible && teilKnopf.getippt) { teilen = 0; Clip.geraet.teilen(); }
        if (aufnahme) dt = 1f / Clip.BPS;
        if (spielt) { if (gs.controls.menuPressed || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.BACK)) { gs.controls.menuPressed = false; schliessen(); return; } gs.controls.mapPressed = gs.controls.actionPressed = false; float t = zeit / Math.max(.1f, dauer); zeit += dt * (aufnahme ? .8f : TEMPO) * (t > .8f ? .8f : 1); if (zeit >= dauer) { schliessen(); return; } filmen(dt); return; }
        if (angebot > 0) angebot -= dt; if (w.player.vehicle instanceof Car c) { if (c.stAir) luft += dt; else { if (luft > .95f) anbieten(); luft = 0; } float l = c.health / Math.max(1, c.maxHealth); if (altLeben - l > .22f && altLeben < 1.01f) anbieten(); altLeben = l; } else { luft = 0; altLeben = 1; } if (w.camera.wackelt() > .62f) anbieten();
        TouchControls t = gs.touch; if (knopf == null || t.get("nochmal") != knopf) knopf = t.addButton("nochmal", "REPLAY", .37f, .775f, .055f, TouchControls.ALWAYS); knopf.visible = angebot > 0 && bereit() && !w.paused && w.city.fremd == null; if (knopf.visible && knopf.getippt) oeffnen();
    }
    private void anbieten() { if (angebot < 6) angebot = 8; }
    @Override public boolean touchDown(float x, float y) { if (aufnahme) return true; if (Clip.geraet != null && x > knipsen[0] && y > knipsen[1] && x < knipsen[0] + knipsen[2] && y < knipsen[1] + knipsen[3]) { AudioSystem.play(w, "click", 1); filmen(); return true; } if (x > gs.hud.W() * .8f && y > gs.hud.H() * .75f || zeit > 1) { AudioSystem.play(w, "click", 1); schliessen(); } return true; }
    @Override public void drag(float x, float y, int finger) { }
    @Override public void up(float x, float y, int finger) { }
    @Override public void draw(GameWorld welt, Hud hud) {
        if (!spielt) return; hud.hideHud = true; gs.touch.menuHandler = this; float W = hud.W(), H = hud.H(), s = hud.scale, b = H * .095f; ch.blockcity.activities.PhoneApp.box(hud, 0, 0, W, b, 0, 0, 0, 1); ch.blockcity.activities.PhoneApp.box(hud, 0, H - b, W, b, 0, 0, 0, 1); hud.batch.begin(); hud.drawText("WIEDERHOLUNG", 18 * s, H - b * .3f, .9f, GOLD, 0); hud.drawText("TIPPEN BEENDET", W - 18 * s, H - b * .34f, .7f, Color.WHITE, 2); hud.batch.end();
        float t = zeit / Math.max(.1f, dauer); ch.blockcity.activities.PhoneApp.box(hud, W * .3f, b * .42f, W * .4f, b * .12f, .3f, .3f, .32f, 1); ch.blockcity.activities.PhoneApp.box(hud, W * .3f, b * .42f, Math.max(b * .12f, W * .4f * t), b * .12f, 1, .8f, .3f, 1);
        if (Clip.geraet != null) { float kb = W * .2f, kh = b * 1.25f, kx = W - kb - 14 * s, ky = b * .2f; knipsen[0] = kx; knipsen[1] = ky; knipsen[2] = kb; knipsen[3] = kh; ch.blockcity.activities.PhoneApp.box(hud, kx, ky, kb, kh, aufnahme ? .6f : .75f, aufnahme ? .15f : .2f, aufnahme ? .15f : .3f, 1); hud.drawText(aufnahme ? "CLIP " + Math.round(t * 100) + " %" : "ALS CLIP TEILEN", kx + kb / 2, ky + kh / 2 + hud.textHeight(.8f) / 2, .8f, Color.WHITE, 1); }
    }
    /** Nur für Tests. */
    public String debug(String a) { if (a.equals("an")) oeffnen(); else if (a.equals("aus")) schliessen(); else if (a.equals("biete")) anbieten(); else if (a.equals("clip")) filmen(); int n = 0; for (Bild b : ring) n += b.daten.size; return "[FILM] Bilder " + voll + " spielt " + spielt + " zeit " + zeit + "/" + dauer + " Speicher " + n * 4 / 1024 + " KB, im letzten Bild " + (voll == 0 ? 0 : bild(voll - 1).wer.size); }
}
