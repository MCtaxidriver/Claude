package ch.blockcity;

import ch.blockcity.input.Controls;
import ch.blockcity.input.KeyboardControls;
import ch.blockcity.input.TouchControls;
import ch.blockcity.render.WorldRenderer;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.ScreenAdapter;

/** Hauptbildschirm: Eingabe -> Welt-Update -> 3D-Render -> HUD. */
public class GameScreen extends ScreenAdapter {
    public static GameScreen current;
    public final BlockCityGame game;
    public final Controls controls = new Controls();
    public final TouchControls touch;
    public final KeyboardControls keyboard;
    public final GameWorld world;
    public final WorldRenderer renderer;
    public final Hud hud;
    /** Für Desktop-Tests: Spieler läuft/fährt automatisch (Env BLOCKCITY_AUTOPILOT=1). */
    private final boolean autopilot;

    public GameScreen(BlockCityGame game) {
        current = this;
        this.game = game;
        touch = new TouchControls(controls);
        keyboard = new KeyboardControls(controls);
        long seed = 20261215L;
        world = new GameWorld(controls, seed);
        renderer = new WorldRenderer(world);
        hud = new Hud(world, touch);
        InputMultiplexer mux = new InputMultiplexer(keyboard, touch);
        Gdx.input.setInputProcessor(mux);
        Gdx.input.setCatchKey(com.badlogic.gdx.Input.Keys.BACK, true);
        String ap = System.getenv("BLOCKCITY_AUTOPILOT");
        autopilot = ap != null && !ap.isEmpty() && Gdx.app.getType() == Application.ApplicationType.Desktop;
        UiHooks.install(this);
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, 1f / 20f);
        controls.beginFrame();
        keyboard.update();
        touch.inVehicle = world.player.vehicle != null;
        touch.update();
        if (autopilot) { controls.moveY = 1f; controls.lookDX += 1.5f; }
        if (Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.BACK)) controls.menuPressed = true;
        if (controls.mapPressed) hud.showBigMap = !hud.showBigMap;
        world.update(dt);
        renderer.render(world);
        hud.render(world);
        controls.endFrame();
    }

    @Override
    public void resize(int width, int height) {
        world.camera.resize(width, height);
        hud.resize(width, height);
    }

    @Override
    public void dispose() {
        renderer.dispose();
        hud.dispose();
        world.dispose();
    }
}
