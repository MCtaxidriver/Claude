package ch.blockcity.activities;

import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;

/** Handy-App KAMERA: Fotomodus, blendet das HUD aus bis zum naechsten Tippen. */
public class CameraApp extends PhoneApp {
    private boolean active; private float age;

    @Override public String title() { return "KAMERA"; }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("KAMERA", x + m, y + h - m * 0.5f, 1f, GOLD, 0);
        hud.drawText("DER FOTOMODUS BLENDET ALLE KNÖPFE AUS.", x + m, y + h - m * 0.5f - hud.textHeight(1f) * 2f, 0.8f, WHITE, 0);
        hud.drawText("TIPPE AUF DEN BILDSCHIRM, DANN SIND SIE WIEDER DA.", x + m, y + h - m * 0.5f - hud.textHeight(1f) * 3.4f, 0.8f, WHITE, 0);
        float bh = h * 0.3f;
        btn(hud, x + m, y + h * 0.16f, w - 2 * m, bh, "FOTO MACHEN", 1.3f, 0.15f, 0.5f, 0.3f, 1);
    }

    /** Fotomodus aktiv: BACK schliesst nur die Kamera, nicht das Pausemenü. */
    public static boolean photoMode;
    /** Zaehlt gemachte Fotos (Fotoauftraege aus der App AUFTRÄGE). */
    public static int shots;

    @Override
    protected void press(int id) {
        active = true; age = 0f; photoMode = true; shots++;
        ch.blockcity.audio.AudioSystem.play("foto", 0.8f, 1);
        ch.blockcity.GameScreen gs = ch.blockcity.GameScreen.current;
        if (gs != null) gs.hud.hideHud = true;
        if (closePhone != null) closePhone.run();
    }

    /** Pro Frame aufrufen (auch bei geschlossenem Handy): Tippen beendet den Fotomodus. */
    public void tick(Hud hud) {
        if (!active) return;
        age += Gdx.graphics.getDeltaTime();
        if (age > 0.6f && Gdx.input != null && (Gdx.input.justTouched() || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.ESCAPE) || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.BACK))) {
            active = false; photoMode = false; hud.hideHud = false;
        }
    }
}
