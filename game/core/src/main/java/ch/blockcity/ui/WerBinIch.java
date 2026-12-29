package ch.blockcity.ui;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Player;
import ch.blockcity.input.TouchControls;
import ch.blockcity.story.Einstieg;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Ganz am Anfang einer neuen Welt: Wie siehst du aus? Vier Zeilen, Zufall, fertig. Danach geht es sofort los. */
public final class WerBinIch implements Hud.Overlay, TouchControls.MenuTouchHandler {
    private static final Color GOLD = new Color(1, .85f, .3f, 1), WEISS = new Color(1, 1, 1, 1), GRAU = new Color(.7f, .74f, .8f, 1);
    private static final String[] ZEILE = {"FRISUR", "OBERTEIL", "HOSE", "HUT"};
    private final GameScreen gs; private final GameWorld w; private boolean offen, gefragt; private float dreh, warte; private final int[] wahl = new int[4]; private int haar;
    private final float[][] feld = new float[10][4]; // vier Zeilen mal zurück und vor, Zufall, Los
    private float altFov;

    public WerBinIch(GameScreen gs) { this.gs = gs; w = gs.world; }
    public boolean offen() { return offen; }

    public void oeffnen() {
        if (offen) return; offen = true; wuerfeln(); var c = w.camera; altFov = c.overrideFov; c.override = true; ch.blockcity.activities.CameraApp.photoMode = true;
    }
    private void wuerfeln() { wahl[0] = MathUtils.random(HumanLook.SCHNITT.length - 2); wahl[1] = MathUtils.random(EconomySystem.FARBEN - 1); do wahl[2] = MathUtils.random(EconomySystem.FARBEN - 1); while (wahl[2] == wahl[1]); wahl[3] = MathUtils.randomBoolean(.35f) ? 1 : 0; haar = MathUtils.random(4); zeigen(); }
    private void zeigen() { EconomySystem.get(w).startLook(wahl[1], wahl[2], wahl[3]); w.player.haare(EconomySystem.HAAR[haar]); w.player.frisieren(HumanLook.SCHNITT[wahl[0]], 0); }
    private int laenge(int z) { return z == 0 ? HumanLook.SCHNITT.length : z == 3 ? 2 : EconomySystem.FARBEN; }
    private String name(int z) { return z == 0 ? HumanLook.SCHNITT_NAME[wahl[0]] : z == 3 ? wahl[3] == 0 ? "Ohne" : "Cap" : EconomySystem.farbName(wahl[z]); }

    public void schliessen() {
        if (!offen) return; offen = false; w.paused = false; var c = w.camera; c.override = false; c.overrideFov = altFov; ch.blockcity.activities.CameraApp.photoMode = false; gs.hud.hideHud = false; if (gs.touch.menuHandler == this) gs.touch.menuHandler = null; c.snapTo(w);
        var ss = ch.blockcity.economy.SaveSystem.get(w); if (ss != null) ss.save(); Einstieg.los(w);
    }

    /** Vor dem Welt-Update. Neue Welt und Menü zu: einmal fragen. */
    public void update(float dt) {
        if (offen) { w.paused = true; dreh += dt; Player p = w.player; float a = p.yaw + MathUtils.sin(dreh * .5f) * .55f, x = p.pos.x + MathUtils.sin(a) * 3.1f, z = p.pos.z + MathUtils.cos(a) * 3.1f; float sx = MathUtils.cos(a) * .95f, sz = -MathUtils.sin(a) * .95f; var c = w.camera; c.overridePos.set(x + sx, p.pos.y + 1.45f, z + sz); c.overrideLook.set(p.pos.x + sx, p.pos.y + 1.05f, p.pos.z + sz); c.overrideFov = 48; if (gs.controls.menuPressed) { gs.controls.menuPressed = false; schliessen(); } return; }
        if (gefragt || gs.menu.isOpen() || w.player.dead) return; if ((warte += dt) < .4f) return; gefragt = true; if (System.getenv("BLOCKCITY_SCENARIO") != null && System.getenv("BLOCKCITY_TUTORIAL") == null) return;
        var ss = ch.blockcity.economy.SaveSystem.get(w); if (ss != null && ss.neueWelt) oeffnen();
    }
    @Override public boolean touchDown(float x, float y) {
        for (int i = 0; i < feld.length; i++) { float[] f = feld[i]; if (x < f[0] || y < f[1] || x > f[0] + f[2] || y > f[1] + f[3]) continue; AudioSystem.play(w, "click", 1); if (i == 9) { schliessen(); return true; } if (i == 8) wuerfeln(); else { int z = i / 2, l = laenge(z); wahl[z] = (wahl[z] + (i % 2 == 0 ? l - 1 : 1)) % l; zeigen(); } return true; }
        return true;
    }
    @Override public void drag(float x, float y, int finger) { }
    @Override public void up(float x, float y, int finger) { }
    private void kasten(Hud h, int i, float x, float y, float b, float ho, float r, float g, float bl) { feld[i][0] = x; feld[i][1] = y; feld[i][2] = b; feld[i][3] = ho; ch.blockcity.activities.PhoneApp.box(h, x, y, b, ho, r, g, bl, 1); }
    @Override public void draw(GameWorld welt, Hud hud) {
        if (!offen) return; hud.hideHud = true; gs.touch.menuHandler = this; float W = hud.W(), H = hud.H(), s = hud.scale, x = W * .5f, b = W * .44f, kh = H * .115f, y = H * .8f;
        ch.blockcity.activities.PhoneApp.box(hud, x - 14 * s, 0, W - x + 14 * s, H, .05f, .07f, .12f, .72f);
        for (int i = 0; i < 4; i++) { float ky = y - (i + 1) * (kh + H * .022f); ch.blockcity.activities.PhoneApp.box(hud, x, ky, b, kh, .13f, .17f, .26f, 1); kasten(hud, i * 2, x, ky, kh, kh, .2f, .3f, .46f); kasten(hud, i * 2 + 1, x + b - kh, ky, kh, kh, .2f, .3f, .46f); }
        float uy = H * .06f; kasten(hud, 8, x, uy, b * .38f, kh * 1.1f, .45f, .3f, .12f); kasten(hud, 9, x + b * .41f, uy, b * .59f, kh * 1.1f, .15f, .55f, .3f);
        hud.batch.begin(); hud.drawText("WER BIST DU?", x + b / 2, H * .955f, 1.7f, GOLD, 1);
        for (int i = 0; i < 4; i++) { float ky = feld[i * 2][1], th = hud.textHeight(1); hud.drawText("<", x + kh / 2, ky + kh / 2 + th * .6f, 1.2f, WEISS, 1); hud.drawText(">", x + b - kh / 2, ky + kh / 2 + th * .6f, 1.2f, WEISS, 1); hud.drawText(ZEILE[i], x + b / 2, ky + kh * .86f, .6f, GRAU, 1); hud.drawText(name(i), x + b / 2, ky + kh * .52f, 1, WEISS, 1); }
        hud.drawText("ZUFALL", x + b * .19f, uy + kh * .55f + hud.textHeight(.95f) / 2, .95f, WEISS, 1); hud.drawText("LOS GEHT'S", x + b * .705f, uy + kh * .55f + hud.textHeight(1.3f) / 2, 1.3f, WEISS, 1); hud.batch.end();
    }
}
