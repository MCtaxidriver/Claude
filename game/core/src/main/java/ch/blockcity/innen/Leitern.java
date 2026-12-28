package ch.blockcity.innen;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntMap;

/** Auf jedes Haus ohne Dachlift führt aussen eine Leiter. Ich suche ihren Platz erst, wenn jemand in die Nähe kommt. */
public final class Leitern implements GameSystem {
    /** Eine Leiter: Fuss, Richtung zum Haus, Unter- und Oberkante, Ausstieg auf dem Dach. */
    public static final class Leiter { public float x, z, nx, nz, unten, oben, dachX, dachY, dachZ; boolean lift; }
    /** Nur für den Test: warum es an einer Wand nicht ging. */
    public static int[] WARUM;
    private static final Leiter KEINE = new Leiter();
    private final GameWorld w; private final IntMap<Leiter> bekannt = new IntMap<>(); private final Array<Leiter> nah = new Array<>(); private final IntMap<ModelInstance> bild = new IntMap<>(); private float suchT;
    private Leiter an; private boolean rauf; private float weg, tick;

    public static Leitern get(GameWorld w) { return w.system(Leitern.class); }
    public Leitern(GameWorld w) { this.w = w; }
    public boolean klettert() { return an != null; }

    /** Felsen sind zum Klettern da, Schiffe und Container haben keine Hauswand. */
    public static boolean braucht(CityMap m, int nr) { CityMap.Building b = m.buildings.get(nr); if (b == null || b.weg || "Rock".equals(b.name) || "Rebberg".equals(b.name) || "Camping".equals(b.name) || "Kieshalde".equals(b.name)) return false; Tuer t = m.tueren == null ? null : m.tueren.nachHaus[nr]; return t == null || !Stockwerke.dach(t); }
    /** Sucht rundherum eine Wand mit freiem Boden davor und einem Dach darüber, auf dem man stehen kann. Hinten ist besser als vorne neben der Tür. */
    public static Leiter suche(CityMap m, int nr) {
        CityMap.Building b = m.buildings.get(nr); Tuer t = m.tueren == null ? null : m.tueren.nachHaus[nr]; float x0 = b.x0 * CityMap.CELL, z0 = b.z0 * CityMap.CELL, x1 = b.x1 * CityMap.CELL, z1 = b.z1 * CityMap.CELL; Leiter best = null; float bs = 1e9f;
        if ("Fernsehturm".equals(b.name)) { Leiter l = new Leiter(); float mx = (x0 + x1) / 2, mz = (z0 + z1) / 2; l.x = mx; l.z = z0 - .12f; l.nz = 1; l.unten = m.boden(mx, z0 - 1); l.oben = l.dachY = 104.5f; l.dachX = mx; l.dachZ = mz - 5.5f; l.lift = true; return l; } // im Turm fährt ein Lift
        for (int s = 0; s < 4; s++) {
            int nx = s == 2 ? 1 : s == 3 ? -1 : 0, nz = s == 0 ? 1 : s == 1 ? -1 : 0; float breit = nx != 0 ? z1 - z0 : x1 - x0, tief = nx != 0 ? x1 - x0 : z1 - z0;
            for (float q = 1.2f; q <= breit - 1.1f; q += 1.3f) {
                float ax = nx > 0 ? x0 : nx < 0 ? x1 : x0 + q, az = nz > 0 ? z0 : nz < 0 ? z1 : z0 + q, fx = ax - nx * 2.2f, fz = az - nz * 2.2f; if (!CityMap.inside(CityMap.cellOf(fx), CityMap.cellOf(fz)) || m.wasser(fx, fz)) continue;
                // Von aussen nach innen gehen, bis die Wand kommt
                float wand = -9, grund = m.boden(fx, fz), hoch = -1000; for (float d = -2; d < Math.min(tief * .5f, 14); d += .2f) { float o = m.oben(ax + nx * d, az + nz * d, 1e6f); if (o > grund + 1.9f) { wand = d; hoch = o; break; } if (o > grund + .9f) break; } if (wand < -1.9f) { if (WARUM != null) WARUM[0]++; continue; }
                float px = ax + nx * (wand - .12f), pz = az + nz * (wand - .12f), vx = px - nx * .55f, vz = pz - nz * .55f; if (m.oben(vx, vz, 1e6f) > grund + 1.1f) { if (WARUM != null) WARUM[1]++; continue; } byte tile = m.tile(CityMap.cellOf(vx), CityMap.cellOf(vz)); if (tile == CityMap.TREE) continue;
                // Ausstieg: ein ebener Fleck gleich hinter der Kante, notfalls höher als sie
                float ex = 0, ey = -1000, ez = 0, eu = 9; for (float d = .8f; d < 4.4f; d += .6f) { float x = ax + nx * (wand + d), z = az + nz * (wand + d), o = m.oben(x, z, 1e6f); if (o < hoch - 2.5f) continue; float u = Math.abs(o - m.oben(x + .5f, z, 1e6f)) + Math.abs(o - m.oben(x - .5f, z, 1e6f)) + Math.abs(o - m.oben(x, z + .5f, 1e6f)) + Math.abs(o - m.oben(x, z - .5f, 1e6f)); if (u < eu - .2f) { eu = u; ex = x; ey = o; ez = z; if (u < .3f) break; } } if (ey < -500) { if (WARUM != null) WARUM[2]++; continue; }
                float preis = Math.abs(q - breit / 2) * .2f + (CityMap.roadTile(tile) ? 30 : 0) + Math.abs(ey - hoch) * 2 + eu * 2 + (hoch - grund) * .02f; if (t != null) { if (t.nx == nx && t.nz == nz) preis += 22; float d = Math.abs(px - t.x) + Math.abs(pz - t.z); if (d < 3.2f) preis += 60; } if (tile == CityMap.SIDEWALK) preis += 8; if (preis >= bs) continue;
                bs = preis; best = new Leiter(); best.x = px; best.z = pz; best.nx = nx; best.nz = nz; best.unten = grund; best.oben = Math.max(hoch, ey); best.dachX = ex; best.dachY = ey; best.dachZ = ez;
            }
        }
        return best;
    }
    private Leiter leiter(int nr) { Leiter l = bekannt.get(nr); if (l == null) { l = braucht(w.city, nr) ? suche(w.city, nr) : null; if (l == null) l = KEINE; bekannt.put(nr, l); } return l == KEINE ? null : l; }

    @Override public void update(GameWorld world, float dt) {
        Player p = w.player; if (an != null) { klettern(p, dt); return; } if (w.city.fremd != null || w.city.keller != null) { nah.clear(); return; }
        if (p.vehicle != null && Math.abs(p.vehicle.speed) > 14) return; // im Vorbeifahren sucht niemand eine Leiter
        if ((suchT -= dt) <= 0) { // pro Durchgang höchstens zwei neue Häuser, damit nichts ruckelt
            suchT = .12f; nah.clear(); int neu = 0, cx = CityMap.cellOf(p.pos.x), cz = CityMap.cellOf(p.pos.z), alt = -1; for (int r = 0; r <= 8; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) { if (Math.max(Math.abs(i), Math.abs(j)) != r || !CityMap.inside(cx + i, cz + j)) continue; int nr = w.city.buildingId[CityMap.idx(cx + i, cz + j)]; if (nr < 0 || nr == alt) continue; alt = nr; if (!bekannt.containsKey(nr) && ++neu > 2) continue; Leiter l = leiter(nr); if (l != null && !nah.contains(l, true)) nah.add(l); }
        }
        if (p.dead || p.vehicle != null || p.swimming || ch.blockcity.economy.MenuUi.isOpen()) return;
        for (Leiter l : nah) {
            float dx = p.pos.x - l.x, dz = p.pos.z - l.z; if (dx * dx + dz * dz < 1.5f * 1.5f && p.pos.y < l.unten + 1.2f) { p.claimAction(l.lift ? "LIFT" : "LEITER"); if (w.controls.actionPressed) { w.controls.actionPressed = false; los(l, true); } return; }
            dx = p.pos.x - l.dachX; dz = p.pos.z - l.dachZ; if (dx * dx + dz * dz < 1.7f * 1.7f && Math.abs(p.pos.y - l.dachY) < 1.2f && l.dachY > l.unten + 2) { p.claimAction("HINUNTER"); if (w.controls.actionPressed) { w.controls.actionPressed = false; los(l, false); } return; }
        }
    }
    public void los(Leiter l, boolean hoch) {
        if (l.lift) { Player p = w.player; AudioSystem.play(w, "klack", .6f); p.vel.setZero(); if (hoch) p.pos.set(l.dachX, l.dachY + .02f, l.dachZ); else p.pos.set(l.x, l.unten + .02f, l.z - 1.2f); p.yaw = w.camera.yaw = MathUtils.PI; w.camera.snapTo(w); w.toast(hoch ? "Aussichtsring, 104 Meter über der Stadt" : "Erdgeschoss", 3); if (hoch) ch.blockcity.missions.Achievements.gib(w, "Schwindelfrei"); return; }
        an = l; rauf = hoch; weg = hoch ? 0 : 1; tick = 0; }
    private void klettern(Player p, float dt) {
        Leiter l = an; if (p.dead) { an = null; return; } float h = l.oben - l.unten, v = Math.max(3.4f, h / 7); weg += (rauf ? 1 : -1) * dt * v / Math.max(1, h); w.controls.moveX = w.controls.moveY = 0; w.controls.jump = false; w.controls.actionPressed = false; p.vel.setZero(); p.onGround = true;
        if ((tick -= dt) <= 0) { tick = .32f; AudioSystem.playAt("klack", p.pos, .35f); if (ch.blockcity.netz.Netz.zusammen()) ch.blockcity.netz.Netz.inst.sende("GE|9"); } p.yaw = MathUtils.atan2(l.nx, l.nz); p.geste = 9; p.gesteT = .2f;
        if (rauf && weg >= 1) { an = null; p.pos.set(l.dachX, l.dachY + .02f, l.dachZ); p.gesteT = 0; w.camera.snapTo(w); if (l.dachY - l.unten > 40) ch.blockcity.missions.Achievements.gib(w, "Schwindelfrei"); return; }
        if (!rauf && weg <= 0) { an = null; p.pos.set(l.x - l.nx * .8f, l.unten + .02f, l.z - l.nz * .8f); p.gesteT = 0; return; }
        p.pos.set(l.x - l.nx * .42f, l.unten + MathUtils.clamp(weg, 0, 1) * h, l.z - l.nz * .42f);
    }

    // ---------------------------------------------------------------- Bild
    private ModelInstance bild(int h) {
        ModelInstance i = bild.get(h); if (i != null) return i; Bau b = new Bau(); int st = 0x8a929a, d = 0x6a727a; for (int s = -1; s <= 1; s += 2) b.q(st, s * .3f, h * .25f, 0, .07f, h * .5f + .9f, .07f); for (float y = .3f; y < h * .5f; y += .38f) b.q(d, 0, y, 0, .56f, .05f, .05f); for (float y = 1; y < h * .5f; y += 2.6f) for (int s = -1; s <= 1; s += 2) b.q(d, s * .3f, y, .09f, .05f, .05f, .16f);
        if (h > 12) for (float y = 2.6f; y < h * .5f; y += 1.5f) { b.q(0xd8b020, 0, y, -.72f, .7f, .05f, .05f).q(0xd8b020, .36f, y, -.38f, .05f, .05f, .7f).q(0xd8b020, -.36f, y, -.38f, .05f, .05f, .7f); } // Schutzkorb
        i = new ModelInstance(b.modell(Bau.matt())); bild.put(h, i); return i;
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; for (Leiter l : nah) { if (l.lift || Vector3.dst2(l.x, 0, l.z, c.x, 0, c.z) > 75 * 75) continue; int h = Math.max(4, MathUtils.round((l.oben - l.unten) * 2)); if (!ctx.cam.frustum.sphereInFrustum(l.x, (l.unten + l.oben) / 2, l.z, h * .3f + 1)) continue; ModelInstance i = bild(h); i.transform.setToTranslation(l.x - l.nx * .1f, l.unten, l.z - l.nz * .1f).rotateRad(Vector3.Y, MathUtils.atan2(l.nx, l.nz)); ctx.batch.render(i, ctx.env); }
        ctx.batch.flush();
    }
    /** Nur für Tests: zur nächsten Leiter stellen. */
    public String debug(String a) { if (a.equals("rauf") || a.equals("runter")) { if (nah.size > 0) { Leiter l = nah.first(); for (Leiter q : nah) if (Vector3.dst2(q.x, 0, q.z, w.player.pos.x, 0, w.player.pos.z) < Vector3.dst2(l.x, 0, l.z, w.player.pos.x, 0, w.player.pos.z)) l = q; los(l, a.equals("rauf")); } } else if (a.equals("hin") && nah.size > 0) { Leiter l = nah.first(); w.player.pos.set(l.x - l.nx * 1.2f, l.unten, l.z - l.nz * 1.2f); w.player.yaw = w.camera.yaw = MathUtils.atan2(l.nx, l.nz); w.camera.snapTo(w); } return "[LEITER] nah " + nah.size + " " + w.player.pos; }
}
