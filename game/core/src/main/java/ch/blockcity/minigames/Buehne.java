package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.math.Vector3;

/**
 * Grundlage für Spiele mit eigener Kulisse. Die Kulisse steht weit draussen über dem Meer, damit sie in jedem Lokal gleich aussieht.
 * Alle Masse gebe ich in Metern ab der Bühnenmitte an.
 */
abstract class Buehne implements Minigames.Game {
    static final float X = 8668, Y = 9, Z = 7700;
    final Minigames mg;
    final GameWorld w;
    final Environment licht = new Environment();
    float ox = X, oy = Y, oz = Z;
    boolean fertig;
    String meldung = "";
    float meldungT;
    private long schlussSeit, schlussZuletzt;
    private final Vector3 bild = new Vector3();
    private RenderContext letzter;

    Buehne(Minigames mg) {
        this.mg = mg; this.w = mg.w;
        licht.set(new ColorAttribute(ColorAttribute.AmbientLight, .66f, .63f, .6f, 1));
        licht.add(new DirectionalLight().set(.5f, .48f, .44f, -.35f, -.85f, .4f));
    }

    void kamera(float x, float y, float z, float lx, float ly, float lz, float fov) {
        w.camera.overridePos.set(ox + x, oy + y, oz + z);
        w.camera.overrideLook.set(ox + lx, oy + ly, oz + lz);
        w.camera.overrideFov = fov;
    }

    /** Einheitswürfel in einer Farbe, für Striche und bewegte Klötze. */
    static ModelInstance klotz(int rgb) { return new ModelInstance(new Bau().q(rgb, 0, 0, 0, 1, 1, 1).modell(Bau.matt())); }
    static ModelInstance leuchtklotz(int rgb) { return new ModelInstance(new Bau().q(rgb, 0, 0, 0, 1, 1, 1).modell(Bau.leuchten((rgb >> 16 & 255) / 300f, (rgb >> 8 & 255) / 300f, (rgb & 255) / 300f))); }
    static ModelInstance kugel(int rgb, float r) { return new ModelInstance(kugelModell((a, b, c) -> rgb, r)); }
    static Model kugelModell(Bau.Farbwahl f, float r) { return new Bau().kugel(f, 0, 0, 0, r, 1, 14, 10, -1).modell(Bau.matt()); }

    void zeichne(RenderContext ctx, ModelInstance m, float x, float y, float z) {
        m.transform.setToTranslation(ox + x, oy + y, oz + z);
        ctx.batch.render(m, licht);
    }
    /** Strich am Boden von a nach b. */
    void strich(RenderContext ctx, ModelInstance m, float ax, float az, float bx, float bz, float y, float dick) {
        float dx = bx - ax, dz = bz - az, l = (float) Math.sqrt(dx * dx + dz * dz);
        if (l < .001f) return;
        m.transform.setToTranslation(ox + (ax + bx) / 2, oy + y, oz + (az + bz) / 2).rotateRad(Vector3.Y, (float) Math.atan2(dx, dz)).scale(dick, dick * .4f, l);
        ctx.batch.render(m, licht);
    }

    @Override public void render3d(RenderContext ctx) { letzter = ctx; bild(ctx); }
    abstract void bild(RenderContext ctx);

    /** Bildschirmpunkt eines Orts der Bühne. */
    Vector3 schirm(float x, float y, float z) {
        bild.set(ox + x, oy + y, oz + z);
        return letzter == null ? bild.set(-999, -999, 2) : letzter.cam.project(bild);
    }

    void sag(String s, float t) { meldung = s; meldungT = t; }
    void ton(String name, float laut) { AudioSystem.play(w, name, laut); }

    void meldung(Hud hud) {
        if (meldungT <= 0) return;
        hud.drawText(meldung, hud.W() / 2, hud.H() * .74f, 1.5f, Ui.GOLD, 1);
    }

    /** Oberste Zeile mit Stand und einer kleineren zweiten Zeile. */
    void kopf(Hud hud, String oben, String unten) {
        float W = hud.W(), H = hud.H();
        hud.box(W * .5f - H * .56f, H * .87f, H * 1.12f, H * .11f, .05f, .07f, .1f, .8f);
        hud.drawText(oben, W / 2, H * .965f, 1.05f, Ui.WHITE, 1);
        hud.drawText(unten, W / 2, H * .915f, .7f, Ui.GOLD, 1);
    }

    void knoepfeSchluss(float W, float H) {
        Ui.setRect(mg.rMain, W * .27f, H * .12f, W * .49f, H * .26f);
        Ui.setRect(mg.rAlt, W * .51f, H * .12f, W * .73f, H * .26f);
    }
    void leer() { Ui.clearRect(mg.rMain); Ui.clearRect(mg.rAlt); Ui.clearRect(mg.rLeft); Ui.clearRect(mg.rRight); Ui.clearRect(mg.rExit); }
    void ende(float W, float H) { Ui.setRect(mg.rExit, W * .03f, H * .85f, W * .165f, H * .96f); }

    void tafel(Hud hud, String titel, Color farbe, String a, String b, String c, String nochmal) {
        float W = hud.W(), H = hud.H(), pw = W * .6f, ph = H * .62f, py = H * .1f;
        Ui.panel(hud, (W - pw) / 2, py, pw, ph);
        hud.drawText(titel, W / 2, py + ph - H * .04f, 1.6f, farbe, 1);
        hud.drawText(a, W / 2, py + ph - H * .17f, 1.2f, Ui.WHITE, 1);
        hud.drawText(b, W / 2, py + ph - H * .27f, 1.1f, Ui.GREEN, 1);
        hud.drawText(c, W / 2, py + ph - H * .37f, .8f, Ui.GREY, 1);
        Ui.button(hud, mg.rMain, nochmal, false, true, .9f);
        Ui.button(hud, mg.rAlt, "FERTIG", false, false, .9f);
    }

    /** Im Schlussbild: nochmals spielen oder aufhören. */
    void schluss() {
        // Kurz warten, sonst drückt der Finger vom Spiel gleich noch einen Schlussknopf
        long jetzt = System.currentTimeMillis();
        if (jetzt - schlussZuletzt > 400) schlussSeit = jetzt;
        schlussZuletzt = jetzt;
        if (jetzt - schlussSeit < 800) return;
        if (mg.mainPressed) schlussZuletzt = 0;
        if (mg.mainPressed) begin();
        else if (mg.altPressed) mg.endGame();
    }
    @Override public void onBack() { mg.endGame(); }
}
