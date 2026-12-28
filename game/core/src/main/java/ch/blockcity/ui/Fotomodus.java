package ch.blockcity.ui;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.input.TouchControls;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import java.io.ByteArrayOutputStream;

/**
 * Fotomodus: Die Welt steht still, ich fliege mit der Kamera herum und knipse.
 * Linke Hälfte ziehen bewegt, rechte Hälfte ziehen schaut. Öffnen über die Handy-App KAMERA oder das Pausemenü.
 */
public final class Fotomodus implements Hud.Overlay, TouchControls.MenuTouchHandler {
    @Override public boolean zeigtImAll() { return true; }
    /** Legt das fertige Bild ab. Die App auf dem Handy schreibt es in die Galerie. */
    public interface Ablage { boolean galerie(String name, byte[] png) throws Exception; }
    public static Ablage ablage;

    /** So weit darf die Kamera von mir weg. */
    public static final float WEIT = 45f;
    private static final int ZU = 0, KNIPS = 1, NAH = 2, FERN = 3;

    private final GameScreen gs;
    public boolean offen;
    public float yaw, pitch, fov;
    /** Bewegung aus dem linken Finger, -1 bis 1. */
    public float vorX, vorY;
    private int links = -1, rechts = -1, zoom = -1;
    private float lx, ly, rx, ry, zoomRichtung, blitz;
    private boolean ausloesen, ersatz, meldungAlt;
    private final Vector3 pos = new Vector3(), mitte = new Vector3(), dir = new Vector3(), alt = new Vector3(), altBlick = new Vector3();
    private float altFov;
    private volatile String meldung;
    private String motiv; private float motivT;
    private float meldungZeit;
    private final float[][] knopf = new float[4][3];
    private final Color farbe = new Color();

    public Fotomodus(GameScreen gs) { this.gs = gs; }

    public void oeffnen() {
        GameWorld w = gs.world;
        if (offen || w.paused || w.player.dead) return;
        var c = w.camera;
        offen = true; w.paused = true;
        ersatz = c.override; alt.set(c.overridePos); altBlick.set(c.overrideLook); altFov = c.overrideFov;
        pos.set(c.cam.position); dir.set(c.cam.direction);
        yaw = MathUtils.atan2(dir.x, dir.z); pitch = (float) Math.asin(MathUtils.clamp(dir.y, -1, 1));
        fov = MathUtils.clamp(c.cam.fieldOfView, 20, 80);
        mitte.set(w.player.vehicle != null ? w.player.vehicle.pos : w.player.pos).add(0, 1.4f, 0);
        links = rechts = zoom = -1; vorX = vorY = 0; blitz = 0; meldung = null;
        c.override = true;
        ch.blockcity.activities.CameraApp.photoMode = true;
        gs.hud.hideHud = true;
        gs.touch.menuHandler = this;
        stellen();
    }

    public void schliessen() {
        if (!offen) return;
        var c = gs.world.camera;
        offen = false; gs.world.paused = false;
        c.override = ersatz; c.overridePos.set(alt); c.overrideLook.set(altBlick); c.overrideFov = altFov;
        ch.blockcity.activities.CameraApp.photoMode = false;
        gs.hud.hideHud = false;
        if (gs.touch.menuHandler == this) gs.touch.menuHandler = null;
    }

    /** Vor dem Welt-Update. */
    public void update(float dt) {
        if (!offen) return;
        if (gs.controls.menuPressed || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.BACK)) { gs.controls.menuPressed = false; schliessen(); return; }
        gs.controls.mapPressed = false; gs.controls.actionPressed = false;
        if (zoom >= 0) fov = MathUtils.clamp(fov + zoomRichtung * 40 * dt, 15, 85);
        float v = 9 * dt, sy = MathUtils.sin(yaw), cy = MathUtils.cos(yaw), cp = MathUtils.cos(pitch), sp = MathUtils.sin(pitch);
        dir.set((sy * cp * vorY - cy * vorX) * v, sp * vorY * v, (cy * cp * vorY + sy * vorX) * v);
        float weg = dir.len();
        if (weg > 1e-4f) {
            dir.scl(1 / weg);
            // Vor Wänden, Möbeln und Autos bleibt die Kamera stehen
            weg = Math.min(weg, Math.max(0, gs.world.city.raycastKamera(pos, dir, weg + .5f) - .5f));
            pos.mulAdd(dir, weg);
            float d = pos.dst(mitte);
            if (d > WEIT) pos.sub(mitte).scl(WEIT / d).add(mitte);
            pos.y = Math.max(pos.y, gs.world.groundHeight(pos.x, pos.z, pos.y) + .35f);
        }
        stellen();
    }

    private void stellen() {
        var c = gs.world.camera;
        float cp = MathUtils.cos(pitch);
        c.overridePos.set(pos);
        c.overrideLook.set(pos.x + MathUtils.sin(yaw) * cp, pos.y + MathUtils.sin(pitch), pos.z + MathUtils.cos(yaw) * cp);
        c.overrideFov = fov;
    }

    public void knipsen() { if (offen && blitz <= 0) ausloesen = true; }

    /** Nach dem Zeichnen der Welt und vor allen Knöpfen, so ist nur die Welt auf dem Bild. */
    public void nachWelt() {
        if (!ausloesen) return;
        ausloesen = false; blitz = .35f;
        ch.blockcity.activities.CameraApp.shots++;
        AudioSystem.play("foto", .8f, 1);
        String fund = ch.blockcity.spass.Fotojagd.get(gs.world).geknipst(gs.world.camera.cam); if (fund != null) { motiv = fund; motivT = 4; }
        String name = "BlockCity-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss-SSS", java.util.Locale.ROOT).format(new java.util.Date()) + ".png";
        Pixmap bild;
        try { bild = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight()); }
        catch (RuntimeException e) { melden("FOTO NICHT GESPEICHERT"); return; }
        // Das Packen dauert auf dem Handy, darum nebenher
        Thread t = new Thread(() -> {
            try {
                java.nio.ByteBuffer p = bild.getPixels();
                for (int i = 3; i < p.limit(); i += 4) p.put(i, (byte) 255);
                PixmapIO.PNG png = new PixmapIO.PNG(bild.getWidth() * bild.getHeight());
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                try { png.setFlipY(true); png.write(o, bild); } finally { png.dispose(); }
                boolean galerie = false;
                if (ablage != null) galerie = ablage.galerie(name, o.toByteArray());
                else Gdx.files.local("fotos/" + name).writeBytes(o.toByteArray(), false);
                melden(galerie ? "FOTO IST IN DER GALERIE" : "FOTO GESPEICHERT");
            } catch (Exception | OutOfMemoryError e) {
                Gdx.app.error("Fotomodus", "Foto nicht gespeichert", e);
                melden("FOTO NICHT GESPEICHERT");
            } finally { bild.dispose(); }
        }, "foto");
        t.setDaemon(true);
        t.start();
    }
    private void melden(String s) { meldung = s; meldungAlt = false; }

    // ---------- Finger ----------
    private int knopfBei(float x, float y) {
        for (int i = 0; i < 4; i++) { float dx = x - knopf[i][0], dy = y - knopf[i][1], r = knopf[i][2] * 1.15f; if (dx * dx + dy * dy < r * r) return i; }
        return -1;
    }
    @Override public boolean touchDown(float x, float y) { return touchDown(x, y, 0); }
    @Override public boolean touchDown(float x, float y, int finger) {
        int k = knopfBei(x, y);
        if (k == ZU) { AudioSystem.play(gs.world, "click", 1f); schliessen(); }
        else if (k == KNIPS) knipsen();
        else if (k >= 0) { zoom = finger; zoomRichtung = k == NAH ? -1 : 1; }
        else if (x < gs.hud.W() * .45f && links < 0) { links = finger; lx = x; ly = y; }
        else if (rechts < 0) { rechts = finger; rx = x; ry = y; }
        return true;
    }
    @Override public void drag(float x, float y, int finger) {
        float s = gs.hud.scale;
        if (finger == links) { vorX = MathUtils.clamp((x - lx) / (70 * s), -1, 1); vorY = MathUtils.clamp((y - ly) / (70 * s), -1, 1); }
        else if (finger == rechts) {
            float k = .0045f / s * fov / 67 * Settings.sensitivity;
            yaw -= (x - rx) * k; pitch = MathUtils.clamp(pitch + (y - ry) * k * (Settings.invertLook ? -1 : 1), -1.45f, 1.45f);
            rx = x; ry = y;
        }
    }
    @Override public void up(float x, float y, int finger) {
        if (finger == links) { links = -1; vorX = vorY = 0; }
        if (finger == rechts) rechts = -1;
        if (finger == zoom) zoom = -1;
    }

    // ---------- Bild ----------
    private void setze(int i, float x, float y, float r) { knopf[i][0] = x; knopf[i][1] = y; knopf[i][2] = r; }

    @Override public void draw(GameWorld w, Hud hud) {
        if (!offen) return;
        float dt = Gdx.graphics.getDeltaTime(), W = hud.W(), H = hud.H(), s = hud.scale;
        hud.hideHud = true;
        gs.touch.menuHandler = this;
        setze(ZU, W - 40 * s, H - 40 * s, 26 * s); setze(KNIPS, W - 70 * s, H * .5f, 40 * s);
        setze(NAH, W - 70 * s, H * .5f + 85 * s, 25 * s); setze(FERN, W - 70 * s, H * .5f - 85 * s, 25 * s);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sh = hud.shapes;
        hud.begin();
        sh.begin(ShapeRenderer.ShapeType.Filled);
        for (float[] k : knopf) { sh.setColor(0, 0, 0, .4f); sh.circle(k[0], k[1], k[2], 28); }
        float[] k = knopf[KNIPS];
        sh.setColor(1, 1, 1, .95f); sh.circle(k[0], k[1], k[2] * .84f, 28);
        sh.setColor(.8f, .2f, .16f, 1); sh.circle(k[0], k[1], k[2] * .64f, 28);
        if (links >= 0) {
            sh.setColor(1, 1, 1, .18f); sh.circle(lx, ly, 62 * s, 28);
            sh.setColor(1, 1, 1, .5f); sh.circle(lx + vorX * 50 * s, ly + vorY * 50 * s, 22 * s, 24);
        }
        if (blitz > 0) { blitz -= dt; sh.setColor(1, 1, 1, Math.max(0, blitz / .35f) * .85f); sh.rect(0, 0, W, H); }
        sh.end();
        hud.batch.begin();
        String[] zeichen = {"X", "", "+", "-"};
        for (int i = 0; i < 4; i++) hud.drawText(zeichen[i], knopf[i][0], knopf[i][1] + hud.textHeight(1.3f) / 2, 1.3f, farbe.set(1, 1, 1, 1), 1);
        if (meldung != null) {
            if (!meldungAlt) { meldungAlt = true; meldungZeit = 2.5f; }
            meldungZeit -= dt;
            if (meldungZeit <= 0) meldung = null;
            else hud.drawText(meldung, W / 2, H * .93f, 1f, farbe.set(1, .9f, .4f, 1), 1);
        } else hud.drawText("LINKS ZIEHEN: FLIEGEN   RECHTS ZIEHEN: SCHAUEN", W / 2, 24 * s, .7f, farbe.set(1, 1, 1, .6f), 1);
        ch.blockcity.spass.Fotojagd f = ch.blockcity.spass.Fotojagd.get(w); for (int i = 0; i < 3; i++) hud.drawText((f.da(i) ? "OK  " : "?  ") + f.motiv(i), 18 * s, H - (16 + i * 19) * s, .75f, f.da(i) ? farbe.set(.45f, 1, .55f, 1) : farbe.set(1, 1, 1, .85f), 0);
        if (motivT > 0) { motivT -= dt; hud.drawText(motiv, W / 2, H * .72f, 1.3f, farbe.set(1, .85f, .3f, 1), 1); }
        hud.batch.end();
    }
}
