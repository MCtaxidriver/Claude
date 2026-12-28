package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import java.util.Random;

/** Flug durchs All: Ich weiche Asteroiden aus, schiesse sie ab und sammle Sternenstaub. Verlieren kann ich nicht, nur weniger verdienen. */
final class Flug extends Fremdwelt {
    static final int BROCKEN = 26, STERNE = 14, SCHUSS = 8;
    static final float LANG = 34, LOHN = 25, BREIT = 17, HOCH = 9;
    boolean zurMond, heim;
    /** Hin fliege ich länger als zurück. */
    float dauer = LANG;
    float t, x, y, vx, vy, treffer, feuerPause;
    int sterne, abschuss;
    private final float[][] b = new float[BROCKEN][5], s = new float[STERNE][3], k = new float[SCHUSS][3], f = new float[10][4];
    private final Random z = new Random();
    private ModelInstance[] brocken;
    private ModelInstance stern, strahl, rakete, flamme;
    /** Fadenkreuz weiss: nichts vor dem Lauf, grün: Asteroid in der Schusslinie. */
    private boolean imVisier;
    float schub;
    private final Vector3 auge = new Vector3();

    Flug(float mx, float mz) { super(mx, mz); }

    void los(boolean mond, boolean zurueck) {
        zurMond = mond; heim = zurueck; dauer = zurueck ? 20 : LANG;
        t = x = y = vx = vy = treffer = feuerPause = 0; sterne = abschuss = 0;
        for (int i = 0; i < BROCKEN; i++) neu(b[i], 120 + i * 17, 1.3f);
        for (int i = 0; i < STERNE; i++) neu(s[i], 60 + i * 26, .8f);
        for (float[] q : k) q[2] = -1;
        for (float[] q : f) q[3] = 0;
    }
    private void neu(float[] q, float weit, float rand) {
        q[0] = (z.nextFloat() * 2 - 1) * BREIT * rand; q[1] = (z.nextFloat() * 2 - 1) * HOCH * rand; q[2] = weit;
        if (q.length > 3) { q[3] = 1 + z.nextFloat() * z.nextFloat() * 3.4f; q[4] = z.nextFloat() * 360; }
    }

    @Override public float boden(float x, float z) { return -10000; }
    @Override public float schwerkraft() { return 0; }
    @Override protected boolean rand(Vector3 p) { return false; }
    @Override public void aufwachen(Vector3 aus) { aus.set(mx, 0, mz); }
    @Override public boolean film() { return true; }
    boolean fertig() { return t >= dauer; }

    @Override public void update(GameWorld w, float dt) {
        t += dt;
        ch.blockcity.entity.Player c = w.player;
        // Die Kamera schaut nach +Z, rechts auf dem Bild ist darum -X. Wischen lenkt genauso wie der Joystick
        float lenkX = MathUtils.clamp(c.steuerX + w.controls.lookDX * .045f, -1.6f, 1.6f), lenkY = MathUtils.clamp(c.steuerY - w.controls.lookDY * .045f, -1.6f, 1.6f);
        if (ch.blockcity.ui.Settings.invertFlug) lenkY = -lenkY;
        vx = MathUtils.lerp(vx, -lenkX * 25, Math.min(1, 10 * dt)); vy = MathUtils.lerp(vy, lenkY * 18, Math.min(1, 10 * dt));
        schub = MathUtils.lerp(schub, w.controls.jump ? 1 : 0, Math.min(1, 4 * dt));
        x = MathUtils.clamp(x + vx * dt, -BREIT, BREIT); y = MathUtils.clamp(y + vy * dt, -HOCH, HOCH);
        treffer -= dt; feuerPause -= dt;
        float tempo = (62 + 26 * Math.min(1, t / dauer)) * (1 + .8f * schub);
        t += dt * .8f * schub;
        imVisier = false;
        if (c.steuerFeuer && feuerPause <= 0) {
            feuerPause = .22f;
            for (float[] q : k) if (q[2] < 0) { q[0] = x; q[1] = y; q[2] = 6; AudioSystem.play(w, "laser", .5f); break; }
        }
        for (float[] q : k) if (q[2] >= 0 && (q[2] += 260 * dt) > 330) q[2] = -1;
        for (float[] q : f) if (q[3] > 0) { q[3] -= dt; q[2] -= tempo * .5f * dt; }
        boolean ende = t > dauer - 3.5f; // am Schluss wird der Raum frei
        for (float[] q : b) {
            q[2] -= tempo * dt; q[4] += 40 * dt;
            if (q[2] < -14) { if (ende) q[2] = -14; else neu(q, 380 + z.nextFloat() * 60, 1.3f); continue; }
            for (float[] p : k) if (p[2] >= 0 && Math.abs(p[2] - q[2]) < 8 + q[3] && Math.hypot(p[0] - q[0], p[1] - q[1]) < q[3] + 1.4f) {
                p[2] = -1; abschuss++; knall(q[0], q[1], q[2]);
                AudioSystem.play(w, "explosion", .5f);
                neu(q, 400 + z.nextFloat() * 60, 1.3f); break;
            }
            if (q[2] > 10 && q[2] < 260 && Math.hypot(x - q[0], y - q[1]) < q[3] + 1.4f) imVisier = true;
            if (Math.abs(q[2]) < 2.4f + q[3] && Math.hypot(x - q[0], y - q[1]) < q[3] + .9f && treffer <= 0) {
                treffer = 1.6f; sterne = Math.max(0, sterne - 2);
                knall(q[0], q[1], q[2]); neu(q, 420, 1.3f);
                AudioSystem.play(w, "aufprall2", 1); w.camera.shake(.6f);
            }
        }
        for (float[] q : s) {
            q[2] -= tempo * dt;
            if (q[2] > 0 && q[2] < 45) { float zug = Math.min(1, 1.6f * dt); if (Math.hypot(x - q[0], y - q[1]) < 6.5f) { q[0] += (x - q[0]) * zug; q[1] += (y - q[1]) * zug; } }
            if (Math.abs(q[2]) < 3.4f && Math.hypot(x - q[0], y - q[1]) < 2.9f) { sterne++; AudioSystem.play(w, "pickup", .7f); neu(q, 340 + z.nextFloat() * 90, .8f); }
            else if (q[2] < -14) { if (ende) q[2] = -14; else neu(q, 340 + z.nextFloat() * 90, .8f); }
        }
        float wack = treffer > 1 ? (treffer - 1) * .7f : 0;
        auge.set(mx + x * .72f + MathUtils.random(-wack, wack), y * .72f + 3.4f + MathUtils.random(-wack, wack), mz - 15);
        w.camera.override = true; w.camera.overrideFov = 66 + 12 * schub;
        w.camera.overridePos.set(auge);
        w.camera.overrideLook.set(mx + x * .8f, y * .8f + 1, mz + 40);
    }
    private void knall(float x, float y, float z) {
        for (float[] q : f) if (q[3] <= 0) { q[0] = x; q[1] = y; q[2] = z; q[3] = .5f; return; }
    }

    @Override public void render(GameWorld w, RenderContext ctx) {
        if (brocken == null) {
            Random r = new Random(5);
            Bau q = new Bau();
            brocken = new ModelInstance[4];
            for (int i = 0; i < 4; i++) { q.brocken(new int[]{0x8a7a6c, 0x74706e, 0x92806a, 0x6a6460}[i], 0, 0, 0, 1, r).brocken(0x5e5650, .5f, .3f, .2f, .6f, r); brocken[i] = new ModelInstance(q.modell(Bau.glatt())); }
            for (int i = 0; i < 5; i++) {
                float a = i * 72, c = a + 36, e = a - 36;
                for (int v = -1; v <= 1; v += 2) {
                    float ax = MathUtils.sinDeg(a), ay = MathUtils.cosDeg(a), cx = MathUtils.sinDeg(c) * .45f, cy = MathUtils.cosDeg(c) * .45f, ex = MathUtils.sinDeg(e) * .45f, ey = MathUtils.cosDeg(e) * .45f;
                    q.farbe(0xffd84a).dreieck(0, 0, v * .3f, ax, ay, 0, v > 0 ? ex : cx, v > 0 ? ey : cy, 0);
                    q.farbe(0xffb020).dreieck(0, 0, v * .3f, v > 0 ? cx : ex, v > 0 ? cy : ey, 0, ax, ay, 0);
                }
            }
            stern = new ModelInstance(q.modell(Bau.leuchten(.55f, .4f, .05f)));
            q.q(0x60ffb0, 0, 0, 0, .22f, .22f, 5);
            strahl = new ModelInstance(q.modell(Bau.leuchten(.2f, .9f, .5f)));
            rakete = new ModelInstance(Rakete.modell());
            flamme = Rakete.flamme();
        }
        for (int i = 0; i < BROCKEN; i++) if (b[i][2] > -13) {
            brocken[i & 3].transform.setToTranslation(mx + b[i][0], b[i][1], mz + b[i][2]).rotate(.4f, 1, .2f, b[i][4] + i * 50).scale(b[i][3], b[i][3], b[i][3]);
            ctx.batch.render(brocken[i & 3], ctx.env);
           
        }
        for (float[] q : s) if (q[2] > -13) {
            stern.transform.setToTranslation(mx + q[0], q[1], mz + q[2]).rotate(0, 1, 0, t * 160 + q[0] * 30).scale(1.1f, 1.1f, 1.1f);
            ctx.batch.render(stern, ctx.env);
        }
        for (float[] q : k) if (q[2] >= 0) { strahl.transform.setToTranslation(mx + q[0], q[1], mz + q[2]); ctx.batch.render(strahl, ctx.env); }
        for (float[] q : f) if (q[3] > 0) {
            float g = 1 + (.5f - q[3]) * 14;
            stern.transform.setToTranslation(mx + q[0], q[1], mz + q[2]).rotate(1, 1, 0, q[3] * 900).scale(g, g, g);
            ctx.batch.render(stern, ctx.env);
        }
        // Die Rakete liegt waagrecht und legt sich in die Kurve
        float m = .34f;
        rakete.transform.setToTranslation(mx + x, y, mz - 3.5f).rotate(0, 1, 0, vx * .7f).rotate(1, 0, 0, 90 - vy * 1.3f).rotate(0, 1, 0, -vx * 1.6f).scale(m, m, m);
        if (treffer <= 0 || (int) (treffer * 12) % 2 == 0) ctx.batch.render(rakete, ctx.env);
        flamme.transform.set(rakete.transform).translate(0, 1.6f, 0);
        Rakete.flackern(flamme, .8f + schub);
        ctx.batch.render(flamme, ctx.env);
    }

    /** Wohin es geht: Mond oder Erde wachsen langsam. */
    void ziel(Himmel h, RenderContext ctx) {
        float n = Math.min(1, t / dauer), g = n * n;
        Vector3 c = ctx.cam.position;
        if (heim) h.erde(ctx.batch, c, 40, 20 - 60 * g, 860, 40 + 330 * g, t * .6f);
        else {
            if (zurMond) h.mond(ctx.batch, c, 30, 40 - 60 * g, 860, 24 + 330 * g);
            else { h.erde(ctx.batch, c, 160 + 200 * n, -430, 640, 330, 40 + t * .6f); h.mond(ctx.batch, c, -260, 190, 800, 22); }
        }
    }
    private final Vector3 ziel = new Vector3();
    private static final Color GOLD = new Color(1, .85f, .3f, 1);
    void hud(ch.blockcity.ui.Hud hud) {
        float W = hud.W(), H = hud.H();
        hud.box(W / 2 - H * .32f, H * .79f, H * .64f, H * .1f, .05f, .07f, .1f, .8f);
        hud.drawText("STERNE " + sterne + "    ASTEROIDEN " + abschuss, W / 2, H * .87f, 1, GOLD, 1);
        hud.box(W / 2 - H * .3f, H * .805f, H * .6f, H * .012f, 1, 1, 1, .2f);
        hud.box(W / 2 - H * .3f, H * .805f, H * .6f * Math.min(1, t / dauer), H * .012f, .4f, .9f, 1, 1);
        // Fadenkreuz genau dort, wo die Schüsse hinfliegen
        ziel.set(mx + x, y, mz + 90);
        ch.blockcity.GameScreen.current.world.camera.cam.project(ziel, 0, 0, W, H);
        float r = H * .028f, d = H * .005f, cr = imVisier ? .3f : 1, cb = imVisier ? .3f : 1;
        hud.box(ziel.x - r, ziel.y - d / 2, r * .6f, d, cr, 1, cb, .85f); hud.box(ziel.x + r * .4f, ziel.y - d / 2, r * .6f, d, cr, 1, cb, .85f);
        hud.box(ziel.x - d / 2, ziel.y - r, d, r * .6f, cr, 1, cb, .85f); hud.box(ziel.x - d / 2, ziel.y + r * .4f, d, r * .6f, cr, 1, cb, .85f);
        if (t < 5) hud.drawText("JOYSTICK ODER WISCHEN: LENKEN    FEUER: SCHIESSEN    SPRUNG: VOLLGAS", W / 2, H * .3f, .8f, Color.WHITE, 1);
    }
}
