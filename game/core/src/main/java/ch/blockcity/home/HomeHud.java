package ch.blockcity.home;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;

/** Hinweistext "E: Garage / Haus" über dem unteren Bildrand. */
public class HomeHud implements Hud.Overlay {
    public static void install(GameScreen s) { s.hud.overlays.add(new HomeHud()); }

    @Override
    public void draw(GameWorld w, Hud hud) {
        HomeSystem hs = HomeSystem.get(w);
        if (hs == null || hs.hint == null || MenuUi.isOpen()) return;
        hud.begin();
        hud.drawHint(hs.hint, 0.6f, 0.9f, 1f);
    }
}
