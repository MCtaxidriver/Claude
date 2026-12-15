package ch.blockcity.input;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.utils.Array;

/**
 * Touch-Steuerung: virtueller Joystick links, Knöpfe rechts, Kamera ziehen mit dem restlichen rechten Bildschirm.
 * Koordinaten der Knöpfe sind y-oben (wie beim HUD-Zeichnen). Weitere Knöpfe mit addButton() hinzufügen.
 */
public class TouchControls extends InputAdapter {
    public static final int FOOT = 1, VEHICLE = 2, ALWAYS = 3, MENU_ONLY = 4;

    public static class TouchButton {
        public final String id;
        public String label;
        /** Position: fx/fy in Bildschirmhöhen; fx < 0 = von rechts gemessen. r = Radius in Bildschirmhöhen. */
        public float fx, fy, r;
        public int mode;
        public float x, y, radius; // berechnet (Pixel, y-oben)
        public boolean held, pressed;
        public boolean visible = true; // zusätzlich von aussen steuerbar
        int pointer = -1;
        TouchButton(String id, String label, float fx, float fy, float r, int mode) {
            this.id = id; this.label = label; this.fx = fx; this.fy = fy; this.r = r; this.mode = mode;
        }
        boolean hit(float px, float py) { float dx = px - x, dy = py - y; return dx * dx + dy * dy <= radius * radius * 1.25f; }
    }

    public final Array<TouchButton> buttons = new Array<>();
    public final Controls controls;
    public boolean inVehicle;
    /** Wenn ein Menü offen ist, gehen Touches an das Menü (siehe menuTouch). */
    public MenuTouchHandler menuHandler;

    public interface MenuTouchHandler { boolean touchDown(float x, float yUp); }

    // Joystick
    public int joyPointer = -1;
    public float joyOriginX, joyOriginY, joyX, joyY, joyRadius;
    // Kamera
    private int lookPointer = -1;
    private float lastLookX, lastLookY;
    private int w = 1, h = 1;

    public TouchControls(Controls controls) {
        this.controls = controls;
        addButton("fire", "FEUER", -0.2f, 0.3f, 0.12f, ALWAYS);
        addButton("jump", "SPRUNG", -0.45f, 0.14f, 0.08f, FOOT);
        addButton("brake", "BREMSE", -0.45f, 0.14f, 0.08f, VEHICLE);
        addButton("action", "E", -0.14f, 0.58f, 0.075f, ALWAYS);
        addButton("weapon", "WAFFE", -0.42f, 0.38f, 0.07f, FOOT);
        addButton("sprint", "RENNEN", -0.66f, 0.12f, 0.065f, FOOT);
        addButton("up", "HOCH", -0.66f, 0.34f, 0.065f, VEHICLE);
        addButton("down", "RUNTER", -0.66f, 0.12f, 0.065f, VEHICLE);
        addButton("menu", "II", -0.07f, 0.93f, 0.055f, ALWAYS);
        addButton("map", "KARTE", -0.2f, 0.93f, 0.055f, ALWAYS);
        addButton("mission", "JOB", -0.33f, 0.93f, 0.055f, ALWAYS);
        // Hoch/Runter nur für Flugzeuge sichtbar: Aircraft-Modul setzt visible
        get("up").visible = false;
        get("down").visible = false;
    }

    public TouchButton addButton(String id, String label, float fx, float fy, float r, int mode) {
        TouchButton b = new TouchButton(id, label, fx, fy, r, mode);
        buttons.add(b);
        layout();
        return b;
    }

    public TouchButton get(String id) {
        for (TouchButton b : buttons) if (b.id.equals(id)) return b;
        return null;
    }

    public boolean active(TouchButton b) {
        if (!b.visible) return false;
        if (b.mode == ALWAYS) return true;
        return inVehicle ? (b.mode & VEHICLE) != 0 : (b.mode & FOOT) != 0;
    }

    public void layout() {
        w = Math.max(1, Gdx.graphics.getWidth());
        h = Math.max(1, Gdx.graphics.getHeight());
        for (TouchButton b : buttons) {
            b.radius = b.r * h;
            b.x = b.fx < 0 ? w + b.fx * h : b.fx * h;
            b.y = b.fy * h;
        }
        joyRadius = 0.14f * h;
    }

    /** Pro Frame: Button-Zustände in Controls übertragen. */
    public void update() {
        if (w != Gdx.graphics.getWidth() || h != Gdx.graphics.getHeight()) layout();
        controls.fire |= held("fire");
        controls.jump |= held("jump");
        controls.brake |= held("brake");
        controls.sprint |= held("sprint");
        controls.up |= held("up");
        controls.down |= held("down");
        controls.actionPressed |= pressed("action");
        controls.weaponNextPressed |= pressed("weapon");
        controls.menuPressed |= pressed("menu");
        controls.mapPressed |= pressed("map");
        controls.missionPressed |= pressed("mission");
        if (joyPointer >= 0) {
            float dx = (joyX - joyOriginX) / joyRadius, dy = (joyY - joyOriginY) / joyRadius;
            float l = (float) Math.sqrt(dx * dx + dy * dy);
            if (l > 1) { dx /= l; dy /= l; }
            controls.moveX += dx; controls.moveY += dy;
        }
        for (TouchButton b : buttons) b.pressed = false;
    }

    private boolean held(String id) { TouchButton b = get(id); return b != null && b.held && active(b); }
    private boolean pressed(String id) { TouchButton b = get(id); return b != null && b.pressed && active(b); }

    @Override
    public boolean touchDown(int sx, int sy, int pointer, int button) {
        float x = sx, y = h - sy;
        if (menuHandler != null && menuHandler.touchDown(x, y)) return true;
        for (TouchButton b : buttons) {
            if (active(b) && b.hit(x, y)) { b.held = true; b.pressed = true; b.pointer = pointer; return true; }
        }
        if (x < w * 0.42f && y < h * 0.75f && joyPointer < 0) {
            joyPointer = pointer; joyOriginX = joyX = x; joyOriginY = joyY = y;
            return true;
        }
        if (lookPointer < 0) { lookPointer = pointer; lastLookX = x; lastLookY = y; }
        return true;
    }

    @Override
    public boolean touchDragged(int sx, int sy, int pointer) {
        float x = sx, y = h - sy;
        if (pointer == joyPointer) { joyX = x; joyY = y; return true; }
        if (pointer == lookPointer) {
            controls.lookDX += x - lastLookX;
            controls.lookDY += y - lastLookY;
            lastLookX = x; lastLookY = y;
            return true;
        }
        // Finger von Knopf zu Kamera ziehen lassen: Knopf bleibt gehalten
        return true;
    }

    @Override
    public boolean touchUp(int sx, int sy, int pointer, int button) {
        if (pointer == joyPointer) joyPointer = -1;
        if (pointer == lookPointer) lookPointer = -1;
        for (TouchButton b : buttons) if (b.pointer == pointer) { b.held = false; b.pointer = -1; }
        return true;
    }
}
