package ch.blockcity.economy;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;

/** Zeigt den Shop-Hinweis ("E: Autohaus ...") und installiert das Menü-System. */
public class EconomyHud implements Hud.Overlay {
    public static void install(GameScreen s) {
        MenuUi.install(s);
        s.hud.overlays.add(new EconomyHud());
    }

    @Override
    public void draw(GameWorld w, Hud hud) {
        EconomySystem es = EconomySystem.get(w);
        if (es == null || es.hint == null || MenuUi.isOpen()) return;
        hud.begin();
        hud.drawHint(es.hint, 1f, 0.95f, 0.5f);
    }
}
