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
    public static final int ICON_NONE = 0, ICON_LEFT = 1, ICON_RIGHT = 2, ICON_DOOR = 3, ICON_PEDAL = 4, ICON_FLAME = 5, ICON_HAND = 6, ICON_CROSS = 7,
            ICON_BULLET = 8, ICON_AIM = 9, ICON_JUMP = 10, ICON_PHONE = 11, ICON_PANEL = 12, ICON_ARROW_L = 13, ICON_ARROW_R = 14, ICON_HOPP = 15;

    public static class TouchButton {
        public final String id;
        public String label;
        /** Position: fx/fy in Bildschirmhöhen; fx < 0 = von rechts gemessen. r = Radius in Bildschirmhöhen. */
        public float fx, fy, r;
        public int mode;
        public float x, y, radius; // berechnet (Pixel, y-oben)
        public boolean held, pressed;
        /** Genau ein Bild lang wahr nach einem Tipp. Für Systeme, die nach update() drankommen: pressed ist dort schon gelöscht. */
        public boolean getippt;
        public boolean visible = true; // zusätzlich von aussen steuerbar
        /** Nur bei Auto/Boot-Steuerung sichtbar bzw. dort versteckt. */
        public boolean driveOnly, hideInDrive;
        /** Halbe Breite/Höhe in Bildschirmhöhen für rechteckige Knöpfe (0 = Kreis). */
        public float hw, hh;
        public float rw, rh; // berechnet (Pixel)
        public int icon;
        /** Ring-Anzeige (Nitro-Aufladung): -1 = keiner, 0..1 = Füllstand (1 = bereit). */
        public float progress = -1f;
        int pointer = -1;
        TouchButton(String id, String label, float fx, float fy, float r, int mode) {
            this.id = id; this.label = label; this.fx = fx; this.fy = fy; this.r = r; this.mode = mode;
        }
        boolean hit(float px, float py) {
            if (rw > 0) return Math.abs(px - x) <= rw * 1.08f && Math.abs(py - y) <= rh * 1.08f;
            float dx = px - x, dy = py - y; return dx * dx + dy * dy <= radius * radius * 1.25f; }
    }

    /** Sicherer Rand (Anteil der Breite) gegen runde Ecken/Notch; HUD nutzt safeX ebenfalls. */
    public static final float SAFE = 0.03f;
    public float safeX;
    public final Array<TouchButton> buttons = new Array<>();
    public final Controls controls;
    public boolean inVehicle;
    /** In Auto/Motorrad/Boot: Pfeile + Pedale statt Joystick. */
    public boolean driveMode;
    /** Wenn ein Menü offen ist, gehen Touches an das Menü (siehe menuTouch). */
    public MenuTouchHandler menuHandler;

    public interface MenuTouchHandler {
        boolean touchDown(float x, float yUp);
        /** Mit Fingernummer, damit ich Ziehen und Loslassen zuordnen kann. */
        default boolean touchDown(float x, float yUp, int pointer) { return touchDown(x, yUp); }
        default void drag(float x, float yUp, int pointer) { }
        default void up(float x, float yUp, int pointer) { }
    }

    /** Vollbild-Karte: bekommt alle Touches (Down/Drag/Up mit Pointer, y nach oben), solange gesetzt. */
    public interface MapTouchHandler { void down(float x, float yUp, int pointer); void drag(float x, float yUp, int pointer); void up(float x, float yUp, int pointer); }
    public MapTouchHandler mapHandler;

    // Joystick
    public int joyPointer = -1;
    public float joyOriginX, joyOriginY, joyX, joyY, joyRadius;
    // Kamera
    /** Minimap-Rechteck (Pixel, y oben-Ursprung unten); Tippen darauf öffnet die grosse Karte. Vom HUD gesetzt. */
    public float mapHitX, mapHitY, mapHitS;
    private boolean mapTap;
    /** "Ziel loeschen"-Knopf unter der Minimap (vom MapScreen gesetzt, W=0: aus). */
    public float clearHitX, clearHitY, clearHitW, clearHitH;
    public boolean clearTap;
    /** Gesprächsfeld der Story, antippen springt zum nächsten Satz (W=0: aus). */
    public float redeHitX, redeHitY, redeHitW, redeHitH;
    public boolean redeTap;
    private int lookPointer = -1;
    private float lastLookX, lastLookY;
    private int w = 1, h = 1;
    /** Layout-Einheit in Pixeln (= Höhe im Querformat). */
    public float unit = 1f;

    public TouchControls(Controls controls) {
        this.controls = controls;
        TouchButton b;
        // Zu Fuss: rechts FEUER gross, ZIELEN darueber/links, SPRUNG unten rechts
        b = addButton("fire", "", -0.2f, 0.34f, 0.12f, FOOT); b.icon = ICON_BULLET;
        b = addButton("aim", "", -0.39f, 0.48f, 0.062f, FOOT); b.icon = ICON_AIM;
        b = addButton("jump", "", -0.1f, 0.12f, 0.08f, FOOT); b.icon = ICON_JUMP;
        // Tuer-Knopf (Auto ein-/aussteigen, Kontext): rechts Mitte
        b = addButton("action", "", -0.14f, 0.55f, 0.07f, ALWAYS); b.icon = ICON_DOOR;
        // Waffenfeld oben rechts neben Pause: Pfeile und Munitionsfeld (Antippen = nachladen)
        b = addButton("wprev", "", -0.47f, 0.905f, 0.045f, FOOT); b.icon = ICON_LEFT;
        b = addButton("wnext", "", -0.19f, 0.905f, 0.045f, FOOT); b.icon = ICON_RIGHT;
        b = addButton("wammo", "", -0.33f, 0.905f, 0.06f, FOOT); b.hw = 0.095f; b.hh = 0.052f; b.icon = ICON_PANEL;
        // Fahrzeugsteuerung (Auto/Boot): Pfeile links, Pedale rechts
        b = addButton("steerL", "", 0.17f, 0.2f, 0.12f, VEHICLE); b.driveOnly = true; b.icon = ICON_LEFT;
        b = addButton("steerR", "", 0.45f, 0.2f, 0.12f, VEHICLE); b.driveOnly = true; b.icon = ICON_RIGHT;
        b = addButton("gas", "GAS", -0.13f, 0.23f, 0.1f, VEHICLE); b.driveOnly = true; b.hw = 0.075f; b.hh = 0.19f; b.icon = ICON_PEDAL;
        b = addButton("pedalBrake", "BREMSE", -0.33f, 0.15f, 0.08f, VEHICLE); b.driveOnly = true; b.hw = 0.09f; b.hh = 0.12f; b.icon = ICON_PEDAL;
        b = addButton("handbrake", "", -0.33f, 0.37f, 0.065f, VEHICLE); b.driveOnly = true; b.icon = ICON_HAND;
        b = addButton("hopp", "", -0.5f, 0.375f, 0.065f, VEHICLE); b.driveOnly = true; b.icon = ICON_HOPP;
        // Nitro: über der Handbremse (TuningShop schaltet sichtbar)
        b = addButton("nitro", "", -0.33f, 0.56f, 0.065f, VEHICLE); b.driveOnly = true; b.icon = ICON_FLAME; b.progress = 1f; b.visible = false;
        // Kanone, nur im Panzer sichtbar
        b = addButton("kanone", "", -0.53f, 0.2f, 0.09f, VEHICLE); b.driveOnly = true; b.icon = ICON_BULLET; b.visible = false;
        // Hebestrahl, nur im UFO sichtbar
        b = addButton("strahl", "STRAHL", -0.2f, 0.3f, 0.1f, VEHICLE); b.visible = false;
        addButton("up", "HOCH", -0.66f, 0.34f, 0.065f, VEHICLE);
        addButton("landen", "LANDEN", -0.84f, 0.12f, 0.06f, VEHICLE); get("landen").visible = false;
        addButton("down", "RUNTER", -0.66f, 0.12f, 0.065f, VEHICLE);
        addButton("menu", "II", -0.07f, 0.905f, 0.06f, ALWAYS);
        // Kamera umschalten (Ego/Third Person): oben rechts neben der Minimap
        addButton("cam", "1P", 0.37f, 0.905f, 0.048f, ALWAYS);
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

    /** Im All fehlen manche Knöpfe: kein Handyempfang, im Flug kein Sprung, schwerelos keine Waffen. */
    public boolean imAll, kino, film, schwebt, fahrt;
    /** Unterwegs mit Bus, Bahn, Metro oder Fähre darf das Handy heraus. */
    public boolean handy;

    /** Als Beifahrer eines Freundes lenke ich nicht, darf aber schiessen. */
    public boolean mitfahrt;

    public boolean active(TouchButton b) {
        if (!b.visible || kino) return false;
        if (mitfahrt) return b.mode == ALWAYS || b.id.equals("fire") || b.id.startsWith("w") && b.mode == FOOT;
        if (handy && b.id.equals("phone")) return true;
        if (fahrt && !b.id.equals("action") && !b.id.equals("menu") && !b.id.endsWith("An") && !b.id.endsWith("Sicht")) return false;
        if (film && !b.id.equals("action") && !b.id.equals("menu") && !b.id.equals("fire") && !b.id.equals("jump")) return false;
        if (imAll && b.id.equals("phone")) return false;
        if (schwebt && !b.driveOnly && (b.icon == ICON_BULLET || b.icon == ICON_AIM || b.id.startsWith("w"))) return false;
        if (b.driveOnly) return driveMode;
        if (b.hideInDrive && driveMode) return false;
        if (b.mode == ALWAYS) return true;
        return inVehicle ? (b.mode & VEHICLE) != 0 : (b.mode & FOOT) != 0;
    }

    /** Alle gehaltenen Knöpfe und den Joystick loslassen. */
    public void loslassen() { releaseAll(); joyPointer = -1; }

    public void layout() {
        w = Math.max(1, Gdx.graphics.getWidth());
        h = Math.max(1, Gdx.graphics.getHeight());
        safeX = SAFE * w;
        // Einheit: Bildschirmhöhe, im Hochformat kleiner (sonst überdecken sich linke und rechte Knöpfe)
        float u = Math.min(h, w / 1.15f);
        unit = u;
        for (TouchButton b : buttons) {
            b.radius = b.r * u;
            b.x = b.fx < 0 ? w - safeX + b.fx * u : safeX + b.fx * u;
            b.y = b.fy > 0.7f ? h - (1f - b.fy) * u : b.fy * u; // obere Knöpfe bleiben oben
            b.rw = b.hw * u; b.rh = b.hh * u;
        }
        joyRadius = 0.14f * u;
    }

    /** Pro Frame: Button-Zustände in Controls übertragen. */
    public void update() {
        if (w != Gdx.graphics.getWidth() || h != Gdx.graphics.getHeight()) layout();
        // Auch ein ganz kurzer Tipp zählt, bei dem der Finger im selben Bild wieder oben ist
        controls.fire |= held("fire") || pressed("fire") || held("kanone") || pressed("kanone") || held("strahl");
        controls.reloadPressed |= pressed("wammo");
        controls.aimPressed |= pressed("aim");
        controls.weaponPrevPressed |= pressed("wprev");
        controls.nitroPressed |= pressed("nitro");
        if (held("steerL")) controls.moveX -= 1f;
        if (held("steerR")) controls.moveX += 1f;
        if (held("gas")) controls.moveY += 1f;
        if (held("pedalBrake")) controls.moveY -= 1f;
        controls.brake |= held("handbrake");
        controls.hopp |= pressed("hopp");
        controls.jump |= held("jump") || pressed("jump");
        controls.up |= held("up");
        controls.down |= held("down");
        controls.actionPressed |= pressed("action");
        controls.actionHeld |= held("action");
        controls.weaponNextPressed |= pressed("wnext");
        controls.menuPressed |= pressed("menu");
        controls.camPressed |= pressed("cam");
        if (mapTap) { controls.mapPressed = true; mapTap = false; }
        if (joyPointer >= 0 && !driveMode) {
            float dx = (joyX - joyOriginX) / joyRadius, dy = (joyY - joyOriginY) / joyRadius;
            float l = (float) Math.sqrt(dx * dx + dy * dy);
            if (l > 1) { dx /= l; dy /= l; }
            controls.moveX += dx; controls.moveY += dy;
        }
        for (TouchButton b : buttons) { b.getippt = b.pressed && active(b); b.pressed = false; }
        checkOverlaps();
    }

    /** Zuletzt gefundene Überlappung (für Tests), null = keine. */
    public String overlap;
    private String lastLogged;

    /** Prüft, ob sich zwei gleichzeitig sichtbare Knöpfe (inkl. Beschriftung darunter) überdecken, und meldet es im Log. */
    private void checkOverlaps() {
        overlap = null;
        float lab = 0.045f * unit;
        for (int i = 0; i < buttons.size; i++) {
            TouchButton a = buttons.get(i);
            if (!active(a)) continue;
            float ax = a.rw > 0 ? a.rw : a.radius, ay = a.rh > 0 ? a.rh : a.radius, al = a.label != null && !a.label.isEmpty() && a.rw <= 0 ? lab : 0f;
            for (int j = i + 1; j < buttons.size; j++) {
                TouchButton c = buttons.get(j);
                if (!active(c)) continue;
                float cx = c.rw > 0 ? c.rw : c.radius, cy = c.rh > 0 ? c.rh : c.radius, cl = c.label != null && !c.label.isEmpty() && c.rw <= 0 ? lab : 0f;
                boolean ox = Math.abs(a.x - c.x) < ax + cx - 2f;
                boolean oy = a.y - ay - al < c.y + cy - 2f && c.y - cy - cl < a.y + ay - 2f;
                if (ox && oy) { overlap = a.id + "/" + c.id; break; }
            }
            if (overlap != null) break;
        }
        if (overlap != null && !overlap.equals(lastLogged)) {
            lastLogged = overlap;
            Gdx.app.error("TouchControls", "Knöpfe überlappen: " + overlap + " (" + w + "x" + h + ")");
            System.err.println("[UI] Knoepfe ueberlappen: " + overlap + " (" + w + "x" + h + ")");
        }
    }

    /** Knopf verschieben (fx/fy wie bei addButton), Layout nur bei Änderung neu rechnen. */
    public void moveButton(String id, float fx, float fy) {
        TouchButton b = get(id);
        if (b == null || b.fx == fx && b.fy == fy) return;
        b.fx = fx; b.fy = fy; layout();
    }

    /** Pro Frame vor update(): Fahrmodus und Aktionsknopf (Tuer / Kontext) aus dem Spielzustand ableiten. */
    public void configure(ch.blockcity.GameWorld world) {
        ch.blockcity.entity.Player p = world.player;
        inVehicle = p.vehicle != null;
        boolean was = driveMode;
        mitfahrt = p.vehicle instanceof ch.blockcity.netz.Geist;
        driveMode = inVehicle && !mitfahrt && !p.vehicle.isAircraft();
        if (was != driveMode) releaseAll();
        TouchButton kn = get("kanone");
        if (kn != null) kn.visible = p.vehicle instanceof ch.blockcity.entity.Car car && car.panzer();
        TouchButton hp = get("hopp");
        if (hp != null) hp.visible = p.vehicle instanceof ch.blockcity.entity.Car hc && hc.kannSpringen() && !(hc instanceof ch.blockcity.entity.Wunderwagen q && q.art != 0) && !ch.blockcity.vehicles.Autopilot.faehrt(hc);
        TouchButton st = get("strahl");
        if (st != null) st.visible = p.vehicle instanceof ch.blockcity.weltraum.Ufo;
        TouchButton cb = get("cam");
        if (cb != null) cb.label = ch.blockcity.ui.Settings.firstPerson ? "3P" : "1P"; // zeigt, wohin der Knopf umschaltet
        TouchButton a = get("action");
        if (a == null) return;
        if (p.dead || kino) { a.visible = false; return; }
        float wantFx = -0.14f, wantFy = inVehicle ? 0.55f : 0.60f;
        if (a.fx != wantFx || a.fy != wantFy) { a.fx = wantFx; a.fy = wantFy; layout(); }
        if (inVehicle && p.actionContext && p.actionContextLabel != null) { a.visible = true; a.icon = ICON_NONE; a.label = p.actionContextLabel; } // z.B. TUNING in der Werkstatt
        else if (inVehicle) { a.visible = true; a.icon = ICON_DOOR; a.label = p.vehicle.isAircraft() ? "" : (p.vehicle.showsRider() ? "ABSTEIGEN" : "AUSSTEIGEN"); }
        else if (p.actionContext) { a.visible = true; a.icon = ICON_NONE; a.label = p.actionContextLabel != null ? p.actionContextLabel : "OK"; }
        else if (p.reachVehicle != null) { a.visible = true; a.icon = ICON_DOOR; a.label = p.reachVehicle.showsRider() ? "AUFSTEIGEN" : "EINSTEIGEN"; }
        else a.visible = false;
    }

    private void releaseAll() {
        for (TouchButton b : buttons) { b.held = false; b.pointer = -1; }
        joyPointer = -1;
    }

    private boolean held(String id) { TouchButton b = get(id); return b != null && b.held && active(b); }
    private boolean pressed(String id) { TouchButton b = get(id); return b != null && b.pressed && active(b); }

    @Override
    public boolean touchDown(int sx, int sy, int pointer, int button) {
        float x = sx, y = h - sy;
        if (mapHandler != null) { mapHandler.down(x, y, pointer); return true; }
        if (menuHandler != null && menuHandler.touchDown(x, y, pointer)) return true;
        if (clearHitW > 0 && x >= clearHitX && x <= clearHitX + clearHitW && y >= clearHitY && y <= clearHitY + clearHitH) { clearTap = true; return true; }
        if (redeHitW > 0 && x >= redeHitX && x <= redeHitX + redeHitW && y >= redeHitY && y <= redeHitY + redeHitH) { redeTap = true; return true; }
        if (mapHitS > 0 && x >= mapHitX && x <= mapHitX + mapHitS && y >= mapHitY && y <= mapHitY + mapHitS) { mapTap = true; return true; }
        for (TouchButton b : buttons) {
            if (active(b) && b.hit(x, y)) { b.held = true; b.pressed = true; b.pointer = pointer; return true; }
        }
        if ((driveMode || mitfahrt) && ch.blockcity.audio.AudioSystem.radioTipp(x, y)) return true;
        if (!driveMode && !mitfahrt && x < w * 0.42f && y < h * 0.75f && joyPointer < 0) {
            joyPointer = pointer; joyOriginX = joyX = x; joyOriginY = joyY = y;
            return true;
        }
        if (lookPointer < 0) { lookPointer = pointer; lastLookX = x; lastLookY = y; }
        return true;
    }

    @Override
    public boolean touchDragged(int sx, int sy, int pointer) {
        float x = sx, y = h - sy;
        if (mapHandler != null) { mapHandler.drag(x, y, pointer); return true; }
        if (menuHandler != null) menuHandler.drag(x, y, pointer);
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

    /** Android bricht Berührungen ab, etwa bei einer Systemgeste. Das zählt wie Loslassen. */
    @Override
    public boolean touchCancelled(int sx, int sy, int pointer, int button) { return touchUp(sx, sy, pointer, button); }

    @Override
    public boolean touchUp(int sx, int sy, int pointer, int button) {
        if (mapHandler != null) { mapHandler.up(sx, h - sy, pointer); }
        if (menuHandler != null) menuHandler.up(sx, h - sy, pointer);
        if (pointer == joyPointer) joyPointer = -1;
        if (pointer == lookPointer) lookPointer = -1;
        for (TouchButton b : buttons) if (b.pointer == pointer) { b.held = false; b.pointer = -1; }
        return true;
    }
}
