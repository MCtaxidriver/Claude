package ch.blockcity.activities;

import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;

/** Handy-App KAMERA: öffnet den Fotomodus ({@link ch.blockcity.ui.Fotomodus}). */
public class CameraApp extends PhoneApp {
    @Override public String title() { return "KAMERA"; }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("KAMERA", x + m, y + h - m * 0.5f, 1f, GOLD, 0);
        hud.drawText("DIE WELT STEHT STILL, DU FLIEGST MIT DER KAMERA.", x + m, y + h - m * 0.5f - hud.textHeight(1f) * 2f, 0.8f, WHITE, 0);
        hud.drawText("DEINE FOTOS LANDEN IN DER GALERIE.", x + m, y + h - m * 0.5f - hud.textHeight(1f) * 3.4f, 0.8f, WHITE, 0);
        float bh = h * 0.3f;
        btn(hud, x + m, y + h * 0.16f, w - 2 * m, bh, "FOTO MACHEN", 1.3f, 0.15f, 0.5f, 0.3f, 1);
    }

    /** Fotomodus aktiv: BACK schliesst nur die Kamera, nicht das Pausemenü. */
    public static boolean photoMode;
    /** Zaehlt gemachte Fotos (Fotoauftraege aus der App AUFTRÄGE). */
    public static int shots;

    @Override
    protected void press(int id) {
        if (closePhone != null) closePhone.run();
        ch.blockcity.GameScreen gs = ch.blockcity.GameScreen.current;
        if (gs != null) gs.foto.oeffnen();
    }
}
