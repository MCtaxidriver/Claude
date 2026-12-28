package ch.blockcity.spass;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Plaetze;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Achievements;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Abbruchplatz mit Kran und Kugel. Drei alte Häuser aus Klötzen darf man umhauen. Was nichts mehr unter sich hat, fällt herunter.
 * Nach ein paar Minuten hat die Gemeinde drei neue alte Häuser hingestellt.
 */
public final class Abriss implements GameSystem, Hud.Overlay {
    private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.45f, 1, .6f, 1); private static final int NX = 5, NY = 6, NZ = 5, N = NX * NY * NZ, LOHN = 6, BONUS = 400; private static final float S = 1.6f, SPITZE = 17, SEIL = 12.8f, KUGEL = 1.45f, NEU = 200;
    static final class Haus { float x, z, y, neuT; final byte[] stein = new byte[N]; int voll, da, art; boolean fertig, frisch = true; float[] fest; ModelInstance bild; }
    static final class Brocken { final Vector3 p = new Vector3(), v = new Vector3(), achse = new Vector3(); float dreh, grad, t; int farbe; }
    static final class Staub { final Vector3 p = new Vector3(), v = new Vector3(); float t, gross; }
    private final GameWorld w; private float x, y, z; private boolean da; private final Array<Haus> haeuser = new Array<>(); private final Array<Brocken> brocken = new Array<>(); private final Array<Staub> staub = new Array<>();
    private boolean ich, fremd; private float a = .3f, r = 15, dreh, netzT, fremdT, klang, lohnT; private int lohn; private final Vector3 kugel = new Vector3(), kv = new Vector3(), spitze = new Vector3(), v = new Vector3(); private final StringBuilder weg = new StringBuilder();
    private ModelInstance turm, ausleger, ball, glied, zaun; private Array<ModelInstance> tafel; private final ModelInstance[] stein = new ModelInstance[12]; private ModelInstance wolke;

    public static Abriss get(GameWorld w) { return w.system(Abriss.class); }
    public Abriss(GameWorld w) { this.w = w; }
    public static void install(ch.blockcity.GameScreen s) { s.hud.overlays.add(get(s.world)); }
    public Vector3 ort() { return new Vector3(x + 4.5f, y, z + 4.5f); }

    // ---------------------------------------------------------------- Aufstellen
    public void aufstellen() {
        CityMap m = w.city; int cx = CityMap.cellOf(3560), cz = CityMap.cellOf(4460); suche: for (int q = 0; q < 160; q++) for (int i = -q; i <= q; i++) for (int j = -q; j <= q; j += Math.abs(i) == q ? 1 : Math.max(1, 2 * q)) if (gut(m, cx + i, cz + j)) { x = CityMap.cellCenter(cx + i); z = CityMap.cellCenter(cz + j); da = true; for (int b = -3; b <= 3; b++) for (int c = -3; c <= 3; c++) m.tiles[CityMap.idx(cx + i + b, cz + j + c)] = CityMap.WERKHOF; break suche; }
        if (!da) return; y = m.boden(x, z); m.plaetze.reserviere(Plaetze.platz("Abbruch", x, z, 0, 0, 0, 27, 27)); m.fest(x - 2, y, z - 2, x + 2, y + 15, z + 2); m.pois.add(new CityMap.PointOfInterest("landmark", "Abbruchplatz", x + 4.5f, z + 4.5f));
        for (int i = 0; i < 3; i++) { Haus h = new Haus(); float g = .75f + i * MathUtils.PI2 / 3; h.x = x + MathUtils.sin(g) * 17.5f; h.z = z + MathUtils.cos(g) * 17.5f; h.y = m.boden(h.x, h.z); h.art = i; haeuser.add(h); bauen(h); } spitze(); kugel.set(spitze).add(0, -SEIL, 0);
    }
    private boolean gut(CityMap m, int cx, int cz) { float h = m.boden(CityMap.cellCenter(cx), CityMap.cellCenter(cz)); for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++) { if (!CityMap.inside(cx + i, cz + j)) return false; byte t = m.tile(cx + i, cz + j); if (t != CityMap.GRASS && t != CityMap.PARK && t != CityMap.WERKHOF && t != CityMap.TREE) return false; float px = CityMap.cellCenter(cx + i), pz = CityMap.cellCenter(cz + j); if (Math.abs(i) < 4 && Math.abs(j) < 4 && (Math.abs(m.boden(px, pz) - h) > .7f || m.oben(px, pz, 1e6f) > -500 || m.plaetze.belegt(px, pz, 3))) return false; } return true; }
    private static int nr(int i, int j, int k) { return (j * NZ + k) * NX + i; }
    /** 1 Mauer, 2 Fenster, 3 Tür, 4 Boden, 5 Dach. */
    private void bauen(Haus h) {
        int hoch = h.art == 1 ? NY : NY - 1; h.voll = 0; for (int j = 0; j < NY; j++) for (int k = 0; k < NZ; k++) for (int i = 0; i < NX; i++) { boolean rand = i == 0 || k == 0 || i == NX - 1 || k == NZ - 1; byte t = 0; if (j < hoch - 1) t = rand ? (byte) (j == 0 && i == 2 && k == NZ - 1 ? 3 : j % 2 == 1 && ((i % 2 == 1) != (k % 2 == 1)) ? 2 : 1) : j == 2 ? (byte) 4 : 0; else if (j == hoch - 1) t = 5; h.stein[nr(i, j, k)] = t; if (t != 0) h.voll++; }
        h.da = h.voll; h.fertig = false; h.frisch = true; h.neuT = 0; if (h.fest == null) { float b = NX * S / 2, t = NZ * S / 2; h.fest = new float[]{h.x - b, h.y, h.z - t, h.x + b, h.y + hoch * S, h.z + t}; w.city.stelle(h.fest); }
    }
    private static final int[][] FARBE = {{0xb8563c, 0x9c4632}, {0xd8c49a, 0xc4ae82}, {0x8a9aa8, 0x76869a}};
    private int farbe(Haus h, int t, int n) { return switch (t) { case 2 -> 0x5f8fb4; case 3 -> 0x5a3a22; case 4 -> 0x8a6a44; case 5 -> h.art == 1 ? 0x4a5058 : 0x6e3428; default -> FARBE[h.art][(n * 7 + n / 5) % 3 == 0 ? 1 : 0]; }; }

    // ---------------------------------------------------------------- Kran
    private void spitze() { spitze.set(x + MathUtils.sin(a) * r, y + SPITZE, z + MathUtils.cos(a) * r); }
    @Override public void update(GameWorld world, float dt) {
        if (!da) return; Player p = w.player; float d = Vector3.dst2(x, 0, z, p.pos.x, 0, p.pos.z); if (d > 300 * 300 || w.city.fremd != null) { if (ich) aussteigen(false); return; } klang -= dt; if (fremdT > 0) fremdT -= dt; if (lohnT > 0) lohnT -= dt;
        for (Haus h : haeuser) if (h.fertig && (h.neuT += dt) > NEU && (d > 60 * 60 || h.neuT > NEU + 60)) { if (Vector3.dst2(h.x, 0, h.z, p.pos.x, 0, p.pos.z) > 9 * 9) bauen(h); }
        if (ich) { if (p.dead || p.vehicle != null) { aussteigen(false); } else fahren(p, dt); } else if (!p.dead && p.vehicle == null && w.city.keller == null && !ch.blockcity.economy.MenuUi.isOpen() && d < 5.6f * 5.6f && p.pos.y < y + 3) { p.claimAction(fremdT > 0 ? "BESETZT" : "ABRISSKRAN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; if (fremdT <= 0) { ich = true; dreh = 0; p.vel.setZero(); AudioSystem.play(w, "door", 1); w.toast("Joystick dreht und schiebt den Ausleger. Hol Schwung, dann triff die Häuser.", 6, GOLD); } } }
        if (fremdT <= 0) schwingen(dt); steine(dt);
    }
    private void aussteigen(boolean stehen) { ich = false; w.camera.override = false; fahrt(false); if (stehen) { w.player.pos.set(x + 4.6f, y + .05f, z + 4.6f); w.player.vel.setZero(); w.player.gesteT = 0; } w.camera.snapTo(w); }
    private void fahrt(boolean an) { ch.blockcity.GameScreen g = ch.blockcity.GameScreen.current; if (g != null) g.touch.fahrt = an; }
    private void fahren(Player p, float dt) {
        var c = w.controls; fahrt(true); p.claimAction("AUSSTEIGEN"); if (c.actionPressed) { c.actionPressed = false; aussteigen(true); return; } float mx = c.moveX, my = c.moveY; c.moveX = c.moveY = 0; c.jump = c.fire = false;
        dreh += (-mx * .72f - dreh) * Math.min(1, dt * 2.6f); a += dreh * dt; r = MathUtils.clamp(r + my * 11 * dt, 8, 25); spitze(); p.pos.set(x + MathUtils.sin(a) * 1.6f, y + 12.4f, z + MathUtils.cos(a) * 1.6f); p.vel.setZero(); p.onGround = true; p.yaw = a; p.geste = 8; p.gesteT = .3f;
        var cam = w.camera; cam.override = true; float t = Math.min(1, dt * 4); v.set(x - MathUtils.sin(a) * 13 - MathUtils.cos(a) * 11, y + 18, z - MathUtils.cos(a) * 13 + MathUtils.sin(a) * 11); if (cam.overridePos.dst2(v) > 80 * 80) cam.overridePos.set(v); else cam.overridePos.lerp(v, t); v.set(spitze.x, y + 5, spitze.z); if (cam.overrideLook.dst2(v) > 80 * 80) cam.overrideLook.set(v); else cam.overrideLook.lerp(v, t); cam.overrideFov = 60; cam.overrideUp.set(0, 1, 0);
        if ((netzT -= dt) <= 0 && Netz.zusammen()) { netzT = .12f; Netz.inst.sende("XA|" + f(a) + "|" + f(r) + "|" + f(kugel.x) + "|" + f(kugel.y) + "|" + f(kugel.z)); }
    }
    private static String f(float q) { return String.valueOf(Math.round(q * 100) / 100f); }
    /** Die Kugel ist ein Pendel an einem straffen Seil. Trifft sie einen Klotz, nimmt sie ihn mit und wird etwas langsamer. */
    private void schwingen(float dt) {
        int n = 6; float h = Math.min(dt, .05f) / n; for (int q = 0; q < n; q++) {
            kv.y -= 9.8f * 2.3f * h; kv.scl(1 - .28f * h); kugel.mulAdd(kv, h); v.set(kugel).sub(spitze); float l = v.len(); if (l > SEIL) { v.scl(1 / l); kugel.set(spitze).mulAdd(v, SEIL); float aus = kv.dot(v); // Das Seil zieht mit der Spitze mit
                float sx = MathUtils.cos(a) * r * dreh, sz = -MathUtils.sin(a) * r * dreh, soll = ich ? v.x * sx + v.z * sz : 0; if (aus > soll) kv.mulAdd(v, soll - aus); if (l > SEIL + .02f) kv.mulAdd(v, -(l - SEIL) * 6); }
            if (kugel.y < y + KUGEL) { kugel.y = y + KUGEL; if (kv.y < 0) kv.y = 0; kv.scl(.97f); } if (ich) treffen();
        } if (ich && weg.length() > 0) { if (Netz.zusammen()) Netz.inst.sende("XB" + weg); weg.setLength(0); }
    }
    private void treffen() {
        for (int g = 0; g < haeuser.size; g++) { Haus h = haeuser.get(g); if (h.da == 0 || Math.abs(kugel.x - h.x) > 6 || Math.abs(kugel.z - h.z) > 6) continue; boolean los = false; float ox = h.x - NX * S / 2, oz = h.z - NZ * S / 2; int i0 = (int) Math.floor((kugel.x - KUGEL - ox) / S), i1 = (int) Math.floor((kugel.x + KUGEL - ox) / S), j0 = (int) Math.floor((kugel.y - KUGEL - h.y) / S), j1 = (int) Math.floor((kugel.y + KUGEL - h.y) / S), k0 = (int) Math.floor((kugel.z - KUGEL - oz) / S), k1 = (int) Math.floor((kugel.z + KUGEL - oz) / S);
            for (int j = Math.max(0, j0); j <= Math.min(NY - 1, j1); j++) for (int k = Math.max(0, k0); k <= Math.min(NZ - 1, k1); k++) for (int i = Math.max(0, i0); i <= Math.min(NX - 1, i1); i++) { int o = nr(i, j, k); if (h.stein[o] == 0) continue; float v2 = kv.len(); if (v2 < 2.6f) { v.set(kugel.x - (ox + (i + .5f) * S), 0, kugel.z - (oz + (k + .5f) * S)).nor(); float s = kv.dot(v); if (s < 0) kv.mulAdd(v, -1.3f * s); kugel.mulAdd(v, .04f); continue; } loesen(h, g, i, j, k, kv.x * .8f, kv.y * .5f + 2, kv.z * .8f); kv.scl(.955f); los = true; }
            if (los) { stuetzen(h, g); krach(MathUtils.clamp(kv.len() / 14, .35f, 1)); w.camera.shake(.16f); verdienen(h); }
        }
    }
    private void krach(float laut) { if (klang > 0) return; klang = .11f; AudioSystem.playAt("crash", kugel, laut); }
    private int offen;
    private void verdienen(Haus h) { int g = offen * LOHN; offen = 0; if (g > 0) { w.addMoney(g, null); lohn = lohnT > 0 ? lohn + g : g; lohnT = 1.6f; } if (!h.fertig && h.da < h.voll * .22f) { h.fertig = true; h.neuT = 0; if (h.fest != null) { w.city.nimm(h.fest); h.fest = null; } w.addMoney(BONUS, "Haus abgebrochen"); Achievements.gib(w, "Kein Stein auf dem andern"); AudioSystem.play("erfolg", .8f, 1); } else if (h.fest != null && h.da < h.voll * .6f) { w.city.nimm(h.fest); h.fest = null; } }
    private void loesen(Haus h, int g, int i, int j, int k, float vx, float vy, float vz) {
        int o = nr(i, j, k), t = h.stein[o]; if (t == 0) return; h.stein[o] = 0; h.da--; h.frisch = true; offen++; if (ich) weg.append('|').append(g * N + o); Brocken b = brocken.size > 240 ? brocken.removeIndex(0) : new Brocken(); b.p.set(h.x + (i + .5f - NX / 2f) * S, h.y + (j + .5f) * S, h.z + (k + .5f - NZ / 2f) * S); b.v.set(vx + MathUtils.random(-1.6f, 1.6f), vy + MathUtils.random(-.6f, 1.6f), vz + MathUtils.random(-1.6f, 1.6f)); b.achse.set(MathUtils.random(-1f, 1), MathUtils.random(-1f, 1), MathUtils.random(-1f, 1)).nor(); b.dreh = MathUtils.random(60, 340); b.grad = 0; b.t = 0; b.farbe = h.art * 4 + (t == 2 ? 1 : t == 5 ? 2 : t == 4 || t == 3 ? 3 : 0); brocken.add(b); if (MathUtils.randomBoolean(.35f)) puff(b.p, 1.4f);
    }
    private void puff(Vector3 p, float gross) { if (staub.size > 60) return; Staub s = new Staub(); s.p.set(p); s.v.set(MathUtils.random(-1.2f, 1.2f), MathUtils.random(.6f, 2), MathUtils.random(-1.2f, 1.2f)); s.gross = gross; staub.add(s); }
    private final int[] kosten = new int[N];
    /** Jeder Klotz braucht einen Weg zum Boden und darf höchstens drei Klötze weit überhängen. */
    private void stuetzen(Haus h, int g) {
        for (int runde = 0; runde < 2; runde++) { java.util.Arrays.fill(kosten, 99); for (int k = 0; k < NZ; k++) for (int i = 0; i < NX; i++) if (h.stein[nr(i, 0, k)] != 0) kosten[nr(i, 0, k)] = 0; boolean neu = true; while (neu) { neu = false; for (int j = 0; j < NY; j++) for (int k = 0; k < NZ; k++) for (int i = 0; i < NX; i++) { int o = nr(i, j, k); if (h.stein[o] == 0) continue; int c = kosten[o]; if (j > 0) c = Math.min(c, kosten[nr(i, j - 1, k)]); if (j < NY - 1) c = Math.min(c, kosten[nr(i, j + 1, k)] + 1); if (i > 0) c = Math.min(c, kosten[nr(i - 1, j, k)] + 1); if (i < NX - 1) c = Math.min(c, kosten[nr(i + 1, j, k)] + 1); if (k > 0) c = Math.min(c, kosten[nr(i, j, k - 1)] + 1); if (k < NZ - 1) c = Math.min(c, kosten[nr(i, j, k + 1)] + 1); if (c < kosten[o]) { kosten[o] = c; neu = true; } } }
            boolean fiel = false; for (int j = 0; j < NY; j++) for (int k = 0; k < NZ; k++) for (int i = 0; i < NX; i++) { int o = nr(i, j, k); if (h.stein[o] != 0 && kosten[o] > 3) { loesen(h, g, i, j, k, 0, -1, 0); fiel = true; } } if (!fiel) break; }
    }
    private void steine(float dt) {
        for (int i = brocken.size - 1; i >= 0; i--) { Brocken b = brocken.get(i); b.t += dt; if (b.t > 9) { brocken.removeIndex(i); continue; } if (b.t > 1 && b.v.len2() < .02f) continue; b.v.y -= 17 * dt; b.p.mulAdd(b.v, dt); b.grad += b.dreh * dt; float g = w.city.boden(b.p.x, b.p.z) + S * .42f; if (b.p.y < g) { b.p.y = g; if (b.v.y < -5) { krach(.4f); if (MathUtils.randomBoolean(.4f)) puff(b.p, 1.8f); } b.v.y = b.v.y < -3 ? -b.v.y * .25f : 0; b.v.x *= .55f; b.v.z *= .55f; b.dreh *= .45f; } }
        for (int i = staub.size - 1; i >= 0; i--) { Staub s = staub.get(i); s.t += dt; if (s.t > 1.5f) staub.removeIndex(i); else { s.p.mulAdd(s.v, dt); s.v.scl(1 - dt * 1.4f); } }
    }
    public void vonNetz(String[] p) {
        if (!da) return; if (p[1].equals("XA")) { fremdT = 1.2f; a = Float.parseFloat(p[2]); r = Float.parseFloat(p[3]); spitze(); v.set(Float.parseFloat(p[4]), Float.parseFloat(p[5]), Float.parseFloat(p[6])); kugel.lerp(v, .8f); return; }
        for (int i = 2; i < p.length; i++) { int q = Integer.parseInt(p[i]); if (q < 0 || q >= N * haeuser.size) continue; Haus h = haeuser.get(q / N); int o = q % N; loesen(h, q / N, o % NX, o / (NX * NZ), o / NX % NZ, 0, 0, 0); if (h.fest != null && h.da < h.voll * .6f) { w.city.nimm(h.fest); h.fest = null; } if (h.da < h.voll * .22f) h.fertig = true; } offen = 0; krach(.7f);
    }

    // ---------------------------------------------------------------- Bild
    private void modelle() {
        int o = 0xf0b429, g = 0x3a3f46; Bau b = new Bau(); for (int s = -1; s <= 1; s += 2) { b.q(0x1c1e22, s * 1.7f, .55f, 0, 1, 1.1f, 5.4f).q(g, s * 1.7f, .55f, 0, 1.06f, .5f, 4.2f); for (int i = -2; i <= 2; i++) b.q(0x5a6068, s * 2.22f, .5f, i * .95f, .06f, .55f, .55f); } b.q(g, 0, 1.3f, 0, 3.2f, .7f, 3.4f); for (int s = -1; s <= 1; s += 2) for (int e = -1; e <= 1; e += 2) { b.q(o, s * .95f, 6.6f, e * .95f, .22f, 10, .22f); for (float h = 1.8f; h < 11; h += 1.9f) { b.q(o, 0, h, e * .95f, 1.9f, .14f, .14f).q(o, s * .95f, h, 0, .14f, .14f, 1.9f); } } b.q(g, 0, 11.8f, 0, 2.6f, .4f, 2.6f); turm = ch.blockcity.render.Glanz.draussen(new ModelInstance(b.modell(Bau.matt())));
        b = new Bau(); b.q(o, 0, 13.6f, -1.8f, 2.4f, 2.2f, 3).q(g, 0, 13.4f, -4.2f, 2.8f, 2.2f, 1.8f).q(o, 0, 12.2f, 0, 2.6f, .5f, 4).q(0xe8ecee, 0, 12.4f, 1.6f, 1.9f, .1f, 1.8f).q(0xe8ecee, 0, 14.7f, 1.6f, 2.1f, .2f, 2); for (int s = -1; s <= 1; s += 2) b.q(o, s * .95f, 13.5f, .7f, .12f, 2.3f, .12f).q(o, s * .95f, 13.5f, 2.5f, .12f, 2.3f, .12f); b.q(0x9ac8e0, 0, 13.9f, 2.52f, 1.8f, 1.2f, .05f); ausleger = new ModelInstance(b.modell(Bau.matt()));
        ball = new ModelInstance(new Bau().kugel((nx, ny, nz) -> ny > .55f ? 0x5a6068 : 0x2c3036, 0, 0, 0, KUGEL, 1, 10, 7, -2).q(0x6a7078, 0, KUGEL + .1f, 0, .5f, .4f, .5f).modell(Bau.matt())); glied = new ModelInstance(new Bau().q(0xffffff, 0, .5f, 0, 1, 1, 1).modell(Bau.matt())); wolke = new ModelInstance(new Bau().q(0xcfc4b4, 0, 0, 0, 1, 1, 1).modell(Bau.glas(.45f)));
        for (int h = 0; h < 3; h++) for (int t = 0; t < 4; t++) { int f = t == 0 ? FARBE[h][0] : t == 1 ? 0x5f8fb4 : t == 2 ? h == 1 ? 0x4a5058 : 0x6e3428 : 0x8a6a44; stein[h * 4 + t] = new ModelInstance(new Bau().q(f, 0, 0, 0, S * .92f, t == 1 ? S * .5f : S * .92f, t == 1 ? S * .4f : S * .92f).modell(Bau.matt())); }
        b = new Bau(); for (int i = 0; i < 4; i++) { b.ort(0, 0, 0, i * 90); for (int k = -6; k <= 6; k++) { if (i == 0 && Math.abs(k) < 2) continue; b.q(0x5a6068, k * 4, .55f, 26.5f, .14f, 1.1f, .14f); if (k < 6 && !(i == 0 && (k == -2 || k == 1))) for (int q = 0; q < 5; q++) b.q(q % 2 == 0 ? 0xd8342a : 0xf4f4f0, k * 4 + .4f + q * .8f, .85f, 26.5f, .8f, .28f, .08f); } } b.ort().q(0x6a4526, -3.2f, 1.6f, 27.4f, .2f, 3.2f, .2f).q(0x6a4526, 3.2f, 1.6f, 27.4f, .2f, 3.2f, .2f); Lichter l = new Lichter(); l.schild(b, "ABBRUCH", 0, 2.2f, 27.4f, .2f, 0xffc040); zaun = ch.blockcity.render.Glanz.draussen(new ModelInstance(b.modell(Bau.matt()))); tafel = l.fertig();
    }
    private ModelInstance hausbild(Haus h) {
        Bau b = new Bau(); for (int j = 0; j < NY; j++) for (int k = 0; k < NZ; k++) for (int i = 0; i < NX; i++) { int o = nr(i, j, k), t = h.stein[o]; if (t == 0) continue; float px = (i + .5f - NX / 2f) * S, py = (j + .5f) * S, pz = (k + .5f - NZ / 2f) * S; int f = farbe(h, t, o); if (t == 2 || t == 3) { boolean quer = k == 0 || k == NZ - 1; b.q(farbe(h, 1, o), px, py, pz, S, S, S); for (int s = -1; s <= 1; s += 2) { if (t == 2) { if (quer) b.q(0xf0ece0, px, py, pz + s * S / 2, 1.16f, 1.16f, .08f).q(f, px, py, pz + s * (S / 2 + .03f), .92f, .92f, .08f); else b.q(0xf0ece0, px + s * S / 2, py, pz, .08f, 1.16f, 1.16f).q(f, px + s * (S / 2 + .03f), py, pz, .08f, .92f, .92f); } else b.q(f, px, py - .08f, pz + s * S / 2, 1, 1.42f, .08f); } } else if (t == 5) b.q(f, px, py, pz, i == 0 || i == NX - 1 ? S + .02f : S, S, S).q(Bau.heller(f, 1.18f), px, py + S * .42f, pz, S + .3f, .18f, S + .3f); else b.q(f, px, py, pz, S, S, S); }
        if (h.bild != null) { Wiederholung.vergiss(h.bild.model); h.bild.model.dispose(); } h.bild = b.leer() ? null : new ModelInstance(b.modell(Bau.matt())); if (h.bild != null) h.bild.transform.setToTranslation(h.x, h.y, h.z); h.frisch = false; return h.bild;
    }
    private void strebe(RenderContext ctx, float ax, float ay, float az, float bx, float by, float bz, float dick, Color c) { v.set(bx - ax, by - ay, bz - az); float l = v.len(); glied.transform.setToTranslation(ax, ay, az).rotate(Vector3.Y, v.scl(1 / l)).scale(dick, l, dick); ((com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute) glied.materials.first().get(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.Diffuse)).color.set(c); ctx.batch.render(glied, ctx.env); ctx.batch.flush(); }
    private static final Color GELB = new Color(.94f, .7f, .16f, 1), DUNKEL = new Color(.14f, .15f, .17f, 1);
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (!da || w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; float d = Vector3.dst2(x, 0, z, c.x, 0, c.z); if (d > Math.min(320 * 320, ctx.viewDistance * ctx.viewDistance)) return; if (turm == null) modelle(); float grad = a * MathUtils.radiansToDegrees;
        turm.transform.setToTranslation(x, y, z); ctx.batch.render(turm, ctx.env); ausleger.transform.setToTranslation(x, y, z).rotate(0, 1, 0, grad); ctx.batch.render(ausleger, ctx.env); zaun.transform.setToTranslation(x, y, z); ctx.batch.render(zaun, ctx.env); for (ModelInstance m : tafel) { m.transform.setToTranslation(x, y, z); ctx.batch.render(m, ctx.env); }
        for (Haus h : haeuser) { if (h.frisch) hausbild(h); if (h.bild != null) ctx.batch.render(h.bild, ctx.env); }
        float s = MathUtils.sin(a), k = MathUtils.cos(a), fx = x + s * 1.9f, fz = z + k * 1.9f; for (int e = -1; e <= 1; e += 2) { strebe(ctx, fx + k * e * .55f, y + 12.6f, fz - s * e * .55f, spitze.x + k * e * .18f, spitze.y, spitze.z - s * e * .18f, .26f, GELB); strebe(ctx, x - s * 3 + k * e * .5f, y + 16.2f, z - k * 3 - s * e * .5f, spitze.x, spitze.y + .2f, spitze.z, .06f, DUNKEL); strebe(ctx, x - s * 1.4f + k * e * .6f, y + 14.6f, z - k * 1.4f - s * e * .6f, x - s * 3 + k * e * .5f, y + 16.2f, z - k * 3 - s * e * .5f, .18f, GELB); } int n = 6; for (int i = 1; i < n; i++) { float t = i / (float) n, u = .55f + (.18f - .55f) * t; float px = MathUtils.lerp(fx, spitze.x, t), py = MathUtils.lerp(y + 12.6f, spitze.y, t), pz = MathUtils.lerp(fz, spitze.z, t); strebe(ctx, px - k * u, py, pz + s * u, px + k * u, py, pz - s * u, .14f, GELB); }
        strebe(ctx, spitze.x, spitze.y, spitze.z, kugel.x, kugel.y + KUGEL, kugel.z, .1f, DUNKEL); ball.transform.setToTranslation(kugel); ctx.batch.render(ball, ctx.env);
        for (Brocken b : brocken) { if (!ctx.cam.frustum.sphereInFrustum(b.p, 1.5f)) continue; float g = b.t > 8 ? Math.max(.01f, 9 - b.t) : 1; ModelInstance m = stein[b.farbe]; m.transform.setToTranslation(b.p).rotate(b.achse, b.grad).scale(g, g, g); ctx.batch.render(m, ctx.env); ctx.batch.flush(); }
        for (Staub q : staub) { float g = q.gross * (.6f + q.t * 1.5f); wolke.transform.setToTranslation(q.p).rotate(0, 1, 0, q.t * 60).scale(g, g, g); ((com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute) wolke.materials.first().get(com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute.Type)).opacity = .45f * (1 - q.t / 1.5f); ctx.batch.render(wolke, ctx.env); ctx.batch.flush(); }
    }
    @Override public void draw(GameWorld world, Hud hud) { if (!ich || w.paused || hud.hideHud) return; int voll = 0, n = 0; for (Haus h : haeuser) { voll += h.voll; n += h.fertig ? 0 : h.da; } Spass.tafel(hud, n == 0 ? "ALLES WEG" : "NOCH " + n + " KLÖTZE", n == 0 ? "DIE GEMEINDE STELLT BALD NEUE HÄUSER HIN" : LOHN + " CHF PRO KLOTZ, " + BONUS + " FÜR EIN GANZES HAUS", GOLD); if (lohnT > 0) hud.drawText("+" + lohn, hud.W() / 2, hud.H() * .72f, 1.5f, GRUEN, 1); }
    /** Nur für Tests. */
    public String debug(String b) { switch (b) { case "hin" -> { w.player.pos.set(x + 3.5f, y + .1f, z + 3.5f); w.player.yaw = w.camera.yaw = -2.3f; w.camera.snapTo(w); } case "weit" -> { w.player.pos.set(x + 4, y + .1f, z + 38); w.player.yaw = w.camera.yaw = 3.14f; w.camera.snapTo(w); } case "rein" -> ich = true; case "raus" -> aussteigen(true); default -> { } } int n = 0; for (Haus h : haeuser) n += h.da; return "[ABRISS] " + da + " " + x + "," + z + " Klötze " + n + " Brocken " + brocken.size + " Kugel " + kugel + " Tempo " + kv.len(); }
}
