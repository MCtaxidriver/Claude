package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;

/** Strassenrennen: Checkpoints entlang echter Strassen, Rennen gegen die Uhr mit Gold/Silber/Bronze. Laeuft in der normalen Welt. */
final class Race {
    static final int N = 7, GOLD_PAY = 600, SILVER_PAY = 350, BRONZE_PAY = 200;
    static final float RADIUS = 20f;
    static final int COUNT = 0, RUN = 1, DONE = 2;

    final Minigames mg;
    final GameWorld w;
    boolean active;
    int phase, cp, medal;
    float t, countT, goT, gold, silver, bronze;
    int reward;
    boolean record;
    final float[] cx = new float[N], cz = new float[N];
    final RoadNetwork.Hit hit = new RoadNetwork.Hit();
    final Color cNext = new Color(0.2f, 1f, 0.4f, 1), cLater = new Color(1f, 0.9f, 0.2f, 0.6f);
    final float[][] mk = new float[2][5];
    String sTime = "", sCp = "", sRes1 = "", sRes2 = "", sRes3 = "";
    int hT = -1, hC = -1;

    Race(Minigames mg) { this.mg = mg; this.w = mg.w; }

    static String fmt(float s) {
        int c = (int) (s * 100);
        int m = c / 6000, sec = (c / 100) % 60, h = c % 100;
        return m + ":" + (sec < 10 ? "0" : "") + sec + "." + (h < 10 ? "0" : "") + h;
    }

    // ---- Start-Ringe ----
    static final int NS = 3;
    final float[] sx = new float[NS], sz = new float[NS], sy = new float[NS];
    int nStart; boolean startsInit;
    final Color cStart = new Color(1f, 0.85f, 0.1f, 0.9f);
    final float[][] smk = new float[NS][5];
    float hintT;

    private void initStarts() {
        startsInit = true;
        RoadNetwork rn = w.city.roads;
        if (rn == null) return;
        boolean[] used = new boolean[rn.edgeCount];
        for (int k = 0; k < NS; k++) {
            int best = -1; float bl = 0;
            for (int e = 0; e < rn.edgeCount; e++) {
                if (rn.eBridge[e] || rn.eLen[e] <= bl) continue;
                rn.sample(e, 1, rn.eLen[e] * 0.5f, hit);
                boolean ok = true;
                for (int i = 0; i < nStart; i++) { float dx = hit.x - sx[i], dz = hit.z - sz[i]; if (dx * dx + dz * dz < 300f * 300f) ok = false; }
                if (ok) { best = e; bl = rn.eLen[e]; }
            }
            if (best < 0) break;
            rn.sample(best, 1, rn.eLen[best] * 0.5f, hit);
            sx[nStart] = hit.x; sz[nStart] = hit.z; nStart++;
        }
    }

    void tickStarts(float dt) {
        if (active) return;
        if (!startsInit) initStarts();
        Vehicle v = w.player.vehicle;
        hintT = 0;
        if (v == null) return;
        for (int i = 0; i < nStart; i++) {
            float dx = v.pos.x - sx[i], dz = v.pos.z - sz[i], d2 = dx * dx + dz * dz;
            if (d2 < 7f * 7f) { startAt(sx[i], sz[i]); return; }
            if (d2 < 45f * 45f) hintT = 1;
        }
    }

    void start() { startAt(w.player.pos.x, w.player.pos.z); }

    void startAt(float px0, float pz0) {
        if (active) return;
        if (!(w.player.vehicle instanceof Vehicle) || w.player.vehicle == null) { w.toast("Du brauchst ein Auto", 2.5f); return; }
        RoadNetwork rn = w.city.roads;
        if (rn == null) { w.toast("Keine Strassen gefunden", 2.5f); return; }
        float ox = px0, oz = pz0, total = 0f;
        int n = 0;
        for (int tries = 0; tries < 60 && n < N; tries++) {
            float lo = 110f + (tries > 30 ? -40f : 0f), hi = 230f;
            if (!rn.randomPointNear(ox, oz, lo, hi, w.rnd, hit)) continue;
            boolean ok = true;
            for (int i = 0; i < n; i++) { float dx = hit.x - cx[i], dz = hit.z - cz[i]; if (dx * dx + dz * dz < 90f * 90f) ok = false; }
            if (!ok) continue;
            cx[n] = hit.x; cz[n] = hit.z; total += (float) Math.sqrt((hit.x - ox) * (hit.x - ox) + (hit.z - oz) * (hit.z - oz));
            ox = hit.x; oz = hit.z; n++;
        }
        if (n < N) { w.toast("Hier ist kein Rennen möglich – fahr auf eine grössere Strasse", 3f); return; }
        float base = total * 1.35f;
        gold = base / 21f; silver = base / 15f; bronze = base / 10.5f;
        active = true; phase = COUNT; countT = 3.99f; cp = 0; t = 0; medal = 0; reward = 0; goT = 0;
        MenuClose();
        Navigator nv = Navigator.get(w);
        if (nv != null) { nv.setWaypoint(cx[0], cz[0], "Checkpoint 1"); nv.refresh(w); }
        w.toast("Strassenrennen: Fahre durch alle Checkpoints!", 3f);
    }

    private void MenuClose() { ch.blockcity.economy.MenuUi.close(); }

    private void beep(float v) { ch.blockcity.audio.AudioSystem.play(w, "click", v); }

    void update(float dt) {
        if (!active) { tickStarts(dt); return; }
        if (goT > 0) goT -= dt;
        if (phase == DONE) { if (w.player.vehicle == null || goT <= 0 && t < 0) end(false); return; }
        Vehicle v = w.player.vehicle;
        if (v == null || w.player.dead) { end(false); w.toast("Rennen abgebrochen", 2f); return; }
        if (phase == COUNT) {
            int before = (int) countT;
            countT -= dt;
            if ((int) countT != before && countT > 0) beep(0.6f);
            if (countT <= 0) { phase = RUN; goT = 1.2f; beep(1f); }
            return;
        }
        t += dt;
        float dx = v.pos.x - cx[cp], dz = v.pos.z - cz[cp];
        if (dx * dx + dz * dz < RADIUS * RADIUS) {
            cp++;
            beep(1f);
            Navigator nv = Navigator.get(w);
            if (cp >= N) { finish(); if (nv != null) nv.clearWaypoint(); return; }
            if (nv != null) { nv.setWaypoint(cx[cp], cz[cp], "Checkpoint " + (cp + 1)); nv.refresh(w); }
        }
    }

    private void finish() {
        phase = DONE;
        medal = t <= gold ? 3 : t <= silver ? 2 : t <= bronze ? 1 : 0;
        reward = medal == 3 ? GOLD_PAY : medal == 2 ? SILVER_PAY : medal == 1 ? BRONZE_PAY : 50;
        w.addMoney(reward, "Strassenrennen");
        int ms = (int) (t * 1000);
        record = Minigames.bestRaceMs == 0 || ms < Minigames.bestRaceMs;
        if (record) Minigames.bestRaceMs = ms;
        mg.save();
        String[] mn = {"KEINE MEDAILLE", "BRONZE", "SILBER", "GOLD"};
        sRes1 = "ZIEL!  ZEIT " + fmt(t);
        sRes2 = mn[medal] + "   +" + reward + " CHF";
        sRes3 = record ? "NEUE BESTZEIT!" : "BESTZEIT " + fmt(Minigames.bestRaceMs / 1000f);
        beep(1f);
    }

    void end(boolean abort) {
        if (!active) return;
        active = false;
        Navigator nv = Navigator.get(w);
        if (nv != null && nv.wpName.startsWith("Checkpoint")) nv.clearWaypoint();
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
            hud.box(W * 0.5f - H * 0.36f, H * 0.86f, H * 0.72f, H * 0.12f, 0, 0, 0, 0.55f);
            int tt = (int) (t * 10);
            if (tt != hT || cp != hC) { hT = tt; hC = cp; sTime = "ZEIT " + fmt(t); sCp = "CHECKPOINT " + Math.min(cp + 1, N) + "/" + N; }
            hud.drawText(sTime, W / 2, H * 0.965f, 1.2f, Ui.WHITE, 1);
            hud.drawText(sCp, W / 2, H * 0.905f, 0.8f, Ui.GOLD, 1);
            if (phase == COUNT) {
                int c = (int) countT;
                float fr = countT - c;
                hud.drawText(c == 0 ? "LOS!" : String.valueOf(c), W / 2, H * 0.62f, 2.5f + 1.5f * fr, c == 1 ? Ui.GREEN : Ui.GOLD, 1);
                hud.drawText("BEREIT MACHEN", W / 2, H * 0.4f, 0.8f, Ui.WHITE, 1);
            } else if (goT > 0) hud.drawText("LOS!", W / 2, H * 0.62f, 4f, Ui.GREEN, 1);
            else if (t < 12f) hud.drawText("FAHRE DURCH ALLE LEUCHTENDEN CHECKPOINTS – SO SCHNELL DU KANNST", W / 2, H * 0.3f, 0.6f, Ui.WHITE, 1);
        } else {
            float pw = W * 0.5f, ph = H * 0.4f, px = (W - pw) / 2, py = H * 0.4f;
            Ui.panel(hud, px, py, pw, ph);
            hud.drawText(sRes1, W / 2, py + ph - H * 0.05f, 1.4f, Ui.WHITE, 1);
            hud.drawText(sRes2, W / 2, py + ph - H * 0.16f, 1.3f, medal == 3 ? Ui.GOLD : Ui.GREEN, 1);
            hud.drawText(sRes3, W / 2, py + ph - H * 0.26f, 0.9f, record ? Ui.GOLD : Ui.GREY, 1);
            hud.drawText("ENDE-KNOPF ODER AUTO VERLASSEN = FERTIG", W / 2, py + H * 0.04f, 0.55f, Ui.GREY, 1);
        }
    }
}
