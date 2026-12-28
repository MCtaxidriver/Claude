package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Bowling: 5 Runden, Zielen (Pfeile), Drall- und Kraftanzeige per Tipp, einfache Kegelphysik. */
final class Bowling implements Minigames.Game {
    static final int AIM = 0, SPIN = 1, POWER = 2, ROLL = 3, SETTLE = 4, RESULT = 5;
    static final float BALL_R = 0.21f, PIN_R = 0.14f, HEAD_Z = 12f, GUTTER = 0.88f;
    static final int FRAMES = 5;
    static final int ST_UP = 0, ST_FALL = 1, ST_DOWN = 2, ST_GONE = 3;

    final Minigames mg;
    final GameWorld w;
    final ModelInstance ballInst;
    final ModelInstance[] pinInst = new ModelInstance[10];
    final float[] px = new float[10], pz = new float[10], pvx = new float[10], pvz = new float[10], pfall = new float[10];
    final float[] pdx = new float[10], pdz = new float[10];
    final int[] pst = new int[10];
    final Vector3 ball = new Vector3();
    float bvx, bvz, startX, spin, power, meter, meterDir = 1f, settleT, rollT, msgT;
    boolean gutter, ballActive;
    int phase, frame, roll, nRolls, reward, score;
    final int[] rolls = new int[24];
    boolean newRecord;
    String msg = "";
    float lx, lz;
    int cF = -1, cRoll = -1, cSc = -1, cRec = -1;
    String top1 = "", top2 = "";

    Bowling(Minigames mg) {
        this.mg = mg; this.w = mg.w;
        ballInst = new ModelInstance(Sites.ball);
        ballInst.materials.get(0).set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(0.12f, 0.15f, 0.55f, 1f));
        for (int i = 0; i < 10; i++) pinInst[i] = new ModelInstance(Sites.pin);
    }

    @Override public void begin() {
        lx = mg.lanePos[0]; lz = mg.lanePos[1];
        frame = 0; roll = 0; nRolls = 0; firstStrike = false; score = 0; reward = 0; newRecord = false; msg = ""; msgT = 0; startX = 0; spin = 0;
        for (int i = 0; i < rolls.length; i++) rolls[i] = 0;
        setPins(true);
        toAim();
    }

    private void setPins(boolean all) {
        int k = 0;
        for (int r = 0; r < 4; r++) for (int c = 0; c <= r; c++) {
            px[k] = (c - r / 2f) * 0.43f; pz[k] = HEAD_Z + r * 0.38f;
            if (all || pst[k] == ST_GONE) { pst[k] = ST_UP; }
            if (all) { pvx[k] = pvz[k] = 0; pfall[k] = 0; }
            k++;
        }
        if (all) for (int i = 0; i < 10; i++) pst[i] = ST_UP;
    }

    private void toAim() {
        phase = AIM; ballActive = false; upBefore = standing();
        ball.set(lx + startX, BALL_R + Sites.ground(w, lx, lz) + 0.12f, lz + 0.4f);
        spin = 0; meter = 0; meterDir = 1f;
        gutter = false;
        var p = w.player;
        p.pos.set(lx - 1.5f, Sites.ground(w, lx, lz) + 0.1f, lz - 0.5f);
        p.yaw = 0; p.vel.setZero(); p.aiming = true; p.nahkampf = 0;
        camera();
    }

    private void camera() {
        float cz = lz - 3.2f, look = 12f;
        if (phase == ROLL && ballActive) cz = Math.max(lz - 3.2f, Math.min(ball.z - 4f, lz + 7f));
        else if (phase == SETTLE || phase == RESULT) cz = lz + 6.2f;
        float gy = Sites.ground(w, lx, lz);
        w.camera.overridePos.set(lx + ball.x * 0.0f + (phase == AIM || phase == SPIN || phase == POWER ? startX * 0.5f : (ball.x - lx) * 0.3f), gy + 1.7f, cz);
        w.camera.overrideLook.set(lx, gy + 0.3f, cz + look);
        w.camera.overrideFov = 50f;
    }

    @Override public void layout(float W, float H) {
        Ui.clearRect(mg.rMain); Ui.clearRect(mg.rAlt); Ui.clearRect(mg.rLeft); Ui.clearRect(mg.rRight); Ui.clearRect(mg.rExit);
        if (phase == RESULT) {
            Ui.setRect(mg.rMain, W * 0.27f, H * 0.12f, W * 0.49f, H * 0.26f);
            Ui.setRect(mg.rAlt, W * 0.51f, H * 0.12f, W * 0.73f, H * 0.26f);
            return;
        }
        Ui.setRect(mg.rExit, W * 0.03f, H * 0.84f, W * 0.2f, H * 0.96f);
        if (phase == AIM) {
            Ui.setRect(mg.rLeft, W * 0.03f, H * 0.06f, W * 0.17f, H * 0.28f);
            Ui.setRect(mg.rRight, W * 0.19f, H * 0.06f, W * 0.33f, H * 0.28f);
            Ui.setRect(mg.rAlt, W * 0.35f, H * 0.06f, W * 0.58f, H * 0.28f);
        }
        if (phase == AIM || phase == SPIN || phase == POWER) Ui.setRect(mg.rMain, W * 0.66f, H * 0.06f, W * 0.97f, H * 0.3f);
    }

    @Override public void update(float dt) {
        if (msgT > 0) msgT -= dt;
        if (phase == RESULT) {
            if (mg.mainPressed) begin();
            else if (mg.altPressed) mg.endGame();
            return;
        }
        if (mg.exitPressed) { onBack(); return; }
        switch (phase) {
            case AIM:
                if (mg.leftDown) startX = Math.max(-0.7f, startX - 0.7f * dt);
                if (mg.rightDown) startX = Math.min(0.7f, startX + 0.7f * dt);
                startX = Math.max(-0.7f, Math.min(0.7f, startX + mg.dragDx * 0.0016f));
                if (mg.altPressed) spinSel = spinSel == 0 ? 1 : (spinSel == 1 ? -1 : 0);
                ball.x = lx + startX;
                if (mg.mainDown || mg.mainPressed) { phase = POWER; meter = 0f; meterDir = 1f; spin = spinSel * 0.8f; }
                break;
            case SPIN:
                meter += meterDir * dt * 1.3f;
                if (meter > 1f) { meter = 1f; meterDir = -1f; } else if (meter < 0f) { meter = 0f; meterDir = 1f; }
                if (mg.mainPressed) { spin = (meter - 0.5f) * 2f; phase = POWER; meter = 0f; meterDir = 1f; }
                break;
            case POWER:
                meter += meterDir * dt * 1.5f;
                if (meter > 1f) { meter = 1f; meterDir = -1f; } else if (meter < 0f) { meter = 0f; meterDir = 1f; }
                if (mg.mainReleased || !mg.mainDown) { power = meter; launch(); }
                break;
            case ROLL:
                rollBall(dt);
                break;
            case SETTLE:
                settleT += dt;
                simPins(dt);
                if (settleT > 1.2f && (settleT > 3.5f || pinsAtRest())) rollDone();
                break;
            default: break;
        }
        camera();
    }

    void launch() {
        float v = 6.5f + 7f * power;
        bvz = v; bvx = 0; gutter = false; ballActive = true; phase = ROLL; rollT = 0;
        ball.x = lx + startX; ball.z = lz + 0.4f;
        w.player.aiming = false; w.player.punchTimer = 0.28f;
        ch.blockcity.audio.AudioSystem.play(w, "click", 0.7f);
    }

    private void rollBall(float dt) {
        rollT += dt;
        float rz = ball.z - lz;
        if (!gutter && rz > 2f && rz < 14f) bvx += spin * 1.25f * dt * (bvz / 10f);
        ball.x += bvx * dt; ball.z += bvz * dt;
        float rx = ball.x - lx;
        if (!gutter && Math.abs(rx) > GUTTER) { gutter = true; bvx = 0; ball.x = lx + Math.signum(rx) * 1.1f; ball.y = 0.12f + Sites.ground(w, lx, lz) + 0.04f; }
        if (gutter) ball.x = lx + Math.signum(ball.x - lx) * 1.1f;
        // Ball gegen Kegel
        for (int i = 0; i < 10; i++) {
            if (pst[i] != ST_UP) continue;
            float dx = (lx + px[i]) - ball.x, dz = (lz + pz[i]) - ball.z;
            float d2 = dx * dx + dz * dz, rr = BALL_R + PIN_R;
            if (d2 < rr * rr && !gutter) {
                float d = Math.max(0.001f, (float) Math.sqrt(d2));
                knock(i, bvx * 0.9f + dx / d * 2.2f, bvz * 0.9f + dz / d * 1.0f);
                bvx -= dx / d * 0.35f; bvz *= 0.94f;
            }
        }
        simPins(dt);
        if (ball.z > lz + HEAD_Z + 1.9f || bvz < 1.2f) { phase = SETTLE; settleT = 0; ballActive = false; }
    }

    private void knock(int i, float vx, float vz) {
        pst[i] = ST_FALL; pfall[i] = 0;
        pvx[i] = vx; pvz[i] = vz;
        float l = (float) Math.sqrt(vx * vx + vz * vz);
        if (l < 0.01f) { pdx[i] = 0; pdz[i] = 1; } else { pdx[i] = vx / l; pdz[i] = vz / l; }
    }

    private void simPins(float dt) {
        int sub = 2;
        float h = dt / sub;
        for (int s = 0; s < sub; s++) {
            for (int i = 0; i < 10; i++) {
                if (pst[i] == ST_UP || pst[i] == ST_GONE) continue;
                if (pst[i] == ST_FALL) { pfall[i] += h / 0.4f; if (pfall[i] >= 1f) { pfall[i] = 1f; pst[i] = ST_DOWN; } }
                px[i] += pvx[i] * h; pz[i] += pvz[i] * h;
                float f = Math.max(0f, 1f - 1.6f * h);
                pvx[i] *= f; pvz[i] *= f;
                if (Math.abs(px[i]) > 1.5f) { px[i] = Math.signum(px[i]) * 1.5f; pvx[i] = 0; }
                if (pz[i] > HEAD_Z + 2.2f) { pst[i] = ST_GONE; pvx[i] = pvz[i] = 0; continue; }
                float sp2 = pvx[i] * pvx[i] + pvz[i] * pvz[i];
                if (sp2 < 0.4f) continue;
                for (int j = 0; j < 10; j++) {
                    if (j == i || pst[j] != ST_UP) continue;
                    float dx = px[j] - px[i], dz = pz[j] - pz[i];
                    float d2 = dx * dx + dz * dz;
                    if (d2 < 0.3f * 0.3f) {
                        float d = Math.max(0.001f, (float) Math.sqrt(d2));
                        float sp = (float) Math.sqrt(sp2);
                        knock(j, pvx[i] * 0.7f + dx / d * sp * 0.4f, pvz[i] * 0.7f + dz / d * sp * 0.4f);
                        pvx[i] *= 0.65f; pvz[i] *= 0.65f;
                    }
                }
            }
        }
    }

    private boolean pinsAtRest() {
        for (int i = 0; i < 10; i++) {
            if (pst[i] == ST_FALL) return false;
            if (pst[i] == ST_DOWN && pvx[i] * pvx[i] + pvz[i] * pvz[i] > 0.1f) return false;
        }
        return true;
    }

    private int standing() { int n = 0; for (int i = 0; i < 10; i++) if (pst[i] == ST_UP) n++; return n; }

    private void rollDone() {
        int down = Math.max(0, upBefore - standing());
        rolls[nRolls++] = down;
        boolean allDown = standing() == 0;
        boolean fresh = upBefore == 10;
        if (allDown && fresh) { msg = "STRIKE!"; Minigames.strikesTotal++; }
        else if (allDown) msg = "SPARE!";
        else msg = down == 0 ? "NICHTS" : down + " KEGEL";
        msgT = 2f;
        boolean last = frame == FRAMES - 1, resetAll = false, over = false;
        if (!last) {
            if (roll == 0 && !allDown) roll = 1;
            else { over = true; resetAll = true; }
        } else if (roll == 0) {
            firstStrike = allDown; roll = 1; resetAll = allDown;
        } else if (roll == 1) {
            if (firstStrike || allDown) { roll = 2; resetAll = allDown; } else over = true;
        } else over = true;
        if (over) { frame++; roll = 0; }
        updateScore();
        if (frame >= FRAMES) { endGame(); return; }
        if (resetAll) setPins(true); else removeDown();
        toAim();
    }
    boolean firstStrike;
    int spinSel;
    int upBefore = 10;

    private void removeDown() {
        for (int i = 0; i < 10; i++) if (pst[i] == ST_FALL || pst[i] == ST_DOWN) pst[i] = ST_GONE;
    }

    void updateScore() {
        int s = 0, i = 0;
        for (int f = 0; f < FRAMES && i < nRolls; f++) {
            int r1 = rolls[i];
            if (r1 == 10) { s += 10 + at(i + 1) + at(i + 2); i += 1; }
            else { int r2 = at(i + 1); if (r1 + r2 == 10) s += 10 + at(i + 2); else s += r1 + r2; i += 2; }
            if (f == FRAMES - 1) break;
        }
        score = s;
    }
    private int at(int i) { return i < nRolls ? rolls[i] : 0; }

    @Override public String kennung() { return "bowling"; }
    @Override public int wert() { return score; }
    @Override public String stand() { return score + " PUNKTE"; }
    @Override public boolean zuEnde() { return phase == RESULT; }

    private void endGame() {
        phase = RESULT; ballActive = false; w.player.aiming = false;
        updateScore();
        reward = score;
        if (reward > 0) w.addMoney(reward, "Bowling");
        newRecord = score > Minigames.bestBowl;
        if (newRecord) Minigames.bestBowl = score;
        mg.save();
        camera();
    }

    @Override public void onBack() {
        if (phase != RESULT) {
            updateScore();
            reward = score;
            if (reward > 0) w.addMoney(reward, "Bowling");
            if (score > Minigames.bestBowl) Minigames.bestBowl = score;
        }
        mg.endGame();
    }

    @Override public void render3d(RenderContext ctx) {
        float gy = Sites.ground(w, lx, lz);
        for (int i = 0; i < 10; i++) {
            if (pst[i] == ST_GONE) continue;
            ModelInstance m = pinInst[i];
            float x = lx + px[i], z = lz + pz[i];
            if (pst[i] == ST_UP) m.transform.setToTranslation(x, gy + 0.12f, z).scale(1.35f, 1.35f, 1.35f);
            else {
                float e = pfall[i]; e = e * e * (3f - 2f * e);
                m.transform.setToTranslation(x, gy + 0.12f + 0.16f * e, z).rotate(pdz[i], 0f, -pdx[i], 88f * e).scale(1.35f, 1.35f, 1.35f);
            }
            ctx.batch.render(m, ctx.env);
        }
        if (phase != RESULT) {
            ballInst.transform.setToTranslation(ball.x, ball.y, ball.z);
            if (phase == AIM || phase == SPIN || phase == POWER || ballActive) ctx.batch.render(ballInst, ctx.env);
        }
    }

    @Override public void draw(Hud hud) {
        float W = hud.W(), H = hud.H();
        if (phase != RESULT) {
            hud.box(W * 0.5f - H * 0.5f, H * 0.87f, H * 1.0f, H * 0.11f, .05f, .07f, .1f, .8f);
            int fr = Math.min(frame + 1, FRAMES);
            if (fr != cF || roll != cRoll || score != cSc || Minigames.bestBowl != cRec) {
                cF = fr; cRoll = roll; cSc = score; cRec = Minigames.bestBowl;
                top1 = "RUNDE " + fr + "/" + FRAMES + "  WURF " + (roll + 1) + "   PUNKTE " + score;
                top2 = "REKORD " + cRec;
            }
            hud.drawText(top1, W / 2, H * 0.965f, 1.1f, Ui.WHITE, 1);
            hud.drawText(top2, W / 2, H * 0.915f, 0.7f, Ui.GOLD, 1);
            Ui.button(hud, mg.rExit, "ENDE", false, false, 0.8f);
            if (phase == AIM) {
                Ui.button(hud, mg.rLeft, "<", mg.leftDown, false, 1.6f);
                Ui.button(hud, mg.rRight, ">", mg.rightDown, false, 1.6f);
                Ui.button(hud, mg.rAlt, spinSel == 0 ? "DRALL: KEIN" : (spinSel > 0 ? "DRALL: RECHTS" : "DRALL: LINKS"), false, false, 0.65f);
                Ui.button(hud, mg.rMain, "WERFEN (HALTEN)", false, true, 0.8f);
                hud.drawText("ZIELEN: PFEILE ODER WISCHEN.  WERFEN HALTEN = KRAFT, LOSLASSEN = WURF", W / 2, H * 0.36f, 0.65f, Ui.WHITE, 1);
            } else if (phase == POWER) {
                Ui.button(hud, mg.rMain, "LOSLASSEN!", true, true, 0.9f);
                Ui.meter(hud, W * 0.3f, H * 0.12f, W * 0.34f, H * 0.06f, meter, 0.85f, 0.1f, false);
                hud.drawText("KRAFT: LOSLASSEN IM GRÜNEN BEREICH", W * 0.47f, H * 0.23f, 0.7f, Ui.WHITE, 1);
            }
            if (msgT > 0) {
                boolean big = msg.startsWith("STRIKE") || msg.startsWith("SPARE");
                hud.drawText(msg, W / 2, H * 0.72f + (2f - msgT) * H * 0.04f, big ? 3.4f : 2.2f, big ? Ui.GREEN : Ui.WHITE, 1);
            }
        } else {
            float pw = W * 0.6f, ph = H * 0.62f, px0 = (W - pw) / 2, py = H * 0.1f;
            Ui.panel(hud, px0, py, pw, ph);
            hud.drawText("SPIEL VORBEI", W / 2, py + ph - H * 0.04f, 1.6f, Ui.GOLD, 1);
            hud.drawText("PUNKTE: " + score, W / 2, py + ph - H * 0.17f, 1.4f, Ui.WHITE, 1);
            hud.drawText("BELOHNUNG: " + reward + " CHF", W / 2, py + ph - H * 0.27f, 1.2f, Ui.GREEN, 1);
            hud.drawText(newRecord ? "NEUER REKORD!" : "REKORD: " + Minigames.bestBowl, W / 2, py + ph - H * 0.37f, 1.0f, newRecord ? Ui.GOLD : Ui.GREY, 1);
            Ui.button(hud, mg.rMain, "NOCHMAL", false, true, 1f);
            Ui.button(hud, mg.rAlt, "FERTIG", false, false, 1f);
        }
    }
}
