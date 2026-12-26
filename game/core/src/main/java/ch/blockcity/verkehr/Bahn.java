package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.input.TouchControls;
import ch.blockcity.render.RenderContext;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Die BLOCKBAHN: ein Viadukt rund um die Karte, acht Bahnhöfe mit Lift, drei Personenzüge und ein Güterzug im Takt. */
public final class Bahn extends Linie {
    private static final float[] WEG = {3090, 671, 3098, 752, 3283, 798, 3471, 869, 3655, 976, 3834, 1121, 4006, 1298, 4158, 1488, 4288, 1678, 4441, 1839, 4623, 1940, 4800, 2015, 4914, 2136, 5057, 2205, 5231, 2237, 5400, 2298, 5529, 2419, 5590, 2601, 5702, 2731, 5854, 2749, 5972, 2648, 6030, 2478, 6064, 2295, 6100, 2170, 6138, 2140, 6140, 2200, 6085, 2417, 6017, 2608, 5953, 2800, 5919, 2992, 5925, 3184, 5934, 3376, 5936, 3568, 5936, 3760, 5936, 3952, 5936, 4144, 5936, 4336, 5939, 4528, 5952, 4720, 5973, 4912, 5969, 5104, 5909, 5296, 5807, 5487, 5703, 5674, 5597, 5853, 5461, 6022, 5291, 6162, 5104, 6255, 4912, 6305, 4720, 6321, 4528, 6321, 4336, 6320, 4144, 6321, 3952, 6324, 3760, 6310, 3568, 6236, 3376, 6088, 3184, 5911, 2992, 5753, 2800, 5637, 2608, 5533, 2418, 5372, 2236, 5237, 2081, 5125, 1968, 4997, 1939, 4815, 1920, 4624, 1874, 4432, 1825, 4240, 1812, 4048, 1808, 3856, 1807, 3664, 1794, 3472, 1747, 3280, 1700, 3100, 1720, 2950, 1840, 2892, 2032, 2886, 2224, 2862, 2414, 2784, 2593, 2673, 2730, 2505, 2830, 2319, 2882, 2128, 2905, 1936, 2931, 1744, 2968, 1552, 2987, 1360, 3004, 1168, 3031, 978, 3061, 804, 3087, 685};
    private static final Object[][] HALT = {{"FLUGHAFEN", 3092f, 690f}, {"SEEBURG", 4283f, 1672f}, {"HOCHWIL SÜD", 5984f, 2704f}, {"KURVENTAL", 4624f, 6321f}, {"EISENAU", 2800f, 5637f}, {"WESTFELD", 2152f, 5178f}, {"BLOCK CITY HB", 2380f, 2800f}, {"BLOCK CITY OST", 2912f, 1840f}};
    private static final float WAGEN = 21.4f; private static final int[] LAENGE = {5, 5, 5, 8};
    private final Array<ModelInstance> bild = new Array<>(); private ModelInstance[] stueck; private ModelInstance lok, wagen, ende, gueter[]; private final Array<Bahnhof> bhf = new Array<>(); private float lift = -1; private boolean hinauf; private Bahnhof liftBei; private float pfiff;
    private static final class Bahnhof { Halt h; float yaw, seite; final Vector3 mitte = new Vector3(), lift = new Vector3(); ModelInstance bau, glas; Array<ModelInstance> licht; final Array<Statist> leute = new Array<>(); }

    public static Bahn get(GameWorld w) { return w.system(Bahn.class); }
    public Bahn(GameWorld w) { super(w); tempo = 50; schub = 5; steht = 9; anzahl = 4; }
    @Override protected String was() { return "Zug"; } @Override protected String nummer() { return "IC 7"; } @Override protected float preisFaktor() { return .55f; } @Override protected String ton() { return "lift_tuer"; }
    @Override protected String spruch(int i) { return new String[]{"GESCHÄTZTE FAHRGÄSTE, WIR SIND PÜNKTLICH. WIR BITTEN UM ENTSCHULDIGUNG.", "DER SPEISEWAGEN IST OFFEN. DAS GIPFELI IST VON GESTERN.", "BITTE FÜSSE VOM SITZ. JA, AUCH SIE.", "WEGEN EINER KUH AUF DEM GLEIS FAHREN WIR HEUTE OHNE GRUND SCHNELLER.", "RUHEWAGEN: DENKEN SIE BITTE LEISE."}[i % 5]; }
    // ---------------------------------------------------------------- Selber fahren, für den Beruf Lokführer
    public boolean fuehrer; float fs, fv; private TouchControls.TouchButton bGas, bBremse, bBlick; private boolean gasProbe, bremsProbe;
    @Override protected boolean gesperrt() { return fuehrer; }
    @Override protected float ort(int fz) { return fuehrer && fz == 0 ? fs : super.ort(fz); }
    @Override protected float schnell(int fz) { return fuehrer && fz == 0 ? fv : super.schnell(fz); }
    void fuehrerAn(int h) { if (faehrt >= 0) debugAnkommen(); fuehrer = true; fs = halte.get(h).s; fv = 0; sicht = 2; if (w.player.vehicle != null) w.player.exitVehicle(w); GameScreen g = GameScreen.current; if (g != null) { g.touch.fahrt = true; if (bGas == null || g.touch.get("lokGasAn") != bGas) { bGas = g.touch.addButton("lokGasAn", "GAS", -.2f, .42f, .11f, TouchControls.FOOT); bBremse = g.touch.addButton("lokBremseAn", "BREMSE", -.2f, .16f, .11f, TouchControls.FOOT); bBlick = g.touch.addButton("lokSicht", "SICHT", -.46f, .16f, .07f, TouchControls.FOOT); } bGas.visible = bBremse.visible = bBlick.visible = true; } }
    void fuehrerAus() { if (!fuehrer) return; fuehrer = false; w.camera.override = false; int b = 0; float bd = 1e9f; for (int i = 0; i < halte.size; i++) { float d = Math.abs(bisHalt(i)); if (d < bd) { bd = d; b = i; } } w.player.pos.set(halte.get(b).platz); w.player.vel.setZero(); w.camera.snapTo(w); if (GameScreen.current != null) GameScreen.current.touch.fahrt = false; if (bGas != null) bGas.visible = bBremse.visible = bBlick.visible = false; }
    /** Meter bis zum Haltepunkt, negativ heisst vorbeigefahren. */
    float bisHalt(int h) { float d = (halte.get(h).s - fs) % st.laenge; if (d < -st.laenge / 2) d += st.laenge; if (d > st.laenge / 2) d -= st.laenge; return d; }
    int haltNach(int h) { return (h + 1) % halte.size; }
    void fuehrerSchritt(float dt, boolean darf) {
        var c = w.controls; boolean gas = darf && (bGas != null && bGas.held || c.moveY > .3f || gasProbe), br = !darf || bBremse != null && bBremse.held || c.moveY < -.3f || bremsProbe; if (bBlick != null && bBlick.getippt || c.camPressed) sicht = (sicht + 1) % 3; c.moveX = c.moveY = 0; c.fire = c.jump = false;
        fv = MathUtils.clamp(fv + (br ? -7.5f : gas ? 5.5f * (1 - fv / 75) : -.35f) * dt, 0, 62); fs = (fs + fv * dt) % st.laenge; sitz(0, w.player.pos); w.player.vel.setZero(); w.player.onGround = true; blick(0, dt);
    }
    private float zD, zB; void zeige(float d, float brems) { zD = d; zB = brems; }
    /** Tacho im Führerstand: Tempo, Weg bis zum Halt und dahinter rot der Bremsweg. */
    @Override public void draw(GameWorld world, ch.blockcity.ui.Hud hud) {
        super.draw(world, hud); if (!fuehrer || w.paused || hud.hideHud) return; float W = hud.W(), H = hud.H(), s = hud.scale, bw = W * .36f, bx = W * .5f - bw / 2, by = H * .06f, m = 900; hud.box(bx - 12 * s, by - 12 * s, bw + 24 * s, 62 * s, .04f, .07f, .11f, .85f); hud.box(bx, by, bw, 8 * s, .3f, .36f, .44f, 1);
        float x = MathUtils.clamp(1 - zD / m, 0, 1), y = Math.min(1 - x, zB / m); boolean br = zD < zB * 1.12f + 8 && fv > 2; hud.box(bx, by, bw * x, 8 * s, .3f, .8f, .45f, 1); hud.box(bx + bw * x, by, bw * y, 8 * s, 1, .35f, .2f, 1); hud.box(bx + bw - 2 * s, by - 4 * s, 4 * s, 16 * s, 1, .85f, .3f, 1);
        hud.drawText(Math.round(fv * 3.6f) + " KM/H", bx, by + 42 * s, 1.3f, com.badlogic.gdx.graphics.Color.WHITE, 0); hud.drawText(br ? "BREMSEN!" : "HALT IN " + Math.max(0, Math.round(zD)) + " M", bx + bw, by + 40 * s, 1, br ? com.badlogic.gdx.graphics.Color.ORANGE : com.badlogic.gdx.graphics.Color.WHITE, 2);
    }
    public static float[] debugGleis(GameWorld w) { Bahn b = get(w); float[] a = new float[b.st.n * 2]; for (int i = 0; i < b.st.n; i++) { a[i * 2] = b.st.x[i]; a[i * 2 + 1] = b.st.z[i]; } return a; }
    public static float[] debugWege(GameWorld w) { return Schiffe.get(w).debugWege(); }
    void probe(boolean gas, boolean br) { gasProbe = gas; bremsProbe = br; }

    /** Güterzug hält nie für Leute. */
    @Override protected int stehtBei(int fz) { return fz == 3 || fuehrer && fz == 0 ? -1 : super.stehtBei(fz); }
    @Override protected int naechstes(int h) { int b = 0; float bd = 1e9f; for (int i = 0; i < 3; i++) { float d = stehtBei(i) == h ? 0 : bis(i, h); if (d < bd) { bd = d; b = i; } } return b; }

    /** Verschiebt den Bahnhof ein Stück, bis der Lift neben der Strasse auf trockenem Boden steht. */
    private float frei(CityMap m, Strecke s, Bahnhof b, float mitte) {
        for (int k = 0; k < 40; k++) { float a = mitte + (k % 2 == 0 ? 1 : -1) * (k + 1) / 2 * 4; s.punkt(a, b.mitte); b.yaw = s.yaw(a); float sn = MathUtils.sin(b.yaw), cs = MathUtils.cos(b.yaw); int[] land = new int[2]; for (int i = 0; i < 2; i++) for (int l = -32; l <= 32; l += 8) if (m.tileAt(b.mitte.x + sn * l + cs * (i == 0 ? 1 : -1) * 11, b.mitte.z + cs * l - sn * (i == 0 ? 1 : -1) * 11) != CityMap.WATER) land[i]++; b.seite = land[0] >= land[1] ? 1 : -1; boolean gut = true; for (float r = 7; r <= 14 && gut; r += 3.5f) for (float l = 20; l <= 26 && gut; l += 3) { ort(b, l, r, v); byte t = m.tileAt(v.x, v.z); gut = t != CityMap.WATER && t != CityMap.BUILDING && t != CityMap.BRIDGE && !CityMap.roadTile(t); } if (gut) return a; }
        return mitte;
    }
    /** Nach dem Gelände. */
    public void aufstellen() {
        CityMap m = w.city; Strecke s = new Strecke(WEG); for (int i = 0; i < s.n; i++) { float h = 0; for (int k = -8; k <= 8; k++) { int j = Math.floorMod(i + k, s.n); h = Math.max(h, m.boden(s.x[j], s.z[j])); } s.y[i] = 8.2f + h; } s.glatt(120); for (int i = 0; i < s.n; i++) s.y[i] = Math.max(s.y[i], m.boden(s.x[i], s.z[i]) + 6.2f); s.glatt(6); st = s; stueck = new ModelInstance[s.n / 20 + 1];
        for (int i = 0; i < s.n; i++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { int k = CityMap.idx(MathUtils.clamp(CityMap.cellOf(s.x[i]) + a, 0, CityMap.SIZE - 1), MathUtils.clamp(CityMap.cellOf(s.z[i]) + b, 0, CityMap.SIZE - 1)); if (m.tiles[k] == CityMap.TREE) m.tiles[k] = CityMap.GRASS; }
        for (Object[] q : HALT) {
            Halt h = new Halt(); Bahnhof b = new Bahnhof(); b.h = h; h.name = (String) q[0]; h.s = s.bei((Float) q[1], (Float) q[2]); h.s = frei(m, s, b, h.s); s.punkt(h.s, b.mitte); b.yaw = s.yaw(h.s); float sn = MathUtils.sin(b.yaw), cs = MathUtils.cos(b.yaw); int[] land = new int[2];
            for (int k = 0; k < 2; k++) for (int l = -32; l <= 32; l += 8) if (m.tileAt(b.mitte.x + sn * l + cs * (k == 0 ? 1 : -1) * 11, b.mitte.z + cs * l - sn * (k == 0 ? 1 : -1) * 11) != CityMap.WATER) land[k]++; b.seite = land[0] >= land[1] ? 1 : -1;
            float y = b.mitte.y + 1.05f; for (int l = -30; l <= 30; l += 2) for (int r = 0; r < 3; r++) { ort(b, l, 2.8f + r * 2, v); m.fest(v.x - 1.15f, y - .6f, v.z - 1.15f, v.x + 1.15f, y, v.z + 1.15f); } for (int l = -31; l <= 31; l += 1) { if (l > 20 && l < 26) continue; ort(b, l, 8.1f, v); m.fest(v.x - .3f, y, v.z - .3f, v.x + .3f, y + 1.1f, v.z + .3f); }
            ort(b, 0, 5.4f, h.platz); h.platz.y = y; h.yaw = b.yaw - b.seite * MathUtils.HALF_PI; ort(b, 23, 10.2f, b.lift); if (m.tileAt(b.lift.x, b.lift.z) == CityMap.WATER) for (int l = -23; l <= 23; l += 4) { ort(b, l, 10.2f, v); if (m.tileAt(v.x, v.z) != CityMap.WATER) { b.lift.set(v); break; } }
            ort(b, 23, 10.2f, b.lift); b.lift.y = 0; h.hoch = true; ch.blockcity.missions.Places.nearestWalkable(m, b.lift.x + cs * b.seite * 2.6f, b.lift.z - sn * b.seite * 2.6f, h.tief); if (h.tief.dst2(b.lift.x, h.tief.y, b.lift.z) > 30 * 30) h.tief.set(b.lift.x, 0, b.lift.z); h.tief.y = m.boden(h.tief.x, h.tief.z); CityMap.PointOfInterest p = new CityMap.PointOfInterest("landmark", "Bahnhof " + schoen(h.name), h.tief.x, h.tief.z); p.pos.y = h.tief.y; m.pois.add(p); m.plaetze.reserviere(ch.blockcity.city.Plaetze.platz("Bahnhof " + h.name, b.lift.x, b.lift.z, b.yaw, 0, 0, 3.6f, 3.6f)); bhf.add(b); halte.add(h);
        }
        for (int i = 0; i < s.n; i += 5) { byte t = m.tileAt(s.x[i], s.z[i]); if (!CityMap.roadTile(t) && t != CityMap.BRIDGE) m.fest(s.x[i] - .85f, m.boden(s.x[i], s.z[i]) - 1, s.z[i] - .85f, s.x[i] + .85f, s.y[i] - 1.6f, s.z[i] + .85f); }
        m.koerperNeu(); fahrplan(); if (System.getenv("BLOCKCITY_SCENARIO") != null) { System.out.println("[BAHN] Länge " + Math.round(s.laenge) + " Runde " + Math.round(runde) + " s"); for (Halt h : halte) System.out.println("[BAHN] " + h.name + " " + Math.round(h.platz.x) + "," + Math.round(h.platz.y) + "," + Math.round(h.platz.z) + " tief " + Math.round(h.tief.x) + "," + Math.round(h.tief.y) + "," + Math.round(h.tief.z) + " an " + Math.round(h.an)); }
    }
    /** Punkt am Bahnhof: l Meter längs, r Meter von der Gleismitte weg. */
    private static Vector3 ort(Bahnhof b, float l, float r, Vector3 o) { float sn = MathUtils.sin(b.yaw), cs = MathUtils.cos(b.yaw); return o.set(b.mitte.x + sn * l + cs * r * b.seite, b.mitte.y, b.mitte.z + cs * l - sn * r * b.seite); }

    @Override protected void tick(float dt) {
        var p = w.player; if ((pfiff -= dt) <= 0) for (int i = 0; i < 4; i++) { st.punkt(ort(i), v); if (v.dst2(p.pos) < 190 * 190 && schnell(i) > 12) { pfiff = 14; AudioSystem.playAt("zug_vorbei", v, .9f, i == 3 ? .8f : 1); } }
        if (lift >= 0) { lift += dt / 2.6f; float k = MathUtils.clamp(lift, 0, 1), q = k * k * (3 - 2 * k); Bahnhof b = liftBei; float u = b.h.tief.y, o = b.h.platz.y; p.vel.setZero(); w.controls.moveX = w.controls.moveY = 0; p.pos.set(b.lift.x, hinauf ? MathUtils.lerp(u, o, q) : MathUtils.lerp(o, u, q), b.lift.z); if (k >= 1) { lift = -1; if (hinauf) { ort(b, 23, 6.4f, v); p.pos.set(v.x, o, v.z); } else p.pos.set(b.h.tief); AudioSystem.play(w, "lift_gong", .6f); } return; }
        for (Bahnhof b : bhf) {
            float d = b.mitte.dst2(p.pos); boolean nah = d < 100 * 100; if (!nah) { if (b.leute.size > 0) { for (Statist s : b.leute) s.removed = true; b.leute.clear(); } continue; }
            if (b.leute.size == 0) for (int i = 0; i < 4; i++) { ort(b, -20 + i * 9.5f, 5.6f, v); Statist s = new Statist(w, "zug" + i, new int[]{0x3a6ab0, 0xb04a4a, 0x5a8a5a, 0xc8a040}[i], 0x2a3040, i == 2 ? 0x8a5a3c : 0xf0c8a0, new int[]{0x2a1c14, 0x9a6a3a, 0x141414, 0xd8d8d8}[i], i % 2 == 0 ? HumanLook.SHORT : HumanLook.LONG, i == 3, i == 1, i % 2 == 1, v.x, b.h.platz.y, v.z, b.yaw - b.seite * MathUtils.HALF_PI, i == 1 ? Statist.REDET : Statist.STEHT); s.sagt(new String[]{"Vier Sekunden Verspätung. Ein Skandal.", "Ich nehme immer Wagen zwei. Dort riecht es nach Kaffee.", "Fährt der bis Westfeld? Ich frage für einen Freund.", "Früher hatten die Züge noch Fenster zum Öffnen."}[i], "Hinter die Linie bitte!"); w.npcs.add(s); b.leute.add(s); }
            for (Statist s : b.leute) s.lauf(w, dt); if (p.vehicle != null || p.dead || faehrt >= 0 || ch.blockcity.economy.MenuUi.isOpen()) continue;
            float lx = b.lift.x - p.pos.x, lz = b.lift.z - p.pos.z; if (lx * lx + lz * lz > 4.6f * 4.6f && b.h.tief.dst2(p.pos) > 3 * 3) continue; boolean oben = p.pos.y > b.h.platz.y - 2; if (!oben && Math.abs(p.pos.y - b.h.tief.y) > 4) continue; liftBei = b; p.claimAction("LIFT"); if (w.controls.actionPressed) { w.controls.actionPressed = false; hinauf = !oben; lift = 0; AudioSystem.play(w, "lift_tuer", .7f); }
        }
    }
    @Override protected void sitz(int fz, Vector3 o) { st.punkt(ort(fz) - WAGEN * 2, o); o.y += 1.1f; }
    @Override protected void blick(int fz, float dt) {
        var c = w.camera; c.override = true; float s = ort(fz) - WAGEN * 2; st.punkt(s, v); float a = st.yaw(s), sn = MathUtils.sin(a), cs = MathUtils.cos(a);
        if (sicht == 0) { c.overrideFov = 70; c.overridePos.set(v.x + cs * 1.75f, v.y + 2.55f, v.z - sn * 1.75f); c.overrideLook.set(v.x + cs * 30 + sn * 16, v.y - 1, v.z - sn * 30 + cs * 16); }
        else if (sicht == 1) { float q = w.time * .05f; c.overrideFov = 62; c.overridePos.set(v.x + cs * 26 * MathUtils.cos(q) - sn * 34, v.y + 11, v.z - sn * 26 * MathUtils.cos(q) - cs * 34); c.overrideLook.set(v.x + sn * 14, v.y + 1, v.z + cs * 14); }
        else { st.punkt(s + WAGEN * 2 + 10.9f, v); st.punkt(s + WAGEN * 2 + 60, v2); c.overrideFov = 74; c.overridePos.set(v.x, v.y + 2.9f, v.z); c.overrideLook.set(v2.x, v2.y + 1.5f, v2.z); }
    }

    // ---------------------------------------------------------------- Bild
    private void baueStueck(int k) {
        Bau b = new Bau(); int beton = 0xb4b0a6, hell = 0xc8c4ba, stahl = 0x8a9098, dunkel = 0x4a4640; Vector3 a = new Vector3(), c = new Vector3(); for (int i = k * 20; i < Math.min(st.n, (k + 1) * 20); i++) {
            float s = i * Strecke.SCHRITT; st.punkt(s, a); st.punkt(s + Strecke.SCHRITT, c); float yaw = MathUtils.atan2(c.x - a.x, c.z - a.z), sn = MathUtils.sin(yaw), cs = MathUtils.cos(yaw); balken(b, beton, a, c, sn, cs, -2.3f, 2.3f, -.9f, -.1f); balken(b, hell, a, c, sn, cs, -2.45f, -2.1f, -.5f, .45f); balken(b, hell, a, c, sn, cs, 2.1f, 2.45f, -.5f, .45f); for (int r = -1; r <= 1; r += 2) balken(b, stahl, a, c, sn, cs, r * .76f - .06f, r * .76f + .06f, -.1f, .12f);
            for (float t = .15f; t < 1; t += .34f) { float x = a.x + (c.x - a.x) * t, z = a.z + (c.z - a.z) * t, y = a.y + (c.y - a.y) * t; b.farbe(dunkel).viereck(x - cs * 1.25f - sn * .3f, y - .06f, z + sn * 1.25f - cs * .3f, x - cs * 1.25f + sn * .3f, y - .06f, z + sn * 1.25f + cs * .3f, x + cs * 1.25f + sn * .3f, y - .06f, z - sn * 1.25f + cs * .3f, x + cs * 1.25f - sn * .3f, y - .06f, z - sn * 1.25f - cs * .3f); }
            if (i % 5 == 0) { byte t = w.city.tileAt(a.x, a.z); if (!CityMap.roadTile(t) && t != CityMap.BRIDGE) { float u = t == CityMap.WATER ? -4 : w.city.boden(a.x, a.z) - 1; b.q(beton, a.x, (u + a.y - .9f) / 2, a.z, 1.7f, a.y - .9f - u, 1.7f).q(hell, a.x, a.y - 1.25f, a.z, 3.2f, .7f, 3.2f); } }
            if (i % 8 == 4) { float x = a.x - cs * 2.7f, z = a.z + sn * 2.7f; b.q(stahl, x, a.y + 2.8f, z, .22f, 6.2f, .22f); balken2(b, stahl, x, a.y + 5.7f, z, a.x + cs * .3f, a.z - sn * .3f, .12f); } }
        stueck[k] = new ModelInstance(b.modell(Bau.matt()));
    }
    private static void balken2(Bau b, int f, float x, float y, float z, float x1, float z1, float d) { int n = 6; for (int i = 0; i < n; i++) { float t = (i + .5f) / n; b.q(f, x + (x1 - x) * t, y, z + (z1 - z) * t, .6f, d, .6f); } }
    /** Kasten zwischen zwei Punkten, von l bis r quer und von u bis o hoch. */
    static void balken(Bau b, int f, Vector3 a, Vector3 c, float sn, float cs, float l, float r, float u, float o) {
        float ax = a.x + cs * l, az = a.z - sn * l, bx = a.x + cs * r, bz = a.z - sn * r, cx = c.x + cs * l, cz = c.z - sn * l, dx = c.x + cs * r, dz = c.z - sn * r; b.farbe(f).viereck(ax, a.y + o, az, cx, c.y + o, cz, dx, c.y + o, dz, bx, a.y + o, bz).viereck(bx, a.y + u, bz, dx, c.y + u, dz, cx, c.y + u, cz, ax, a.y + u, az).viereck(bx, a.y + o, bz, dx, c.y + o, dz, dx, c.y + u, dz, bx, a.y + u, bz).viereck(ax, a.y + u, az, cx, c.y + u, cz, cx, c.y + o, cz, ax, a.y + o, az);
    }
    private void zuegeBauen() {
        int rot = 0xd02428, weiss = 0xf2f3f5, scheibe = 0x1c2a38, grau = 0x3a4048, gelb = 0xf0c020; float l = 10.4f;
        for (int art = 0; art < 3; art++) {
            Bau b = new Bau(); b.q(grau, 0, .55f, 0, 2.5f, .5f, l * 2 - .6f).q(weiss, 0, 1.55f, 0, 2.9f, 1.5f, l * 2).q(rot, 0, 1.05f, 0, 2.94f, .5f, l * 2 - .1f).q(scheibe, 0, 2.6f, 0, 2.86f, .85f, l * 2 - .5f).q(weiss, 0, 3.3f, 0, 2.9f, .6f, l * 2).q(0xb8bcc2, 0, 3.66f, 0, 2.3f, .16f, l * 2 - .4f);
            for (int k = -1; k <= 1; k += 2) { for (int i = 0; i < 9; i++) b.q(weiss, k * 1.45f, 2.6f, -8.4f + i * 2.1f, .06f, .9f, .22f); for (int t = -1; t <= 1; t += 2) { b.q(rot, k * 1.47f, 2.05f, t * 6.6f, .06f, 2.3f, 1.3f).q(scheibe, k * 1.5f, 2.6f, t * 6.6f, .06f, .9f, .8f); } for (int d = 0; d < 4; d++) b.rohr(0x20242a, k * .8f, .1f, new float[]{-7.6f, -5.6f, 5.6f, 7.6f}[d], .1f, .8f, .1f, 6).q(0x24282e, k * .78f, .42f, new float[]{-7.6f, -5.6f, 5.6f, 7.6f}[d], .16f, .84f, .84f); }
            if (art != 1) { float t = art == 0 ? 1 : -1; b.farbe(rot).viereck(-1.45f, .8f, t * l, 1.45f, .8f, t * l, 1.2f, 1.9f, t * (l + 1.5f), -1.2f, 1.9f, t * (l + 1.5f)).viereck(-1.2f, 1.9f, t * (l + 1.5f), 1.2f, 1.9f, t * (l + 1.5f), 1.45f, .8f, t * l, -1.45f, .8f, t * l); b.q(rot, 0, 1.5f, t * (l + .5f), 2.6f, 1.3f, 1.2f).q(scheibe, 0, 2.6f, t * (l + .3f), 2.5f, .9f, .9f).q(weiss, 0, 3.25f, t * (l + .15f), 2.7f, .5f, .6f); for (int k = -1; k <= 1; k += 2) b.q(0xfff4c8, k * .95f, 1.35f, t * (l + 1.12f), .4f, .26f, .1f); if (art == 0) b.q(grau, 0, 4.4f, -4, 1.7f, .1f, .5f).q(grau, 0, 4.05f, -4, .12f, .7f, .12f); }
            ModelInstance m = new ModelInstance(b.modell(Bau.matt())); if (art == 0) lok = m; else if (art == 1) wagen = m; else ende = m;
        }
        gueter = new ModelInstance[4]; int[] fa = {0xc04a28, 0x2a6aa8, 0x3a8a50, 0xd8a020}; for (int i = 0; i < 4; i++) { Bau b = new Bau(); b.q(grau, 0, .7f, 0, 2.6f, .35f, l * 2 - .4f); for (int k = -1; k <= 1; k += 2) for (int d = 0; d < 4; d++) b.q(0x24282e, k * .78f, .42f, new float[]{-7.6f, -5.6f, 5.6f, 7.6f}[d], .16f, .84f, .84f); if (i == 3) { b.farbe(0xe8e8e4); for (int k = 0; k < 12; k++) { float a0 = k * MathUtils.PI2 / 12, a1 = (k + 1) * MathUtils.PI2 / 12; b.viereck(MathUtils.sin(a0) * 1.4f, 2.3f + MathUtils.cos(a0) * 1.4f, 9.2f, MathUtils.sin(a1) * 1.4f, 2.3f + MathUtils.cos(a1) * 1.4f, 9.2f, MathUtils.sin(a1) * 1.4f, 2.3f + MathUtils.cos(a1) * 1.4f, -9.2f, MathUtils.sin(a0) * 1.4f, 2.3f + MathUtils.cos(a0) * 1.4f, -9.2f); } b.q(0xd8d8d4, 0, 2.3f, 9.1f, 2, 2, .3f).q(0xd8d8d4, 0, 2.3f, -9.1f, 2, 2, .3f); } else for (int k = -1; k <= 1; k += 2) { int f = fa[(i + (k > 0 ? 1 : 0)) % 4]; b.q(f, 0, 2.2f, k * 4.9f, 2.6f, 2.6f, 9.2f); for (int r = 0; r < 7; r++) b.q(Bau.heller(f, .82f), 0, 2.2f, k * 4.9f - 3.9f + r * 1.3f, 2.66f, 2.4f, .2f); } gueter[i] = new ModelInstance(b.modell(Bau.matt())); }
    }
    private void baueBahnhof(Bahnhof b) {
        Bau q = new Bau(), g = new Bau(); Lichter l = new Lichter(); int beton = 0xc4c0b6, blau = 0x1c3a78, weiss = 0xf2f2ee, stahl = 0x9aa2aa; float y = 1.05f; // Längs ist z, das Perron liegt bei x > 0 mal Seite
        float s = b.seite; q.q(beton, s * 5, y - .35f, 0, 6.4f, .7f, 63).q(0xf0d020, s * 2.35f, y + .01f, 0, .3f, .03f, 63).q(0x8a867c, s * 5.4f, y + .005f, 0, 5, .02f, 62); for (int i = -1; i <= 1; i++) { if (Math.abs(i) == 1 || true) { q.q(stahl, s * 6.4f, y + 2, i * 17, .3f, 4, .3f); } } q.q(blau, s * 5, y + 4.1f, 0, 6.8f, .25f, 44).q(weiss, s * 1.7f, y + 4.1f, 0, .2f, .5f, 44); for (int i = 0; i < 31; i++) { float z = -30 + i * 2; if (z > 20 && z < 26) continue; q.q(stahl, s * 8.1f, y + .55f, z, .08f, 1.1f, .08f); } q.q(stahl, s * 8.1f, y + 1.1f, -5, .1f, .08f, 50).q(stahl, s * 8.1f, y + 1.1f, 28.5f, .1f, .08f, 5); for (int i = -1; i <= 1; i += 2) { q.q(0x8a5a34, s * 7.2f, y + .45f, i * 9, .6f, .1f, 3).q(0x8a5a34, s * 7.5f, y + .85f, i * 9, .1f, .6f, 3); }
        for (int i = -1; i <= 1; i += 2) { byte t = w.city.tileAt(ort(b, i * 20, 5, v).x, v.z); if (!CityMap.roadTile(t) && t != CityMap.BRIDGE) { float u = (t == CityMap.WATER ? -4 : w.city.boden(v.x, v.z)) - b.mitte.y; q.q(beton, s * 5, (u + y - .7f) / 2, i * 20, 2.4f, y - .7f - u, 2.4f); } }
        float u = b.h.tief.y - b.mitte.y, o = y + 3; for (int a = -1; a <= 1; a += 2) for (int c = -1; c <= 1; c += 2) q.q(stahl, s * 10.2f + a * 1.4f, (u + o) / 2, 23 + c * 1.4f, .16f, o - u, .16f); q.q(blau, s * 10.2f, o + .1f, 23, 3.4f, .25f, 3.4f).q(beton, s * 8.8f, y - .2f, 23, 1.4f, .4f, 3); g.q(0x9ad0f0, s * 10.2f + 1.4f, (u + o) / 2, 23, .06f, o - u, 2.7f).q(0x9ad0f0, s * 10.2f, (u + o) / 2, 24.4f, 2.7f, o - u, .06f).q(0x9ad0f0, s * 10.2f, (u + o) / 2, 21.6f, 2.7f, o - u, .06f); q.q(0x1a1f28, s * 10.2f, u + 3.6f, 23, 3.2f, .9f, 3.2f);
        b.bau = new ModelInstance(q.modell(Bau.matt())); b.glas = new ModelInstance(g.modell(Bau.glas(.3f))); float dreh = b.yaw * MathUtils.radiansToDegrees; b.bau.transform.setToTranslation(b.mitte).rotate(Vector3.Y, dreh); b.glas.transform.set(b.bau.transform);
        // Schild quer zum Gleis, von der Strasse und vom Zug aus lesbar
        Bau k = new Bau(); float gr = Math.min(.3f, 15f / (b.h.name.length() * 4)); k.q(blau, 0, 0, 0, b.h.name.length() * 4 * gr + 1.4f, gr * 5 + 1, .3f); l.schrift(b.h.name, 0, -gr * 2.5f, 0, gr, 0xffffff); ModelInstance tafel = new ModelInstance(k.modell(Bau.matt())); b.licht = l.fertig(); ort(b, 0, 5, v); tafel.transform.setToTranslation(v.x, b.mitte.y + 6.4f, v.z).rotate(Vector3.Y, dreh + 90); for (ModelInstance m : b.licht) m.transform.set(tafel.transform); b.licht.add(tafel);
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (st == null || w.city.fremd != null) return; float weit = ctx.viewDistance + 80, w2 = weit * weit; Vector3 c = ctx.cam.position;
        for (int k = 0; k < stueck.length; k++) { int i = Math.min(st.n - 1, k * 20 + 10); float dx = st.x[i] - c.x, dz = st.z[i] - c.z; if (dx * dx + dz * dz > w2 || k * 20 >= st.n) continue; v.set(st.x[i], st.y[i], st.z[i]); if (!ctx.cam.frustum.sphereInFrustum(v, 66)) continue; if (stueck[k] == null) baueStueck(k); ctx.batch.render(stueck[k], ctx.env); }
        for (Bahnhof b : bhf) { if (b.mitte.dst2(c) > w2 || !ctx.cam.frustum.sphereInFrustum(b.mitte, 45)) continue; if (b.bau == null) baueBahnhof(b); ctx.batch.render(b.bau, ctx.env); for (ModelInstance m : b.licht) ctx.batch.render(m, ctx.env); ctx.batch.render(b.glas, ctx.env); }
        if (lok == null) zuegeBauen(); int ich = fuehrer ? 0 : faehrt; for (int f = 0; f < (fuehrer ? 1 : 4); f++) { float s = ort(f); for (int i = 0; i < LAENGE[f]; i++) { float q = s - i * WAGEN; st.punkt(q, v); if (v.dst2(c) > w2 || !ctx.cam.frustum.sphereInFrustum(v, 14)) continue; if (f == ich && sicht == 2 && i == 0 || f == ich && sicht == 0 && i == 2) continue; float x = v.x, y = v.y, z = v.z; st.punkt(q + 6, v2); st.punkt(q - 6, v); float yaw = MathUtils.atan2(v2.x - v.x, v2.z - v.z), neig = MathUtils.atan2(v2.y - v.y, 12); ModelInstance m = i == 0 ? lok : f == 3 ? gueter[(i - 1) % 4] : i == LAENGE[f] - 1 ? ende : wagen; m.transform.setToTranslation((v.x + v2.x) / 2, (v.y + v2.y) / 2 + .1f, (v.z + v2.z) / 2).rotateRad(Vector3.Y, yaw).rotateRad(Vector3.X, -neig); ctx.batch.render(m, ctx.env); } }
    }
    public static void install(GameScreen s) { get(s.world).anmelden(s, "bahn"); }
}
