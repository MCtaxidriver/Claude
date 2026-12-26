package ch.blockcity.verkehr;

import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.boats.Boat;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.Berufe;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.Places;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Drei Berufe für weite Wege: Lokführer im IC 7, Pilotin vom Flugtaxi, Retter auf dem See. */
public final class Weitdienst extends Mission {
    private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1), GELB = new Color(1, .8f, .1f, 1), HAUT = new Color(.95f, .78f, .62f, 1);
    private final int b; private int nr, verdient, fehler, halt; private float warte, uhr, sinken; private boolean dabei; private Vehicle v; private final Vector3 ort = new Vector3(); private final Array<Vector3> leute = new Array<>(); private Character gast; private Vector3 land;
    public Weitdienst(int beruf) { super(Berufe.ID[beruf], Berufe.NAME[beruf]); b = beruf; isJob = true; giver = beruf == Berufe.LOK ? "BLOCKBAHN" : beruf == Berufe.HELI ? "Flugtaxi Zentrale" : "Seerettung"; intro = Berufe.TEXT[beruf]; }
    private void geld(int grund, String text) { int l = Berufe.lohn(b, grund); verdient += l; lohn(l, text); Berufe.punkt(w, b); }
    private void feierabend() { clearTarget(); extra.clear(); progress = timer = -1; info = null; successText = "Schicht fertig, " + verdient + " CHF verdient."; if (verdient > 0) succeed(); else fail("Heute war nicht dein Tag."); }

    @Override protected void onStart() {
        nr = verdient = fehler = 0; dabei = false; v = null; gast = null; leute.clear(); Vector3 p = w.player.pos;
        if (b == Berufe.LOK) { Bahn a = Bahn.get(w); int h = 0; for (int i = 0; i < a.halte.size; i++) if (a.halte.get(i).platz.dst2(p) < a.halte.get(h).platz.dst2(p)) h = i; a.fuehrerAn(h); halt = a.haltNach(h); warte = 2; w.toast("Du sitzt im Führerstand am Bahnhof " + Linie.schoen(a.halte.get(h).name), 4, GOLD); return; }
        if (b == Berufe.HELI) { if (w.player.vehicle instanceof Helicopter h) v = h; else { Places.nearestRoad(w.city, p.x, p.z, ort); v = Helicopter.create(w, false, ort.x, w.groundHeight(ort.x, ort.z, 0), ort.z, Places.roadYaw(w.city, ort.x, ort.z)); ownVehicles.add(v); } if (w.player.vehicle != v) { stage = 0; setTarget(v.pos, 4); objective = "Steig in den Heli"; } else flug(); return; }
        land = wasserplatz(p, ort); if (land == null) { fail("Hier in der Nähe ist kein Wasser."); return; } if (w.player.vehicle instanceof Boat x) v = x; else { v = Boat.create(w, Boat.SPEED, ort.x, ort.z, MathUtils.atan2(ort.x - land.x, ort.z - land.z)); ownVehicles.add(v); } if (w.player.vehicle != v) { setTarget(v.pos, 5); objective = "Geh zum Ufer und steig ins Rettungsboot"; } else see();
    }
    /** Nächster Platz mit offenem Wasser und das Ufer dazu. */
    private Vector3 wasserplatz(Vector3 p, Vector3 o) {
        CityMap m = w.city; int cx = CityMap.cellOf(p.x), cz = CityMap.cellOf(p.z); for (int r = 1; r < 170; r++) for (int k = 0; k < 8 * r; k += 2) { int s = k / (2 * r), t = k % (2 * r) - r, x = cx + (s == 0 ? t : s == 1 ? r : s == 2 ? -t : -r), z = cz + (s == 0 ? -r : s == 1 ? t : s == 2 ? r : -t); if (!offen(x, z, 2)) continue; Vector3 l = Places.nearestWalkable(m, CityMap.cellCenter(x), CityMap.cellCenter(z), new Vector3()); if (l.dst(CityMap.cellCenter(x), l.y, CityMap.cellCenter(z)) > 45) continue; o.set(CityMap.cellCenter(x), 0, CityMap.cellCenter(z)); return l; } return null;
    }
    private boolean offen(int x, int z, int r) { if (x < r || z < r || x >= CityMap.SIZE - r || z >= CityMap.SIZE - r) return false; for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) if (w.city.tile(x + i, z + j) != CityMap.WATER) return false; return true; }
    private void see() { stage = 1; timer = 210; for (int i = 0; i < 4000 && leute.size < 5; i++) { float a = w.rnd.nextFloat() * MathUtils.PI2, d = 70 + w.rnd.nextFloat() * (120 + i * .1f), x = v.pos.x + MathUtils.sin(a) * d, z = v.pos.z + MathUtils.cos(a) * d; if (offen(CityMap.cellOf(x), CityMap.cellOf(z), 1)) leute.add(new Vector3(x, 0, z)); } sinken = leute.size; }
    private void flug() {
        stage = 1; warte = 0; Vector3 p = v.pos; float min = dabei ? 420 : 160, max = dabei ? 1000 : 380; ort.set(p.x, 0, p.z); for (int i = 0; i < 200; i++) if (Places.randomCurbAround(w.city, w.rnd, p.x, p.z, min, max, ort)) break; Places.nearestRoad(w.city, ort.x, ort.z, ort); setTarget(ort, 13); ownPeople.clear(); gast = null;
        if (!dabei) gast = makePerson(ort.x + 7, ort.z + 3, new Color(.3f + w.rnd.nextFloat() * .6f, .3f + w.rnd.nextFloat() * .5f, .5f, 1), new Color(.2f, .22f, .32f, 1)); else timer = 70 + playerDist(ort.x, ort.z) / 14; targetColor.set(dabei ? .3f : 1, dabei ? 1 : .85f, .3f, 1);
    }
    @Override public void update(float dt) {
        uhr += dt; if (b == Berufe.LOK) { lok(dt); return; } if (v == null || v.dead || v.removed) { fail("Dein Dienstfahrzeug ist kaputt."); return; }
        if (stage == 0) { setTarget(v.pos, 4); if (w.player.vehicle == v) { if (b == Berufe.HELI) flug(); else see(); } else if (playerDist(v.pos.x, v.pos.z) > 1500) fail("Du bist weggelaufen."); return; }
        if (w.player.vehicle != v) { objective = "Zurück ins Dienstfahrzeug"; setTarget(v.pos, 4); warte += dt; if (warte > 25) feierabend(); return; }
        if (b == Berufe.HELI) { heli(dt); return; }
        // See
        if (leute.size > 0) { Vector3 n = null; extra.clear(); for (Vector3 q : leute) { extra.add(q); if (n == null || q.dst2(v.pos) < n.dst2(v.pos)) n = q; } setTarget(n, 9); targetPillar = true; objective = "Hol die Leute aus dem Wasser (" + (int) (sinken - leute.size) + " / " + (int) sinken + ")"; progress = 1 - leute.size / sinken; if (Places.dist2d(v.pos, n.x, n.z) < 9) { leute.removeValue(n, true); AudioSystem.play(w, "pickup", .8f); geld(180, new String[]{"Gerettet, mitsamt Luftmatratze", "Gerettet", "Gerettet, das Glace leider nicht", "Gerettet, er wollte nur baden", "Gerettet"}[leute.size % 5]); } return; }
        extra.clear(); setTarget(land, 34); objective = "Bring alle ans Ufer"; if (playerDist(land.x, land.z) < 34) { geld(600, "Alle an Land"); feierabend(); }
    }
    private void heli(float dt) {
        setTarget(ort, 13); objective = (dabei ? "Bring den Fahrgast ans Ziel und lande" : "Lande neben dem Fahrgast") + " (" + (nr + 1) + " / 3)"; float hoch = v.pos.y - w.groundHeight(v.pos.x, v.pos.z, v.pos.y); info = "Höhe " + Math.max(0, Math.round(hoch)) + " m"; if (hoch > 3) { sinken = Math.max(sinken * (1 - dt), -v.vel.y); warte = 0; return; }
        if (playerDist(ort.x, ort.z) > 15 || playerSpeed() > 3) return; if ((warte += dt) < 1.2f) return; boolean sanft = sinken < 5; sinken = 0;
        if (!dabei) { dabei = true; AudioSystem.play(w, "lift_tuer", .6f); w.toast(new String[]{"Fahrgast: Zum Zahnarzt. Fliegen Sie langsam.", "Fahrgast: Folgen Sie diesem Vogel!", "Fahrgast: Haben Sie das schon einmal gemacht?"}[nr % 3], 4, GOLD); flug(); return; }
        dabei = false; geld(500 + (sanft ? 200 : 0), sanft ? "Sanfte Landung" : "Abgesetzt, mit Rückenweh"); timer = -1; if (++nr >= 3) feierabend(); else flug();
    }
    private void lok(float dt) {
        Bahn a = Bahn.get(w); warte -= dt; if (selbst) probe(); a.fuehrerSchritt(dt, warte <= 0); float d = a.bisHalt(halt), brems = a.fv * a.fv / 15; clearTarget(); String name = a.halte.get(halt).name; if (warte > 0) { objective = "Türen auf, die Leute steigen ein"; info = null; return; } timer = -1;
        objective = d > brems * 1.12f + 8 || a.fv < 2 ? "Fahr nach " + Linie.schoen(name) + " (" + (nr + 1) + " / 3)" : "JETZT BREMSEN!"; a.zeige(d, brems); progress = MathUtils.clamp(1 - d / 2500, 0, 1);
        if (a.fv < .2f && Math.abs(d) < 16) { int g = 250 + Math.round((16 - Math.abs(d)) * 18); geld(g, Math.abs(d) < 2 ? "Auf den Meter genau" : "Halt in " + Linie.schoen(name)); AudioSystem.play(w, "lift_tuer", .8f); weiter(a); }
        else if (d < -45) { fehler++; w.toast("Durchgefahren! In " + Linie.schoen(name) + " winken sie dir nach.", 4, ROT); if (fehler > 1) { if (verdient > 0) feierabend(); else fail("Zweimal durchgefahren. Der Fahrplan weint."); return; } weiter(a); }
    }
    private void weiter(Bahn a) { nr++; warte = a.fv > 1 ? 0 : 4; if (nr >= 3) feierabend(); else halt = a.haltNach(halt); }
    /** Nur für Tests: bremst und fährt von selbst. */
    public static boolean selbst; private void probe() { Bahn a = Bahn.get(w); float d = a.bisHalt(halt), s = a.fv * a.fv / 15; a.probe(d > s + 1.2f && a.fv < 58, d <= s + .6f && a.fv > 0); }
    @Override public void cleanup() { if (b == Berufe.LOK) { Bahn.get(w).probe(false, false); Bahn.get(w).fuehrerAus(); } super.cleanup(); }
    @Override public void render3d(RenderContext ctx, MarkerRenderer mr) { if (gast != null) drawPerson(ctx, gast); for (int i = 0; i < leute.size; i++) { Vector3 q = leute.get(i); float y = -.35f + .12f * MathUtils.sin(uhr * 2 + i), a = uhr * .5f + i; mr.box(ctx, q.x, y + .35f, q.z, a, .55f, .5f, .4f, GELB); mr.box(ctx, q.x, y + .8f, q.z, a, .36f, .38f, .36f, HAUT); float arm = MathUtils.sin(uhr * 7 + i) * .3f; mr.box(ctx, q.x + MathUtils.cos(a) * .45f, y + 1 + arm * .4f, q.z - MathUtils.sin(a) * .45f, a, .14f, .7f, .14f, HAUT); mr.box(ctx, q.x, y + .12f, q.z, -a, 1.5f, .16f, 1.5f, ROT); } }
}
