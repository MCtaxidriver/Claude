package ch.blockcity.input;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.InputAdapter;

/** Desktop-Steuerung zum Testen: WASD, Pfeile = Kamera, Leertaste, E, Ctrl/J = Feuer, Q = Waffe, M = Karte, Esc = Menü. */
public class KeyboardControls extends InputAdapter {
    private final Controls c;
    public KeyboardControls(Controls c) { this.c = c; }

    public void update() {
        if (Gdx.input.isKeyPressed(Keys.W)) c.moveY += 1;
        if (Gdx.input.isKeyPressed(Keys.S)) c.moveY -= 1;
        if (Gdx.input.isKeyPressed(Keys.A)) c.moveX -= 1;
        if (Gdx.input.isKeyPressed(Keys.D)) c.moveX += 1;
        if (Gdx.input.isKeyPressed(Keys.LEFT)) c.lookDX -= 6;
        if (Gdx.input.isKeyPressed(Keys.RIGHT)) c.lookDX += 6;
        if (Gdx.input.isKeyPressed(Keys.UP)) c.lookDY += 4;
        if (Gdx.input.isKeyPressed(Keys.DOWN)) c.lookDY -= 4;
        c.jump |= Gdx.input.isKeyPressed(Keys.SPACE);
        c.brake |= Gdx.input.isKeyPressed(Keys.SPACE);
        c.hopp |= Gdx.input.isKeyPressed(Keys.C);
        c.sprint |= Gdx.input.isKeyPressed(Keys.SHIFT_LEFT);
        c.fire |= Gdx.input.isKeyPressed(Keys.CONTROL_LEFT) || Gdx.input.isKeyPressed(Keys.J);
        c.down |= Gdx.input.isKeyPressed(Keys.F);
        c.up |= Gdx.input.isKeyPressed(Keys.R);
    }

    @Override
    public boolean keyDown(int k) {
        switch (k) {
            case Keys.E: c.actionPressed = true; return true;
            case Keys.T: c.reloadPressed = true; return true;
            case Keys.Z: c.aimPressed = true; return true;
            case Keys.X: c.weaponPrevPressed = true; return true;
            case Keys.Q: c.weaponNextPressed = true; return true;
            case Keys.M: c.mapPressed = true; return true;
            case Keys.N: ch.blockcity.audio.AudioSystem.radioWeiter(1); return true;
            case Keys.V: c.camPressed = true; return true;
            case Keys.ESCAPE: case Keys.P: c.menuPressed = true; return true;
            case Keys.TAB: c.missionPressed = true; return true;
            case Keys.H: c.hornPressed = true; return true;
        }
        return false;
    }
}
