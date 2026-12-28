package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import com.badlogic.gdx.Gdx;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.entity.Car;
import ch.blockcity.city.RoadFollower;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Strassenrennen: Checkpoints entlang echter Strassen, Rennen gegen die Uhr mit Gold/Silber/Bronze. Laeuft in der normalen Welt. */
final class Race {
    int N = 7;
    static final int GOLD_PAY = 400, SILVER_PAY = 250, BRONZE_PAY = 120;
    static final float RADIUS = 20f;
    static final int COUNT = 0, RUN = 1, DONE = 2;

    final Minigames mg;
    final GameWorld w;
    boolean active;
    int phase, cp, medal;
    float t, countT, goT, gold, silver, bronze;
    int reward;
    boolean record;
    final float[] cx = new float[96], cz = new float[96];
    final RoadNetwork.Hit hit = new RoadNetwork.Hit();
    final Color cNext = new Color(0.2f, 1f, 0.4f, 1), cLater = new Color(1f, 0.9f, 0.2f, 0.6f);
    final float[][] mk = new float[2][5];
    String sTime = "", sCp = "", sRes1 = "", sRes2 = "", sRes3 = "";
    int hT = -1, hC = -1;

    // ---- Rivalen ----
    static final boolean RIVALS_ON = false; // reines Rennen gegen die Uhr: Medaillenzeit ist sichtbar, kein verwirrender Platz
    static final boolean DBG = System.getenv("BLOCKCITY_PROFILE") != null || System.getenv("BLOCKCITY_DEBUG") != null;
    static final int NR = 2, WIN_BONUS = 100;
    static final class Rival {
        Car car; ch.blockcity.entity.Character drv; final RoadFollower fol = new RoadFollower();
        int cp; float finishT = -1, stuckT, noProgT, cruise; final float[] mk = new float[5];
        float lastX, lastZ, startX, startZ, startYaw;
    }
    final Rival[] rv = new Rival[NR];
    int place = 1;
    String sPlace = "";
    int hP = -1;
    static final String[] RIV_TYPE = {"sports", "sports"};
    static final float[][] RIV_COL = {{1f, 0.2f, 0.9f}, {0.1f, 0.9f, 1f}};

    void spawnRivals(Vehicle pv) {
        if (!RIVALS_ON) return;
        float lx = (float) Math.cos(pv.yaw), lz = -(float) Math.sin(pv.yaw);
        for (int i = 0; i < NR; i++) {
            float side = i == 0 ? 3.6f : -3.6f, back = i == 0 ? -3f : -7f;
            float x = pv.pos.x + lx * side + pv.forwardX() * back, z = pv.pos.z + lz * side + pv.forwardZ() * back;
            Rival r = new Rival();
            r.car = ch.blockcity.vehicles.VehicleFactory.create(w, RIV_TYPE[i], x, z, pv.yaw, new Color(RIV_COL[i][0], RIV_COL[i][1], RIV_COL[i][2], 1f));
            r.car.trafficOwned = false;
            r.drv = ch.blockcity.missions.RoadDriver.makeDriver(w, r.car);
            r.cruise = i == 0 ? 19f : 21f;
            r.startX = r.lastX = r.car.pos.x; r.startZ = r.lastZ = r.car.pos.z; r.startYaw = pv.yaw;
            r.mk[2] = RIV_COL[i][0]; r.mk[3] = RIV_COL[i][1]; r.mk[4] = RIV_COL[i][2];
            rv[i] = r;
        }
    }

    void removeRivals() {
        for (int i = 0; i < NR; i++) {
            Rival r = rv[i]; if (r == null) continue;
            r.car.driver = null; r.drv.vehicle = null; r.car.removed = true; rv[i] = null;
        }
    }

    float progress(float x, float z, int c) {
        if (c >= N) return N * 1000f;
        float dx = cx[c] - x, dz = cz[c] - z;
        return c * 1000f - (float) Math.sqrt(dx * dx + dz * dz);
    }

    void updateRivals(float dt, Vehicle pv) {
        float pp = progress(pv.pos.x, pv.pos.z, cp);
        int ahead = 0;
        RoadNetwork rn = w.city.roads;
        for (int i = 0; i < NR; i++) {
            Rival r = rv[i]; if (r == null) continue;
            Car c = r.car;
            if (!c.dead && !c.exploded && c.maxHealth > 0) c.health = c.maxHealth; // Rivalen sind unverwundbar
            if (phase == COUNT || rn == null) { c.drive(w, 0f, 0f, true, dt); continue; }
            if (r.finishT >= 0) { c.drive(w, 0f, 0f, true, dt); ahead++; continue; }
            // Checkpoint?
            float dx = c.pos.x - cx[r.cp], dz = c.pos.z - cz[r.cp];
            if (dx * dx + dz * dz < RADIUS * RADIUS) {
                r.lastX = cx[r.cp]; r.lastZ = cz[r.cp]; r.cp++; r.noProgT = 0;
                if (r.cp >= N) { r.finishT = t; ahead++; continue; }
            }
            float rp = progress(c.pos.x, c.pos.z, r.cp);
            if (rp > pp) ahead++;
            float scale = MathUtils.clamp(1f + (pp - rp) / 500f, 0.8f, 1.25f);
            steer(rn, r, dt, scale);
            // Festgefahren / kein Fortschritt -> auf Strasse zum letzten Checkpoint setzen
            if (Math.abs(c.speed) < 1.5f || c.dead || c.exploded) r.stuckT += dt; else r.stuckT = 0;
            r.noProgT += dt;
            if (r.stuckT > 4f || r.noProgT > 35f) teleport(r);
        }
        place = 1 + ahead;
        logT += dt;
        if (logT > 3f) { logT = 0; if (DBG) for (int i = 0; i < NR; i++) if (rv[i] != null) Gdx.app.log("RACE", "rival" + i + " tgt=" + (int) cx[Math.min(rv[i].cp, N - 1)] + "," + (int) cz[Math.min(rv[i].cp, N - 1)] + " cp=" + rv[i].cp + " x=" + (int) rv[i].car.pos.x + " z=" + (int) rv[i].car.pos.z + " v=" + (int) rv[i].car.speed + " place=" + place); }
    }
    float logT;

    void teleport(Rival r) {
        Car c = r.car;
        float tx = r.cp < N ? cx[r.cp] : r.lastX, tz = r.cp < N ? cz[r.cp] : r.lastZ;
        if (c.dead || c.exploded) { c.dead = false; c.exploded = false; c.health = c.maxHealth; c.wreckAge = 0; }
        c.pos.set(r.lastX, w.groundHeight(r.lastX, r.lastZ, 0f), r.lastZ);
        c.yaw = MathUtils.atan2(tx - r.lastX, tz - r.lastZ);
        c.speed = 0; r.fol.edge = -1; r.stuckT = 0; r.noProgT = 0;
        if (DBG) Gdx.app.log("RACE", "rival teleport cp=" + r.cp);
    }

    void steer(RoadNetwork rn, Rival r, float dt, float scale) {
        Car car = r.car; RoadFollower fol = r.fol;
        if (!fol.attached()) { if (!fol.attach(rn, car.pos.x, car.pos.z, car.forwardX(), car.forwardZ(), 200f)) { car.drive(w, 0f, 0f, true, dt); return; } }
        // Route: gierig zum Checkpoint
        if (fol.nextEdge < 0 && fol.remaining(rn) < 45f) {
            int node = fol.endNode(rn), deg = rn.degree(node), be = -1; float bd = 1e18f;
            float gx = cx[Math.min(r.cp, N - 1)], gz = cz[Math.min(r.cp, N - 1)];
            for (int k = 0; k < deg; k++) {
                int e = rn.edgeAt(node, k);
                if (e == fol.edge && deg > 1) continue;
                int o = rn.otherNode(e, node);
                float dx = rn.nx[o] - gx, dz = rn.nz[o] - gz, d = dx * dx + dz * dz + (e == fol.edge ? 1e6f : 0f);
                if (d < bd) { bd = d; be = e; }
            }
            if (be >= 0) fol.forceNext(rn, be);
        }
        fol.update(rn, car.pos.x, car.pos.z, w.rnd, false, 0, 0);
        float look = 7f + Math.min(Math.abs(car.speed), 24f) * 0.55f;
        fol.target(rn, look, RoadNetwork.LANE);
        float dx = fol.tx - car.pos.x, dz = fol.tz - car.pos.z;
        float diff = MathUtils.atan2(dx, dz) - car.yaw;
        while (diff > MathUtils.PI) diff -= MathUtils.PI2;
        while (diff < -MathUtils.PI) diff += MathUtils.PI2;
        float steer = MathUtils.clamp(-diff * 2.2f, -1f, 1f);
        float target = r.cruise * scale * (Math.abs(diff) > 0.6f ? 0.45f : 1f) / (1f + fol.curve * 1.6f);
        if (fol.remaining(rn) < 12f) target = Math.min(target, 10f);
        float th = car.speed < target ? 1f : (car.speed > target + 3 ? -0.6f : 0.1f);
        if (Math.abs(car.speed) < 1.2f && th > 0) r.stuckT += dt * 0.0f;
        car.drive(w, th, steer, false, dt);
    }

    Race(Minigames mg) { this.mg = mg; this.w = mg.w; }

    static String fmt(float s) {
        int c = (int) (s * 100);
        int m = c / 6000, sec = (c / 100) % 60, h = c % 100;
        return m + ":" + (sec < 10 ? "0" : "") + sec + "." + (h < 10 ? "0" : "") + h;
    }

    // ---- Start-Ringe ----
    static final int NS = 5;
    final float[] sx = new float[NS], sz = new float[NS], sy = new float[NS];
    int nStart; boolean startsInit;
    final Color cStart = new Color(1f, 0.85f, 0.1f, 0.9f);
    final float[][] smk = new float[NS][5];
    float hintT;
    /** Rennen auf der Rennstrecke, mit eigener Bestzeit. */
    boolean rundkurs;
    /** Die grosse Inselrunde: einmal um die ganze Karte. */
    boolean insel;

    void initStarts() {
        startsInit = true;
        RoadNetwork rn = w.city.roads;
        if (rn == null) return;
        boolean[] used = new boolean[rn.edgeCount];
        for (int k = 0; k < NS - 2; k++) {
            int best = -1; float bl = 0;
            for (int e = 0; e < rn.edgeCount; e++) {
                if (rn.eBridge[e] || rn.eLen[e] <= bl || rn.strecke(e)) continue;
                rn.sample(e, 1, rn.eLen[e] * 0.5f, hit);
                boolean ok = true;
                for (int i = 0; i < nStart; i++) { float dx = hit.x - sx[i], dz = hit.z - sz[i]; if (dx * dx + dz * dz < 300f * 300f) ok = false; }
                if (ok) { best = e; bl = rn.eLen[e]; }
            }
            if (best < 0) break;
            rn.sample(best, 1, rn.eLen[best] * 0.5f, hit);
            sx[nStart] = hit.x; sz[nStart] = hit.z; nStart++;
            w.city.pois.add(new ch.blockcity.city.CityMap.PointOfInterest("race", "Strassenrennen", hit.x, hit.z)); // Kartensymbol Zielflagge
        }
        if (rn.streckeVon < 0) return;
        int start = rn.eFrom[ch.blockcity.city.Neuland.ringVon];
        sx[nStart] = ch.blockcity.world.Aussenposten.zielX(); sz[nStart] = ch.blockcity.world.Aussenposten.zielZ(); nStart++;
        w.city.pois.add(new ch.blockcity.city.CityMap.PointOfInterest("race", "Rundkurs Kurvental", sx[nStart - 1], sz[nStart - 1]));
        sx[nStart] = rn.nx[start]; sz[nStart] = rn.nz[start]; nStart++;
        w.city.pois.add(new ch.blockcity.city.CityMap.PointOfInterest("race", "Grosse Inselrunde", sx[nStart - 1], sz[nStart - 1]));
    }

    /** So weit ist die Runde in Metern, 0 = noch nicht berechnet. */
    float inselLaenge;
    /** Wo die Inselrunde beginnt. */
    void inselStart(com.badlogic.gdx.math.Vector3 out) { if (!startsInit) initStarts(); out.set(sx[nStart - 1], 0, sz[nStart - 1]); }

    /** Der Ringstrasse nach stelle ich etwa alle 420 m ein Tor auf. */
    private boolean inselTore() {
        RoadNetwork rn = w.city.roads;
        com.badlogic.gdx.utils.IntArray kanten = new com.badlogic.gdx.utils.IntArray();
        float total = 0;
        for (int e = ch.blockcity.city.Neuland.ringVon; e < ch.blockcity.city.Neuland.ringBis; e++) { kanten.add(e); total += rn.eLen[e]; }
        if (kanten.size == 0) return false;
        N = MathUtils.clamp(Math.round(total / 420f), 10, cx.length);
        float schritt = total / N, bis = schritt, da = 0; int n = 0;
        for (int k = 0; k < kanten.size && n < N; k++) {
            float l = rn.eLen[kanten.get(k)];
            while (n < N - 1 && bis <= da + l) { rn.sample(kanten.get(k), 0, bis - da, hit); cx[n] = hit.x; cz[n] = hit.z; n++; bis += schritt; }
            da += l;
        }
        cx[N - 1] = sx[nStart - 1]; cz[N - 1] = sz[nStart - 1];
        inselLaenge = total;
        if (System.getenv("BLOCKCITY_SCENARIO") != null) { // [DEBUG] engster Radius auf der ganzen Runde
            float eng = 1e9f, ex = 0, ez = 0; com.badlogic.gdx.utils.FloatArray p = new com.badlogic.gdx.utils.FloatArray();
            pfad = p;
            for (int k = 0; k < kanten.size; k++) for (float s = 0; s < rn.eLen[kanten.get(k)]; s += 12) { rn.sample(kanten.get(k), 0, s, hit); p.add(hit.x, hit.z); }
            for (int k = 0; k + 11 < p.size; k += 2) { float ax = p.get(k), az = p.get(k + 1), bx = p.get(k + 4), bz = p.get(k + 5), qx = p.get(k + 8), qz = p.get(k + 9), l = (float) Math.hypot(bx - ax, bz - az), m = (float) Math.hypot(qx - bx, qz - bz), c = Math.abs((bx - ax) * (qz - bz) - (bz - az) * (qx - bx)) / Math.max(1e-3f, l * m), r = (l + m) / 2 / Math.max(1e-4f, (float) Math.asin(Math.min(1, c))); if (r < 160) System.out.printf("[RING] eng r=%.0f bei %d,%d%n", r, (int) (bx / 8), (int) (bz / 8)); if (r < eng) { eng = r; ex = bx; ez = bz; } }
            System.out.printf("[RING] %.0f m, engster Radius %.0f m bei %d,%d%n", total, eng, (int) (ex / 8), (int) (ez / 8));
        }
        return n == N - 1;
    }

    /** Nach einem Rennen stehe ich oft noch im Startring. Neu geht es erst los, wenn ich einmal hinausgefahren bin. */
    private boolean warDrin;
    void tickStarts(float dt) {
        if (active) return;
        if (!startsInit) initStarts();
        Vehicle v = w.player.vehicle;
        hintT = 0;
        if (v == null) { warDrin = false; return; }
        if (warDrin) { boolean nah = false; for (int i = 0; i < nStart; i++) nah |= Math.hypot(v.pos.x - sx[i], v.pos.z - sz[i]) < 16; warDrin = nah; }
        for (int i = 0; i < nStart; i++) {
            float dx = v.pos.x - sx[i], dz = v.pos.z - sz[i], d2 = dx * dx + dz * dz;
            if (d2 < 7f * 7f && !warDrin) { startAt(sx[i], sz[i]); return; }
            if (d2 < 45f * 45f) hintT = 1;
        }
    }

    // ---------------- Gegen Mitspieler ----------------
    /** Warte ich vor dem Start noch auf andere? */
    private boolean zusammen;
    private float sendeT, meineZeit;
    private String gewinner = "";
    static final float WARTEZEIT = 13.9f;
    boolean wartet() { return active && zusammen && phase == COUNT && countT > 4; }
    String daten() {
        StringBuilder b = new StringBuilder().append(insel ? 2 : rundkurs ? 1 : 0).append(';').append(Math.round(countT * 10) / 10f).append(';').append(gold).append(';').append(silver).append(';').append(bronze);
        for (int i = 0; i < N; i++) b.append(';').append(Math.round(cx[i] * 10) / 10f).append(',').append(Math.round(cz[i] * 10) / 10f);
        return b.toString();
    }
    boolean mitfahren(String daten, float x, float z, int nr) {
        String[] q = daten.split(";");
        if (active || q.length < 7 || q.length - 5 > cx.length) return false;
        N = q.length - 5;
        ch.blockcity.entity.Player p = w.player;
        if (p.vehicle != null && !(p.vehicle instanceof Car)) p.exitVehicle(w);
        // Startplatz neben dem anderen, wer zu Fuss kommt bekommt einen Sportwagen
        float gx = Float.parseFloat(q[5].split(",")[0]), gz = Float.parseFloat(q[5].split(",")[1]), yaw = MathUtils.atan2(gx - x, gz - z);
        if (w.city.roads != null && w.city.roads.nearestEdgePoint(x, z, 30, hit)) { float s = hit.tx * (gx - x) + hit.tz * (gz - z) >= 0 ? 1 : -1; yaw = MathUtils.atan2(hit.tx * s, hit.tz * s); }
        float fx = MathUtils.sin(yaw), fz = MathUtils.cos(yaw), quer = nr % 2 == 0 ? 3.4f : -3.4f, vor = -(nr / 2) * 6.5f;
        com.badlogic.gdx.math.Vector3 o = new com.badlogic.gdx.math.Vector3(x + fz * quer + fx * vor, 0, z - fx * quer + fz * vor);
        ch.blockcity.vehicles.VehicleFactory.findSafeSpot(w, o.x, o.z, 1.6f, o);
        if (p.vehicle instanceof Car c) { c.pos.set(o.x, w.groundHeight(o.x, o.z, 1), o.z); c.speed = c.slip = 0; c.yaw = yaw; p.pos.set(c.pos); }
        else { Car c = ch.blockcity.vehicles.VehicleFactory.create(w, "sports", o.x, o.z, yaw); p.pos.set(c.pos); p.enterVehicle(w, c); }
        w.camera.snapTo(w);
        rundkurs = q[0].equals("1"); insel = q[0].equals("2");
        gold = Float.parseFloat(q[2]); silver = Float.parseFloat(q[3]); bronze = Float.parseFloat(q[4]);
        for (int i = 0; i < N; i++) { String[] e = q[5 + i].split(","); cx[i] = Float.parseFloat(e[0]); cz[i] = Float.parseFloat(e[1]); }
        beginnen(Float.parseFloat(q[1]), true);
        return true;
    }
    void post(ch.blockcity.netz.Mitspieler m, String[] p) {
        if (p[1].equals("RF")) { m.rennPunkt = Integer.parseInt(p[2]); m.rennWeg = Float.parseFloat(p[3]); m.rennAlter = 0; }
        else if (p[1].equals("RE") && active && zusammen && gewinner.isEmpty() && phase != DONE) { gewinner = m.name; w.toast(m.name + " ist im Ziel: " + fmt(Float.parseFloat(p[2])), 4, m.farbe); m.rennPunkt = N; }
    }
    private void rennPlatz() {
        int vor = 0, zahl = 1;
        float ich = progress(w.player.vehicle.pos.x, w.player.vehicle.pos.z, cp);
        for (ch.blockcity.netz.Mitspieler m : ch.blockcity.netz.Netz.inst.leute) {
            if (!ch.blockcity.netz.Netz.inst.truppe.beiMir(m)) continue;
            zahl++;
            if (m.rennPunkt * 1000f - m.rennWeg > ich || m.rennPunkt >= N) vor++;
        }
        place = 1 + vor; fahrer = zahl;
    }
    private int fahrer = 1;

    void start() { startAt(w.player.pos.x, w.player.pos.z); }

    void startAt(float px0, float pz0) {
        if (active) return;
        if (!(w.player.vehicle instanceof Vehicle) || w.player.vehicle == null) { w.toast("Du brauchst ein Auto", 2.5f); return; }
        RoadNetwork rn = w.city.roads;
        if (rn == null) { w.toast("Keine Strassen gefunden", 2.5f); return; }
        float ox = px0, oz = pz0, total = 0f;
        int n = 0;
        insel = nStart == NS && Math.hypot(px0 - sx[NS - 1], pz0 - sz[NS - 1]) < 9;
        if (insel) {
            rundkurs = false;
            if (!inselTore()) { N = 7; insel = false; w.toast("Die Inselrunde ist gerade gesperrt", 3f); return; }
            gold = inselLaenge / 52f; silver = inselLaenge / 40f; bronze = inselLaenge / 28f;
            beginnen(ch.blockcity.netz.Netz.zusammen() ? WARTEZEIT : 3.99f, ch.blockcity.netz.Netz.zusammen());
            return;
        }
        N = 7;
        for (int tries = 0; tries < 60 && n < N; tries++) {
            float lo = 110f + (tries > 30 ? -40f : 0f), hi = 230f;
            if (!rn.randomPointNear(ox, oz, lo, hi, w.rnd, hit)) continue;
            boolean ok = true;
            for (int i = 0; i < n; i++) { float dx = hit.x - cx[i], dz = hit.z - cz[i]; if (dx * dx + dz * dz < 90f * 90f) ok = false; }
            if (!ok) continue;
            cx[n] = hit.x; cz[n] = hit.z; total += (float) Math.sqrt((hit.x - ox) * (hit.x - ox) + (hit.z - oz) * (hit.z - oz));
            ox = hit.x; oz = hit.z; n++;
        }
        // Auf dem Rundkurs fahre ich eine Runde im Uhrzeigersinn, die Tore stehen immer gleich
        rundkurs = rn.nearestEdgePoint(px0, pz0, 14f, hit) && rn.strecke(hit.edge);
        if (rundkurs) {
            total = 0; n = N;
            for (int e = rn.streckeVon; e < rn.streckeBis - 1; e++) total += rn.eLen[e];
            for (int i = 0; i < N - 1; i++) { int kn = rn.eFrom[rn.streckeVon + (i * 2 + 4) % (rn.streckeBis - rn.streckeVon - 1)]; cx[i] = rn.nx[kn]; cz[i] = rn.nz[kn]; }
            cx[N - 1] = ch.blockcity.world.Aussenposten.zielX(); cz[N - 1] = ch.blockcity.world.Aussenposten.zielZ();
        }
        if (n < N) { w.toast("Hier ist kein Rennen möglich, fahr auf eine grössere Strasse", 3f); return; }
        float base = total * 1.35f;
        gold = base / 21f; silver = base / 15f; bronze = base / 10.5f;
        if (rundkurs) { gold = total / 32f; silver = total / 27f; bronze = total / 21f; }
        beginnen(ch.blockcity.netz.Netz.zusammen() ? WARTEZEIT : 3.99f, ch.blockcity.netz.Netz.zusammen());
    }

    private void beginnen(float warten, boolean mitAnderen) {
        active = true; phase = COUNT; countT = warten; cp = 0; t = 0; medal = 0; reward = 0; goT = 0;
        zusammen = mitAnderen; gewinner = ""; fahrer = 1;
        if (mitAnderen) for (ch.blockcity.netz.Mitspieler m : ch.blockcity.netz.Netz.inst.leute) { m.rennPunkt = 0; m.rennWeg = 0; }
        MenuClose();
        if (w.city.roads != null) w.city.roads.ringFrei = insel;
        if (insel) ringRaeumen(true);
        place = 1; hP = -1;
        removeRivals(); spawnRivals((Vehicle) w.player.vehicle);
        Navigator nv = Navigator.get(w);
        if (nv != null) { nv.pushWaypoint("Checkpoint"); nv.setWaypoint(cx[0], cz[0], "Checkpoint 1"); nv.refresh(w); }
        w.toast(mitAnderen ? "Rennen! Gleich geht es los, die anderen können noch mitmachen" : insel ? "Die grosse Inselrunde: " + Math.round(inselLaenge / 100f) / 10f + " km um die ganze Karte, " + N + " Tore. Umsteigen ist erlaubt." : rundkurs ? "Eine Runde auf Zeit!" : "Strassenrennen: Fahre durch alle Checkpoints!", 3f);
    }

    private float raeumT;
    /** Auf der Inselrunde ist die Ringstrasse gesperrt: Wer dort noch fährt, verschwindet, sobald er nicht direkt vor mir ist. */
    private void ringRaeumen(boolean alle) {
        RoadNetwork rn = w.city.roads;
        for (Vehicle v : w.vehicles) if (v instanceof Car q && q.trafficOwned && !v.removed && v != w.player.vehicle && (alle || v.pos.dst2(w.player.pos) > 70 * 70) && rn.nearestEdgePoint(v.pos.x, v.pos.z, 12, hit) && RoadNetwork.ring(hit.edge)) { v.removed = true; if (v.driver != null) v.driver.removed = true; }
    }

    private void MenuClose() { ch.blockcity.economy.MenuUi.close(); }

    private void beep(float v) { ch.blockcity.audio.AudioSystem.play(w, "click", v); }


    /** FERTIG-Knopf im Ergebnisfenster (Rennen/Pizza laufen ohne Minispiel-Eingabe, darum eigener Tipp-Test). */
    final float[] rDone = new float[]{-1000f, -1000f, -1000f, -1000f};
    float resultT;
    boolean doneTapped() {
        if (!com.badlogic.gdx.Gdx.input.justTouched()) return false;
        float x = com.badlogic.gdx.Gdx.input.getX(), y = com.badlogic.gdx.Gdx.graphics.getHeight() - com.badlogic.gdx.Gdx.input.getY();
        return x >= rDone[0] && x <= rDone[2] && y >= rDone[1] && y <= rDone[3];
    }

    void update(float dt) {
        if (!active) { tickStarts(dt); return; }
        if (goT > 0) goT -= dt;
        if (phase == DONE) {
            resultT += dt;
            if (w.player.vehicle == null && !insel || doneTapped() || resultT > 10f) { Ui.clearRect(rDone); end(false); }
            return;
        }
        Vehicle v = w.player.vehicle;
        if (insel && v == null && !w.player.dead && phase == RUN) { // auf der langen Runde darf ich das Auto wechseln, die Uhr läuft weiter
            t += dt;
            return;
        }
        if (v == null || w.player.dead) { end(false); w.toast("Rennen abgebrochen", 2f); return; }
        updateRivals(dt, v);
        if (insel && (raeumT -= dt) < 0) { raeumT = .4f; ringRaeumen(false); }
        if (phase == COUNT) {
            int before = (int) countT;
            countT -= dt;
            if ((int) countT != before && countT > 0 && countT < 4) beep(0.6f);
            if (zusammen && countT < 4 && Math.abs(v.speed) > 1) { v.speed = 0; } // kein Frühstart
            if (countT <= 0) { phase = RUN; goT = 1.2f; beep(1f); }
            return;
        }
        t += dt;
        if (zusammen && ch.blockcity.netz.Netz.zusammen()) {
            rennPlatz();
            if ((sendeT -= dt) <= 0) { sendeT = .4f; ch.blockcity.netz.Netz.inst.truppe.melde("RF|" + cp + "|" + Math.round(Math.hypot(v.pos.x - cx[cp], v.pos.z - cz[cp]))); }
        }
        float dx = v.pos.x - cx[cp], dz = v.pos.z - cz[cp];
        if (dx * dx + dz * dz < RADIUS * RADIUS && !(insel && (v.isAircraft() || v instanceof ch.blockcity.boats.Boat))) { // geflogen gilt nicht
            cp++;
            beep(1f);
            Navigator nv = Navigator.get(w);
            if (cp >= N) { finish(); if (nv != null) nv.clearWaypoint(); return; }
            if (nv != null) { nv.setWaypoint(cx[cp], cz[cp], "Checkpoint " + (cp + 1)); nv.refresh(w); }
        }
    }

    /** Test: Rennen sofort beenden (Ergebnisfenster ansehen). */
    public void debugFinish() { if (active && phase != DONE) { t = 140f; finish(); } }

    /** Test: Mittellinie der Inselrunde, alle 12 m ein Punkt. */
    static com.badlogic.gdx.utils.FloatArray pfad;
    /** Test: nächstes Tor der laufenden Runde. */
    boolean debugTor(com.badlogic.gdx.math.Vector3 o) { if (!active || phase != RUN || cp >= N) return false; o.set(cx[cp], 0, cz[cp]); return true; }

    private void finish() {
        phase = DONE; resultT = 0f;
        for (int i = 0; i < NR; i++) if (rv[i] != null && rv[i].finishT >= 0 && rv[i].finishT < t) { }
        medal = t <= gold ? 3 : t <= silver ? 2 : t <= bronze ? 1 : 0;
        reward = medal == 3 ? GOLD_PAY : medal == 2 ? SILVER_PAY : medal == 1 ? BRONZE_PAY : 0;
        if (insel) { reward = 4000 + reward * 20; ch.blockcity.activities.Erbe.rundeGefahren(w); }
        int ahead = 0;
        for (int i = 0; i < NR; i++) if (rv[i] != null && rv[i].finishT >= 0) ahead++;
        place = 1 + ahead;
        if (RIVALS_ON && place == 1) { reward += WIN_BONUS; }
        if (zusammen && ch.blockcity.netz.Netz.zusammen()) {
            rennPlatz();
            ch.blockcity.netz.Netz.inst.truppe.melde("RE|" + t);
            if (fahrer > 1 && place == 1) reward += 500;
        }
        if (medal == 3) ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.RACEWIN);
        w.addMoney(reward, insel ? "Inselrunde" : "Strassenrennen");
        removeRivals();
        int ms = (int) (t * 1000);
        int alt = insel ? Minigames.bestInselMs : rundkurs ? Minigames.bestRundeMs : Minigames.bestRaceMs;
        record = alt == 0 || ms < alt;
        if (record) { if (insel) Minigames.bestInselMs = ms; else if (rundkurs) Minigames.bestRundeMs = ms; else Minigames.bestRaceMs = ms; alt = ms; }
        mg.save();
        String[] mn = {"KEINE MEDAILLE", "BRONZE", "SILBER", "GOLD"};
        sRes1 = "ZIEL!  ZEIT " + fmt(t);
        sRes2 = mn[medal] + "   +" + reward + " CHF";
        if (fahrer > 1) sRes1 += "   PLATZ " + place + "/" + fahrer;
        sRes1 = sRes1 + (RIVALS_ON ? "   PLATZ " + place + "/" + (NR + 1) : "");
        sRes3 = record ? "NEUE BESTZEIT!" : "BESTZEIT " + fmt(alt / 1000f);
        beep(1f);
        System.out.println("[RACE] result place=" + place + "/" + (NR + 1) + " reward=" + reward + " medal=" + medal);
    }

    void end(boolean abort) {
        if (!active) return;
        active = false; warDrin = true;
        if (w.city.roads != null) w.city.roads.ringFrei = false;
        if (zusammen && ch.blockcity.netz.Netz.inst != null) ch.blockcity.netz.Netz.inst.truppe.verlassen();
        zusammen = false;
        removeRivals();
        Navigator nv = Navigator.get(w);
        if (nv != null) nv.popWaypoint(w, "Checkpoint");
    }

    void render3d(RenderContext ctx) {
        MarkerRenderer mr = MarkerRenderer.get();
        Hud hud = mg.screen != null ? mg.screen.hud : null;
        if (!active) {
            for (int i = 0; i < nStart; i++) {
                float gy = w.groundHeight(sx[i], sz[i], 0f);
                mr.pillar(ctx, sx[i], gy, sz[i], 1.2f, 25f, cStart);
                mr.ring(ctx, sx[i], gy + 3.5f, sz[i], 0f, 4f, cStart);
                mr.ring(ctx, sx[i], gy + 3.5f, sz[i], 1.5708f, 4f, cStart);
                if (hud != null) { float[] m = smk[i]; m[0] = sx[i]; m[1] = sz[i]; m[2] = 1f; m[3] = 0.85f; m[4] = 0.1f; hud.markers.add(m); }
            }
            return;
        }
        if (phase == DONE) return;
        for (int i = 0; i < NR; i++) { Rival r = rv[i]; if (r != null && hud != null) { r.mk[0] = r.car.pos.x; r.mk[1] = r.car.pos.z; hud.markers.add(r.mk); } }
        for (int k = 0; k < 2; k++) {
            int i = cp + k;
            if (i >= N) break;
            float gy = w.groundHeight(cx[i], cz[i], 0f);
            Color c = k == 0 ? cNext : cLater;
            mr.pillar(ctx, cx[i], gy, cz[i], k == 0 ? 6f : 4f, k == 0 ? 120f : 60f, c);
            if (k == 0) mr.arrow(ctx, cx[i], gy + 9f, cz[i], 2.5f, c);
            if (hud != null) { float[] m = mk[k]; m[0] = cx[i]; m[1] = cz[i]; m[2] = c.r; m[3] = c.g; m[4] = c.b; hud.markers.add(m); }
        }
    }

    void drawHud(Hud hud) {
        float W = hud.W(), H = hud.H();
        if (!active) {
            if (hintT > 0) hud.drawText("Rennen starten? Fahr durch den Ring", W / 2, H * 0.3f, 0.8f, Ui.GOLD, 1);
            return;
        }
        if (phase != DONE) {
            hud.box(W * 0.5f - H * 0.36f, H * 0.86f, H * 0.72f, H * 0.12f, .05f, .07f, .1f, .8f);
            int tt = (int) (t * 10);
            if (tt != hT || cp != hC) { hT = tt; hC = cp; sTime = "ZEIT " + fmt(t); sCp = "CHECKPOINT " + Math.min(cp + 1, N) + "/" + N; }
            hud.drawText(sTime, W / 2, H * 0.965f, 1.2f, Ui.WHITE, 1);
            hud.drawText(sCp, W / 2, H * 0.905f, 0.8f, Ui.GOLD, 1);
            // Nächste erreichbare Medaille: Zielzeit sichtbar
            int tgt = t <= gold ? 3 : t <= silver ? 2 : t <= bronze ? 1 : 0;
            if (fahrer > 1) { hP = -1; sPlace = "PLATZ " + place + "/" + fahrer; } else if (hP != tgt) { hP = tgt; sPlace = tgt == 3 ? "GOLD BIS " + fmt(gold) : tgt == 2 ? "SILBER BIS " + fmt(silver) : tgt == 1 ? "BRONZE BIS " + fmt(bronze) : "KEINE MEDAILLE MEHR"; }
            hud.drawText(sPlace, W / 2, H * 0.84f, 0.8f, tgt == 3 ? Ui.GOLD : tgt == 0 ? Ui.GREY : Ui.WHITE, 1);
            if (phase == COUNT && countT >= 4) {
                hud.drawText("START IN " + (int) (countT - 3), W / 2, H * 0.62f, 1.6f, Ui.GOLD, 1);
                hud.drawText(ch.blockcity.netz.Truppe.helferZahl() > 0 ? ch.blockcity.netz.Truppe.helferZahl() + " FAHREN MIT" : "WARTE AUF MITSPIELER", W / 2, H * 0.5f, 0.8f, Ui.WHITE, 1);
            } else if (phase == COUNT) {
                int c = (int) countT;
                float fr = countT - c;
                hud.drawText(c == 0 ? "LOS!" : String.valueOf(c), W / 2, H * 0.62f, 2.5f + 1.5f * fr, c == 1 ? Ui.GREEN : Ui.GOLD, 1);
                hud.drawText("BEREIT MACHEN", W / 2, H * 0.4f, 0.8f, Ui.WHITE, 1);
            } else if (goT > 0) hud.drawText("LOS!", W / 2, H * 0.62f, 4f, Ui.GREEN, 1);
            else if (t < 12f && !insel) hud.drawText("FAHR SO SCHNELL DU KANNST DURCH ALLE CHECKPOINTS", W / 2, H * 0.3f, 0.6f, Ui.WHITE, 1);
        } else {
            float pw = W * 0.5f, ph = H * 0.4f, px = (W - pw) / 2, py = H * 0.22f;
            Ui.panel(hud, px, py, pw, ph);
            hud.drawText(sRes1, W / 2, py + ph - H * 0.05f, 1.4f, Ui.WHITE, 1);
            hud.drawText(sRes2, W / 2, py + ph - H * 0.16f, 1.3f, medal == 3 ? Ui.GOLD : Ui.GREEN, 1);
            hud.drawText(sRes3, W / 2, py + ph - H * 0.26f, 0.9f, record ? Ui.GOLD : Ui.GREY, 1);
            Ui.setRect(rDone, W / 2 - H * 0.22f, py + H * 0.025f, W / 2 + H * 0.22f, py + H * 0.105f);
            Ui.button(hud, rDone, "FERTIG", false, true, 0.9f);
        }
    }
}
