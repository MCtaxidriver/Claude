package ch.blockcity.anlass;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.nav.Navigator;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Erdbeben, Überschwemmung und Lawine: Acht Leute sitzen fest. Ich bringe sie zum Sanitätszelt, zwei zu Fuss, vier im Auto. Alle Mitspieler retten zusammen. */
public final class Katastrophe implements GameSystem, Hud.Overlay {
    public static final String PREFS = "blockcity_katastrophe"; public static final int BEBEN = 0, FLUT = 1, LAWINE = 2, N = 8; public static final String[] NAME = {"ERDBEBEN", "ÜBERSCHWEMMUNG", "LAWINE"}; private static final float ZEIT = 270;
    private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .45f, .35f, 1), GRUEN = new Color(.45f, 1, .6f, 1), BLAU = new Color(.6f, .9f, 1, 1);
    private final GameWorld w; private final Preferences p; public boolean auto = true; public int gerettet, einsaetze, art = -1; private float zeit, pause = 900, wackel, takt, welle; private final Vector3 mitte = new Vector3(), zelt = new Vector3(), v = new Vector3();
    /** Zustand der Leute: 0 sitzt fest, 1 ist bei mir, 2 bei jemand anderem, 3 gerettet. graben zählt die Schläge. */
    private final Vector3[] ort = new Vector3[N]; private final int[] ist = new int[N], graben = new int[N]; private final Statist[] leute = new Statist[N]; private final float[][] truemmer = new float[46][5]; private int meine;
    private ModelInstance zeltB, wasser, haufen, schnee, staub; private ModelInstance[] stein; private Array<ModelInstance> zeltL;

    public static Katastrophe get(GameWorld w) { return w.system(Katastrophe.class); }
    public Katastrophe(GameWorld w) { this.w = w; for (int i = 0; i < N; i++) ort[i] = new Vector3(); Preferences q = null; try { q = Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException ignored) { } p = q; if (p != null) { auto = p.getBoolean("auto", true); gerettet = p.getInteger("gerettet", 0); einsaetze = p.getInteger("einsaetze", 0); } }
    private void merke() { if (p == null) return; p.putBoolean("auto", auto); p.putInteger("gerettet", gerettet); p.putInteger("einsaetze", einsaetze); p.flush(); }
    public void auto(boolean b) { auto = b; merke(); }
    public boolean laeuft() { return art >= 0; }
    public int offen() { int k = 0; for (int i : ist) if (i < 3) k++; return k; } public int rest() { return MathUtils.ceil(zeit); } public Vector3 zelt() { return zelt; }

    // ---------------------------------------------------------------- Beginn und Ende
    public void starten(int a) { if (laeuft()) return; long s = System.nanoTime() & 0xffffff; if (Netz.zusammen()) Netz.inst.sende("KS|" + a + "|" + s); los(a, s, null); }
    private void los(int a, long same, Mitspieler wer) {
        art = a; zeit = ZEIT; meine = 0; welle = 0; java.util.Random z = new java.util.Random(same); CityMap m = w.city; java.util.Arrays.fill(ist, 0); java.util.Arrays.fill(graben, 0);
        if (a == LAWINE) { var g = m.gelaende.gipfel.get(z.nextInt(m.gelaende.gipfel.size())); mitte.set(g[0], 0, g[1]); for (int k = 0; k < 400; k++) { float w2 = z.nextFloat() * 6.283f, r = 70 + z.nextFloat() * 160, x = g[0] + MathUtils.sin(w2) * r, q = g[1] + MathUtils.cos(w2) * r; if (frei(x, q) && m.gelaende.steil(CityMap.cellOf(x), CityMap.cellOf(q)) < .5f && m.boden(x, q) > 12) { mitte.set(x, 0, q); break; } } }
        else { float[][] o = a == BEBEN ? new float[][]{{2076, 2130}, {1700, 2300}, {4600, 1500}, {4400, 5900}} : new float[][]{{4700, 1560}, {2560, 1700}, {1300, 4960}, {4200, 4420}}; float[] q = o[z.nextInt(o.length)]; mitte.set(q[0], 0, q[1]); Places.nearestRoad(m, q[0], q[1], mitte); }
        mitte.y = m.boden(mitte.x, mitte.z); float weit = a == LAWINE ? 46 : 85; for (int i = 0; i < N; i++) { ort[i].set(mitte); for (int k = 0; k < 300; k++) { float w2 = z.nextFloat() * 6.283f, r = 16 + z.nextFloat() * weit, x = mitte.x + MathUtils.sin(w2) * r, q = mitte.z + MathUtils.cos(w2) * r; if (!frei(x, q) || a == FLUT && Math.abs(m.boden(x, q) - mitte.y) > .5f) continue; boolean nah = false; for (int j = 0; j < i; j++) nah |= Vector3.dst2(x, 0, q, ort[j].x, 0, ort[j].z) < 14 * 14; if (nah) continue; ort[i].set(x, m.boden(x, q), q); break; } }
        zelt.set(mitte); for (int k = 0; k < 600; k++) { float w2 = z.nextFloat() * 6.283f, r = (a == LAWINE ? 55 : 95) + z.nextFloat() * 40, x = mitte.x + MathUtils.sin(w2) * r, q = mitte.z + MathUtils.cos(w2) * r; if ((a == LAWINE || Math.abs(m.boden(x, q) - mitte.y) < 3) && frei(x, q) && frei(x + 4, q) && frei(x - 4, q) && frei(x, q + 4)) { zelt.set(x, m.boden(x, q), q); break; } }
        for (float[] t : truemmer) { float w2 = z.nextFloat() * 6.283f, r = z.nextFloat() * 110; t[0] = mitte.x + MathUtils.sin(w2) * r; t[1] = mitte.z + MathUtils.cos(w2) * r; t[2] = .5f + z.nextFloat() * 1.3f; t[3] = z.nextFloat() * 360; t[4] = z.nextInt(3); }
        einsaetze++; merke(); AudioSystem.play(w, a == BEBEN ? "donner" : "schiffshorn", 1); w.toast((wer == null ? "" : wer.name + " meldet: ") + new String[]{"ERDBEBEN! Acht Leute sitzen in den Trümmern fest.", "DER SEE KOMMT! Acht Leute warten auf Dächern und Kisten.", "LAWINE! Acht Skifahrer stecken im Schnee."}[a], 7, ROT); w.toast("Handy, App ANLÄSSE bringt dich hin.", 7, BLAU); if (nahe(400)) fuehren();
    }
    private boolean frei(float x, float z) { byte t = w.city.tileAt(x, z); return t != CityMap.WATER && t != CityMap.BUILDING && t != CityMap.BRIDGE && w.city.oben(x, z, w.city.boden(x, z) + 40) < w.city.boden(x, z) + .4f; }
    private boolean nahe(float r) { return Vector3.dst2(w.player.pos.x, 0, w.player.pos.z, mitte.x, 0, mitte.z) < r * r; }
    public void fuehren() { Navigator g = Navigator.get(w); if (g != null) g.setWaypoint(zelt.x, zelt.z, "Sanitätszelt"); }
    /** Der Rettungshelikopter bringt mich gratis hin. */
    public void hinfliegen() { Player q = w.player; if (!laeuft() || q.vehicle != null || q.dead || w.wantedLevel > 0) { w.toast(q.vehicle != null ? "Steig zuerst aus." : "Mit Fahndung nimmt dich kein Rettungsheli mit.", 3, ROT); return; } q.pos.set(zelt.x + 3, w.groundHeight(zelt.x + 3, zelt.z + 6, zelt.y + 4), zelt.z + 6); q.vel.setZero(); w.camera.snapTo(w); AudioSystem.play(w, "erfolg", .5f); w.toast("Der Rettungsheli setzt dich beim Zelt ab. Viel Glück.", 4, BLAU); }
    private void ende(boolean gut) {
        int k = N - offen(); if (gut) { AudioSystem.play(w, "erfolg", 1); w.addMoney(4000 + meine * 2500, "Rettungseinsatz"); w.toast("Alle acht gerettet! Davon " + meine + " durch dich. Der Gemeindepräsident weint ein bisschen.", 7, GRUEN); Achievements.gib(w, "Lebensretter"); } else { if (meine > 0) w.addMoney(meine * 1200, "Rettungseinsatz"); w.toast("Zeit um. " + k + " von acht gerettet, die anderen holt die Feuerwehr.", 6, GOLD); }
        for (int i = 0; i < N; i++) if (leute[i] != null) { leute[i].removed = true; leute[i] = null; } art = -1; pause = MathUtils.random(1300, 2100); Navigator g = Navigator.get(w); if (g != null && g.hasWp && "Sanitätszelt".equals(g.wpName)) g.clearWaypoint(); merke();
    }
    /** KS Art und Same, KR Nummer und Zustand (1 mitgenommen, 0 verloren, 3 gerettet). */
    public void vonNetz(Mitspieler m, String[] q) { if (q[1].equals("KS")) { if (!laeuft()) los(MathUtils.clamp(Integer.parseInt(q[2]), 0, 2), Long.parseLong(q[3]), m); return; } if (!laeuft()) return; int i = MathUtils.clamp(Integer.parseInt(q[2]), 0, N - 1), z = Integer.parseInt(q[3]); if (ist[i] == 3) return; ist[i] = z == 1 ? 2 : z; if (z == 3) w.toast(m.name + " hat jemanden gerettet. Noch " + offen() + ".", 3, m.farbe); if (z == 0) ort[i].set(m.pos); if (offen() == 0) ende(true); }
    private void setze(int i, int z) { ist[i] = z; if (Netz.zusammen()) Netz.inst.sende("KR|" + i + "|" + z); }

    @Override public void update(GameWorld world, float dt) {
        if (!laeuft()) { if (!auto || Netz.zusammen() && !Netz.inst.fuehre()) return; var ms = ch.blockcity.missions.MissionSystem.get(w); if (w.wantedLevel == 0 && w.city.fremd == null && (ms == null || ms.active == null) && (pause -= dt) <= 0) starten(MathUtils.random(2)); return; }
        zeit -= dt; takt += dt; welle = Math.min(1, welle + dt / 14); Player c = w.player; boolean da = nahe(260) && w.city.fremd == null; if (zeit <= 0) { ende(false); return; }
        for (int i = 0; i < N; i++) { if (ist[i] >= 2 || !da) { if (leute[i] != null) { leute[i].removed = true; leute[i] = null; } continue; } if (leute[i] == null) { leute[i] = new Statist(w, "opfer" + i, new int[]{0xe05040, 0x4080c0, 0x50a060, 0xd0a030}[i % 4], 0x2a3450, i % 3 == 0 ? 0x8a5a3c : 0xf0c8a0, new int[]{0x2a1c14, 0x9a6a3a, 0xd8b060}[i % 3], i % 2 == 0 ? HumanLook.LONG : HumanLook.SHORT, false, i == 3, i % 2 == 0, ort[i].x, ort[i].y, ort[i].z, i, Statist.TANZT); leute[i].sagt("Hilfe! Hier!", "Endlich! Ich dachte schon, ich müsse zahlen.", "Mein Büsi ist schon in Sicherheit. Typisch."); w.npcs.add(leute[i]); }
            Statist s = leute[i]; s.lauf(w, dt); if (ist[i] == 0) { s.pos.set(ort[i].x, ort[i].y + (art == FLUT ? 1.5f : art == LAWINE ? -.9f + graben[i] * .3f : 0), ort[i].z); continue; } // bei mir: läuft hinterher oder sitzt im Auto
            int k = 0; for (int j = 0; j < i; j++) if (ist[j] == 1) k++; float a = c.vehicle != null ? c.vehicle.yaw : c.yaw; s.pos.set(c.pos.x - MathUtils.sin(a) * (1.1f + k * .9f), c.vehicle != null ? c.pos.y - 40 : c.pos.y, c.pos.z - MathUtils.cos(a) * (1.1f + k * .9f)); s.yaw = a; }
        if (!da) return; if (art == BEBEN) { wackel -= dt; if (wackel < -9) { wackel = 2.4f; AudioSystem.play(w, "donner", .7f); } if (wackel > 0) w.camera.shake(.12f); } if (art == FLUT && c.vehicle == null && !c.dead && drin(c.pos)) { c.vel.x *= 1 - .9f * dt; c.vel.z *= 1 - .9f * dt; if (takt > 1.6f && Math.abs(c.vel.x) + Math.abs(c.vel.z) > 1) { takt = 0; AudioSystem.play(w, "platsch", .3f); } }
        if (c.dead) { for (int i = 0; i < N; i++) if (ist[i] == 1) { ort[i].set(c.pos); setze(i, 0); } return; } int bei = 0; for (int i : ist) if (i == 1) bei++; int platz = c.vehicle != null ? 4 : 2;
        if (bei > 0 && Vector3.dst2(c.pos.x, 0, c.pos.z, zelt.x, 0, zelt.z) < (c.vehicle != null ? 12 * 12 : 7 * 7)) { for (int i = 0; i < N; i++) if (ist[i] == 1) { setze(i, 3); meine++; gerettet++; } merke(); if (gerettet >= 25) Achievements.gib(w, "Schutzengel"); AudioSystem.play(w, "heilen", 1); if (offen() == 0) { ende(true); return; } w.toast("In Sicherheit! Noch " + offen() + " Leute.", 3, GRUEN); return; }
        if (bei >= platz) return; for (int i = 0; i < N; i++) if (ist[i] == 0 && Vector3.dst2(c.pos.x, 0, c.pos.z, ort[i].x, 0, ort[i].z) < (c.vehicle != null ? 6 * 6 : 2.8f * 2.8f)) { if (c.vehicle != null && Math.abs(c.vehicle.speed) > 4) return; int n = art == LAWINE ? 4 : art == BEBEN ? 2 : 1; boolean fertig = graben[i] >= n - 1; c.claimAction(fertig ? "MITNEHMEN" : art == LAWINE ? "GRABEN" : "FREIRÄUMEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; c.punchTimer = .28f; if (!fertig) { graben[i]++; AudioSystem.play(w, "stein", .9f); } else { setze(i, 1); AudioSystem.play(w, "pickup", .9f); w.toast(bei + 1 >= platz ? "Voll! Ab zum Zelt." : "Dabei. Einer hat noch Platz.", 2, BLAU); } } return; }
    }
    private boolean drin(Vector3 q) { return Vector3.dst2(q.x, 0, q.z, mitte.x, 0, mitte.z) < 120 * 120 && q.y < pegel(); }
    private float pegel() { return mitte.y + .75f * welle; }

    // ---------------------------------------------------------------- Bild
    private ModelInstance m(Bau b) { return new ModelInstance(b.modell(Bau.matt())); }
    private void bauen() {
        Bau b = new Bau(); Lichter l = new Lichter(); java.util.Random z = new java.util.Random(5); int we = 0xf4f4f0, ro = 0xd82828; b.q(we, 0, 1.2f, -2.4f, 7, 2.4f, .12f).q(we, -3.5f, 1.2f, 0, .12f, 2.4f, 4.8f).q(we, 3.5f, 1.2f, 0, .12f, 2.4f, 4.8f); for (int i = 0; i < 8; i++) b.q(i % 2 == 0 ? we : 0xe4e4e0, -3.15f + i * .9f, 2.5f + (3.5f - Math.abs(i - 3.5f)) * .22f, 0, .92f, .14f, 5.2f); b.q(ro, 0, 3.7f, 2.5f, 1.8f, 1.8f, .1f).q(we, 0, 3.7f, 2.52f, 1.2f, .4f, .12f).q(we, 0, 3.7f, 2.52f, .4f, 1.2f, .12f); for (int s = -1; s <= 1; s += 2) b.q(0x5a7a5a, s * 1.9f, .5f, -.6f, 1, .16f, 2.2f).q(we, s * 1.9f, .62f, -.6f, .9f, .12f, 2).q(0x4a4e54, s * 1.9f, .25f, -.6f, .1f, .5f, 1.8f); b.q(0xf0c020, 4.6f, .4f, 2, .9f, .8f, .9f).q(0xe06020, 5.4f, .3f, 1.2f, .7f, .6f, .7f); for (int i = 0; i < 10; i++) b.q(i % 2 == 0 ? ro : we, -4.5f + i, .9f, 4.4f, 1, .1f, .06f); l.q(0x40a0ff, -3, 3, 2.4f, .4f, .4f, .4f).q(0x40a0ff, 3, 3, 2.4f, .4f, .4f, .4f); zeltB = m(b); zeltL = l.fertig();
        b.farbe(0x5a8a90); int n = 28; for (int i = 0; i < n; i++) { float a = i * MathUtils.PI2 / n, c = (i + 1) * MathUtils.PI2 / n; for (int r = 0; r < 4; r++) { float r0 = r * 30, r1 = r0 + 30; b.farbe((i + r) % 2 == 0 ? 0x5a7f86 : 0x64898e); b.viereck(MathUtils.sin(a) * r0, 0, MathUtils.cos(a) * r0, MathUtils.sin(a) * r1, 0, MathUtils.cos(a) * r1, MathUtils.sin(c) * r1, 0, MathUtils.cos(c) * r1, MathUtils.sin(c) * r0, 0, MathUtils.cos(c) * r0); } } for (int i = 0; i < 40; i++) { float a = z.nextFloat() * 6.28f, r = z.nextFloat() * 112; b.q(new int[]{0x8a6440, 0xd0a040, 0x4a6a8a, 0x9a9a90}[i % 4], MathUtils.sin(a) * r, 0, MathUtils.cos(a) * r, .8f + z.nextFloat(), .3f, .3f + z.nextFloat()); } wasser = new ModelInstance(b.modell(Bau.glas(.82f)));
        b.q(0x3a6a9a, 0, .75f, 0, 2.2f, 1.5f, 2.2f).q(0x2a5078, 0, 1.45f, 0, 2.3f, .12f, 2.3f).q(0xe8e8e0, 0, .8f, 1.12f, 1.4f, .5f, .04f); haufen = m(b); b.kugel((nx, ny, nz) -> ny > .4f ? 0xffffff : 0xe0eaf2, 0, -.3f, 0, 1.7f, .8f, 10, 6, -.1f); for (int i = 0; i < 6; i++) b.brocken(0xf0f6fa, z.nextFloat() * 3 - 1.5f, .3f, z.nextFloat() * 3 - 1.5f, .5f, z); schnee = m(b); stein = new ModelInstance[3]; for (int k = 0; k < 3; k++) { for (int i = 0; i < 7; i++) b.brocken(new int[]{0x8a8680, 0xa09890, 0x7a5a48, 0x6a6a6e}[z.nextInt(4)], z.nextFloat() * 2 - 1, .25f + z.nextFloat() * .4f, z.nextFloat() * 2 - 1, .3f + z.nextFloat() * .5f, z); b.q(0x9a9088, 0, .7f, .2f, 1.7f, .2f, .5f).q(0x4a4e54, .3f, 1, 0, .06f, 1.1f, .06f).q(0x4a4e54, -.2f, .9f, .3f, .06f, .9f, .06f); stein[k] = m(b); } b.kugel((nx, ny, nz) -> 0xf4f8fc, 0, 0, 0, 1, .8f, 8, 6, -1); staub = new ModelInstance(b.modell(Bau.glas(.35f)));
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (!laeuft() || w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; if (c.dst2(mitte) > 420 * 420) return; if (zeltB == null) bauen(); var b = ctx.batch; zeltB.transform.setToTranslation(zelt); b.render(zeltB, ctx.env); for (ModelInstance m : zeltL) { m.transform.set(zeltB.transform); b.render(m, ctx.env); } b.flush();
        if (art != FLUT) for (float[] t : truemmer) { float y = w.city.boden(t[0], t[1]); if (Vector3.dst2(t[0], 0, t[1], c.x, 0, c.z) > 130 * 130) continue; ModelInstance m = art == BEBEN ? stein[(int) t[4]] : schnee; float g = art == BEBEN ? t[2] : t[2] * 1.6f; m.transform.setToTranslation(t[0], y, t[1]).rotate(Vector3.Y, t[3]).scale(g, g, g); b.render(m, ctx.env); b.flush(); }
        for (int i = 0; i < N; i++) if (ist[i] == 0) { ModelInstance m = art == FLUT ? haufen : art == LAWINE ? schnee : stein[i % 3]; float g = art == FLUT ? 1 : 1.2f - graben[i] * .25f; m.transform.setToTranslation(ort[i].x + (art == BEBEN ? .9f : 0), ort[i].y, ort[i].z).scale(g, g, g); b.render(m, ctx.env); b.flush(); }
        if (art == LAWINE && welle < 1) for (int i = 0; i < 26; i++) { float a = i * 2.4f, r = 40 * (1 - welle) + i % 5 * 6, g = 6 + i % 4 * 2, x = mitte.x + MathUtils.sin(a) * r, q = mitte.z + MathUtils.cos(a) * r; staub.transform.setToTranslation(x, w.city.boden(x, q) + 4 + 30 * (1 - welle), q).scale(g, g, g); b.render(staub, ctx.env); b.flush(); }
        MarkerRenderer r = MarkerRenderer.get(); r.pillar(ctx, zelt.x, zelt.y, zelt.z, 1.4f, 60, GRUEN); r.groundRing(ctx, zelt.x, zelt.y + .06f, zelt.z, 6.5f, GRUEN); for (int i = 0; i < N; i++) if (ist[i] == 0) r.pillar(ctx, ort[i].x, ort[i].y + 2.6f, ort[i].z, .5f, 22, ROT); b.flush(); if (art == FLUT) { wasser.transform.setToTranslation(mitte.x, pegel() + .04f * MathUtils.sin(w.time * 1.4f), mitte.z).rotate(Vector3.Y, w.time * .6f); b.render(wasser, ctx.env); b.flush(); }
    }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) {
        if (!laeuft() || w.paused || hud.hideHud || !nahe(400) || ch.blockcity.activities.PhoneHud.istOffen()) return; float W = hud.W(), H = hud.H(), s = hud.scale; int bei = 0; for (int i : ist) if (i == 1) bei++; float bw = 230 * s, x = W / 2 - bw / 2, y = H * .8f; hud.box(x, y, bw, 34 * s, .12f, .05f, .05f, .86f); hud.drawText(NAME[art] + "   " + (int) zeit / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", (int) zeit % 60), W / 2, y + 29 * s, .8f, zeit < 45 ? ROT : GOLD, 1); hud.drawText("GERETTET " + (N - offen()) + "/8" + (bei > 0 ? "   BEI DIR " + bei + ", AB ZUM ZELT" : "   ROTE SÄULEN: LEUTE"), W / 2, y + 14 * s, .6f, bei > 0 ? GRUEN : Color.WHITE, 1);
    }
    /** Nur für Tests: an,art / hin / nimm / zelt / zeit. */
    public String debug(String a, int k) { Player q = w.player; switch (a) { case "an" -> starten(k); case "heli" -> hinfliegen(); case "hin" -> { q.pos.set(ort[k].x + 1.6f, w.groundHeight(ort[k].x + 1.6f, ort[k].z + 1.6f, ort[k].y + 3), ort[k].z + 1.6f); w.camera.yaw = q.yaw = -2.3f; w.camera.snapTo(w); } case "nimm" -> { graben[k] = 9; setze(k, 1); } case "zelt" -> { q.pos.set(zelt.x + 1, w.groundHeight(zelt.x, zelt.z + 4, zelt.y + 3), zelt.z + 4); w.camera.snapTo(w); } default -> { } } return "[KAT] " + a + " art " + art + " offen " + offen() + " meine " + meine + " mitte " + mitte + " zelt " + zelt; }
}
