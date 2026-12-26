package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.boats.Boat;
import ch.blockcity.city.CityMap;
import ch.blockcity.missions.Places;
import ch.blockcity.render.RenderContext;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Alles, was schwimmt und gross ist: die Fähre zum Mitfahren, dazu drei Containerfrachter auf hoher See. */
public final class Schiffe extends Linie {
    private static final float[] MITTE = {4298, 2093, 4202, 2104, 4060, 2148, 3886, 2190, 3710, 2234, 3581, 2293, 3560, 2367, 3659, 2438, 3825, 2503, 4000, 2581, 4078, 2770, 4136, 2960, 4163, 3152, 4155, 3344, 4106, 3532, 4011, 3705, 3905, 3844, 3869, 3937, 3933, 3969, 4041, 3915, 4132, 3778, 4198, 3598, 4255, 3408, 4301, 3216, 4324, 3024, 4325, 2832, 4320, 2640, 4333, 2453, 4359, 2283, 4344, 2148};
    private static final float[] SUED = {840, 1697, 716, 1759, 620, 1911, 604, 2097, 673, 2288, 704, 2480, 679, 2672, 673, 2864, 671, 3056, 641, 3248, 582, 3440, 531, 3628, 526, 3800, 585, 3928, 712, 3993, 884, 4017, 1072, 4032, 1264, 4053, 1456, 4071, 1648, 4078, 1840, 4080, 2032, 4080, 2222, 4077, 2405, 4062, 2558, 4007, 2651, 3893, 2658, 3746, 2578, 3622, 2433, 3546, 2254, 3490, 2064, 3417, 1872, 3323, 1680, 3217, 1490, 3096, 1310, 2947, 1164, 2778, 1079, 2599, 1047, 2414, 1039, 2224, 1027, 2034, 991, 1855, 914, 1725};
    private static final float[] OST = {7060, 600, 7056, 1100, 7056, 1700, 7056, 2300, 7060, 2800, 7085, 3400, 7088, 3900, 7063, 4560, 7056, 5136, 7054, 5712, 7006, 6288, 6978, 6672, 6918, 6835, 6813, 6951, 6660, 7006, 6288, 7024, 5712, 7037, 5330, 7055, 5021, 7075, 5099, 7100, 5456, 7115, 6032, 7120, 6606, 7117, 6900, 7060, 7070, 6850, 7120, 6400, 7125, 5648, 7125, 4880, 7125, 4112, 7125, 3344, 7125, 2576, 7125, 1808, 7122, 1040, 7105, 640};
    public static final float LANG = 104, BREIT = 17;
    /** Ein Frachter: Strecke, Versatz und Tempo. */
    private static final class Frachter { Strecke st; float s, v; int art; float horn = MathUtils.random(10, 60); final Vector3 pos = new Vector3(); float yaw; }
    private final Array<Frachter> frachter = new Array<>(); private ModelInstance[] rumpf; private ModelInstance faehre, gischt; private final Array<Pier> piers = new Array<>(); private float zeit;
    private static final class Pier { Halt h; ModelInstance bau; Array<ModelInstance> licht; }

    public static Schiffe get(GameWorld w) { return w.system(Schiffe.class); }
    public Schiffe(GameWorld w) { super(w); tempo = 21; schub = 1.6f; steht = 10; anzahl = 2; }
    @Override protected String was() { return "Fähre"; } @Override protected String nummer() { return "F 3"; } @Override protected float preisFaktor() { return .8f; } @Override protected String ton() { return "schiffshorn"; }
    @Override protected String spruch(int i) { return new String[]{"BITTE DIE MÖWEN NICHT FÜTTERN. SIE FRAGEN NICHT.", "SCHWIMMWESTEN SIND UNTER DEM SITZ. DER SITZ IST AUSVERKAUFT.", "AN BORD GIBT ES EGLIFILET. ES WAR HEUTE NOCH IM SEE.", "WER SEEKRANK IST, BITTE NACH LEE SCHAUEN."}[i % 4]; }
    public void aufstellen() {
        CityMap m = w.city; st = new Strecke(MITTE); java.util.Arrays.fill(st.y, -.6f); Object[][] q = {{"SEEBURG", 4298f, 2093f}, {"FLUGZEUGTRÄGER", 3560f, 2367f}, {"TANNFELS", 4324f, 3024f}, {"EISENAU", 3910f, 3965f}};
        for (Object[] o : q) { Halt h = new Halt(); h.name = (String) o[0]; h.s = st.bei((Float) o[1], (Float) o[2]); if (h.name.startsWith("FLUG")) { h.platz.set(Traeger.get(w).landeplatz()); h.tief.set(h.platz); h.yaw = MathUtils.HALF_PI; halte.add(h); continue; } st.punkt(h.s, v); ufer(v, h.platz); h.tief.set(h.platz); h.yaw = MathUtils.atan2(v.x - h.platz.x, v.z - h.platz.z); halte.add(h); Pier p = new Pier(); p.h = h; piers.add(p); CityMap.PointOfInterest c = new CityMap.PointOfInterest("landmark", "Fähre " + schoen(h.name), h.platz.x, h.platz.z); c.pos.y = h.platz.y; m.pois.add(c); }
        fahrplan(); neu(SUED, 0, 9, 0); neu(OST, 0, 12, 1); neu(OST, .5f, 11, 2); neu(OST, .27f, 12, 0); if (System.getenv("BLOCKCITY_SCENARIO") != null) for (Halt h : halte) System.out.println("[FÄHRE] " + h.name + " " + Math.round(h.platz.x) + "," + Math.round(h.platz.y) + "," + Math.round(h.platz.z) + " Runde " + Math.round(runde));
    }
    private void neu(float[] p, float ab, float tempo, int art) { Frachter f = new Frachter(); f.st = new Strecke(p); java.util.Arrays.fill(f.st.y, -.6f); f.s = ab * f.st.laenge; f.v = tempo; f.art = art; f.st.punkt(f.s, f.pos); f.yaw = f.st.yaw(f.s); frachter.add(f); }
    /** Nächste begehbare Stelle am Land, bevorzugt nahe an einer Strasse. */
    private void ufer(Vector3 wo, Vector3 o) {
        CityMap m = w.city; int cx = CityMap.cellOf(wo.x), cz = CityMap.cellOf(wo.z); float bd = 1e9f; for (int j = -70; j <= 70; j++) for (int i = -70; i <= 70; i++) { int x = cx + i, z = cz + j; if (x < 2 || z < 2 || x >= CityMap.SIZE - 2 || z >= CityMap.SIZE - 2) continue; byte t = m.tile(x, z); if (t == CityMap.WATER || t == CityMap.BRIDGE || t == CityMap.BUILDING || CityMap.roadTile(t)) continue; float q = CityMap.cellCenter(x), r = CityMap.cellCenter(z); if (m.boden(q, r) > 5) continue; boolean see = false; for (int k = -2; k <= 2 && !see; k++) see = m.tile(x + k, z) == CityMap.WATER || m.tile(x, z + k) == CityMap.WATER; if (!see) continue; float d = (float) Math.sqrt(i * i + j * j); Places.nearestRoad(m, q, r, v2); d += Math.min(60, v2.dst(q, v2.y, r) / 8) * .25f; if (d < bd) { bd = d; o.set(q, m.boden(q, r), r); } }
    }
    float[] debugWege() { com.badlogic.gdx.utils.FloatArray a = new com.badlogic.gdx.utils.FloatArray(); for (int i = 0; i < st.n; i++) a.add(st.x[i], st.z[i]); for (Frachter f : frachter) for (int i = 0; i < f.st.n; i++) a.add(f.st.x[i], f.st.z[i]); for (int i = -100; i <= 100; i += 8) a.add(Traeger.X + i, Traeger.Z); return a.toArray(); }
    /** Der Frachter, der mir am nächsten ist, für Aufträge. */
    public Vector3 frachterOrt() { Frachter b = frachter.first(); for (Frachter f : frachter) if (f.pos.dst2(w.player.pos) < b.pos.dst2(w.player.pos)) b = f; return b.pos; }
    public Vector3 suedFrachter() { return frachter.first().pos; }

    @Override protected void tick(float dt) {
        zeit += dt; var p = w.player; for (Frachter f : frachter) { f.s = (f.s + f.v * dt) % f.st.laenge; f.st.punkt(f.s, f.pos); f.yaw = f.st.yaw(f.s); if ((f.horn -= dt) <= 0) { f.horn = MathUtils.random(45, 90); if (f.pos.dst2(p.pos) < 500 * 500) AudioSystem.playAt("schiffshorn", f.pos, 1, .8f + f.art * .12f); }
            // Rumpf schiebt Boote und Schwimmer zur Seite
            Vector3 q = p.vehicle != null ? p.vehicle.pos : p.pos; if (q.y < 9 && (p.vehicle == null || p.vehicle instanceof Boat || p.vehicle instanceof ch.blockcity.entity.Wunderwagen)) weg(q, f.pos, f.yaw, LANG / 2, BREIT / 2 + 1.5f); }
        for (int i = 0; i < anzahl; i++) if (i != faehrt) { st.punkt(ort(i), v2); Vector3 q = p.vehicle != null ? p.vehicle.pos : p.pos; if (q.y < 6 && faehrt < 0) weg(q, v2, st.yaw(ort(i)), 23, 6.5f); }
    }
    private static void weg(Vector3 q, Vector3 s, float yaw, float l, float b) { float sn = MathUtils.sin(yaw), cs = MathUtils.cos(yaw), dx = q.x - s.x, dz = q.z - s.z, vor = dx * sn + dz * cs, quer = dx * cs - dz * sn; if (Math.abs(vor) > l || Math.abs(quer) > b) return; float d = (quer < 0 ? -b : b) - quer; q.x += cs * d; q.z -= sn * d; }
    @Override protected void sitz(int fz, Vector3 o) { float s = ort(fz); st.punkt(s, o); float a = st.yaw(s); o.x -= MathUtils.sin(a) * 6; o.z -= MathUtils.cos(a) * 6; o.y = 7.3f; w.player.yaw = a; }
    @Override protected void blick(int fz, float dt) {
        var c = w.camera; c.override = true; float s = ort(fz); st.punkt(s, v); float a = st.yaw(s), sn = MathUtils.sin(a), cs = MathUtils.cos(a), q = w.time * .06f;
        if (sicht == 0) { c.overrideFov = 64; c.overridePos.set(v.x + MathUtils.sin(a + 2.4f + q) * 40, 13, v.z + MathUtils.cos(a + 2.4f + q) * 40); c.overrideLook.set(v.x, 5, v.z); } else if (sicht == 1) { c.overrideFov = 70; c.overridePos.set(v.x - sn * 9, 9.3f, v.z - cs * 9); c.overrideLook.set(v.x + sn * 30, 5.5f, v.z + cs * 30); } else { c.overrideFov = 74; c.overridePos.set(v.x - sn * 1.5f + cs * 1.6f, 12.6f, v.z - cs * 1.5f - sn * 1.6f); c.overrideLook.set(v.x - sn * 40, 1, v.z - cs * 40); }
    }

    // ---------------------------------------------------------------- Bild
    /** Schiffsrumpf mit spitzem Bug, von der Wasserlinie bis zum Deck. */
    static void rumpf(Bau b, int f, int unten, float lang, float breit, float hoch) {
        float h = lang / 2, r = breit / 2, bug = Math.min(lang * .17f, breit * 1.3f); float[][] p = {{-h, r * .85f}, {-h + 3, r}, {h - bug, r}, {h - bug * .4f, r * .62f}, {h, .15f}};
        for (int i = 0; i < p.length - 1; i++) for (int s = -1; s <= 1; s += 2) { float z0 = p[i][0], x0 = p[i][1] * s, z1 = p[i + 1][0], x1 = p[i + 1][1] * s, e = .82f; for (int k = 0; k < 2; k++) { float u = k == 0 ? -2.5f : .9f, o = k == 0 ? .9f : hoch, q = k == 0 ? e : e + .06f, w = k == 0 ? e + .06f : 1; b.farbe(k == 0 ? unten : f); if (s > 0) b.viereck(x0 * q, u, z0, x1 * q, u, z1, x1 * w, o, z1, x0 * w, o, z0); else b.viereck(x1 * q, u, z1, x0 * q, u, z0, x0 * w, o, z0, x1 * w, o, z1); } }
        b.farbe(f).viereck(-p[0][1], -2.5f, -h, p[0][1], -2.5f, -h, p[0][1], hoch, -h, -p[0][1], hoch, -h).viereck(-p[0][1], hoch, -h, p[0][1], hoch, -h, p[0][1], -2.5f, -h, -p[0][1], -2.5f, -h); for (int i = 0; i < p.length - 1; i++) b.farbe(0x7a4a3a).viereck(-p[i][1], hoch, p[i][0], -p[i + 1][1], hoch, p[i + 1][0], p[i + 1][1], hoch, p[i + 1][0], p[i][1], hoch, p[i][0]).viereck(p[i][1], hoch, p[i][0], p[i + 1][1], hoch, p[i + 1][0], -p[i + 1][1], hoch, p[i + 1][0], -p[i][1], hoch, p[i][0]);
    }
    private void bauen() {
        rumpf = new ModelInstance[3]; int[] farbe = {0x1f3f6a, 0x8a2428, 0x20604a}, bunt = {0xc84a2c, 0x2f74b4, 0x3c9458, 0xe0a828, 0xb8bcc0, 0x7a4a9a, 0xd86a30}; for (int k = 0; k < 3; k++) {
            java.util.Random r = new java.util.Random(k * 7 + 3); Bau b = new Bau(); rumpf(b, farbe[k], 0x7a2620, LANG, BREIT, 7); for (int reihe = 0; reihe < 9; reihe++) for (int x = 0; x < 6; x++) { int hoch = 2 + r.nextInt(4); if (reihe == 8) hoch = Math.min(hoch, 2); if (reihe == 8 && (x == 0 || x == 5)) continue; for (int e = 0; e < hoch; e++) b.q(bunt[r.nextInt(7)], -6.5f + x * 2.6f, 8.35f + e * 2.6f, -24 + reihe * 7.3f, 2.48f, 2.48f, 6.9f); }
            b.q(0xf0f0ec, 0, 14, -38, 14, 14, 9).q(0x203040, 0, 19.6f, -33.4f, 14.2f, 1.6f, .3f).q(0xf0f0ec, 0, 21.4f, -37.5f, 17, 1.2f, 8).q(farbe[k], 0, 23, -42, 4, 6, 4).q(0x20242a, 0, 26.2f, -42, 4.2f, .8f, 4.2f).q(0xf0f0ec, 0, 24.5f, -36, .3f, 6, .3f).q(0xf0a020, 4.5f, 12, -44.5f, 1.6f, 1.6f, 5); for (int e = 0; e < 4; e++) for (int i = 0; i < 5; i++) b.q(0x203040, -5 + i * 2.5f, 9.5f + e * 2.4f, -33.45f, 1.2f, 1, .1f); b.q(0x9aa0a6, 0, 9, 45, .4f, 5, .4f); rumpf[k] = new ModelInstance(b.modell(Bau.matt())); }
        Bau b = new Bau(); rumpf(b, 0xf2f4f6, 0x2a5a9a, 46, 11.5f, 3.4f); b.q(0x2a5a9a, 0, 3.1f, -3, 11.7f, .35f, 36).q(0xf2f4f6, 0, 4.8f, -4, 9.6f, 2.8f, 28).q(0x1c2c3c, 0, 5.1f, -4, 9.7f, 1.1f, 26).q(0x8a5a34, 0, 6.35f, -5, 9.8f, .3f, 30).q(0xf2f4f6, 0, 8, 6.5f, 7, 2.8f, 5).q(0x1c2c3c, 0, 8.4f, 8.9f, 6.6f, 1.1f, .4f).q(0xd8302c, 0, 9, 1.5f, 2.2f, 4, 2.6f).q(0xf4f4f4, 0, 9.6f, 1.5f, 2.3f, .7f, 2.7f); for (int i = 0; i < 6; i++) for (int s = -1; s <= 1; s += 2) b.q(0xd8902c, s * 2.4f, 6.95f, -4 - i * 2.2f, 2.6f, .12f, .5f).q(0xd8902c, s * 2.4f, 7.3f, -4.25f - i * 2.2f, 2.6f, .6f, .08f); for (int i = 0; i < 16; i++) for (int s = -1; s <= 1; s += 2) b.q(0xc0c6cc, s * 4.8f, 7.05f, 9 - i * 1.9f, .06f, 1.1f, .06f); for (int s = -1; s <= 1; s += 2) b.q(0xc0c6cc, s * 4.8f, 7.6f, -5, .08f, .08f, 30); b.q(0xf4f4f4, 0, 10, -19, .12f, 3.4f, .12f).q(0xd82020, .9f, 11, -19, 1.7f, 1.1f, .05f).q(0xffffff, .9f, 11, -19, .8f, .24f, .08f).q(0xffffff, .9f, 11, -19, .24f, .8f, .08f); faehre = new ModelInstance(b.modell(Bau.matt()));
        Bau g = new Bau(); for (int i = 0; i < 26; i++) for (int s = -1; s <= 1; s += 2) { float t = i / 26f; g.q(0xeaf4fa, s * (.5f + t * .55f), 0, .5f - t * 1.35f, .05f + t * .05f, 1, .034f); } for (int i = 0; i < 14; i++) g.q(0xdcecf4, MathUtils.sin(i * 2.4f) * .34f, 0, -.52f - i * .05f, .3f, 1, .03f); gischt = new ModelInstance(g.modell(Bau.glas(.55f)));
        for (Pier p : piers) { Bau q = new Bau(); Lichter l = new Lichter(); for (int i = 0; i < 12; i++) q.q(i % 2 == 0 ? 0x9a7048 : 0x8a6440, 0, .16f, i * 2.2f, 4, .22f, 2.1f); for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) q.q(0x5a4028, s * 2.1f, -.6f, 2 + i * 7, .35f, 3.4f, .35f); q.q(0x2a5a9a, -4.6f, 1.5f, -2, 3.6f, 3, 3.2f).q(0xf2f4f6, -4.6f, 3.2f, -2, 4.4f, .4f, 4).q(0x1c2c3c, -2.78f, 1.7f, -2, .06f, 1.1f, 2).q(0x9aa2aa, 2.6f, 2.6f, -2, .2f, 5.2f, .2f).q(0x2a5a9a, 2.6f, 5.4f, -2, 6.6f, 2, .3f); l.schrift("FÄHRE", 2.6f, 4.9f, -2, .22f, 0xffffff); p.bau = new ModelInstance(q.modell(Bau.matt())); p.bau.transform.setToTranslation(p.h.platz).rotateRad(Vector3.Y, p.h.yaw); p.licht = l.fertig(); for (ModelInstance m : p.licht) m.transform.set(p.bau.transform); }
    }
    private void welle(RenderContext ctx, Vector3 p, float yaw, float b, float l, float tempo) { if (tempo < 1) return; gischt.transform.setToTranslation(p.x, -.42f, p.z).rotateRad(Vector3.Y, yaw).scale(b, .12f, l * (.9f + .05f * MathUtils.sin(zeit * 3))); ctx.batch.render(gischt, ctx.env); }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (st == null || w.city.fremd != null) return; if (rumpf == null) bauen(); float weit = Math.max(ctx.viewDistance + 200, 460), w2 = weit * weit; Vector3 c = ctx.cam.position; for (Frachter f : frachter) { if (f.pos.dst2(c) > w2 || !ctx.cam.frustum.sphereInFrustum(f.pos, 62)) continue; ModelInstance m = rumpf[f.art]; m.transform.setToTranslation(f.pos.x, -.6f + .12f * MathUtils.sin(zeit * .7f + f.art), f.pos.z).rotateRad(Vector3.Y, f.yaw); ctx.batch.render(m, ctx.env); welle(ctx, f.pos, f.yaw, BREIT * .62f, LANG * .55f, f.v); }
        for (int i = 0; i < anzahl; i++) { float s = ort(i); st.punkt(s, v); if (v.dst2(c) > w2 || !ctx.cam.frustum.sphereInFrustum(v, 30)) continue; float a = st.yaw(s - 6) , t = schnell(i); faehre.transform.setToTranslation(v.x, -.6f + .08f * MathUtils.sin(zeit + i), v.z).rotateRad(Vector3.Y, a); ctx.batch.render(faehre, ctx.env); welle(ctx, v, a, 7.4f, 26, t); }
        for (Pier p : piers) if (p.h.platz.dst2(c) < w2) { ctx.batch.render(p.bau, ctx.env); for (ModelInstance m : p.licht) ctx.batch.render(m, ctx.env); }
    }
    public static void install(GameScreen s) { get(s.world).anmelden(s, "faehre"); }
}
