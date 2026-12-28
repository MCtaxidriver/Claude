package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Schiessstand: 60 s lang auftauchende Scheiben treffen. Mitte 3 Punkte, sonst 1. CHF 3 pro Punkt. */
final class Range {
    static final int MAXT = 5, PAY = 3;
    static final float TIME = 60f, R = 0.95f, CENTER = 0.38f;

    final Minigames mg;
    final GameWorld w;
    boolean active, done, ok;
    float x, z, left, doneT, spawnT, popT, popTot, baseYaw;
    int score, hits, shots, earned;
    boolean record;
    final float[] tx = new float[MAXT], tz = new float[MAXT], ty = new float[MAXT], tvx = new float[MAXT], tt = new float[MAXT];
    final boolean[] tbox = new boolean[MAXT];
    final float[] mk = new float[5];
    final Color red = new Color(0.9f, 0.12f, 0.1f, 1), white = new Color(0.97f, 0.97f, 0.97f, 1), wood = new Color(0.65f, 0.45f, 0.2f, 1), ring = new Color(0.9f, 0.2f, 0.15f, 0.9f);
    String sTime = "", sInfo = "", sPop = "", sRes1 = "", sRes2 = "", sRes3 = "";
    int hT = -1, hS = -1;
    // gesicherter Waffenzustand
    private int sCur, sClip, sRes;
    private boolean sOwn;
    private int lastClip;
    private final Vector3 o = new Vector3(), d = new Vector3();

    Range(Minigames mg) { this.mg = mg; this.w = mg.w; }

    /** Mehrere Stände, x und z zeigen immer auf den nächsten. */
    private final com.badlogic.gdx.utils.FloatArray xs = new com.badlogic.gdx.utils.FloatArray(), zs = new com.badlogic.gdx.utils.FloatArray();
    void naechster() {
        float best = Float.MAX_VALUE;
        for (int i = 0; i < xs.size && !active; i++) {
            float d = com.badlogic.gdx.math.Vector2.dst2(xs.get(i), zs.get(i), w.player.pos.x, w.player.pos.z);
            if (d < best) { best = d; x = xs.get(i); z = zs.get(i); }
        }
    }

    void init(float ax, float az) {
        float[] p = new float[2];
        if (Sites.find(w.city, ax, az, 3, 3, 3, 120, -1, p)) {
            Sites.belegen(w.city,p,3,3,false);
            xs.add(p[0]); zs.add(p[1]);
            if (!ok) { ok = true; x = p[0]; z = p[1]; }
            w.city.pois.add(new ch.blockcity.city.CityMap.PointOfInterest("range", "Schiessstand", p[0], p[1]));
        }
    }

    void start() {
        if (active || w.player.dead) return;
        ch.blockcity.economy.MenuUi.close();
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws == null) return;
        float ex = w.player.pos.x - x, ez = w.player.pos.z - z;
        boolean weit = ex * ex + ez * ez > 10f * 10f;
        if (weit && w.wantedLevel > 0) { w.toast("Schüttle zuerst die Polizei ab.", 2.5f); return; }
        if (w.player.vehicle != null) w.player.exitVehicle(w);
        if (weit) { // aus dem Handy gestartet: direkt an den Stand, sonst bricht die Runde gleich wieder ab
            w.player.pos.set(x, w.groundHeight(x, z, 0f), z); w.player.vel.setZero();
            w.camera.snapTo(w);
        }
        int P = Weapon.PISTOL;
        sCur = ws.current; sOwn = ws.owned[P]; sClip = ws.clip[P]; sRes = ws.reserve[P];
        ws.eigenePistole = sOwn ? sClip + sRes : -1;
        ws.owned[P] = true; ws.current = P; ws.reloading = false;
        ws.clip[P] = Weapon.ALL[P].clip; ws.reserve[P] = 99;
        lastClip = ws.clip[P];
        baseYaw = w.camera.yaw;
        active = true; done = false; left = TIME; score = hits = shots = 0; spawnT = 0.3f; popT = 0;
        for (int i = 0; i < MAXT; i++) tt[i] = 0;
        Navigator nv = Navigator.get(w);
        if (nv != null && nv.hasWp && "Schiessstand".equals(nv.wpName)) nv.clearWaypoint();
        ch.blockcity.netz.Truppe.spielBeginnt();
        w.toast("Schiessstand: 60 Sekunden, triff die Scheiben!", 3f);
    }

    private void restore() {
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws == null) return;
        int P = Weapon.PISTOL;
        ws.owned[P] = sOwn; ws.clip[P] = sClip; ws.reserve[P] = sRes; ws.current = sCur; ws.reloading = false; ws.eigenePistole = -2;
    }

    private void spawn() {
        for (int i = 0; i < MAXT; i++) {
            if (tt[i] > 0) continue;
            // Scheiben fest vor dem Stand (nicht am Spieler), damit sie beim Weggehen nicht mitwandern
            float a = baseYaw + MathUtils.random(-0.6f, 0.6f), dist = MathUtils.random(10f, 25f);
            float px = x + MathUtils.sin(a) * dist, pz = z + MathUtils.cos(a) * dist;
            tx[i] = px; tz[i] = pz;
            tbox[i] = w.rnd.nextInt(4) == 0;
            ty[i] = w.groundHeight(px, pz, 0f) + (tbox[i] ? 0.5f : MathUtils.random(1.2f, 2.2f));
            tvx[i] = w.rnd.nextInt(3) == 0 ? MathUtils.random(1.2f, 2.5f) * (w.rnd.nextBoolean() ? 1 : -1) : 0f;
            tt[i] = MathUtils.random(1.5f, 2.5f);
            return;
        }
    }

    void update(float dt) {
        if (!active) {
            naechster();
            if (!ok || mg.active != null || w.player.dead || w.player.vehicle != null) return;
            float dx = w.player.pos.x - x, dz = w.player.pos.z - z;
            if (dx * dx + dz * dz < 4f * 4f) {
                w.player.claimAction("SCHIESSSTAND");
                if (w.controls.actionPressed) { w.controls.actionPressed = false; start(); }
            }
            return;
        }
        if (popT > 0) popT -= dt;
        if (done) { doneT -= dt; if (doneT <= 0f) end(); return; }
        if (w.player.dead) { end(); return; }
        { float ex = w.player.pos.x - x, ez = w.player.pos.z - z; // weggegangen oder eingestiegen: abbrechen
          if (ex * ex + ez * ez > 12f * 12f || w.player.vehicle != null) { end(); w.toast("Schiessstand abgebrochen.", 2f); return; } }
        left -= dt;
        WeaponSystem ws = WeaponSystem.get(w);
        int P = Weapon.PISTOL;
        if (ws != null) {
            ws.owned[P] = true;
            if (ws.current != P && ws.hasWeapon(ws.current) && Weapon.ALL[ws.current].isMelee()) { /* Faeuste ok, aber wir wollen schiessen */ ws.current = P; }
            if (ws.current == P) {
                if (ws.clip[P] < lastClip) { shots++; shoot(ws); }
                ws.reserve[P] = 99;
                if (ws.clip[P] < 3 || ws.reloading) { ws.clip[P] = Weapon.ALL[P].clip; ws.reloading = false; }
                lastClip = ws.clip[P];
            }
        }
        for (int i = 0; i < MAXT; i++) {
            if (tt[i] <= 0) continue;
            tt[i] -= dt; tx[i] += tvx[i] * dt * MathUtils.cos(baseYaw); tz[i] -= tvx[i] * dt * MathUtils.sin(baseYaw);
        }
        spawnT -= dt;
        if (spawnT <= 0) { spawn(); spawnT = 0.6f; }
        if (left <= 0) finish();
    }

    /** Strahl aus Kamera durch Fadenkreuz gegen Zielkugeln. */
    private void shoot(WeaponSystem ws) {
        o.set(w.camera.cam.position); d.set(ws.aimDirection());
        int best = -1; float bestT = 1e9f, bestPerp = 0;
        for (int i = 0; i < MAXT; i++) {
            if (tt[i] <= 0) continue;
            float cx = tx[i] - o.x, cy = ty[i] - o.y, cz = tz[i] - o.z;
            float t = cx * d.x + cy * d.y + cz * d.z;
            if (t < 1f || t >= bestT) continue;
            float px = cx - d.x * t, py = cy - d.y * t, pz = cz - d.z * t;
            float perp = (float) Math.sqrt(px * px + py * py + pz * pz);
            if (perp < R) { best = i; bestT = t; bestPerp = perp; }
        }
        if (best < 0) return;
        int pts = bestPerp < CENTER ? 3 : 1;
        score += pts; hits++; ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.RANGEHIT);
        sPop = "+" + pts; popT = 0.7f; popTot = pts;
        tt[best] = 0;
        ch.blockcity.audio.AudioSystem.play(w, "click", 1f);
    }

    /** Debug: Kamera per Feedback auf das frischeste Ziel richten und ueber den echten Waffenweg feuern. */
    void debugAimFire() {
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws == null || !active || done) { ws0(false); return; }
        int b = -1; float bt = 0;
        for (int i = 0; i < MAXT; i++) if (tt[i] > bt) { bt = tt[i]; b = i; }
        if (b < 0) { ws0(false); return; }
        d.set(tx[b] - w.camera.cam.position.x, ty[b] - w.camera.cam.position.y, tz[b] - w.camera.cam.position.z).nor();
        Vector3 r = ws.aimDirection();
        float ey = MathUtils.atan2(d.x, d.z) - MathUtils.atan2(r.x, r.z);
        while (ey > MathUtils.PI) ey -= MathUtils.PI2; while (ey < -MathUtils.PI) ey += MathUtils.PI2;
        float ep = (float) (Math.asin(d.y) - Math.asin(r.y));
        w.camera.yaw += ey * 0.5f; w.camera.pitch -= ep * 0.5f;
        ws.dbgFire = Math.abs(ey) < 0.01f && Math.abs(ep) < 0.01f;
        if (Math.random() < 0.03) System.out.println("[RANGE] ey=" + ey + " ep=" + ep + " fire=" + ws.dbgFire + " clip=" + ws.clip[Weapon.PISTOL] + " cur=" + ws.current + " reload=" + ws.reloading);
        if (ws.dbgFire && shots != dbgShots) { dbgShots = shots; System.out.println("[RANGE] shots=" + shots + " hits=" + hits + " score=" + score); }
    }
    private void ws0(boolean f) { WeaponSystem x = WeaponSystem.get(w); if (x != null) x.dbgFire = f; }
    private int dbgShots = -1;

    /** Fuer Szenario: trifft das naechste Ziel genau in die Mitte. */
    void autoHit() {
        for (int i = 0; i < MAXT; i++) if (tt[i] > 0) { score += 3; hits++; shots++; sPop = "+3"; popT = 0.7f; tt[i] = 0; return; }
    }

    private void finish() {
        done = true; doneT = 5f;
        restore();
        earned = score * PAY;
        w.addMoney(earned, null);
        if (score > Minigames.bestRange) { Minigames.bestRange = score; record = true; } else record = false;
        mg.save();
        sRes1 = "SCHIESSSTAND";
        sRes2 = score + " Punkte  +" + earned + " CHF";
        sRes3 = hits + " Treffer / " + shots + " Schüsse   " + (record ? "NEUER REKORD!" : "REKORD " + Minigames.bestRange);
    }

    void end() {
        if (!active) return;
        if (!done) restore();
        active = false; done = false;
    }

    void render3d(RenderContext ctx) {
        MarkerRenderer mr = MarkerRenderer.get();
        Hud hud = mg.screen != null ? mg.screen.hud : null;
        if (!active && ok) {
            float gy = w.groundHeight(x, z, 0f);
            mr.pillar(ctx, x, gy, z, 2.2f, 60f, ring);
            mr.arrow(ctx, x, gy + 5f, z, 1.5f, ring);
            if (hud != null) { mk[0] = x; mk[1] = z; mk[2] = ring.r; mk[3] = ring.g; mk[4] = ring.b; hud.markers.add(mk); }
        }
        if (!active || done) return;
        for (int i = 0; i < MAXT; i++) {
            if (tt[i] <= 0) continue;
            float gy = w.groundHeight(tx[i], tz[i], 0f);
            float yaw = MathUtils.atan2(w.player.pos.x - tx[i], w.player.pos.z - tz[i]);
            float fx = MathUtils.sin(yaw) * 0.06f, fz = MathUtils.cos(yaw) * 0.06f;
            if (tbox[i]) { mr.box(ctx, tx[i], ty[i] - 0.5f, tz[i], yaw, 1.0f, 1.0f, 1.0f, wood); continue; }
            mr.box(ctx, tx[i], gy, tz[i], yaw, 0.18f, ty[i] - gy - 0.9f, 0.18f, wood);
            float c = ty[i] - 0.95f;
            mr.box(ctx, tx[i], c, tz[i], yaw, 1.9f, 1.9f, 0.14f, red);
            mr.box(ctx, tx[i] + fx, c + 0.3f, tz[i] + fz, yaw, 1.3f, 1.3f, 0.14f, white);
            mr.box(ctx, tx[i] + fx * 2, c + 0.55f, tz[i] + fz * 2, yaw, 0.7f, 0.7f, 0.14f, red);
        }
    }

    void drawHud(Hud hud) {
        if (!active) return;
        float W = hud.W(), H = hud.H();
        if (popT > 0) hud.drawText(sPop, W / 2 + W * 0.07f, H * 0.62f, 1.6f, popTot >= 3 ? Ui.GOLD : Ui.GREEN, 1);
        if (!done) {
            hud.box(W * 0.5f - H * 0.36f, H * 0.86f, H * 0.72f, H * 0.12f, .05f, .07f, .1f, .8f);
            int tm = (int) Math.ceil(Math.max(0f, left));
            if (tm != hT || score != hS) { hT = tm; hS = score; sTime = "ZEIT " + tm + " s"; sInfo = "PUNKTE " + score + "   CHF " + score * PAY; }
            hud.drawText(sTime, W / 2, H * 0.965f, 1.2f, left < 10f ? Ui.RED : Ui.WHITE, 1);
            hud.drawText(sInfo, W / 2, H * 0.905f, 0.8f, Ui.GOLD, 1);
            hud.drawText("TRIFF DIE SCHEIBEN MIT FEUER, MITTE = 3 PUNKTE", W / 2, H * 0.3f, 0.6f, Ui.WHITE, 1);
        } else {
            float pw = W * 0.55f, ph = H * 0.4f, px = (W - pw) / 2, py = H * 0.4f;
            Ui.panel(hud, px, py, pw, ph);
            hud.drawText(sRes1, W / 2, py + ph - H * 0.05f, 1.4f, Ui.WHITE, 1);
            hud.drawText(sRes2, W / 2, py + ph - H * 0.16f, 1.3f, Ui.GREEN, 1);
            hud.drawText(sRes3, W / 2, py + ph - H * 0.26f, 0.8f, record ? Ui.GOLD : Ui.GREY, 1);
            hud.drawText("SCHLIESST VON SELBST, ODER X OBEN RECHTS", W / 2, py + H * 0.04f, 0.55f, Ui.GREY, 1);
        }
    }
}
