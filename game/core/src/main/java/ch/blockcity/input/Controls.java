package ch.blockcity.input;

/**
 * Abstrahierte Eingaben. TouchControls (Handy) und KeyboardControls (Desktop) schreiben hier rein,
 * Spieler/Fahrzeuge/Systeme lesen nur hier.
 * "Pressed"-Felder sind einmalige Impulse und werden nach jedem Frame zurückgesetzt.
 */
public class Controls {
    /** Joystick, -1..1. moveY > 0 = vorwärts / Gas, moveX > 0 = rechts. */
    public float moveX, moveY;
    /** Kamera-Drehung in Pixeln seit letztem Frame (wird pro Frame zurückgesetzt). */
    public float lookDX, lookDY;

    // gehaltene Tasten
    public boolean actionHeld; // Aktionsknopf gehalten (Ueberfall)
    public boolean fire, jump, sprint, brake, up, down, hopp;

    // Impulse
    public boolean actionPressed;      // ein-/aussteigen, Shop betreten
    public boolean weaponNextPressed;  // Waffe wechseln
    public boolean menuPressed;        // Pause/Menü
    public boolean missionPressed;     // Mission starten / Missionsmenü
    public boolean hornPressed;
    public boolean nitroPressed;
    public boolean reloadPressed;      // nachladen
    public boolean aimPressed;         // Zielmodus ein/aus
    public boolean weaponPrevPressed;  // vorherige Waffe
    public boolean mapPressed;         // grosse Karte
    public boolean camPressed;         // Ego-Perspektive ein/aus

    /** Zu Beginn jedes Frames: gehaltene Werte zurücksetzen (Eingabequellen addieren danach neu). */
    public void beginFrame() {
        moveX = moveY = 0;
        fire = jump = sprint = brake = up = down = hopp = actionHeld = false;
    }

    public void endFrame() {
        lookDX = lookDY = 0;
        actionPressed = weaponNextPressed = menuPressed = missionPressed = hornPressed = nitroPressed = mapPressed = reloadPressed = aimPressed = weaponPrevPressed = camPressed = false;
    }
}
