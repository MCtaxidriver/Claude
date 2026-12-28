package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.AuftraegeApp;
import ch.blockcity.activities.PhoneApp;
import ch.blockcity.activities.PhoneHud;
import ch.blockcity.activities.spiele.Selbstspieler;
import ch.blockcity.activities.spiele.Spiel;
import ch.blockcity.activities.spiele.SpieleApp;
import ch.blockcity.input.TouchControls;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;

/**
 * Szenario "handy": Ich bediene das Handy nur mit echten Berührungen in Bildschirmpunkten.
 * BLOCKCITY_SCN_ARG 0 bis 8 spielt ein Handyspiel von Anfang bis Ende, 20 prüft die App AUFTRÄGE, 30 öffnet der Reihe nach jede App, 31 die Unterseiten von AUTOS, IMMOBILIEN und CASINO.
 * Fotos schreibt der Desktop-Starter, sobald blockcity.foto gesetzt ist.
 */
final class HandyScenario {
    private HandyScenario() {}

    private static final float[] xy = new float[2];
    private static int schritt, haltend = -1, fehler;
    private static float zeit, haltX, haltY, spielzeit;
    private static Selbstspieler hand;
    private static TouchControls touch;

    private static void foto(String was) { System.setProperty("blockcity.foto", was); }
    private static void pruef(String was, boolean gut) { if (!gut) fehler++; System.out.println("[HANDY] " + (gut ? "gut: " : "FEHLER: ") + was); }
    private static void weiter() { schritt++; zeit = 0; }

    private static int my(float y) { return Math.round(Gdx.graphics.getHeight() - y); }
    private static void ab(float x, float y) { Gdx.input.getInputProcessor().touchDown(Math.round(x), my(y), 0, 0); }
    private static void hin(float x, float y) { Gdx.input.getInputProcessor().touchDragged(Math.round(x), my(y), 0); }
    private static void auf(float x, float y) { Gdx.input.getInputProcessor().touchUp(Math.round(x), my(y), 0, 0); }
    /** Tippt und hebt den Finger im nächsten Bild wieder. */
    private static void tipp() { haltX = xy[0]; haltY = xy[1]; haltend = 1; ab(haltX, haltY); }
    private static boolean tippHandy(String was) { boolean da = PhoneHud.debugOrt(was, xy); if (da) tipp(); return da; }
    private static boolean tippApp(PhoneApp a, int id) { boolean da = a.debugOrt(id, xy); if (da) tipp(); return da; }

    static void lauf(GameWorld w, int arg) {
        float dt = Math.min(0.05f, Gdx.graphics.getDeltaTime());
        zeit += dt;
        if (haltend >= 0) { if (haltend-- == 0) auf(haltX, haltY); return; }
        if (touch == null) for (InputProcessor p : ((InputMultiplexer) Gdx.input.getInputProcessor()).getProcessors()) if (p instanceof TouchControls t) touch = t;
        if (schritt == 0) {
            if (zeit < 1f) return;
            TouchControls.TouchButton b = touch.get("phone");
            xy[0] = b.x; xy[1] = b.y; tipp(); weiter();
            return;
        }
        if (schritt == 1) { if (zeit < 0.4f) return; pruef("Handy offen", PhoneHud.debugOffen()); foto("home"); weiter(); return; }
        if (arg == 30) rundgang(); else if (arg == 31) garage(w); else if (arg == 22) startknoepfe(w); else if (arg >= 20) auftraege(w); else spiel(w, (SpieleApp) PhoneHud.debugNach("SPIELE"), arg);
        if (zeit > 60) { pruef("Schritt " + schritt + " dauert zu lange", false); ende(); }
    }

    private static void ende() {
        System.out.println("[HANDY] fertig, Fehler: " + fehler);
        System.setProperty("blockcity.fertig", "1");
        schritt = 1000; zeit = -1e6f;
    }

    private static void spiel(GameWorld w, SpieleApp app, int nr) {
        Spiel s = app.debugSpiel(nr);
        switch (schritt) {
            case 2 -> { pruef("SPIELE steht auf der Startseite", tippHandy("SPIELE")); weiter(); }
            case 3 -> { if (zeit > 0.3f) { foto("liste"); weiter(); } }
            case 4 -> { if (zeit > 0.2f) { pruef("Kachel " + s.titel(), tippApp(app, SpieleApp.debugId(nr))); weiter(); } }
            case 5 -> { if (zeit > 0.3f) { pruef("Startbild", app.debugAktiv() == nr && s.zustand == Spiel.START); foto("start"); weiter(); } }
            case 6 -> { if (zeit > 0.2f) {
                pruef("START", tippApp(app, SpieleApp.D_NEU));
                hand = new Selbstspieler(s, new Selbstspieler.Hand() {
                    @Override public void runter(float x, float y) { app.debugPunkt(x, y, xy); ab(xy[0], xy[1]); }
                    @Override public void zieh(float x, float y) { app.debugPunkt(x, y, xy); hin(xy[0], xy[1]); }
                    @Override public void los(float x, float y) { app.debugPunkt(x, y, xy); auf(xy[0], xy[1]); }
                });
                spielzeit = 0; weiter();
            } }
            case 7 -> { if (spiele(s, dt(), 7f)) { foto("mitte"); weiter(); } }
            case 8 -> { if (s.zustand == Spiel.ENDE) { schritt = 12; return; } pruef("PAUSE", tippApp(app, SpieleApp.D_PAUSE)); weiter(); }
            case 9 -> { if (zeit > 0.3f) { pruef("steht", s.zustand == Spiel.PAUSE); foto("pause"); weiter(); } }
            case 10 -> { if (zeit > 0.2f) { pruef("WEITER", tippApp(app, SpieleApp.D_WEITER)); weiter(); } }
            case 11 -> { if (spiele(s, dt(), 18f)) { pruef("läuft oder fertig", s.zustand != Spiel.PAUSE); foto("spaet"); hand.verlieren = true; weiter(); } }
            case 12 -> { if (s.zustand == Spiel.ENDE) weiter(); else hand.zug(dt()); }
            case 13 -> { if (zeit > 1.4f) { pruef("Rekord stimmt, Punkte " + s.punkte + " Rekord " + s.rekord, s.rekord >= s.punkte); foto("ende"); weiter(); } }
            case 14 -> { if (zeit > 0.2f) { pruef("NOCHMAL", tippApp(app, SpieleApp.D_NEU)); weiter(); } }
            case 15 -> { if (zeit > 0.3f) { pruef("neue Runde", s.zustand == Spiel.LAUF && s.punkte <= 5); pruef("Handy zu", tippHandy("X")); weiter(); } }
            case 16 -> { if (zeit > 0.3f) { pruef("Spiel hält an, wenn das Handy zugeht", !PhoneHud.debugOffen() && s.zustand == Spiel.PAUSE && !w.paused); ende(); } }
            default -> { }
        }
    }
    private static float dt() { return Math.min(0.05f, Gdx.graphics.getDeltaTime()); }
    private static boolean spiele(Spiel s, float dt, float bis) {
        spielzeit += dt;
        if (s.zustand == Spiel.LAUF) hand.zug(dt);
        return s.zustand == Spiel.ENDE || spielzeit >= bis;
    }

    /** Jede Kachel, jeder Reiter und alles unter MEHR, der Reihe nach angetippt. */
    private static final String[] ALLE = {"MISSIONEN", "TYRANNEN", "AUFTRÄGE", "ZURÜCK", "GESCHÄFTE", "FIRMA", "BAUERNHÖFE", "RESTAURANT", "SCHWARZMARKT", "ZURÜCK", "FREIZEIT", "ABENTEUER", "ADRESSEN", "SPIELE", "FUSSBALL", "ANLÄSSE", "HAUSTIER", "ZURÜCK", "KAUFEN", "FLUGZEUGE", "IMMOBILIEN", "WAFFEN", "ZURÜCK", "FREUNDE", "GESTEN", "ZURÜCK", "BANK", "BATZEN", "BÖRSE", "ZURÜCK", "KAMERA", "ZURÜCK", "SPEICHERN", "ZURÜCK",
            "MEHR", "STATISTIK", "ZURÜCK", "SCHATZSUCHE", "ZURÜCK", "WETTER", "ZURÜCK", "ANWALT", "ZURÜCK", "TASTATUR", "ZURÜCK", "CHEATS", "ZURÜCK"};
    private static int app;
    /** Name der App, dann die Kennungen, die ich der Reihe nach antippe. -1 ist ZURÜCK in der Kopfzeile. */
    private static final Object[][] UNTEN = {{"AUTOS", 100, 7, -1, -1, 3}, {"CASINO", 1, 60, 2, 60, 3, 60, 4}};
    private static int tief, gang;
    private static void garage(GameWorld w) {
        if (zeit < 0.35f) return;
        zeit = 0;
        if (schritt == 2) {
            if (app >= UNTEN.length) { ende(); return; }
            if (UNTEN[app][0].equals("CASINO")) { if (gang < 2) { pruef("Weg " + gang, tippHandy(gang == 0 ? "FREIZEIT" : "SPIELE")); gang++; return; } pruef("CASINO", tippApp(PhoneHud.debugNach("SPIELE"), SpieleApp.D_CASINO)); tief = 1; schritt = 3; return; }
            if (app == 0) ch.blockcity.home.HomeSystem.get(w).addCar("sedan", 0x3060c0ff, null);
            pruef((String) UNTEN[app][0], tippHandy(UNTEN[app][0].equals("AUTOS") ? "KAUFEN" : (String) UNTEN[app][0])); tief = 1; schritt = 3; return;
        }
        if (schritt == 3) { foto("tief" + app + (tief - 1)); schritt = 4; return; }
        if (tief >= UNTEN[app].length) {
            for (int i = 0; i < 4 && !PhoneHud.debugOrt("SPIELE", xy); i++) { if (PhoneHud.debugOrt("ZURÜCK", xy)) { tipp(); return; } }
            app++; schritt = 2; return;
        }
        int id = (Integer) UNTEN[app][tief++];
        if (id < 0) pruef("ZURÜCK", tippHandy("ZURÜCK")); else pruef("Knopf " + id, tippApp(PhoneHud.debugNach(UNTEN[app][0].equals("HÄUSER") ? "IMMOBILIEN" : (String) UNTEN[app][0]), id));
        schritt = 3;
    }

    private static void rundgang() {
        if (zeit < 0.35f) return;
        zeit = 0;
        switch (schritt) {
            case 2 -> { if (app >= ALLE.length) { ende(); return; } pruef(ALLE[app], tippHandy(ALLE[app])); schritt = 3; }
            default -> { foto("app" + (char) ('a' + app / 26) + (char) ('a' + app % 26)); app++; schritt = 2; }
        }
    }

    private static final String[] WAGEN = {null, "sedan", "taxi", "ambulance", "van"};
    private static int wagen, zeile;
    private static String gestartet;
    /** Jeden Startknopf unter AKTIVITÄTEN einmal drücken: zu Fuss, im Auto, im Taxi, in der Ambulanz und im Lieferwagen. */
    private static void startknoepfe(GameWorld w) {
        AuftraegeApp a = (AuftraegeApp) PhoneHud.debugNach("AKTIVITÄTEN");
        var ms = ch.blockcity.missions.MissionSystem.get(w); var mg = ch.blockcity.minigames.Minigames.get(w);
        switch (schritt) {
            case 2 -> { // einsteigen
                if (PhoneHud.debugOffen()) tippHandy("X");
                if (w.player.vehicle != null) { w.player.vehicle.removed = true; w.player.exitVehicle(w); }
                if (WAGEN[wagen] != null) { var v = ch.blockcity.vehicles.VehicleFactory.create(w, WAGEN[wagen], w.player.pos.x + 3, w.player.pos.z, 0); w.player.enterVehicle(w, v); }
                zeile = 0; schritt = 3; zeit = 0;
            }
            case 3 -> { if (zeit < 0.3f) return;
                PhoneHud.openApp("AKTIVITÄTEN"); a.debugReiter(AuftraegeApp.D_AKTIV);
                while (zeile < a.debugZeilen() && !a.debugStartbar(zeile)) zeile++;
                if (zeile >= a.debugZeilen()) { if (++wagen >= WAGEN.length) ende(); else schritt = 2; return; }
                gestartet = (WAGEN[wagen] == null ? "zu Fuss" : WAGEN[wagen]) + ": " + a.debugTitel(zeile);
                a.debugStart(zeile); schritt = 4; zeit = 0;
            }
            case 4 -> { if (zeit < 0.7f) return;
                pruef(gestartet + " läuft" + (ms.active != null ? " als Auftrag " + ms.active.getClass().getSimpleName() : ""), ms.active != null || mg.isBusy());
                if (ms.active != null) ms.cancelActive();
                if (mg.isBusy()) { var b = touch.get("zombieEnd"); if (b.visible) { xy[0] = b.x; xy[1] = b.y; tipp(); } }
                schritt = 5; zeit = 0;
            }
            case 5 -> { if (zeit < 0.7f) return;
                pruef(gestartet + " beendet", ms.active == null && !mg.isBusy());
                zeile++; schritt = 3; zeit = 0;
            }
            default -> { }
        }
    }

    private static void auftraege(GameWorld w) {
        AuftraegeApp a = (AuftraegeApp) PhoneHud.debugNach("AUFTRÄGE");
        float W = Gdx.graphics.getWidth(), H = Gdx.graphics.getHeight();
        switch (schritt) {
            case 2 -> { if (zeit > .3f) { zeit = 0; if (tippHandy("AUFTRÄGE")) weiter(); else pruef("AUFGABEN steht auf der Startseite", tippHandy("AUFGABEN")); } }
            case 3 -> { if (zeit > 0.4f) { tippApp(a, AuftraegeApp.D_REITER + 4); foto("alles"); weiter(); } }
            case 4 -> { ab(W * 0.4f, H * 0.25f); weiter(); }
            case 5 -> { hin(W * 0.4f, H * (0.25f + Math.min(1, zeit * 2) * 0.45f)); if (zeit > 0.6f) { auf(W * 0.4f, H * 0.7f); weiter(); } }
            case 6 -> { if (zeit > 0.2f) { pruef("Liste rollt", a.debugRolle() > H * 0.2f); foto("gerollt"); weiter(); } }
            case 7, 9, 11, 13 -> { if (zeit > 0.2f) { pruef("Reiter", tippApp(a, AuftraegeApp.D_REITER + new int[]{3, 1, 3, 4}[(schritt - 7) / 2])); weiter(); } }
            case 8, 10, 12, 14 -> { if (zeit > 0.3f) { pruef("Zeilen " + a.debugZeilen(), a.debugZeilen() > 0); foto("reiter" + (schritt - 6) / 2); weiter(); } }
            case 15 -> { if (zeit > 0.2f) { pruef("GPS zu " + a.debugTitel(0), tippApp(a, AuftraegeApp.D_GPS)); weiter(); } }
            case 16 -> { if (zeit > 0.5f) { pruef("Route gesetzt, Handy zu", !PhoneHud.debugOffen() && ch.blockcity.nav.Navigator.get(w).hasWp); foto("gps"); weiter(); } }
            case 17 -> { if (zeit > 0.3f) { TouchControls.TouchButton b = touch.get("phone"); xy[0] = b.x; xy[1] = b.y; tipp(); weiter(); } }
            case 18 -> { if (zeit > 0.3f) { zeit = 0; if (tippHandy("AUFTRÄGE")) weiter(); else tippHandy("AUFGABEN"); } }
            case 19 -> { if (zeit > 0.3f) { tippApp(a, AuftraegeApp.D_REITER + 1); weiter(); } }
            case 20 -> { if (zeit > 0.3f) { pruef("ANNEHMEN " + a.debugTitel(0), tippApp(a, AuftraegeApp.D_START)); weiter(); } }
            case 21 -> { if (zeit > 0.8f) { pruef("Auftrag läuft", ch.blockcity.missions.MissionSystem.get(w).active != null); foto("laeuft"); weiter(); } }
            case 22 -> { if (zeit > 0.3f) { TouchControls.TouchButton b = touch.get("phone"); xy[0] = b.x; xy[1] = b.y; tipp(); weiter(); } }
            case 23 -> { if (zeit > 0.3f) { zeit = 0; if (tippHandy("AUFTRÄGE")) weiter(); else tippHandy("AUFGABEN"); } }
            case 24 -> { if (zeit > 0.3f) { foto("abbrechen"); weiter(); } }
            case 25 -> { if (zeit > 0.2f) { pruef("ABBRECHEN", tippApp(a, AuftraegeApp.D_ABBRUCH)); weiter(); } }
            case 26 -> { if (zeit > 0.3f) { pruef("Auftrag weg", ch.blockcity.missions.MissionSystem.get(w).active == null); foto("danach"); weiter(); } }
            case 27 -> { if (zeit > 0.2f) { tippHandy("ZURÜCK"); weiter(); } }
            case 28 -> { if (zeit > 0.3f) { pruef("wieder Startseite", tippHandy("AUFGABEN")); ende(); } }
            default -> { }
        }
    }
}
