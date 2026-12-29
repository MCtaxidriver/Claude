package ch.blockcity.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * Spieler-Einstellungen (persistiert in Preferences "blockcity-settings"). Statisch, damit alle Module
 * ohne Referenz darauf zugreifen können: z.B. {@code Settings.volume}, {@code Settings.viewDistance()}.
 */
public final class Settings {
    private Settings() {}

    /** Lautstärke Effekte 0..1. */
    public static float volume = 0.8f;
    /** Hintergrundmusik an/aus. */
    public static boolean music = true;
    /** Gewählter Radiosender: 0 aus, ab 1 die Sender, -1 noch nie gewählt. */
    public static int radio = -1;
    /** Kamera-Empfindlichkeit (Faktor, 0.3..2.5). */
    public static float sensitivity = 1f;
    /** Vertikale Kamera-Achse invertieren. */
    public static boolean invertLook;
    /** Oben und unten beim Gyroskop umkehren, unabhängig vom Wischen. */
    public static boolean invertGyro;
    /** Rakete wie ein Flugzeug: Joystick nach unten zieht hoch. */
    public static boolean invertFlug;
    /** Schatten der Häuser und Bäume. Auf Qualität Niedrig sind sie immer aus. */
    public static boolean schatten = true;
    /** Spiegelbilder, Laternenlicht und der letzte Schliff über dem Bild. */
    public static boolean effekte = true;
    /** 0 aus, 1 sparsam, 2 voll. */
    public static int effekte() { return effekte ? quality : 0; }
    /** Einfaches Fliegen: Hebel nach oben steigt, kein Absturz bei wenig Tempo. */
    public static boolean flughilfe = true;
    /** Schnee: 0 nach Kalender, 1 immer, 2 nie. */
    public static int winter;
    /** Von selbst speichern. */
    public static boolean autosave = true;
    /** Sprache: 0 Deutsch, 1 Englisch, -1 noch nie gewählt, dann entscheidet das Gerät. */
    public static int sprache = -1;
    /** Grafikqualität: 0 = niedrig, 1 = mittel, 2 = hoch (steuert Sichtweite). */
    public static int quality = 1;
    /** FPS-Anzeige. */
    public static boolean showFps;
    /** Vibration bei Treffern/Explosionen (Android). */
    public static boolean vibration = true;
    /** Wetter (Regen, Nebel, Gewitter) an/aus. */
    public static boolean weather = true;
    /** Minimap dreht sich mit der Kamera (sonst Norden oben). */
    public static boolean rotateMinimap;
    /** Grösse der Touch-Knöpfe (Faktor 0.8..1.3). */
    public static float buttonScale = 1f;
    /** GPS-Leitpfeil ueber dem Spieler. */
    public static boolean gpsArrow = true;

    /** Gyroskop-Blicksteuerung (Handy-Bewegung dreht die Kamera). */
    public static boolean gyro;
    /** Ego-Perspektive (First Person) statt Kamera hinter der Figur. */
    public static boolean firstPerson;
    /** Gyro-Empfindlichkeit (0.5..3.0). */
    public static float gyroSens = 1f;

    public static final String[] QUALITY_NAMES = {"Niedrig", "Mittel", "Hoch"};
    private static final float[] VIEW_DIST = {220f, 320f, 420f};
    private static final float[] VEH_DIST = {130f, 190f, 260f}, NPC_DIST = {70f, 100f, 130f}, LOD_DIST = {120f, 160f, 190f};
    private static final float[] TRAFFIC = {0.5f, 0.75f, 1f}, PEDS = {0.5f, 0.75f, 1f};

    private static boolean loaded;

    /** Sichtweite in Metern für die aktuelle Qualitätsstufe. */
    public static float viewDistance() { return VIEW_DIST[Math.max(0, Math.min(2, quality))]; }

    private static int q() { return Math.max(0, Math.min(2, quality)); }
    /** Zeichendistanz fuer Fahrzeuge / Fussgaenger / volle Detail-Modelle (Meter). */
    public static float vehicleDistance() { return VEH_DIST[q()]; }
    public static float npcDistance() { return NPC_DIST[q()]; }
    public static float detailDistance() { return LOD_DIST[q()]; }
    /** Dichte-Faktoren (Verkehr, Passanten) je Grafikstufe. */
    public static float trafficScale() { return TRAFFIC[q()]; }
    public static float pedScale() { return PEDS[q()]; }

    private static Preferences prefs() {
        try {
            return Gdx.app != null ? Gdx.app.getPreferences("blockcity-settings") : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void load() {
        if (loaded) return;
        loaded = true;
        // Handys: standardmässig mittlere Qualität, Desktop hoch
        try {
            if (Gdx.app != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Desktop) quality = 2;
        } catch (Throwable ignored) {}
        Preferences p = prefs();
        if (p == null) return;
        try {
            volume = clamp(p.getFloat("volume", volume), 0f, 1f);
            music = p.getBoolean("music", music);
            radio = p.getInteger("radio", radio);
            sensitivity = clamp(p.getFloat("sensitivity", sensitivity), 0.3f, 2.5f);
            invertLook = p.getBoolean("invertLook", invertLook);
            invertGyro = p.getBoolean("invertGyro", invertLook);
            winter = Math.max(0, Math.min(2, p.getInteger("winter", winter)));
            schatten = p.getBoolean("schatten", schatten);
            effekte = p.getBoolean("effekte", effekte);
            flughilfe = p.getBoolean("flughilfe", flughilfe);
            invertFlug = p.getBoolean("invertFlug", invertFlug);
            autosave = p.getBoolean("autosave", autosave);
            quality = Math.max(0, Math.min(2, p.getInteger("quality", quality)));
            sprache = Math.max(-1, Math.min(1, p.getInteger("sprache", sprache)));
            showFps = p.getBoolean("showFps", showFps);
            vibration = p.getBoolean("vibration", vibration);
            weather = p.getBoolean("weather", weather);
            rotateMinimap = p.getBoolean("rotateMinimap", rotateMinimap);
            buttonScale = clamp(p.getFloat("buttonScale", buttonScale), 0.8f, 1.3f);
            gpsArrow = p.getBoolean("gpsArrow", gpsArrow);
            gyro = p.getBoolean("gyro", gyro);
            firstPerson = p.getBoolean("firstPerson", firstPerson);
            if (System.getenv("BLOCKCITY_FP") != null) firstPerson = true; // [DEBUG]
            gyroSens = clamp(p.getFloat("gyroSens", gyroSens), 0.5f, 3f);
            String qe = System.getenv("BLOCKCITY_QUALITY"); // Debug (Desktop): Grafikstufe 0..2 erzwingen
            if (qe != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Desktop) try { quality = Math.max(0, Math.min(2, Integer.parseInt(qe))); } catch (NumberFormatException ignored) {}
        } catch (Throwable t) {
            Gdx.app.error("Settings", "load failed", t);
        }
        String se = System.getenv("BLOCKCITY_SPRACHE"); if (se != null) sprache = se.equals("en") ? Sprache.ENGLISCH : Sprache.DEUTSCH; // [DEBUG]
        String lf = System.getenv("BLOCKCITY_LUECKEN"); if (lf != null) Sprache.pruefer = (de, en) -> { try (java.io.FileWriter w = new java.io.FileWriter(lf, true)) { w.write(de.replace("\n", "\\n") + "\t" + (en == null ? "-" : en.replace("\n", "\\n")) + "\n"); } catch (java.io.IOException ignored) {} }; // [DEBUG]
        Sprache.setze(sprache < 0 ? Sprache.vomGeraet() : sprache);
    }

    public static void save() {
        Preferences p = prefs();
        if (p == null) return;
        try {
            p.putFloat("volume", volume);
            p.putBoolean("music", music);
            p.putInteger("radio", radio);
            p.putFloat("sensitivity", sensitivity);
            p.putBoolean("invertLook", invertLook);
            p.putBoolean("invertGyro", invertGyro);
            p.putBoolean("schatten", schatten);
            p.putBoolean("effekte", effekte);
            p.putBoolean("flughilfe", flughilfe);
            p.putInteger("winter", winter);
            p.putBoolean("invertFlug", invertFlug);
            p.putBoolean("autosave", autosave);
            p.putInteger("quality", quality); p.putInteger("sprache", sprache);
            p.putBoolean("showFps", showFps);
            p.putBoolean("vibration", vibration);
            p.putBoolean("weather", weather);
            p.putBoolean("rotateMinimap", rotateMinimap);
            p.putFloat("buttonScale", buttonScale);
            p.putBoolean("gpsArrow", gpsArrow);
            p.putBoolean("gyro", gyro);
            p.putBoolean("firstPerson", firstPerson);
            p.putFloat("gyroSens", gyroSens);
            p.flush();
        } catch (Throwable t) {
            Gdx.app.error("Settings", "save failed", t);
        }
    }

    /** Kurze Vibration (nur wenn eingeschaltet und unterstützt). */
    public static void vibrate(int millis) {
        if (!vibration) return;
        try {
            if (Gdx.input != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Android) Gdx.input.vibrate(millis);
        } catch (Throwable ignored) {}
    }

    private static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }
}
