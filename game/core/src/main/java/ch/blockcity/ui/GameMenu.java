package ch.blockcity.ui;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.input.TouchControls;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.MissionSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/** Titelbildschirm, Pausemenü, Einstellungen, Hilfe, Statistik. Touch-freundlich (grosse Knöpfe). */
public class GameMenu implements Hud.Overlay {
    @Override public boolean zeigtImAll() { return true; }
    public static final int NONE = 0, TITLE = 1, PAUSE = 2, SETTINGS = 3, HELP = 4, STATS = 5, ACH = 6, WORLDS = 7, NEWWORLD = 8, SERVER = 9, STAENDE = 10, NEUERSTAND = 11;
    private static final int B_PLAY = 1, B_RESUME = 2, B_SETTINGS = 3, B_MAP = 4, B_HELP = 5, B_STATS = 6, B_BACK = 7, B_ACH = 8, B_NEXT = 9, B_ZOMBIE = 10, B_SET0 = 20,
            B_WORLD0 = 40, B_DEL0 = 50, B_CREATE = 61, B_MAINMENU = 62, B_CREATECHEAT = 63, B_FOTO = 64, B_SERVER = 65, B_STAND = 66, B_NEUM = 67, B_SAVE = 68, B_KOPIE0 = 70;
    private static final String[] QUALITY = {"NIEDRIG", "MITTEL", "HOCH"};

    public int screen = TITLE;
    private int backTo = TITLE;
    private final GameScreen gs;
    private final TouchControls touch;
    private final Color tc = new Color();
    private boolean pausedByMe;

    private final float[] bx = new float[24], by = new float[24], bw = new float[24], bh = new float[24];
    private final String[] bl = new String[24];
    private final int[] bid = new int[24];
    private final boolean[] barrow = new boolean[24];
    private int nb;
    private final String[] setLabels = new String[17];
    private boolean setDirty = true;
    private String[] statLines = new String[0];
    private float anim;
    private int helpPage, achPage;
    /** Welten-Menü: Platz der neuen Welt, Cheats-Wahl, Löschen-Bestätigung, schon im Spiel gewesen? */
    private int newSlot, delArm = -1;
    private boolean started;
    private static boolean dbgCreated; private float dbgT;
    private final TouchControls.MenuTouchHandler handler = this::onTouch;
    /** Serverliste, dieselbe Seite wie die App MEHRSPIELER im Handy. */
    private final ch.blockcity.netz.ServerApp server = new ch.blockcity.netz.ServerApp();
    /** Beitreten oder öffnen aus dem Hauptmenü: braucht zuerst eine Welt. Ohne eigene lege ich eine an. */
    private String wartet;
    private void mitWelt(String ziel) {
        int s = ch.blockcity.Worlds.mehrSlot();
        if (s < 0) { wartet = ziel; newSlot = ch.blockcity.Worlds.MEHR; screen = NEUERSTAND; return; }
        if (s == ch.blockcity.Worlds.current) { play(); ch.blockcity.netz.ServerApp.los(ziel); return; }
        ch.blockcity.netz.ServerApp.merkeZiel(ziel); ch.blockcity.Worlds.load(s);
    }
    private void standGewaehlt(int s) { ch.blockcity.Worlds.waehleMehr(s); if (wartet != null) { String z = wartet; wartet = null; mitWelt(z); } else screen = SERVER; }
    /** Aus einer Einzelspieler Welt in den Mehrspieler wechseln: speichern, dann die Serverliste. */
    public void zumMehrspieler() { ch.blockcity.economy.SaveSystem ss = ch.blockcity.economy.SaveSystem.get(gs.world); if (ss != null) ss.saveNow(); openTitle(); action(B_SERVER, 1); }
    private static String standName(int i) { return i < 0 ? "SPIELSTAND WÄHLEN" : "SPIELSTAND " + (i - ch.blockcity.Worlds.MEHR + 1); }

    public GameMenu(GameScreen gs) {
        this.gs = gs; this.touch = gs.touch;
        openTitle();
    }

    public boolean isOpen() { return screen != NONE; }

    public void openTitle() {
        screen = TITLE; pause(true);
        gs.world.camera.orbit = true;
        gs.world.camera.orbitCenter.set(gs.world.player.pos).add(0, 4, 0);
    }

    /** Erfolge aus dem Handy öffnen (ZURÜCK schliesst wieder). */
    public void openAchievements() {
        if (screen != NONE) return;
        screen = ACH; backTo = NONE; achPage = 0; pause(true);
    }

    public void openPause() {
        if (screen != NONE || gs.world.paused) return;
        screen = PAUSE; pause(true);
    }

    private void pause(boolean p) {
        if (p) { gs.world.paused = true; pausedByMe = true; }
        else if (pausedByMe) { gs.world.paused = false; pausedByMe = false; }
    }

    /** Titel/Menü sofort schliessen (Autopilot-Tests). */
    public void startNow() { if (screen != NONE) close(); }

    /** Nur für Desktop-Screenshots (Env BLOCKCITY_MENU=pause|settings|help|stats). */
    public void debugOpen(String n) {
        if (n.equals("pause")) { screen = PAUSE; backTo = PAUSE; }
        else if (n.equals("settings")) { screen = SETTINGS; backTo = PAUSE; }
        else if (n.equals("help")) { screen = HELP; backTo = PAUSE; }
        else if (n.equals("stats")) { screen = STATS; backTo = PAUSE; buildStats(); }
        else if (n.equals("ach")) { screen = ACH; backTo = PAUSE; }
        else if (n.equals("worlds")) { screen = WORLDS; }
        else if (n.equals("server")) { action(B_SERVER, 1); return; }
        else if (n.equals("staende")) screen = STAENDE; else if (n.equals("neuerstand")) { newSlot = 5; screen = NEUERSTAND; }
        else if (n.equals("newworld")) { screen = NEWWORLD; newSlot = 1; }
        else if (n.equals("createworld")) { if (dbgCreated) return; dbgCreated = true; newSlot = 1; action(B_CREATE, 1); return; } // Test: Welt 2 ohne Cheats
        try { int pg = Integer.parseInt(System.getenv("BLOCKCITY_MENU_PAGE")); helpPage = Math.max(0, Math.min(HELP_PAGES.length - 1, pg)); achPage = Math.max(0, Math.min(ACH_PAGES - 1, pg)); } catch (RuntimeException ignored) { }
        pause(true);
    }

    /** Ins Spiel starten (nach Weltwahl): beim ersten Mal Haus wählen lassen. */
    public void play() {
        boolean first = !started;
        close();
        if (first) { ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(gs.world); if (hs != null) hs.openSpawnChooser(); }
    }

    private void close() {
        started = true;
        screen = NONE; pause(false);
        gs.hud.hideHud = false;
        gs.world.camera.orbit = false;
        gs.world.camera.snapTo(gs.world);
    }

    /** Vor world.update aufrufen: Menü-Taste / Zurück behandeln. */
    public void update() {
        TouchControls.MenuTouchHandler cur = touch.menuHandler;
        if (screen == NONE) {
            if (gs.controls.menuPressed && !gs.world.paused) { gs.controls.menuPressed = false; openPause(); }
            return;
        }
        if (cur == null) touch.menuHandler = handler;
        if (screen == SERVER && System.getenv("BLOCKCITY_BEITRITT") != null && (dbgT += com.badlogic.gdx.Gdx.graphics.getDeltaTime()) > 9) { dbgT = -999; server.debugRein(System.getenv("BLOCKCITY_BEITRITT")); } // [DEBUG]
        gs.controls.mapPressed = false; gs.controls.actionPressed = false; gs.controls.missionPressed = false;
        if (gs.controls.menuPressed) {
            gs.controls.menuPressed = false;
            back();
        }
    }

    private void back() {
        switch (screen) {
            case PAUSE: click(); close(); break;
            case SETTINGS: Settings.save(); apply(); click(); screen = backTo; break;
            case HELP: case STATS: case ACH: click(); if (backTo == NONE) close(); else screen = backTo; break;
            case WORLDS: case SERVER: click(); screen = TITLE; break;
            case NEWWORLD: click(); screen = WORLDS; break;
            case STAENDE: click(); wartet = null; screen = SERVER; break;
            case NEUERSTAND: click(); screen = STAENDE; break;
            default: break;
        }
    }

    /** Einstellungen anwenden (Sichtweite). */
    public void apply() {
        try {
            gs.renderer.ctx.viewDistance = Settings.viewDistance();
            ch.blockcity.weather.WeatherSystem.enabled = Settings.weather;
        } catch (Throwable ignored) {}
    }

    private void click() { AudioSystem.play(gs.world, "click", 1f); }

    private boolean onTouch(float x, float y) {
        if (screen == NONE) return false;
        for (int i = 0; i < nb; i++) {
            if (x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i]) {
                action(bid[i], x < bx[i] + bw[i] * 0.5f ? -1 : 1);
                return true;
            }
        }
        if (screen == SERVER) { server.down(x, y, 0); server.up(x, y, 0); }
        return true;
    }

    private void action(int id, int dir) {
        click();
        switch (id) {
            case B_RESUME: close(); break;
            case B_PLAY: screen = WORLDS; delArm = -1; break;
            case B_SERVER: screen = SERVER; server.start = this::mitWelt; server.oeffnen(gs.world); break;
            case B_CREATE: ch.blockcity.Worlds.create(newSlot, false); ch.blockcity.Worlds.load(newSlot); break;
            case B_CREATECHEAT: ch.blockcity.Worlds.create(newSlot, true); ch.blockcity.Worlds.load(newSlot); break;
            case B_SAVE: { var ss = ch.blockcity.economy.SaveSystem.get(gs.world); if (ss != null) ss.saveNow(); break; }
            case B_STAND: screen = STAENDE; delArm = -1; break;
            case B_NEUM: ch.blockcity.Worlds.create(newSlot, false); standGewaehlt(newSlot); break;
            case B_MAINMENU: {
                ch.blockcity.economy.SaveSystem ss = ch.blockcity.economy.SaveSystem.get(gs.world); if (ss != null) ss.saveNow();
                openTitle();
                break;
            }
            case B_SETTINGS: backTo = screen; screen = SETTINGS; setDirty = true; break;
            case B_HELP: backTo = screen; screen = HELP; helpPage = 0; break;
            case B_ACH: backTo = screen; screen = ACH; achPage = 0; break;
            case B_NEXT:
                if (screen == HELP) helpPage = (helpPage + 1) % HELP_PAGES.length;
                else achPage = (achPage + 1) % ACH_PAGES;
                break;
            case B_STATS: backTo = screen; screen = STATS; buildStats(); break;
            case B_MAP: close(); gs.hud.showBigMap = true; break;
            case B_FOTO: close(); gs.foto.oeffnen(); break;
            case B_BACK: back(); break;
            case B_ZOMBIE: close(); { ch.blockcity.minigames.Minigames mg = ch.blockcity.minigames.Minigames.get(gs.world); if (mg != null) mg.routeToLab(); } break;
            default:
                if (id >= B_KOPIE0 && id < B_KOPIE0 + ch.blockcity.Worlds.N) { ch.blockcity.Worlds.kopiere(id - B_KOPIE0, newSlot); standGewaehlt(newSlot); }
                else if (id >= B_WORLD0 && id < B_WORLD0 + ch.blockcity.Worlds.ALLE) {
                    int i = id - B_WORLD0;
                    delArm = -1;
                    if (ch.blockcity.Worlds.istMehr(i)) { if (ch.blockcity.Worlds.exists(i)) standGewaehlt(i); else { newSlot = i; screen = NEUERSTAND; } return; }
                    if (!ch.blockcity.Worlds.exists(i)) { newSlot = i; screen = NEWWORLD; }
                    else if (i == ch.blockcity.Worlds.current) play();
                    else ch.blockcity.Worlds.load(i);
                } else if (id >= B_DEL0 && id < B_DEL0 + ch.blockcity.Worlds.ALLE) {
                    int i = id - B_DEL0;
                    if (delArm == i && ch.blockcity.Worlds.istMehr(i)) { delArm = -1; ch.blockcity.Worlds.zuruecksetzen(i); }
                    else if (delArm == i) { ch.blockcity.Worlds.delete(i); delArm = -1; if (i == ch.blockcity.Worlds.current) started = true; }
                    else delArm = i;
                } else if (id >= B_SET0) { changeSetting(id - B_SET0, dir); setDirty = true; apply(); }
        }
    }

    /** Links Ton, Bild und Spiel, rechts alles zur Kamera und zum Gyroskop. */
    private static final int[] SET_ORDNUNG = {0, 1, 4, 14, 7, 6, 5, 13, 16, 2, 3, 10, 11, 12, 15, 8, 9};
    private void changeSetting(int i, int d) {
        switch (i) {
            case 0: Settings.volume = Math.max(0f, Math.min(1f, Math.round((Settings.volume + d * 0.1f) * 10f) / 10f)); break;
            case 1: Settings.music = !Settings.music; break;
            case 2: Settings.sensitivity = Math.max(0.3f, Math.min(2.5f, Math.round((Settings.sensitivity + d * 0.1f) * 10f) / 10f)); break;
            case 3: Settings.invertLook = !Settings.invertLook; break;
            case 4: Settings.quality = Math.max(0, Math.min(2, Settings.quality + d)); break;
            case 5: Settings.showFps = !Settings.showFps; break;
            case 6: Settings.vibration = !Settings.vibration; if (Settings.vibration) Settings.vibrate(40); break;
            case 7: Settings.weather = !Settings.weather; break;
            case 8: Settings.rotateMinimap = !Settings.rotateMinimap; break;
            case 9: Settings.gpsArrow = !Settings.gpsArrow; break;
            case 12: Settings.invertGyro = !Settings.invertGyro; break;
            case 14: Settings.schatten = !Settings.schatten; break;
            case 16: Settings.flughilfe = !Settings.flughilfe; break;
            case 15: Settings.invertFlug = !Settings.invertFlug; break;
            case 13: Settings.autosave = !Settings.autosave; break;
            case 10: Settings.gyro = !Settings.gyro; break;
            case 11: Settings.gyroSens = Math.max(0.5f, Math.min(3f, Math.round((Settings.gyroSens + d * 0.25f) * 4f) / 4f)); break;
        }
    }

    private void buildSettingLabels() {
        setLabels[0] = "LAUTSTÄRKE: " + Math.round(Settings.volume * 100) + "%";
        setLabels[1] = "MUSIK: " + (Settings.music ? "AN" : "AUS");
        setLabels[2] = "KAMERA: " + (Math.round(Settings.sensitivity * 10) / 10f);
        setLabels[3] = "WISCHEN OBEN/UNTEN: " + (Settings.invertLook ? "UMGEKEHRT" : "NORMAL");
        setLabels[4] = "GRAFIK: " + QUALITY[Math.max(0, Math.min(2, Settings.quality))];
        setLabels[5] = "FPS ANZEIGEN: " + (Settings.showFps ? "JA" : "NEIN");
        setLabels[6] = "VIBRATION: " + (Settings.vibration ? "AN" : "AUS");
        setLabels[7] = "WETTER: " + (Settings.weather ? "AN" : "AUS");
        setLabels[8] = "MINIMAP DREHEN: " + (Settings.rotateMinimap ? "JA" : "NEIN");
        setLabels[9] = "GPS-PFEIL: " + (Settings.gpsArrow ? "AN" : "AUS");
        setLabels[10] = "GYROSKOP: " + (Settings.gyro ? "AN" : "AUS");
        setLabels[11] = "GYRO-EMPFINDLICHKEIT: " + (Math.round(Settings.gyroSens * 100) / 100f) + "x";
        setLabels[12] = "GYRO OBEN/UNTEN: " + (Settings.invertGyro ? "UMGEKEHRT" : "NORMAL");
        setLabels[13] = "AUTOSPEICHERN: " + (Settings.autosave ? "AN" : "AUS");
        setLabels[14] = "SCHATTEN: " + (!Settings.schatten ? "AUS" : Settings.quality == 0 ? "ERST AB MITTEL" : "AN");
        setLabels[16] = "EINFACHES FLIEGEN: " + (Settings.flughilfe ? "AN" : "AUS");
        setLabels[15] = "RAKETE OBEN/UNTEN: " + (Settings.invertFlug ? "UMGEKEHRT" : "NORMAL");
        setDirty = false;
    }

    private void buildStats() {
        GameWorld w = gs.world;
        int t = (int) w.time, m = t / 60, s = t % 60;
        String missions = null;
        try {
            missions = "REKORDE: BASKET " + ch.blockcity.minigames.Minigames.bestBasket + "  BOWLING " + ch.blockcity.minigames.Minigames.bestBowl + "  ZOMBIES WELLE " + ch.blockcity.minigames.Minigames.bestWave;
        } catch (Throwable ignored) {}
        statLines = new String[missions != null ? 4 : 3];
        statLines[0] = "GELD: CHF " + w.money;
        statLines[1] = "FAHNDUNG: " + w.wantedLevel + " VON 5 STERNEN";
        statLines[2] = "SPIELZEIT: " + m + ":" + (s < 10 ? "0" : "") + s;
        if (missions != null) statLines[3] = missions;
    }

    private static final int ACH_PER = 6, ACH_PAGES = (Achievements.N + ACH_PER - 1) / ACH_PER;
    private static final String[][] HELP_PAGES = {
            {"STEUERUNG",
                    "LINKS: JOYSTICK (RAND = RENNEN). WISCHEN: KAMERA",
                    "FEUER SCHIESST, AIM: ZIELMODUS MIT ZOOM",
                    "FÄUSTE: WEITERTIPPEN GIBT KOMBOS. AIM: DECKUNG UND KONTER",
                    "PFEILE OBEN RECHTS: WAFFE WECHSELN, FELD TIPPEN: LADEN",
                    "AUTO: PFEILE, GAS, BREMSE, HANDBREMSE-SCHEIBE",
                    "AUTORADIO: PFEILE NEBEN DEM TACHO WECHSELN DEN SENDER",
                    "TÜR-KNOPF RECHTS: EIN-/AUSSTEIGEN, HAUSTÜR ÖFFNEN",
                    "MINIKARTE TIPPEN: KARTE. ZIEL LÖSCHEN: X",
                    "HANDY LINKS: AUFTRÄGE, SPIELE, APPS. II: PAUSE"},
            {"ZUSAMMEN SPIELEN",
                    "HAUPTMENÜ ODER HANDY: MEHRSPIELER ZEIGT ALLE STÄDTE",
                    "EIN ANDROID-HANDY TIPPT AUF EIGENE ÖFFNEN,",
                    "DIE ANDEREN TIPPEN IN DER LISTE AUF BEITRETEN",
                    "IPHONE: QR-CODE SCANNEN, DAS SPIEL LÄUFT IM BROWSER",
                    "BEIM AUTO EINES FREUNDES: MITFAHREN TIPPEN",
                    "AUFTRAG, BERUF ODER SPIEL STARTEN: DIE ANDEREN",
                    "SEHEN MITMACHEN. ALLE BEKOMMEN DEN GLEICHEN LOHN",
                    "KARTE: LANGE DRÜCKEN ZEIGT DEN ANDEREN EINE STELLE",
                    "KARTE: ROUTE TEILEN FÜHRT ALLE ZUM GLEICHEN ZIEL"},
            {"NEU IN VERSION 3.3",
                    "RINGSTRASSE: MIT VOLLGAS UM DIE GANZE KARTE",
                    "GROSSE INSELRUNDE: FLAGGE AUF DER NORDBRÜCKE",
                    "APP IMMOBILIEN: LÄDEN, HÄUSER, GANZE STRASSEN",
                    "ZU MEHREREN: WER BEI DIR EINKAUFT, ZAHLT DIR 30 %",
                    "APP FÄHIGKEITEN: 16 TALENTE OHNE OBERGRENZE",
                    "BIS 3 AUTOS STEHEN VOR DEM HAUS, DARÜBER TIEFGARAGE",
                    "FALKENHORST: VILLA AUF DER KLIPPE, MIT FLUGANZUG",
                    "APP BÖRSE: AKTIEN UND LOTTO. RADARKÄSTEN AM RING"},
            {"NEU IN VERSION 4.2",
                    "APP ÖV: KARTE MIT ALLEN LINIEN UND BESTEM WEG",
                    "METRO: ACHT STATIONEN, STERNE VERSCHWINDEN UNTEN",
                    "TAXI: JEDE INSEL HAT IHRE FIRMA, UMSTEIGEN AN PUNKTEN",
                    "TRÄGER: U-BOOT MIT WRACKS, SCHÄTZEN, GEHEIMER BASIS",
                    "STADION: FUSSBALL MIT EIGENEM CLUB UND LIGA",
                    "GOLDENE RÖSTI UND HOF SONNHALDE KAUFEN",
                    "APP ANLÄSSE: FASNACHT UND RETTUNGSEINSÄTZE",
                    "GEFÄNGNIS STURMFELS, HAUSTIERE, GESTEN"},
            {"ZUSAMMEN SPIELEN, NEU",
                    "EIGENE WELTEN FÜR EINZELSPIELER UND MEHRSPIELER",
                    "SPIELSTÄNDE SPEICHERN, KOPIEREN, ZURÜCKSETZEN",
                    "RÄUBER UND POLIZEI MIT RANGLISTE",
                    "AUFHELFEN STATT SPITAL, CHAT, AUTOSCHADEN FÜR ALLE",
                    "FUSSBALL UND KATASTROPHEN GEMEINSAM",
                    "BIS ZU VIER FIRMEN PRO SPIELER"},
            {"NEU IN VERSION 4.1",
                    "BLOCKBAHN: ACHT BAHNHÖFE, LIFT NEHMEN, BILLETT LÖSEN",
                    "FÄHRE UND FRACHTER AUF DEM SEE, STEGE MIT SCHILD",
                    "FLUGZEUGTRÄGER: LANDEN, KATAPULT, JET LEIHEN",
                    "APP EINSÄTZE: 13 MISSIONEN AUF SCHIENE, WASSER, LUFT",
                    "NEUE BERUFE: LOKFÜHRER, FLUGTAXI, SEERETTUNG",
                    "APP FLUG: LINIENFLUG IN DREI SCHRITTEN, F-35 FINDEN",
                    "BLAUER BALKEN IST DIE WESTE, FLUGANZUG ZEIGT HÖHE"},
            {"NEU IN VERSION 4.0",
                    "APP WEGWEISER: ALLES, WAS DU TUN KANNST, ALS BAUM",
                    "APP FIRMA: GRÜNDEN, BAUEN, FORSCHEN, BÖRSENGANG",
                    "APP POLITIK: ABSTIMMUNGEN, ÄMTER, GESETZE",
                    "GIPFELTREFFEN WELTAPERO: BERGBAHN IM SÜDWESTEN",
                    "APP AGENT: NEUN AKTEN ALS BAUM, AUTO DAS FLIEGT",
                    "TORNADO X: KNOPF AUTOPILOT FOLGT DEM GPS",
                    "VOR DER BANK STEHT DER FINANZTYP"},
            {"NEU IN VERSION 3.5",
                    "AUTORADIO: SECHS SENDER, PFEILE NEBEN DEM TACHO",
                    "JEDES AUTO MIT EIGENEM MOTOR, NEUER TON IM GELÄNDE",
                    "FLUGHAFEN: LINIENFLUG STADT NACH WESTFELD UND ZURÜCK",
                    "HOCHWIL TOWER: GLASLIFT ZUR SKYBAR WOLKE 171",
                    "APP SPIELE: GRÜEZI LAUF",
                    "APP BANK: EIGENE BETRÄGE UND KREDITE, LEITZINS",
                    "APP BÖRSE: ELF AKTIEN. TIPPS SIND VERBOTEN, ABER GUT"},
            {"NEU IN VERSION 3.4",
                    "LIFT NEBEN DER HAUSTÜR: OBERE STOCKWERKE, TÜRME",
                    "FALKENHORST: SCHIEBETOR, LABOR IM FELSEN MIT START",
                    "SUPERAUTO TORNADO X: IN DER TIEFGARAGE DER VILLEN",
                    "GESTOHLENES AUTO UMLACKIEREN, DANN IN DIE GARAGE",
                    "APP BATZEN: GELD SENDEN UND ANFORDERN",
                    "APP AUTOS: BRINGEN UND REPARIEREN IN EINEM",
                    "FLUGANZUG: KLAMMERN ZEIGEN DIE ZIELE DER RAKETEN"},
            {"NEU IN DER STADT",
                    "VERGNÜGUNGSPARK: RIESENRAD, KARUSSELL, ACHTERBAHN",
                    "COIFFEUR: HAARE UND BART. BRILLEN: KLEIDERLADEN",
                    "VERKEHRSMUSEUM, IRRGARTEN UND TIERPARK: KARTE",
                    "HANDY, APP BERUFE: FÜNFZEHN BERUFE MIT STUFEN",
                    "IMMOBILIEN: KARTE, FILTER IMMOBILIEN",
                    "WINTER: CHRISTBAUM IM PARK, JEDEN TAG EIN GESCHENK",
                    "SCHNEEBALL: FAUST WÄHLEN, ZIELEN, SCHIESSEN",
                    "DAS SPIEL SPEICHERT VON SELBER"},
            {"LÄDEN UND GELD",
                    "LÄDEN FINDEN: KARTE, FILTER SHOPS, ROUTE",
                    "AUTOHAUS, LUXUS, TÖFF, BOOTE, FLUGZEUGE,",
                    "WAFFEN, KLEIDER, TUNING: IN DEN EINGANG LAUFEN",
                    "BANK: GELD SICHER EINZAHLEN (ZINS)",
                    "GELD: HANDY, APP AUFTRÄGE, AUTOS VERKAUFEN",
                    "HEILEN: SPITAL (EMPFANG, CHF 80, OHNE FAHNDUNG),",
                    "TANKSTELLEN-SHOP ODER ERSTE HILFE IM WAFFENLADEN",
                    "AUSRAUBEN: MIT WAFFE HINEIN, KASSE ANSCHAUEN.",
                    "LÄDEN CHF 100-500, BANK CHF 500-1500 + 5 STERNE,",
                    "POLIZEIPOSTEN: HÄFTLING IN DER ZELLE BEFREIEN"},
            {"STORY",
                    "HANDY, APP STORY: FÜNF KAPITEL, 21 MISSIONEN",
                    "JEDES KAPITEL ENDET MIT EINEM GROSSEN COUP",
                    "GESCHEITERT: WEITER AB DEM ZWISCHENSTAND",
                    "SCHLOSS: TIPPEN, WENN DER STIFT IM GRÜNEN IST",
                    "DIE CREW FÄHRT MIT UND SCHIESST ZURÜCK",
                    "GESPRÄCHE: TIPPEN, DANN GEHT ES WEITER"},
            {"HÄUSER",
                    "JEDES HAUS HAT EINE TÜR: HINGEHEN, ÖFFNEN TIPPEN",
                    "TREPPENHAUS: EINFACH HOCHLAUFEN. LIFT: STOCK WÄHLEN",
                    "ZUOBERST IM LIFT: DACH",
                    "WANDTRESOR KNACKEN: KNOPF HALTEN, STILLER ALARM",
                    "BANDENVERSTECK: ALLE AUSSCHALTEN GIBT CHF 800",
                    "NACHSCHUB DER POLIZEI KOMMT IN WELLEN MIT PAUSEN"},
            {"AKTIVITÄTEN",
                    "HANDY, APP AUFTRÄGE: LISTE MIT GPS-ROUTE",
                    "LEUTE ANSPRECHEN: REDEN, NACH DEM WEG FRAGEN",
                    "TAXI: EINSTEIGEN, FAHRGÄSTE FAHREN",
                    "AUTOS KLAUEN UND IN DER AUTOVERWERTUNG",
                    "VERKAUFEN (WUNSCHLISTE GIBT BONUS)",
                    "BASKETBALL UND BOWLING: ZIELEN UND TIPPEN",
                    "RENNEN, PIZZA-KURIER, SCHIESSSTAND, ZOMBIES",
                    "SPRUNGSCHANZEN: CHF 3 PRO METER, DOPPELT",
                    "BEI SAUBERER LANDUNG, PRO SCHANZE ALLE 2 MIN"},
            {"BANDEN UND GELDKOFFER",
                    "6 BANDEN HABEN EIGENE REVIERE (INSELN)",
                    "ZIELST ODER SCHIESST DU AUF SIE,",
                    "GREIFEN SIE AN. BELOHNUNG",
                    "FÜR AUSGESCHALTETE GRUPPEN.",
                    "16 GELDKOFFER SIND IN DER STADT VERSTECKT,",
                    "EIN GEFUNDENER KOFFER KOMMT NACH 24 H WIEDER"},
            {"BOOTE UND FLUGZEUGE",
                    "BOOTE: BEIM BOOTSHÄNDLER KAUFEN UND HOLEN",
                    "FLUGHAFEN IM NORDOSTEN: FLUGZEUGE",
                    "UND HELIS, HELIS AUCH AUF DÄCHERN",
                    "GAS+ / GAS-: SCHUB, NACH HINTEN",
                    "ZIEHEN = STEIGEN, NACH VORNE = SINKEN",
                    "TÜR-KNOPF IN DER LUFT = FALLSCHIRM",
                    "LANDEN: LANGSAM, GERADE, FLACH"},
            {"NEUE GEGENDEN",
                    "HOCHWIL IM NORDOSTEN: HOCHHÄUSER AM MEER",
                    "SCHNEEHORN: BERGDORF UNTER DEM VIERTEN GIPFEL",
                    "KURVENTAL IM SÜDEN: RENNSTRECKE.",
                    "INS GOLDENE ZEICHEN FAHREN, EINE RUNDE AUF ZEIT",
                    "KASERNE WEHRAU: PANZER UND JEEPS.",
                    "WER SIE KLAUT, HAT DIE ARMEE AM HALS",
                    "BEI 5 STERNEN KOMMEN SOLDATEN UND EIN PANZER",
                    "FOTOMODUS: PAUSE ODER HANDY, APP KAMERA"},
            {"WELTRAUM",
                    "RAKETENPLATZ KAP GANZ IM SÜDOSTEN: ZUM RING GEHEN",
                    "IM FLUG: MIT DEM JOYSTICK STERNE HOLEN, FEUER SCHIESST",
                    "MOND: ROVER FAHREN, 25 KRISTALLE, RENNEN UND GOLF",
                    "DAS UFO STEHT IM GROSSEN KRATER BEI DEN ALIENS",
                    "STRAHL HEBT AUTOS. GANZ HOCH FLIEGEN: ERDE ODER MOND",
                    "RAUMSTATION: DU SCHWEBST DAHIN, WOHIN DU SCHAUST",
                    "ROTE LECKS DRAUSSEN: HINSCHWEBEN UND KURZ WARTEN",
                    "JETPACK VOM RAKETENPLATZ: SPRUNG HALTEN"},
            {"UNTER WASSER",
                    "GELBES U-BOOT AM UFER: AUF DER KARTE ALS U-BOOT",
                    "DU SCHWIMMST DAHIN, WOHIN DU SCHAUST",
                    "20 PERLEN: WARTEN, BIS DIE MUSCHEL AUFGEHT",
                    "TRUHEN: IM WRACK UND IN DER VERSUNKENEN STADT",
                    "HAI KOMMT NÄHER: TIPPEN, WENN HAI BOXEN STEHT",
                    "DER WAL LÄSST DICH REITEN",
                    "KRAKEN IM GRABEN: ALLE FÜNF LEUCHTSTEINE BERÜHREN",
                    "ZURÜCK: BEIM U-BOOT ODER GANZ OBEN AUFTAUCHEN"},
            {"FREIZEIT",
                    "BARS: BILLARD UND DARTS GEGEN EINEN GAST",
                    "BOXCLUB: VIER GEGNER, JEDER IST STÄRKER",
                    "MINIGOLF UND ANGELPLÄTZE: SIEHE KARTE",
                    "ANGELN: BEIM BISS TIPPEN, DANN MIT GEFÜHL EINHOLEN",
                    "SKIRENNEN IN SCHNEEHORN: LINKS ODER RECHTS DRÜCKEN,",
                    "BEIDE ZUSAMMEN HEISST HOCKE",
                    "EIGENE HÄUSER: KREIS HINTER DER TÜR, EINRICHTUNG",
                    "SIEBEN STILE, GRATIS UND JEDERZEIT WECHSELBAR"},
            {"BERGE",
                    "TANNHORN UND ROTSTOCK BEI TANNFELS,",
                    "NEBELGRAT AUF DER WALDINSEL IM NORDWESTEN",
                    "ZU FUSS ODER MIT DEM AUTO DEN WEG HINAUF",
                    "SEILBAHN AUFS TANNHORN: CHF 10 PRO FAHRT",
                    "ERSTES MAL AUF DEM GIPFEL: CHF 400",
                    "GLEITSCHIRM: AM KREUZ STARTEN, MIT DEM BLICK LENKEN",
                    "SCHLITTELN: VOM TANNHORN DURCH ALLE TORE INS TAL"},
            {"POLIZEI UND HANDY",
                    "VERBRECHEN GEBEN STERNE (MAX. 5)",
                    "AUS DEM SUCHKREIS FLIEHEN (KARTE), BIS DIE",
                    "SUCHE ENDET, ODER SPRITZWERK (BIS 3 STERNE, CHF 500)",
                    "HANDY: AUTOS (KAUFEN, VERKAUFEN), BANK,",
                    "TAXI, ANWALT, NEUN SPIELE, ERFOLGE, CASINO",
                    "AUFTRÄGE: JOBS, TAGESZIELE, ÜBERFÄLLE MIT GPS",
                    "SCHATZSUCHE: HINWEISE ZU DEN 16 GELDKOFFERN",
                    "IMMOBILIEN: HÄUSER KAUFEN, MIETE 1X PRO TAG"},
    };

    private void btn(int id, String label, float x, float y, float w, float h, boolean arrows) {
        if (nb >= bx.length) return;
        bx[nb] = x; by[nb] = y; bw[nb] = w; bh[nb] = h; bl[nb] = label; bid[nb] = id; barrow[nb] = arrows; nb++;
    }

    private void layout(float W, float H) {
        nb = 0;
        float cx = W / 2;
        switch (screen) {
            case TITLE: {
                float h = H * 0.1f, g = H * 0.022f, w = H * 0.8f, y = H * 0.42f;
                btn(B_PLAY, "EINZELSPIELER", cx - w / 2, y, w, h, false);
                btn(B_SERVER, "MEHRSPIELER", cx - w / 2, y - h - g, w, h, false);
                btn(B_SETTINGS, "EINSTELLUNGEN", cx - w / 2, y - 2 * (h + g), w, h, false);
                btn(B_HELP, "HILFE", cx - w / 2, y - 3 * (h + g), w, h, false);
                break;
            }
            case SERVER: btn(B_BACK, "ZURÜCK", W * .04f, H * .9f, H * .3f, H * .08f, false); btn(B_STAND, standName(ch.blockcity.Worlds.mehrSlot()), W * .96f - H * .5f, H * .9f, H * .5f, H * .08f, false); break;
            case STAENDE: {
                float h = H * .11f, g = H * .03f, w = W * .44f, dw = W * .24f, gap = W * .02f, y = H * .6f, x = cx - (w + gap + dw) / 2;
                for (int i = ch.blockcity.Worlds.MEHR; i < ch.blockcity.Worlds.ALLE; i++) { float yy = y - (i - ch.blockcity.Worlds.MEHR) * (h + g); boolean da = ch.blockcity.Worlds.exists(i); btn(B_WORLD0 + i, (i == ch.blockcity.Worlds.mehrSlot() ? "> " : "") + standName(i) + (da ? "   CHF " + ch.blockcity.Worlds.money(i) : ": NEU"), x, yy, w, h, false); if (da) btn(B_DEL0 + i, delArm == i ? "WIRKLICH?" : "ZURÜCKSETZEN", x + w + gap, yy, dw, h, false); }
                btn(B_BACK, "ZURÜCK", cx - H * .3f, H * .06f, H * .6f, H * .1f, false); break;
            }
            case NEUERSTAND: {
                float h = H * .085f, g = H * .018f, w = H * .95f, y = H * .6f; btn(B_NEUM, "NEU ANFANGEN", cx - w / 2, y, w, h, false); int k = 1;
                for (int i = 0; i < ch.blockcity.Worlds.N; i++) if (ch.blockcity.Worlds.exists(i)) { btn(B_KOPIE0 + i, "KOPIE VON WELT " + (i + 1) + "   CHF " + ch.blockcity.Worlds.money(i), cx - w / 2, y - k * (h + g), w, h, false); k++; }
                btn(B_BACK, "ZURÜCK", cx - w / 2, H * .03f, w, h * .9f, false); break;
            }
            case WORLDS: {
                float h = H * 0.1f, g = H * 0.022f, w = W * 0.5f, dw = W * 0.16f, gap = W * 0.02f, y = H * 0.71f;
                float x = cx - (w + gap + dw) / 2;
                for (int i = 0; i < ch.blockcity.Worlds.N; i++) {
                    float yy = y - i * (h + g);
                    if (ch.blockcity.Worlds.exists(i)) {
                        String l = "WELT " + (i + 1) + "   CHF " + ch.blockcity.Worlds.money(i) + (ch.blockcity.Worlds.cheats(i) ? "   CHEATS" : "");
                        btn(B_WORLD0 + i, (i == ch.blockcity.Worlds.current ? "> " : "") + l, x, yy, w, h, false);
                        btn(B_DEL0 + i, delArm == i ? "SICHER?" : "LÖSCHEN", x + w + gap, yy, dw, h, false);
                    } else btn(B_WORLD0 + i, "WELT " + (i + 1) + ": NEUE WELT", x, yy, w, h, false);
                }
                btn(B_BACK, "ZURÜCK", cx - H * 0.3f, H * 0.06f, H * 0.6f, H * 0.1f, false);
                break;
            }
            case NEWWORLD: {
                float h = H * 0.11f, g = H * 0.03f, w = H * 0.9f, y = H * 0.55f;
                btn(B_CREATE, "ERSTELLEN: OHNE CHEATS", cx - w / 2, y, w, h, false);
                btn(B_CREATECHEAT, "ERSTELLEN: MIT CHEATS", cx - w / 2, y - h - g, w, h, false);
                btn(B_BACK, "ZURÜCK", cx - w / 2, y - 2 * (h + g), w, h, false);
                break;
            }
            case PAUSE: {
                float h = H * 0.088f, g = H * 0.016f, w = H * 0.8f, y = H * 0.73f;
                btn(B_RESUME, "WEITER", cx - w / 2, y, w, h, false);
                btn(B_SAVE, "SPEICHERN", cx - w / 2, y - 5 * (h + g), w, h, false); btn(B_FOTO, "FOTOMODUS", cx - w / 2, y - (h + g), w, h, false);
                btn(B_SETTINGS, "EINSTELLUNGEN", cx - w / 2, y - 2 * (h + g), w, h, false);
                btn(B_HELP, "HILFE", cx - w / 2, y - 3 * (h + g), w, h, false);
                btn(B_STATS, "STATISTIK", cx - w / 2, y - 4 * (h + g), w, h, false);
                btn(B_MAINMENU, "HAUPTMENÜ", cx - w / 2, y - 6 * (h + g), w, h, false);
                break;
            }
            case SETTINGS: {
                if (setDirty) buildSettingLabels();
                float h = H * 0.064f, g = H * 0.01f, colW = W * 0.44f, gap = W * 0.03f;
                float y0 = H * 0.82f - h;
                for (int n = 0; n < 17; n++) {
                    int i = SET_ORDNUNG[n], col = n < 9 ? 0 : 1, row = n % 9;
                    float x = col == 0 ? cx - gap / 2 - colW : cx + gap / 2;
                    btn(B_SET0 + i, setLabels[i], x, y0 - row * (h + g), colW, h, i == 0 || i == 2 || i == 4 || i == 11);
                }
                btn(B_BACK, "ZURÜCK", cx - colW / 2, y0 - 9 * (h + g), colW, h, false);
                break;
            }
            default: {
                float h = H * 0.11f, w = H * 0.6f;
                if (screen == HELP || screen == ACH) {
                    float w2 = W * 0.4f, gp = W * 0.03f;
                    btn(B_NEXT, "WEITER", cx + gp / 2, H * 0.06f, w2, h, false);
                    btn(B_BACK, "ZURÜCK", cx - gp / 2 - w2, H * 0.06f, w2, h, false);
                } else btn(B_BACK, "ZURÜCK", cx - w / 2, H * 0.06f, w, h, false);
            }
        }
    }

    @Override
    public void draw(GameWorld w, Hud hud) {
        if (screen == NONE) {
            if (touch.menuHandler == handler) touch.menuHandler = null;
            return;
        }
        touch.menuHandler = handler;
        hud.hideHud = true;
        anim += Math.min(Gdx.graphics.getDeltaTime(), 0.1f);
        float W = hud.W(), H = hud.H(), s = hud.scale;
        layout(W, H);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sh = hud.shapes;
        hud.begin();
        sh.begin(ShapeRenderer.ShapeType.Filled);
        sh.setColor(0f, 0f, 0f, screen == TITLE ? 0.3f : 0.62f);
        sh.rect(0, 0, W, H);
        if (screen == TITLE) {
            // Farbige Klötzchen unter dem Titel
            float cs = H * 0.045f, tx = W / 2 - 3 * cs * 1.3f, ty = H * 0.50f;
            float[][] cols = {{0.9f, 0.25f, 0.2f}, {0.95f, 0.7f, 0.15f}, {0.3f, 0.75f, 0.3f}, {0.25f, 0.55f, 0.95f}, {0.7f, 0.35f, 0.9f}, {0.95f, 0.95f, 0.95f}};
            for (int i = 0; i < 6; i++) {
                float bob = (float) Math.sin(anim * 3f + i) * cs * 0.12f;
                float x = tx + i * cs * 1.3f, y = ty + bob;
                sh.setColor(cols[i][0] * 0.6f, cols[i][1] * 0.6f, cols[i][2] * 0.6f, 1f); sh.rect(x, y, cs, cs);
                sh.setColor(cols[i][0], cols[i][1], cols[i][2], 1f); sh.rect(x, y + cs * 0.3f, cs, cs * 0.7f);
                sh.setColor(1f, 1f, 1f, 0.35f); sh.rect(x, y + cs * 0.82f, cs, cs * 0.18f);
            }
        } else if (screen == HELP || screen == STATS || screen == ACH) {
            sh.setColor(0.05f, 0.07f, 0.12f, 0.8f);
            sh.rect(W * 0.1f, H * 0.2f, W * 0.8f, H * 0.62f);
        }
        for (int i = 0; i < nb; i++) {
            boolean primary = bid[i] == B_PLAY || bid[i] == B_RESUME || bid[i] == B_CREATE || (screen == WORLDS && bid[i] == B_WORLD0 + ch.blockcity.Worlds.current && ch.blockcity.Worlds.exists(ch.blockcity.Worlds.current));
            float x = bx[i], y = by[i], bw_ = bw[i], bh_ = bh[i], e = 3 * s;
            sh.setColor(0f, 0f, 0f, 0.55f); sh.rect(x - e, y - e, bw_ + 2 * e, bh_ + 2 * e);
            if (primary) sh.setColor(0.2f, 0.55f, 0.25f, 1f); else sh.setColor(0.17f, 0.22f, 0.32f, 1f);
            sh.rect(x, y, bw_, bh_);
            if (primary) sh.setColor(0.35f, 0.8f, 0.4f, 1f); else sh.setColor(0.28f, 0.36f, 0.5f, 1f);
            sh.rect(x, y + bh_ * 0.62f, bw_, bh_ * 0.38f);
            if (barrow[i]) {
                float ay = y + bh_ / 2, ar = bh_ * 0.22f;
                sh.setColor(1, 1, 1, 0.9f);
                sh.triangle(x + ar * 0.6f, ay, x + ar * 1.6f, ay + ar, x + ar * 1.6f, ay - ar);
                sh.triangle(x + bw_ - ar * 0.6f, ay, x + bw_ - ar * 1.6f, ay + ar, x + bw_ - ar * 1.6f, ay - ar);
            }
        }
        sh.end();

        hud.batch.begin();
        float lh = hud.textHeight(0.9f);
        for (int i = 0; i < nb; i++) {
            float sz = screen == SETTINGS ? 0.75f : 1f;
            hud.drawText(bl[i], bx[i] + bw[i] / 2, by[i] + bh[i] / 2 + hud.textHeight(sz) / 2, sz, tc.set(1, 1, 1, 1), 1);
        }
        switch (screen) {
            case TITLE: {
                float px = PixelFont.px(s, 4.2f);
                float bob = (float) Math.sin(anim * 1.5f) * 4 * s;
                hud.drawText("BLOCK", W / 2, H * 0.97f + bob, 4.2f, tc.set(1f, 0.8f, 0.2f, 1), 1);
                hud.drawText("CITY " + ch.blockcity.GameWorld.VERSION, W / 2, H * 0.97f - hud.textHeight(4.2f) * 1.25f + bob, 4.2f, tc.set(0.35f, 0.75f, 1f, 1), 1);
                hud.drawText("OFFENE KLÖTZCHEN-STADT", W / 2, H * 0.63f, 0.8f, tc.set(0.85f, 0.85f, 0.85f, 1), 1);
                break;
            }
            case SERVER:
                hud.drawText("MEHRSPIELER", W / 2, H * 0.975f, 1.6f, tc.set(.4f, .8f, 1, 1), 1);
                server.render(gs.world, hud, W * .04f, H * .03f, W * .92f, H * .85f, 8 * s);
                break;
            case WORLDS: hud.drawText("EINZELSPIELER", W / 2, H * 0.97f, 1.9f, tc.set(1, .85f, .3f, 1), 1); hud.drawText("DEINE WELTEN. HIER BIST DU ALLEIN, NIEMAND KANN BEITRETEN", W / 2, H * .885f, .8f, tc.set(.85f, .88f, .95f, 1), 1); break;
            case STAENDE: hud.drawText("MEHRSPIELER: DEIN SPIELSTAND", W / 2, H * .95f, 1.7f, tc.set(.4f, .8f, 1, 1), 1); hud.drawText("GELD, HÄUSER UND AUTOS FÜR DIE STÄDTE DEINER FREUNDE", W / 2, H * .82f, .8f, tc.set(.85f, .88f, .95f, 1), 1); break;
            case NEUERSTAND: hud.drawText("MEHRSPIELER: " + standName(newSlot), W / 2, H * .95f, 1.7f, tc.set(.4f, .8f, 1, 1), 1); hud.drawText("WOMIT WILLST DU BEI DEINEN FREUNDEN STARTEN?", W / 2, H * .84f, .9f, tc.set(1, 1, 1, 1), 1); hud.drawText("EINE KOPIE NIMMT ALLES MIT. DANACH LAUFEN BEIDE GETRENNT WEITER", W / 2, H * .78f, .75f, tc.set(.8f, .85f, .95f, 1), 1); break;
            case NEWWORLD:
                hud.drawText("NEUE WELT " + (newSlot + 1), W / 2, H * 0.92f, 2f, tc.set(1, 0.85f, 0.3f, 1), 1);
                hud.drawText("DU STARTEST IN DEINEM ERSTEN HAUS MIT EINER GARAGE", W / 2, H * 0.78f, 0.9f, tc.set(0.9f, 0.9f, 0.9f, 1), 1);
                hud.drawText("OHNE CHEATS: KEINE CHEAT-APP UND KEINE CODES. DAS LÄSST SICH SPÄTER NICHT ÄNDERN", W / 2, H * 0.72f, 0.9f, tc.set(0.75f, 0.8f, 0.9f, 1), 1);
                break;
            case PAUSE:
                hud.drawText("PAUSE", W / 2, H * 0.97f, 2f, tc.set(1, 1, 1, 1), 1); hud.drawText(ch.blockcity.Worlds.titel(ch.blockcity.Worlds.current), W / 2, H * .87f, .8f, ch.blockcity.Worlds.istMehr() ? tc.set(.4f, .8f, 1, 1) : tc.set(1, .85f, .3f, 1), 1);
                hud.drawText(ch.blockcity.activities.SpeichernApp.status(gs.world) + (Settings.autosave ? ". AUTOSPEICHERN IST AN" : ". SPEICHERN: HANDY, APP SPEICHERN"), W / 2, H * 0.03f + hud.textHeight(0.7f), 0.7f, tc.set(1f, 0.85f, 0.4f, 1), 1);
                break;
            case SETTINGS: hud.drawText("EINSTELLUNGEN", W / 2, H * 0.95f, 1.8f, tc.set(1, 1, 1, 1), 1); break;
            case HELP: {
                String[] pg = HELP_PAGES[helpPage];
                hud.drawText("HILFE " + (helpPage + 1) + "/" + HELP_PAGES.length + ": " + pg[0], W / 2, H * 0.95f, 1.3f, tc.set(1, 0.85f, 0.3f, 1), 1);
                float y = H * 0.82f;
                for (int i = 1; i < pg.length; i++) { hud.drawText(pg[i], W * 0.11f, y, 1.2f, tc.set(0.95f, 0.95f, 0.95f, 1), 0); y -= hud.textHeight(1.2f) * 1.7f; }
                break;
            }
            case ACH: {
                Achievements ac = Achievements.get(gs.world);
                if (ac == null) break;
                hud.drawText("ERFOLGE " + ac.unlockedCount() + "/" + Achievements.N, W / 2, H * 0.95f, 1.5f, tc.set(1, 0.85f, 0.3f, 1), 1);
                float y = H * 0.79f, rowH = H * 0.105f;
                for (int i = achPage * ACH_PER; i < Math.min(Achievements.N, (achPage + 1) * ACH_PER); i++) {
                    boolean u = ac.unlocked(i);
                    hud.drawText((u ? "X " : "- ") + ac.name(i), W * 0.12f, y, 1.0f, u ? tc.set(0.45f, 1f, 0.5f, 1) : tc.set(0.7f, 0.7f, 0.75f, 1), 0);
                    hud.drawText(ac.desc(i), W * 0.12f + hud.textWidth("X ", 1.0f), y - hud.textHeight(1.0f) * 1.5f, 0.75f, tc.set(0.75f, 0.8f, 0.9f, 1), 0);
                    y -= rowH;
                }
                break;
            }
            case STATS: {
                hud.drawText("STATISTIK", W / 2, H * 0.95f, 1.8f, tc.set(1, 1, 1, 1), 1);
                float y = H * 0.75f;
                for (String l : statLines) { hud.drawText(l, W * 0.16f, y, 1.1f, tc.set(0.5f, 1f, 0.55f, 1), 0); y -= lh * 2.4f; }
                break;
            }
            default: break;
        }
        hud.batch.end();
    }
}
