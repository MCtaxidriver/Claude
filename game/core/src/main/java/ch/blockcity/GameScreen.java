package ch.blockcity;

import ch.blockcity.input.Controls;
import ch.blockcity.input.KeyboardControls;
import ch.blockcity.input.TouchControls;
import ch.blockcity.render.WorldRenderer;
import ch.blockcity.ui.GameMenu;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.Settings;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.ScreenAdapter;

/** Hauptbildschirm: Eingabe -> Welt-Update -> 3D-Render -> HUD. */
public class GameScreen extends ScreenAdapter {
    public static GameScreen current;
    private final boolean bilderreihe = "rundfahrt".equals(ch.blockcity.debug.TestScenario.env());
    public final BlockCityGame game;
    public final Controls controls = new Controls();
    public final TouchControls touch;
    public final KeyboardControls keyboard;
    public final GameWorld world;
    public final WorldRenderer renderer;
    public final Hud hud;
    public final GameMenu menu;
    public final ch.blockcity.ui.Fotomodus foto;
    public final ch.blockcity.spass.Wiederholung film;
    public final ch.blockcity.ui.WerBinIch wer;
    public final ch.blockcity.netz.Netz netz;
    /** Für Desktop-Tests: Spieler läuft/fährt automatisch (Env BLOCKCITY_AUTOPILOT=1). */
    private final boolean autopilot;

    public GameScreen(BlockCityGame game) {
        current = this;
        this.game = game;
        touch = new TouchControls(controls);
        keyboard = new KeyboardControls(controls);
        ch.blockcity.debug.TestScenario.touchRef = touch; // [DEBUG]
        long seed = 20261215L;
        Settings.load();
        Worlds.init();
        world = new GameWorld(controls, seed);
        renderer = new WorldRenderer(world);
        hud = new Hud(world, touch);
        InputMultiplexer mux = new InputMultiplexer(keyboard, touch);
        Gdx.input.setInputProcessor(mux);
        Gdx.input.setCatchKey(com.badlogic.gdx.Input.Keys.BACK, true);
        String ap = System.getenv("BLOCKCITY_AUTOPILOT");
        autopilot = ap != null && !ap.isEmpty() && Gdx.app.getType() == Application.ApplicationType.Desktop;
        ch.blockcity.debug.Profiler.init();
        UiHooks.install(this);
        menu = new GameMenu(this);
        hud.overlays.add(menu);
        foto = new ch.blockcity.ui.Fotomodus(this);
        hud.overlays.add(foto);
        film = new ch.blockcity.spass.Wiederholung(this);
        hud.overlays.add(film);
        wer = new ch.blockcity.ui.WerBinIch(this); hud.overlays.add(wer);
        hud.overlays.add(ch.blockcity.spass.Schwung.get(world));
        netz = new ch.blockcity.netz.Netz(world);
        hud.overlays.add(new ch.blockcity.netz.FreundeHud(netz, touch));
        menu.apply();
        ch.blockcity.ui.Tutorial.install(this);
        if (autopilot || System.getenv("BLOCKCITY_NOTITLE") != null) menu.startNow();
        else if (Worlds.consumeAutostart()) { menu.play(); ch.blockcity.netz.ServerApp.zumZiel(); } // nach Weltwechsel direkt ins Spiel
        if (System.getenv("BLOCKCITY_MENU") != null) menu.debugOpen(System.getenv("BLOCKCITY_MENU"));
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, 1f / 20f);
        ch.blockcity.debug.Profiler.frameBegin();
        controls.beginFrame();
        keyboard.update();
        ch.blockcity.weltraum.Weltraum all = ch.blockcity.weltraum.Weltraum.get(world);
        touch.imAll = world.city.fremd != null; touch.kino = all != null && all.kino(); touch.film = all != null && all.imFlug(); touch.schwebt = all != null && all.schwebt();
        touch.configure(world);
        touch.update();
        if (autopilot) { controls.moveY = 1f; controls.lookDX += 1.5f; }
        ch.blockcity.debug.TestScenario.pre(world, controls, dt); // [DEBUG]
        if (Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.BACK) && !ch.blockcity.activities.CameraApp.photoMode) controls.menuPressed = true;
        foto.update(dt); film.update(dt); wer.update(dt);
        menu.update();
        if (world.city.fremd != null || world.player.verreist) controls.mapPressed = false; // im All gibt es keine Karte
        if (controls.mapPressed) hud.showBigMap = !hud.showBigMap;
        long p0 = ch.blockcity.debug.Profiler.t();
        world.update(dt);
        netz.update(delta);
        ch.blockcity.audio.AudioSystem.tick(world, dt);
        ch.blockcity.debug.Profiler.addUpdate(p0);
        p0 = ch.blockcity.debug.Profiler.t();
        renderer.render(world);
        foto.nachWelt(); film.nachWelt();
        ch.blockcity.debug.Profiler.addRender(p0);
        p0 = ch.blockcity.debug.Profiler.t();
        if (!bilderreihe) hud.render(world);
        ch.blockcity.debug.Profiler.addHud(p0);
        controls.endFrame();
        ch.blockcity.debug.Profiler.frameEnd(delta);
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return; // minimiert
        world.camera.resize(width, height);
        hud.resize(width, height);
    }

    @Override
    public void pause() {
        // App im Hintergrund: Pausemenü öffnen
        if (menu != null) menu.openPause();
        Settings.save();
        try {
            ch.blockcity.economy.SaveSystem ss = ch.blockcity.economy.SaveSystem.get(world);
            if (ss != null && !world.player.dead) ss.save();
        } catch (RuntimeException e) { Gdx.app.error("GameScreen", "save on pause failed", e); }
    }

    @Override
    public void resume() {
        // GL-Kontext kann verloren gegangen sein: Touch-Zustand zuruecksetzen
        if (touch != null) touch.update();
        renderer.schattenNeu();
    }

    @Override
    public void dispose() {
        ch.blockcity.audio.AudioSystem.dispose();
        renderer.dispose();
        hud.dispose();
        world.dispose();
    }
}
