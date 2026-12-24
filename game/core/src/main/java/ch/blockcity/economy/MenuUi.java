package ch.blockcity.economy;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.input.Controls;
import ch.blockcity.input.TouchControls;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

/**
 * Verwaltet das (höchstens eine) offene Vollbild-Menü von Missionen/Economy: pausiert die Welt,
 * leitet Touches über TouchControls.menuHandler ans Menü, zeichnet es als HUD-Overlay.
 * Desktop: Zifferntasten 1-9 wählen, Pfeil hoch/runter scrollt, Esc/Tab schliesst.
 */
public final class MenuUi {
    private MenuUi() {}

    private static GameScreen screen;
    private static MenuPanel open;
    private static boolean installed;
    private static final TouchControls.MenuTouchHandler HANDLER = (x, y) -> {
        if (open == null) return false;
        return open.touch(x, y);
    };

    /** In UiHooks aufrufen. Registriert Eingabe-Overlay (vorne) und Zeichen-Overlay (hinten). */
    public static void install(GameScreen s) {
        screen = s;
        if (installed) return;
        installed = true;
        // Eingabe zuerst (vor anderen Overlays), damit z.B. "Zurück" nicht zusätzlich das Pausenmenü öffnet
        s.hud.overlays.insert(0, new Hud.Overlay() {
            @Override public void draw(GameWorld w, Hud hud) { handleInput(w); }
            @Override public boolean zeigtImAll() { return true; }
        });
        s.hud.overlays.add(new Hud.Overlay() {
            @Override public void draw(GameWorld w, Hud hud) { if (open != null) open.draw(w, hud); }
            @Override public boolean zeigtImAll() { return true; }
        });
    }

    /** Für ein neues GameScreen (Neustart): erneut installieren erlauben. */
    public static void reinstall(GameScreen s) { installed = false; open = null; install(s); }

    public static boolean isOpen() { return open != null; }
    public static MenuPanel current() { return open; }

    /** Nach dem Neuaufbau an dieselbe Stelle der Liste zurück. */
    public static void rolle(int zeile) { if (open != null) open.scroll = zeile; }

    public static void open(MenuPanel p) {
        GameScreen s = screen != null ? screen : GameScreen.current;
        if (s == null) return;
        screen = s;
        if (open != null && open != p && open.onClose != null) open.onClose.run();
        open = p;
        s.world.paused = true;
        s.touch.menuHandler = HANDLER;
        // gehaltene Knöpfe loslassen
        for (TouchControls.TouchButton b : s.touch.buttons) b.held = false;
        s.touch.joyPointer = -1;
    }

    public static void close() {
        if (open == null) return;
        MenuPanel p = open;
        open = null;
        if (screen != null) {
            screen.world.paused = false;
            if (screen.touch.menuHandler == HANDLER) screen.touch.menuHandler = null;
        }
        if (p.onClose != null) p.onClose.run();
    }

    private static void handleInput(GameWorld w) {
        if (open == null) return;
        Controls c = w.controls;
        if (c.menuPressed || c.missionPressed) {
            c.menuPressed = false; c.missionPressed = false;
            close();
            return;
        }
        c.actionPressed = false;
        c.mapPressed = false;
        // Falls jemand anders das Pausieren aufgehoben hat: erneut setzen
        w.paused = true;
        if (screen != null && screen.touch.menuHandler == null) screen.touch.menuHandler = HANDLER;
        if (Gdx.input == null) return;
        for (int i = 0; i < 9; i++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1 + i)) { open.select(open.scroll + i); return; }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN)) open.scroll++;
        if (Gdx.input.isKeyJustPressed(Input.Keys.UP)) open.scroll--;
    }

    /** Preis anzeigen; nicht leistbar: ausgegraut mit fehlendem Betrag. */
    public static void priceTag(MenuPanel.Item it, int money, int price) {
        it.detail = chf(price);
        it.enabled = money >= price;
        if (!it.enabled && it.sub == null) it.sub = "Es fehlen " + chf(price - money);
    }

    /** Formatiert einen Betrag: 12'500 CHF. */
    public static String chf(int amount) {
        return String.format(java.util.Locale.ROOT, "%,d", amount).replace(',', '\'') + " CHF"; // ROOT: Schweizer Handy-Sprache nutzt sonst ein Zeichen, das die Schrift nicht kennt
    }
}
