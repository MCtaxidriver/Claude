package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Basketball: 60 s, Wurfkraft per Halten/Loslassen, ballistische Flugbahn mit Ring- und Brettkollision. */
final class Basketball implements Minigames.Game {
    static final float TIME = 60f, ry0 = 3.05f, RING_R = 0.45f, BALL_R = 0.2f, G = 12f, RING_Z = 8.2f, BOARD_Z = 8.7f;
    // Wurfpositionen relativ zum Ring (dx, dz)
    static final float[][] SPOTS = {{0f, -4.3f}, {-4f, -5f}, {4f, -7.2f}, {0f, -10.2f}};
    static final int READY = 0, CHARGE = 1, FLIGHT = 2, RESULT = 3;

    final Minigames mg;
    final GameWorld w;
    final ModelInstance ballInst;
    final Vector3 ball = new Vector3(), vel = new Vector3();
    final Vector3 stand = new Vector3(), look = new Vector3();
    int phase, spot, score, baskets, streak, reward;
    float timeLeft, meter, meterDir = 1f, ideal, flightT, msgT, resetT;
    boolean scored, countedBounce, newRecord, started;
    int bounces, cT = -1, cS = -1, cP = -1, cR = -1;
    String top1 = "", top2 = "";
    String msg = "";
    String pop = "", popSub = "", serieStr = "";
    float popT;
    final com.badlogic.gdx.graphics.Color popC = new com.badlogic.gdx.graphics.Color();
    float ringX, ringZ, cx, cz, ry, fy;

    Basketball(Minigames mg) {
        this.mg = mg; this.w = mg.w;
        ballInst = new ModelInstance(Sites.ball);
    }

    @Override public void begin() {
        cx = mg.courtPos[0]; cz = mg.courtPos[1];
        ringX = cx; ringZ = cz + RING_Z; fy = Sites.ground(w, cx, cz) + 0.1f; ry = fy - 0.1f + ry0;
        timeLeft = TIME; score = 0; baskets = 0; streak = 0; spot = 0; phase = READY; msg = ""; msgT = 0; reward = 0; newRecord = false;
        newThrow();
        w.camera.overrideFov = 58f;
        placePlayer();
        updateCamera();
    }

    private float spotDist() { return (float) Math.sqrt(SPOTS[spot][0] * SPOTS[spot][0] + SPOTS[spot][1] * SPOTS[spot][1]); }
    int spotPoints() { return spotDist() >= 7f ? 3 : 2; }

    private void placePlayer() {
        Player p = w.player;
        stand.set(ringX + SPOTS[spot][0], fy, ringZ + SPOTS[spot][1]);
        p.pos.set(stand);
        p.vel.setZero();
        p.yaw = MathUtils.atan2(ringX - stand.x, ringZ - stand.z);
        p.aiming = phase != FLIGHT; p.nahkampf = 0;
    }

    private void newThrow() {
        phase = READY;
        meter = 0; meterDir = 1f;
        ideal = 0.3f + w.rnd.nextFloat() * 0.4f;
        scored = false; bounces = 0; flightT = 0;
        placePlayer();
        handPos(ball);
    }

    private void handPos(Vector3 out) {
        Player p = w.player;
        out.set(p.pos.x + MathUtils.sin(p.yaw) * 0.45f, p.pos.y + 1.7f + (phase == CHARGE ? 0.35f * meter : 0f), p.pos.z + MathUtils.cos(p.yaw) * 0.45f);
    }

    private void updateCamera() {
        float ux = ringX - stand.x, uz = ringZ - stand.z;
        float l = (float) Math.sqrt(ux * ux + uz * uz);
        ux /= l; uz /= l;
        w.camera.overridePos.set(stand.x - ux * 3.8f - uz * 0.7f, stand.y + 3.0f, stand.z - uz * 3.8f + ux * 0.7f);
        w.camera.overrideLook.set(ringX, ry - 0.35f, ringZ);
        w.camera.overrideFov = 56f;
    }

    @Override public void layout(float W, float H) {
        Ui.clearRect(mg.rMain); Ui.clearRect(mg.rAlt); Ui.clearRect(mg.rLeft); Ui.clearRect(mg.rRight); Ui.clearRect(mg.rExit);
        if (phase == RESULT) {
            Ui.setRect(mg.rMain, W * 0.27f, H * 0.12f, W * 0.49f, H * 0.26f);
            Ui.setRect(mg.rAlt, W * 0.51f, H * 0.12f, W * 0.73f, H * 0.26f);
            return;
        }
        Ui.setRect(mg.rMain, W * 0.66f, H * 0.06f, W * 0.97f, H * 0.34f);
        Ui.setRect(mg.rAlt, W * 0.03f, H * 0.06f, W * 0.27f, H * 0.2f);
        Ui.setRect(mg.rExit, W * 0.03f, H * 0.84f, W * 0.2f, H * 0.96f);
    }

    @Override public void update(float dt) {
        if (msgT > 0) msgT -= dt;
        if (popT > 0) popT -= dt;
        if (phase == RESULT) {
            if (mg.mainPressed) begin();
            else if (mg.altPressed) finish();
            return;
        }
        if (mg.exitPressed) { onBack(); return; }
        timeLeft -= dt;
        if (timeLeft <= 0 && phase != FLIGHT) { timeLeft = 0; endRound(); return; }
        if (timeLeft < 0) timeLeft = 0;
        if (mg.altPressed && phase == READY) { spot = (spot + 1) % SPOTS.length; newThrow(); }
        switch (phase) {
            case READY:
                handPos(ball);
                if (mg.mainDown) { phase = CHARGE; meter = 0; meterDir = 1f; }
                break;
            case CHARGE:
                meter += meterDir * dt * 1.5f;
                if (meter > 1f) { meter = 1f; meterDir = -1f; } else if (meter < 0f) { meter = 0f; meterDir = 1f; }
                handPos(ball);
                if (mg.mainReleased || !mg.mainDown) throwBall();
                break;
            case FLIGHT:
                flight(dt);
                break;
            default: break;
        }
        updateCamera();
    }

    void throwBall() {
        Player p = w.player;
        p.punchTimer = 0.28f;
        p.aiming = false;
        handPos(ball);
        float tx = ringX + (w.rnd.nextFloat() - 0.5f) * 0.1f, tz = ringZ;
        float dx = tx - ball.x, dz = tz - ball.z;
        float D = (float) Math.sqrt(dx * dx + dz * dz);
        float dy = ry + 0.15f - ball.y;
        float th = 56f * MathUtils.degRad;
        float cos = MathUtils.cos(th), tan = MathUtils.sin(th) / cos;
        float v2 = G * D * D / (2f * cos * cos * Math.max(0.5f, D * tan - dy));
        float v = (float) Math.sqrt(v2) * (1f + (meter - ideal) * 0.34f);
        float ang = (w.rnd.nextFloat() - 0.5f) * 0.03f;
        float ux = dx / D, uz = dz / D;
        float rx = ux * MathUtils.cos(ang) - uz * MathUtils.sin(ang), rz = ux * MathUtils.sin(ang) + uz * MathUtils.cos(ang);
        vel.set(rx * v * cos, v * MathUtils.sin(th), rz * v * cos);
        phase = FLIGHT; flightT = 0; scored = false; bounces = 0;
    }

    private void flight(float dt) {
        flightT += dt;
        int steps = 4;
        float h = dt / steps;
        for (int s = 0; s < steps; s++) {
            float prevY = ball.y;
            vel.y -= G * h;
            ball.mulAdd(vel, h);
            // Ring (16 Punkte)
            for (int i = 0; i < 16; i++) {
                float a = i * MathUtils.PI2 / 16f;
                float px = ringX + MathUtils.cos(a) * RING_R, pz = ringZ + MathUtils.sin(a) * RING_R;
                float dx = ball.x - px, dy = ball.y - ry, dz = ball.z - pz;
                float d2 = dx * dx + dy * dy + dz * dz, rr = BALL_R + 0.05f;
                if (d2 < rr * rr && d2 > 1e-6f) {
                    float d = (float) Math.sqrt(d2);
                    float nx = dx / d, ny = dy / d, nz = dz / d;
                    ball.set(px + nx * rr, ry + ny * rr, pz + nz * rr);
                    float vn = vel.x * nx + vel.y * ny + vel.z * nz;
                    if (vn < 0) { float k = (1f + 0.5f) * vn; vel.x -= k * nx; vel.y -= k * ny; vel.z -= k * nz; vel.scl(0.96f); }
                }
            }
            // Brett
            float boardZ = ringZ + (BOARD_Z - RING_Z);
            if (ball.z + BALL_R > boardZ - 0.04f && vel.z > 0 && Math.abs(ball.x - ringX) < 0.95f && ball.y > ry - 0.1f && ball.y < ry + 1f) {
                ball.z = boardZ - 0.04f - BALL_R;
                vel.z = -vel.z * 0.5f; vel.x *= 0.9f;
            }
            // Treffer: von oben durch die Ringebene
            if (!scored && prevY > ry && ball.y <= ry && vel.y < 0) {
                float dx = ball.x - ringX, dz = ball.z - ringZ;
                if (dx * dx + dz * dz < (RING_R - 0.03f) * (RING_R - 0.03f)) basket();
            }
            if (scored && ball.y < ry - 0.1f && ball.y > fy + BALL_R) { vel.x *= 0.85f; vel.z *= 0.85f; }
            // Boden
            if (ball.y < fy + BALL_R) {
                ball.y = fy + BALL_R;
                if (vel.y < 0) { vel.y = -vel.y * 0.5f; vel.x *= 0.8f; vel.z *= 0.8f; bounces++; }
            }
        }
        if (flightT > 3.6f || bounces >= 3 || (bounces >= 1 && vel.len2() < 4f && flightT > 1f)) {
            if (!scored) { streak = 0; if (msgT <= 0) { msg = "DANEBEN"; msgT = 1f; } }
            newThrow();
        }
    }

    private void basket() {
        scored = true;
        streak++;
        int pts = spotPoints() + (streak >= 3 ? 1 : 0);
        score += pts; baskets++; Minigames.basketsTotal++;
        msg = "KORB!"; msgT = 1.4f;
        pop = "+" + pts; popT = 1.3f; serieStr = "SERIE x" + streak; popSub = streak >= 3 ? "SERIE x" + streak + "  BONUS +1" : (streak == 2 ? "SERIE x2" : "");
        vel.x *= 0.3f; vel.z *= 0.3f; vel.y = Math.min(vel.y, -2f);
        ch.blockcity.audio.AudioSystem.play(w, "click", 1f);
    }

    private void endRound() {
        phase = RESULT;
        w.player.aiming = false;
        reward = score * 5;
        if (reward > 0) w.addMoney(reward, "Basketball");
        newRecord = score > Minigames.bestBasket;
        if (newRecord) Minigames.bestBasket = score;
        mg.save();
    }

    private void finish() { mg.endGame(); }
    @Override public String kennung() { return "basketball"; }
    @Override public int wert() { return score; }
    @Override public String stand() { return score + " PUNKTE"; }
    @Override public boolean zuEnde() { return phase == RESULT; }

    @Override public void onBack() {
        if (phase != RESULT) { // vorzeitiger Abbruch: bis hier verdientes Geld auszahlen
            reward = score * 5;
            if (reward > 0) w.addMoney(reward, "Basketball");
            if (score > Minigames.bestBasket) Minigames.bestBasket = score;
        }
        mg.endGame();
    }

    @Override public void render3d(RenderContext ctx) {
        ballInst.transform.setToTranslation(ball);
        ctx.batch.render(ballInst, ctx.env);
    }

    @Override public void draw(Hud hud) {
        float W = hud.W(), H = hud.H();
        if (phase != RESULT) {
            hud.box(W * 0.5f - H * 0.42f, H * 0.87f, H * 0.84f, H * 0.11f, .05f, .07f, .1f, .8f);
            int tl = (int) Math.ceil(timeLeft), sp = spotPoints();
            if (tl != cT || score != cS || sp != cP || Minigames.bestBasket != cR) {
                cT = tl; cS = score; cP = sp; cR = Minigames.bestBasket;
                top1 = "ZEIT " + tl + "   PUNKTE " + score;
                top2 = "REKORD " + cR + "   WURF: " + sp + " PUNKTE";
            }
            hud.drawText(top1, W / 2, H * 0.965f, 1.2f, Ui.WHITE, 1);
            hud.drawText(top2, W / 2, H * 0.915f, 0.7f, Ui.GOLD, 1);
            Ui.button(hud, mg.rMain, phase == CHARGE ? "LOSLASSEN" : "WERFEN", mg.mainDown, true, 1.1f);
            Ui.button(hud, mg.rAlt, "ORT WECHSELN", false, false, 0.7f);
            Ui.button(hud, mg.rExit, "ENDE", false, false, 0.8f);
            // Kraftanzeige rechts
            float mx = W * 0.93f, my = H * 0.4f, mh = H * 0.45f, mw = H * 0.05f;
            if (phase == CHARGE || phase == READY) Ui.meter(hud, mx, my, mw, mh, phase == CHARGE ? meter : 0f, ideal, 0.07f, true);
            if (msgT > 0 && !msg.startsWith("KORB")) hud.drawText(msg, W / 2, H * 0.72f, 2f, Ui.RED, 1);
            if (popT > 0) {
                float k = popT / 1.3f, grow = Math.min(1f, (1.3f - popT) * 8f);
                popC.set(0.45f, 1f, 0.5f, Math.min(1f, k * 2.5f));
                float y = H * 0.55f + (1f - k) * H * 0.12f;
                hud.drawText(pop, W / 2, y, 2.6f + 1.4f * grow, popC, 1);
                hud.drawText("KORB!", W / 2, y - hud.textHeight(3.5f) - H * 0.01f, 1.4f, popC, 1);
                if (!popSub.isEmpty()) { popC.set(1f, 0.85f, 0.2f, Math.min(1f, k * 2.5f)); hud.drawText(popSub, W / 2, y - hud.textHeight(3.5f) - H * 0.08f, 1f, popC, 1); }
            }
            // Anleitung (immer sichtbar)
            hud.drawText(phase == CHARGE ? "LOSLASSEN, WENN DER STRICH IM GRÜNEN BEREICH IST!" : "WERFEN HALTEN = KRAFT AUFLADEN, IM GRÜNEN BEREICH LOSLASSEN", W * 0.46f, H * 0.27f, 0.6f, Ui.WHITE, 1);
            if (streak >= 2) hud.drawText(serieStr, W * 0.5f, H * 0.82f, 0.8f, Ui.GOLD, 1);
        } else {
            float pw = W * 0.6f, ph = H * 0.62f, px = (W - pw) / 2, py = H * 0.1f;
            Ui.panel(hud, px, py, pw, ph);
            hud.drawText("ZEIT ABGELAUFEN", W / 2, py + ph - H * 0.04f, 1.6f, Ui.GOLD, 1);
            hud.drawText("PUNKTE: " + score + "   KÖRBE: " + baskets, W / 2, py + ph - H * 0.17f, 1.3f, Ui.WHITE, 1);
            hud.drawText("BELOHNUNG: " + reward + " CHF", W / 2, py + ph - H * 0.27f, 1.2f, Ui.GREEN, 1);
            hud.drawText(newRecord ? "NEUER REKORD!" : "REKORD: " + Minigames.bestBasket, W / 2, py + ph - H * 0.37f, 1.0f, newRecord ? Ui.GOLD : Ui.GREY, 1);
            Ui.button(hud, mg.rMain, "NOCHMAL", false, true, 1f);
            Ui.button(hud, mg.rAlt, "FERTIG", false, false, 1f);
        }
    }
}
