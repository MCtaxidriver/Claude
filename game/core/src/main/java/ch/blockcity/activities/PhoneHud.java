package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.GameScreen;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Player;
import ch.blockcity.input.TouchControls;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Handy-Overlay: Startseite mit allen Apps, Tastatur mit Kurzwahl, Taxi, Anwalt und Statistik. Zeichnet auch Ereignis-Anzeigen. */
public class PhoneHud implements Hud.Overlay {
    private static final int HOME = 0, KEYPAD = 1, STATS = 3, TAXI = 5, LAWYER = 6, CHEATS = 8;
    private static final int B_TAXI = 24, B_LAWYER = 25, B_CHEATS = 30, B_CH0 = 31, B_ERFOLGE = 40, B_DOTAXI = 27, B_DOLAWYER = 28, B_KURZ0 = 60;
    public static final int TAXI_PER_100M = 2, LAWYER_PER_STAR = 500;
    private float fade; private boolean fadeTp; private float fadeX, fadeZ;
    private static final int B_CLEAR = 10, B_CALL = 11, B_BACK = 12, B_CLOSE = 13, B_KEYPAD = 20, B_STATS = 22;
    /** Kurzwahl neben der Tastatur: Nummer und was passiert. */
    private static final String[][] KURZWAHL = {
            {"1337", "GELD +10'000"}, {"4711", "ALLE WAFFEN"}, {"0800", "FAHNDUNG LÖSCHEN"}, {"8888", "SUPERCAR"},
            {"7007", "HELIKOPTER"}, {"5150", "VOLLE GESUNDHEIT"}, {"1969", "MONDGRAVITATION"}, {"2400", "UHRZEIT +6 H"}};
    /** Reihenfolge der Startseite. Apps, die hier fehlen, hänge ich hinten an. */
    /** Die Startseite: links eine Idee, rechts sechs grosse Kacheln und vier kleine, jede heisst so, wie sie funktioniert. Wo mehrere Apps zusammengehören, stehen sie oben als Reiter. KARTE öffnet die grosse Karte. */
    private static final String[][] GRUPPE = {{"KARTE", "WEGE, ÖV, TAXI"}, {"MISSIONEN", "GESCHICHTE UND JOBS", "AUFGABEN", "TYRANNEN", "AUFTRÄGE"}, {"GESCHÄFTE", "VERDIENEN VON SELBST", "GESCHÄFTE", "FIRMA", "BAUERNHÖFE", "RESTAURANT", "SCHWARZMARKT"}, {"FREIZEIT", "ABENTEUER, SPIELE, FESTE", "ABENTEUER", "AKTIVITÄTEN", "ADRESSEN", "SPIELE", "FUSSBALL", "ANLÄSSE", "HAUSTIER"},
            {"KAUFEN", "AUTOS, HÄUSER, WAFFEN", "AUTOS", "FLUGZEUGE", "IMMOBILIEN", "WAFFEN"}, {"FREUNDE", "ZUSAMMEN SPIELEN", "MEHRSPIELER", "FREUNDE", "GESTEN"}, {"BANK", "KONTO, KREDIT, AKTIEN", "BANK", "BATZEN", "BÖRSE"}, {"KAMERA", "FOTO UND SELFIE", "KAMERA"}, {"SPEICHERN", "SPIELSTAND", "SPEICHERN"}, {"MEHR", "ERFOLGE, WETTER, CODES"}};
    private static final int[] GRUPPE_FARBE = {0x2a7a4a, 0xc06a1c, 0x2f62a8, 0x8a3a8c, 0xa8542a, 0x2a86b0, 0x1f7a4c, 0x4a4a8a, 0x3a6a9a, 0x4a5568}; private static final int B_GRUPPE0 = 330, B_REITER0 = 350, MEHR = 40; private int gruppe = -1; private String eltern;
    /** Wie ein Reiter heisst, wenn der App Name nicht passt. */
    private static String reiter(String n) { return switch (n) { case "BATZEN" -> "SENDEN"; case "AUFGABEN" -> "GESCHICHTE, JOBS"; case "GESCHÄFTE" -> "ÜBERSICHT"; case "ADRESSEN" -> "EXKLUSIV"; case "BAUERNHÖFE" -> "HÖFE"; case "AKTIVITÄTEN" -> "SPORT"; case "IMMOBILIEN" -> "HÄUSER"; default -> n; }; }
    /** Reihenfolge unter MEHR. */
    private static final String[] ORDNUNG = {"ERFOLGE", "STATISTIK", "SCHATZSUCHE", "WETTER", "ANWALT", "TASTATUR", "CHEATS"};
    private static final String[] SEITEN = {"ERFOLGE", "ANWALT", "TASTATUR", "STATISTIK", "CHEATS"};
    private static final int[] SEITEN_ID = {B_ERFOLGE, B_LAWYER, B_KEYPAD, B_STATS, B_CHEATS};
    private static final Color WHITE = new Color(1, 1, 1, 1), GREEN = new Color(0.4f, 1f, 0.5f, 1),
            GOLD = new Color(1f, 0.85f, 0.25f, 1), GRAY = new Color(0.75f, 0.78f, 0.85f, 1),
            RED = new Color(1f, 0.45f, 0.4f, 1);

    private static final int APP0 = 50, B_APP0 = 400, B_PREVPAGE = 390, B_NEXTPAGE = 391;
    private int homePage;
    private final CameraApp camera = new CameraApp();
    private final Casino casino = new Casino();
    private final GarageApp garageApp = new GarageApp();
    private final AuftraegeApp auftraege = new AuftraegeApp(false);
    private final ch.blockcity.activities.spiele.SpieleApp spiele = new ch.blockcity.activities.spiele.SpieleApp();
    private final PhoneApp[] apps = {new SpeichernApp(), garageApp, new WaffenApp(), new BankApp(), new ch.blockcity.firma.FirmaApp(), new ch.blockcity.agent.AgentApp(), new ch.blockcity.agent.EinsatzApp(), new ch.blockcity.agent.TyrannenApp(), new GeschaefteApp(), new AdressenApp(), new ch.blockcity.spass.AbenteuerApp(), new ch.blockcity.betrieb.SchwarzApp(), new AufgabenApp(), new ch.blockcity.anlass.AnlaesseApp(), new ch.blockcity.fussball.FussballApp(), new ch.blockcity.betrieb.RestaurantApp(), new ch.blockcity.betrieb.HofApp(), new ch.blockcity.tier.TierApp(false), new ch.blockcity.tier.TierApp(true), new WeatherApp(), camera, casino, new FlugApp(), new TreasureApp(), new ImmobilienApp(), auftraege, new AuftraegeApp(true), spiele, new StoryApp(), new ch.blockcity.netz.FreundeApp(), new ch.blockcity.netz.ServerApp(), new BoersenApp(), new BatzenApp()};
    private final TouchControls touch;
    private final Activities act;
    private boolean open, wasHeld;
    private int screen = HOME;
    private final StringBuilder input = new StringBuilder(8);
    private String msg = "";
    private float msgTime;
    private final StringBuilder sb = new StringBuilder(48);
    private final float[] bx = new float[40], by = new float[40], bw = new float[40], bh = new float[40];
    private final int[] bid = new int[40];
    private int nb;
    private float px, py, pw, ph;
    private GameWorld world;
    private final TouchControls.MenuTouchHandler handler = new TouchControls.MenuTouchHandler() {
        @Override public boolean touchDown(float x, float y) { return onTouch(x, y, 0); }
        @Override public boolean touchDown(float x, float y, int f) { return onTouch(x, y, f); }
        @Override public void drag(float x, float y, int f) { if (open && screen >= APP0) apps[screen - APP0].drag(x, y, f); }
        @Override public void up(float x, float y, int f) { if (open && screen >= APP0) apps[screen - APP0].up(x, y, f); }
    };

    private final String[] startName;
    private final int[] startId; private int mehr;

    private PhoneHud(TouchControls t, Activities a) {
        touch = t; act = a;
        int n = 0;
        startName = new String[SEITEN.length + apps.length]; startId = new int[startName.length];
        for (String o : ORDNUNG) n = einreihen(o, n);
        mehr = n;
        for (PhoneApp pa : apps) pa.closePhone = () -> setOpen(false);
    }

    private int einreihen(String name, int n) {
        for (int i = 0; i < SEITEN.length; i++) if (SEITEN[i].equals(name)) { startName[n] = name; startId[n++] = SEITEN_ID[i]; return n; }
        for (int i = 0; i < apps.length; i++) if (apps[i].title().equals(name)) { startName[n] = name; startId[n++] = B_APP0 + i; return n; }
        return n;
    }

    public static void install(GameScreen s) {
        Activities a = Activities.get(s.world);
        if (a == null) return;
        a.hud = s.hud;
        TouchControls.TouchButton b = s.touch.addButton("phone", "", 0.045f, 0.43f, 0.06f, TouchControls.ALWAYS);
        b.hw = 0.042f; b.hh = 0.075f; b.icon = TouchControls.ICON_PHONE;
        PhoneHud h = new PhoneHud(s.touch, a);
        h.world = s.world;
        Cheats.load(); Cheats.world = s.world;
        s.hud.overlays.add(h);
        last = h;
        String dbg = System.getenv("BLOCKCITY_PHONE"); // nur Desktop-Debug: Handy-Seite oeffnen (0-3)
        if (dbg != null) { try { h.setOpen(true); h.screen = Integer.parseInt(dbg); } catch (RuntimeException ignored) { } }
        String dapp = System.getenv("BLOCKCITY_APP"); // nur Desktop-Debug: App nach Titel öffnen
        if (dapp != null) for (int i = 0; i < h.apps.length; i++) if (h.apps[i].title().equals(dapp)) { h.setOpen(true); h.press(B_APP0 + i); }
    }

    static PhoneHud last;
    /** Debug: Code eintippen und anrufen. */
    public static void debugCode(String code) {
        if (last == null) return;
        last.input.setLength(0); last.input.append(code); last.call();
    }

    public static void debugToggle(int k) { if (last != null) last.cheat(k); }
    public static void debugCheats() { if (last != null) { last.setOpen(true); last.screen = CHEATS; } }

    public static void debugScreen(int sc) { if (last != null) last.screen = sc; }

    /** Ich öffne die App über ihren Platz im Handy. */
    public static void debugApp(int i) { if (last != null && i >= 0 && i < last.apps.length) { last.setOpen(true); last.press(B_APP0 + i); } }
    /** Debug: Seite der Startseite. */
    public static int debugAppCount() { return last == null ? 0 : last.apps.length; }
    public static void debugClose() { if (last != null) last.setOpen(false); }
    public static void debugHomePage(int p) { if (last != null) { last.setOpen(true); last.homePage = p; } }
    public static MissionenApp debugMissions() { if (last == null) return null; return last.auftraege.boerse; }
    public static void debugKatalog() { debugApp(1); last.garageApp.zumKatalog(); }
    public static void debugRoute(boolean auto) {
        if (auto) last.garageApp.shop.ersteRoute();
        else ((WaffenApp)last.apps[2]).ersteRoute();
    }

    /** Öffnet Viererreihe gegen einen Mitspieler. */
    public static void spieleVierer() { if (last != null) { last.setOpen(true); last.oeffne(last.spiele); last.spiele.vierer(); } }
    /** Öffnet die App AUFTRÄGE (Taste M). */
    public static void openAuftraege() { if (last != null) { last.setOpen(true); last.oeffne(last.auftraege); } }
    /** Öffnet eine App nach ihrem Titel, auch aus einer anderen App heraus. */
    public static void openApp(String titel) { debugOeffne(titel); }
    public static void debugOeffne(String titel) { PhoneApp a = debugNach(titel); if (a != null) { last.setOpen(true); last.oeffne(a); } }
    /** Debug: App nach Titel. */
    public static PhoneApp debugNach(String titel) { if (last != null) for (PhoneApp a : last.apps) if (a.title().equals(titel)) return a; return null; }
    public static void debugStart(int seite) { if (last != null) { last.setOpen(seite >= 0); last.screen = HOME; last.homePage = Math.max(0, seite); } }
    public static boolean istOffen() { return last != null && last.open; }
    public static boolean debugOffen() { return last != null && last.open; }
    /** Debug: Mitte eines Symbols auf der Startseite oder des Zurück-Knopfs ("ZURÜCK"). */
    public static boolean debugKnopf(int id, float[] xy) { return last != null && last.open && last.screen >= APP0 && last.apps[last.screen - APP0].debugOrt(id, xy); }
    public static boolean debugOrt(String name, float[] xy) {
        if (last == null || !last.open) return false;
        int id = name.equals("ZURÜCK") ? B_BACK : name.equals("X") ? B_CLOSE : -1;
        for (int i = 0; i < last.mehr; i++) if (name.equals(last.startName[i])) id = last.startId[i];
        if (last.screen == HOME) for (int i = 0; i < GRUPPE.length; i++) if (GRUPPE[i][0].equals(name)) id = B_GRUPPE0 + i;
        if (last.screen >= APP0 && last.gruppe > 0) for (int i = 2; i < GRUPPE[last.gruppe].length; i++) if (GRUPPE[last.gruppe][i].equals(name)) id = B_REITER0 + i - 2;
        for (int i = 0; i < last.nb; i++) if (last.bid[i] == id) { xy[0] = last.bx[i] + last.bw[i] / 2; xy[1] = last.by[i] + last.bh[i] / 2; return true; }
        return false;
    }
    private void oeffne(PhoneApp a) { for (int i = 0; i < apps.length; i++) if (apps[i] == a) press(B_APP0 + i); }

    /** Öffnet direkt die Casino-App (Casino-Gebäude in der Stadt). */
    public static void openCasino() {
        if (last == null) return;
        last.setOpen(true);
        for (int i = 0; i < last.apps.length; i++) if (last.apps[i] == last.casino) {
            last.press(B_APP0 + i);
            last.casino.imGebaeude();
            return;
        }
    }

    public static void debugCasino(int a) {
        if (last == null) return;
        if (a == 9) openCasino();
        else debugApp(6);
        last.casino.debugSetup(last.world, a);
    }

    public static void debugHands(int n) { if (last != null) last.casino.debugHands(last.world, n); }

    public static void debugDruecke(String app, int id) { PhoneApp a = debugNach(app); if (a != null) a.press(id); }
    public static void debugOpen() { if (last != null) last.setOpen(true); }
    /** Debug: Seite oeffnen (5 Taxi, 6 Anwalt). */
    public static void debugPage(int p) { if (last != null) { last.setOpen(true); last.screen = p; } }
    /** Debug: Aktion der aktuellen Seite ausloesen (Taxi fahren, Anwalt bezahlen). */
    public static void debugDo() {
        if (last == null) return;
        if (last.screen == TAXI) last.doTaxi(); else if (last.screen == LAWYER) last.doLawyer();
    }

    private void setOpen(boolean o) {
        if (open && screen >= APP0) apps[screen - APP0].onClose();
        if (open != o) ch.blockcity.audio.AudioSystem.play(world, o ? "handy_auf" : "handy_zu", 0.8f);
        open = o;
        world.paused = o && !ch.blockcity.verkehr.Netzplan.get(world).unterwegs();
        if (o) { ideen = null; idee = 0; screen = HOME; gruppe = -1; eltern = null; input.setLength(0); msg = ""; touch.menuHandler = handler; }
        else if (touch.menuHandler == handler) touch.menuHandler = null;
    }

    private void add(float x, float y, float w, float h, int id) {
        if (nb >= bx.length) return;
        bx[nb] = x; by[nb] = y; bw[nb] = w; bh[nb] = h; bid[nb] = id; nb++;
    }

    private boolean onTouch(float x, float y, int finger) {
        if (!open) return false;
        for (int i = 0; i < nb; i++) {
            if (x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i]) { press(bid[i]); return true; }
        }
        boolean daneben = x < px || x > px + pw || y < py || y > py + ph;
        if (screen >= APP0 && !(daneben && !apps[screen - APP0].gross())) { apps[screen - APP0].down(x, y, finger); return true; }
        if (daneben) setOpen(false);
        return true;
    }

    /** Was unter der Erde nicht geht, weil es einen Ort in der Stadt braucht. */
    private static final String OBEN = ",KARTE,KAUFEN,AUTOS,FLUGZEUGE,HÄUSER,ADRESSEN,SCHWARZMARKT,BAUERNHÖFE,IMMOBILIEN,RESTAURANT,HAUSTIER,SCHATZSUCHE,TASTATUR,CHEATS,MEHRSPIELER,SPEICHERN,";
    private void press(int id) {
        if (id != B_CLOSE) ch.blockcity.audio.AudioSystem.play(world, id >= B_APP0 && id < B_APP0 + apps.length ? "app_auf" : id == B_BACK ? "app_zu" : "tippen", 0.8f);
        if (world.city.fremd != null) { String z = id >= B_APP0 && id < B_APP0 + apps.length ? apps[id - B_APP0].title() : id >= B_GRUPPE0 && id < B_GRUPPE0 + GRUPPE.length ? GRUPPE[id - B_GRUPPE0][0] : id >= B_REITER0 && id < B_REITER0 + 8 ? GRUPPE[gruppe][id - B_REITER0 + 2] : id == B_KEYPAD ? "TASTATUR" : id == B_CHEATS ? "CHEATS" : ""; if (OBEN.contains("," + z + ",")) { msg = z + ": DAS GEHT ERST WIEDER OBEN"; msgTime = 2.5f; return; } }
        if (id >= B_APP0 && id < B_APP0 + apps.length) { gruppe = GRUPPE.length - 1; for (int i = 1; i < GRUPPE.length; i++) for (int k = 2; k < GRUPPE[i].length; k++) if (GRUPPE[i][k].equals(apps[id - B_APP0].title())) gruppe = i; if (apps[id - B_APP0] == casino) gruppe = 3; screen = APP0 + (id - B_APP0); apps[id - B_APP0].world = world; apps[id - B_APP0].onOpen(); return; }
        if (id >= B_GRUPPE0 && id < B_GRUPPE0 + GRUPPE.length) { gruppe = id - B_GRUPPE0; eltern = null; if (gruppe == 0) { setOpen(false); hud0().showBigMap = true; } else if (gruppe == GRUPPE.length - 1) screen = MEHR; else oeffne(GRUPPE[gruppe][2]); return; }
        if (id >= B_REITER0 && id < B_REITER0 + 8) { if (screen >= APP0) apps[screen - APP0].onClose(); oeffne(GRUPPE[gruppe][id - B_REITER0 + 2]); return; }
        if (id == B_IDEE) { if (ideen != null) { Ideen.Idee d = ideen.get(idee % ideen.size); d.tu.run(); } return; }
        if (id == B_ANDERE) { idee++; return; }
        if (id == B_PREVPAGE) { homePage = Math.max(0, homePage - 1); return; }
        if (id == B_NEXTPAGE) { homePage++; return; }
        if (id <= 9) { if (input.length() < 8) input.append((char) ('0' + id)); return; }
        switch (id) {
            case B_CLEAR: if (input.length() > 0) input.setLength(input.length() - 1); break;
            case B_CALL: call(); break;
            case B_BACK: zurueck(); break;
            case B_CLOSE: setOpen(false); break;
            case B_KEYPAD: screen = KEYPAD; break;
            case B_STATS: statistik = null; screen = STATS; break;
            case B_TAXI: screen = TAXI; msgTime = 0; break;
            case B_LAWYER: screen = LAWYER; msgTime = 0; break;
            case B_ERFOLGE: setOpen(false); if (ch.blockcity.GameScreen.current != null) ch.blockcity.GameScreen.current.menu.openAchievements(); break;
            case B_CHEATS:
                if (ch.blockcity.Worlds.cheatsOn()) screen = CHEATS;
                else world.toast("In dieser Welt sind Cheats ausgeschaltet.", 3f, RED);
                break;
            case B_DOTAXI: doTaxi(); break;
            case B_DOLAWYER: doLawyer(); break;
            default:
                if (id >= B_KURZ0 && id < B_KURZ0 + KURZWAHL.length) { input.setLength(0); input.append(KURZWAHL[id - B_KURZ0][0]); }
                else if (id >= B_CH0 && id < B_CH0 + 9) cheat(id - B_CH0);
                break;
        }
    }

    private final com.badlogic.gdx.math.Vector3 rp = new com.badlogic.gdx.math.Vector3();

    /** Zurück: zuerst innerhalb der App, dann zur Startseite. */
    private void zurueck() {
        if (screen >= APP0) { PhoneApp a = apps[screen - APP0]; if (a.back()) return; a.onClose(); }
        if (eltern != null) { String e = eltern; eltern = null; oeffne(e); return; }
        screen = screen != MEHR && gruppe == GRUPPE.length - 1 ? MEHR : HOME;
    }
    private Hud hud0() { return ch.blockcity.GameScreen.current.hud; }
    private void oeffne(String titel) { for (int i = 0; i < apps.length; i++) if (apps[i].title().equals(titel)) { press(B_APP0 + i); return; } }
    /** Öffnet eine App, deren ZURÜCK wieder zur ersten führt. */
    public static void oeffneAus(String app, String von) { if (last != null) { last.oeffne(app); last.eltern = von; } }

    private int taxiCost() {
        ch.blockcity.nav.Navigator n = ch.blockcity.nav.Navigator.get(world);
        if (n == null || !n.hasWp) return -1;
        float dx = n.wpX - world.player.pos.x, dz = n.wpZ - world.player.pos.z;
        return Math.max(TAXI_PER_100M, Math.round((float) Math.sqrt(dx * dx + dz * dz) / 100f * TAXI_PER_100M));
    }

    public static int taxiPreis(GameWorld w, com.badlogic.gdx.math.Vector3 v) { return ch.blockcity.verkehr.Taxi.get(w).preisBis(v); }
    /** Taxi Richtung v, höchstens bis zur Nachbarinsel. Gibt den Grund zurück, wenn es nicht geht. */
    public static String taxiNach(GameWorld w, com.badlogic.gdx.math.Vector3 v) { String s = ch.blockcity.verkehr.Taxi.get(w).nach(v, "Ziel"); if (s == null && last != null) last.setOpen(false); return s; }

    private void doTaxi() {
        int cost = taxiCost();
        if (cost < 0) { say("Setze zuerst einen Wegpunkt auf der Karte", 2.5f); return; }
        String no = ch.blockcity.minigames.Minigames.taxiBlock(world);
        if (no != null) { say(no, 2.5f); return; }
        if (!world.spendMoney(cost, "Taxi")) { say("Zu wenig Geld", 2.5f); return; }
        Challenges.bump(Challenges.TAXI);
        ch.blockcity.nav.Navigator n = ch.blockcity.nav.Navigator.get(world);
        ch.blockcity.missions.Places.nearestRoad(world.city, n.wpX, n.wpZ, rp);
        fadeX = rp.x; fadeZ = rp.z; fadeTp = true; fade = 1f;
        setOpen(false);
    }

    private void doLawyer() {
        int lv = world.wantedLevel;
        if (lv <= 0) { say("Du wirst nicht gesucht", 2.5f); return; }
        WantedSystem ws = WantedSystem.get(world);
        if (ws != null && ws.contact) { say("Die Polizei sieht dich gerade!", 2.5f); return; }
        if (!world.spendMoney(lv * LAWYER_PER_STAR, "Anwalt")) { say("Zu wenig Geld", 2.5f); return; }
        WantedSystem.clear(world);
        setOpen(false);
        world.toast("Der Anwalt hat die Fahndung eingestellt.", 3f, GREEN);
    }

    private void cheat(int k) {
        GameWorld w = world;
        switch (k) {
            case 0: Cheats.god = !Cheats.god; if (Cheats.god) w.player.health = w.player.maxHealth; break;
            case 1: Cheats.carGod = !Cheats.carGod; break;
            case 2:
                Cheats.ammo = !Cheats.ammo;
                if (Cheats.ammo) { WeaponSystem ws = WeaponSystem.get(w); if (ws != null) for (int i = Weapon.BAT; i < WeaponSystem.N; i++) ws.giveWeapon(i, 150); }
                break;
            case 3: Cheats.noPolice = !Cheats.noPolice; if (Cheats.noPolice) WantedSystem.clear(w); break;
            case 4: w.addMoney(100000, "Cheat"); say("100'000 CHF überwiesen", 2f); break;
            case 5: w.dayTime = (w.dayTime + 6f) % 24f; say("Uhrzeit +6 Stunden", 2f); break;
            case 6: act.moon = !act.moon; say(act.moon ? "Mondgravitation AN" : "Mondgravitation AUS", 2f); break;
            default: break;
        }
        Cheats.save();
    }

    private void drawCheats(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("CHEATS", x + m, y + h - m * 0.5f, 1f, GOLD, 0);
        String[] names = {"UNSTERBLICH", "AUTO UNZERSTÖRBAR", "UNENDLICH MUNITION", "KEINE POLIZEI", "GELD +100000", "ZEIT +6 STUNDEN", "MONDGRAVITATION"};
        boolean[] on = {Cheats.god, Cheats.carGod, Cheats.ammo, Cheats.noPolice, false, false, act.moon};
        boolean[] toggle = {true, true, true, true, false, false, true};
        float top = y + h - m * 0.5f - hud.textHeight(1f) * 1.6f;
        float bh = Math.min(hud.textHeight(1f) * 3.2f, (top - y - m) / names.length - m * 0.5f);
        for (int i = 0; i < names.length; i++) {
            float by0 = top - (i + 1) * (bh + m * 0.5f);
            if (toggle[i]) { if (on[i]) PhoneApp.box(hud, x + m, by0, w - 2 * m, bh, 0.15f, 0.6f, 0.25f, 1f); else PhoneApp.box(hud, x + m, by0, w - 2 * m, bh, 0.28f, 0.3f, 0.36f, 1f); }
            else PhoneApp.box(hud, x + m, by0, w - 2 * m, bh, 0.2f, 0.35f, 0.6f, 1f);
            float ty = by0 + bh / 2 + hud.textHeight(0.8f) / 2;
            hud.drawText(names[i], x + m * 2f, ty, 0.8f, WHITE, 0);
            if (toggle[i]) hud.drawText(on[i] ? "AN" : "AUS", x + w - m * 2f, ty, 0.8f, on[i] ? WHITE : GRAY, 2);
            add(x + m, by0, w - 2 * m, bh, B_CH0 + i);
        }
        if (msgTime > 0) { msgTime -= Gdx.graphics.getDeltaTime(); hud.drawText(msg, x + w / 2, y + m * 0.3f, 0.7f, GREEN, 1); }
    }

    private void say(String s, float t) { msg = s; msgTime = t; }

    private void call() {
        GameWorld w = world;
        Player p = w.player;
        String code = input.toString();
        input.setLength(0);
        WeaponSystem ws = WeaponSystem.get(w);
        String antwort = Erbe.anruf(w, code);
        if (antwort != null) { say(antwort, 6f); return; }
        if (!ch.blockcity.Worlds.cheatsOn()) { say("Kein Anschluss unter dieser Nummer", 2.5f); return; } // Welt ohne Cheats: keine Codes
        switch (code) {
            case "1337": w.addMoney(10000, "Cheat"); say("10'000 CHF überwiesen", 2.5f); break;
            case "4711":
                if (ws != null) for (int i = Weapon.BAT; i < WeaponSystem.N; i++) ws.giveWeapon(i, 150);
                say("Alle Waffen geliefert", 2.5f); break;
            case "0800": WantedSystem.clear(w); say("Fahndung gelöscht", 2.5f); break;
            case "8888": spawnCar(w, "supercar"); say("Supercar bestellt", 2.5f); break;
            case "7007": spawnHeli(w); say("Helikopter bestellt", 2.5f); break;
            case "5150": p.health = p.maxHealth; say("Volle Gesundheit", 2.5f); break;
            case "1969": act.moon = !act.moon; say(act.moon ? "Mondgravitation AN" : "Mondgravitation AUS", 2.5f); break;
            case "2400": w.dayTime = (w.dayTime + 6f) % 24f; say("Uhrzeit +6 Stunden", 2.5f); break;
            default: say("Kein Anschluss unter dieser Nummer", 2.5f); return;
        }
        setOpen(false);
        w.toast("Handy: " + msg, 3f, GREEN);
    }

    private void spawnCar(GameWorld w, String id) {
        Player p = w.player;
        float ang = p.yaw + MathUtils.HALF_PI * (p.vehicle != null ? 1f : 0f);
        float x = p.pos.x + MathUtils.sin(ang) * 7f, z = p.pos.z + MathUtils.cos(ang) * 7f;
        VehicleFactory.create(w, id, x, z, p.yaw);
    }

    private void spawnHeli(GameWorld w) {
        Player p = w.player;
        float ang = p.yaw + MathUtils.HALF_PI;
        float x = p.pos.x + MathUtils.sin(ang) * 10f, z = p.pos.z + MathUtils.cos(ang) * 10f;
        Helicopter.create(w, false, x, w.groundHeight(x, z, p.pos.y + 1f), z, p.yaw);
    }

    /** Auch unter der Erde, sonst ist es offen und niemand sieht es. */
    @Override public boolean zeigtImAll() { return true; }
    @Override
    public void draw(GameWorld w, Hud hud) {
        world = w;
        TouchControls.TouchButton b = touch.get("phone");
        boolean held = b != null && b.held;
        boolean toggle = held && !wasHeld;
        wasHeld = held;
        if (Gdx.input != null && Gdx.input.isKeyJustPressed(Input.Keys.K)) toggle = true;
        if (toggle && !w.player.dead && (open || !w.paused)) setOpen(!open);
        if (b != null) b.visible = !open && !hud.hideHud && (w.city.fremd == null || touch.handy);
        if (fade > 0f) {
            fade -= Gdx.graphics.getDeltaTime();
            if (fadeTp && fade < 0.8f) {
                fadeTp = false;
                Player p = w.player;
                if (p.vehicle != null) p.exitVehicle(w);
                p.pos.set(fadeX, w.groundHeight(fadeX, fadeZ, 60f) + 0.5f, fadeZ);
                w.camera.snapTo(w);
            }
            float a = fade > 0.85f ? (1f - fade) / 0.15f : fade < 0.2f ? fade / 0.2f : 1f;
            hud.box(0, 0, hud.W(), hud.H(), 0f, 0f, 0f, Math.max(0f, Math.min(1f, a)));
        }
        if (!open) {
            if (w.city.fremd != null) return;
            if (Cheats.any() && !hud.hideHud) hud.drawText("CHEAT", hud.W() - 8f * hud.scale, hud.H() * 0.5f, 0.6f, RED, 2);
            act.events.drawHud(w, hud);
            return;
        }
        if (w.controls.menuPressed) {
            w.controls.menuPressed = false;
            if (screen != HOME) zurueck(); else setOpen(false);
        }
        handleKeys();
        drawPhone(hud);
    }

    private void handleKeys() {
        if (Gdx.input == null) return;
        for (int i = 0; i < 10; i++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_0 + i) && screen == KEYPAD && input.length() < 8) input.append((char) ('0' + i));
        }
        if (screen == KEYPAD && Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) call();
        if (screen == KEYPAD && Gdx.input.isKeyJustPressed(Input.Keys.BACKSPACE) && input.length() > 0) input.setLength(input.length() - 1);
    }

    private void drawPhone(Hud hud) {
        float W = hud.W(), H = hud.H(), s = hud.scale;
        ch.blockcity.verkehr.Netzplan np = ch.blockcity.verkehr.Netzplan.get(world); boolean faehrt = np.unterwegs(); world.paused = !faehrt; // unterwegs geht die Fahrt weiter, während ich spiele oder etwas nachschaue
        boolean gross = screen >= APP0 && apps[screen - APP0].gross();
        // Spiele bekommen fast den ganzen Bildschirm, der Rand bleibt für Kameraloch und runde Ecken frei
        pw = gross ? W - 2 * Math.max(8 * s, W * 0.035f) : W * 0.87f; ph = H * (gross ? 0.97f : 0.92f);
        px = (W - pw) / 2; py = (H - ph) / 2;
        nb = 0;
        boolean lief = hud.batch.isDrawing();
        if (!lief) hud.batch.begin();
        PhoneApp.box(hud, 0, 0, W, H, 0f, 0f, 0f, 0.6f);
        PhoneApp.box(hud, px, py, pw, ph, 0.02f, 0.025f, 0.035f, 0.99f);
        float m = 8f * s;
        float sx = px + m, sy = py + m, sw = pw - 2 * m, sh = ph - 2 * m;
        PhoneApp.box(hud, sx, sy, sw, sh, 0.12f, 0.15f, 0.2f, 1f);
        // Statusleiste
        float bar = 30f * s, top = sy + sh;
        float by0 = top - bar;
        PhoneApp.box(hud, sx, by0, sw, bar, 0.06f, 0.08f, 0.11f, 1f);
        float tcy = by0 + bar / 2 + hud.textHeight(0.8f) / 2;
        if (screen == HOME) hud.drawText(ch.blockcity.Worlds.titel(ch.blockcity.Worlds.current).toUpperCase(java.util.Locale.ROOT), sx + m, tcy, 0.8f, GRAY, 0);
        else {
            float bkw = 90f * s;
            PhoneApp.box(hud, sx + m * 0.5f, by0 + 3 * s, bkw, bar - 6 * s, 0.25f, 0.3f, 0.4f, 1f);
            hud.drawText("ZURÜCK", sx + m * 0.5f + bkw / 2, tcy, 0.8f, WHITE, 1);
            add(sx + m * 0.5f, by0 + 3 * s, bkw, bar - 6 * s, B_BACK);
        }
        // Uhrzeit, Geld, Akku
        int mins = (int) (world.dayTime * 60f) % 1440;
        sb.setLength(0);
        sb.append(mins / 60 < 10 ? "0" : "").append(mins / 60).append(':').append(mins % 60 < 10 ? "0" : "").append(mins % 60);
        int zahl = 0; if (screen >= APP0 && gruppe > 0 && eltern == null) for (int i = 2; i < GRUPPE[gruppe].length; i++) if (reiterDa(i)) zahl++; boolean mitReiter = zahl > 1; if (faehrt && np.bei >= 0) { sb.setLength(0); sb.append(np.jetzt()); } if (!mitReiter) hud.drawText(sb.toString(), sx + sw / 2, tcy, 0.8f, WHITE, 1);
        else { int n = zahl; float x0 = sx + 98 * s, bw = Math.min(130 * s, (sw * .7f - 98 * s) / n); int k = 0; for (int i = 2; i < GRUPPE[gruppe].length; i++) { if (!reiterDa(i)) continue; boolean an = apps[screen - APP0].title().equals(GRUPPE[gruppe][i]); float rx = x0 + k++ * bw; PhoneApp.box(hud, rx, by0 + 3 * s, bw - 4 * s, bar - 6 * s, an ? .85f : .17f, an ? .6f : .22f, an ? .12f : .32f, 1); PhoneApp.fit(hud, reiter(GRUPPE[gruppe][i]), rx + bw / 2 - 2 * s, by0 + bar / 2 + hud.textHeight(.72f) / 2, bw - 8 * s, .72f, WHITE, 1); add(rx, by0, bw - 4 * s, bar, B_REITER0 + i - 2); } }
        float xb = sx + sw - bar - m * 0.5f;
        PhoneApp.box(hud, xb, by0 + 3 * s, bar - 6 * s, bar - 6 * s, 0.75f, 0.2f, 0.2f, 1f);
        hud.drawText("X", xb + (bar - 6 * s) / 2, tcy, 0.8f, WHITE, 1);
        add(xb, by0 + 3 * s, bar - 6 * s, bar - 6 * s, B_CLOSE);
        float bx0 = xb - m - 26 * s;
        PhoneApp.box(hud, bx0, by0 + bar * 0.3f, 22 * s, bar * 0.4f, 0.8f, 0.85f, 0.9f, 1f);
        PhoneApp.box(hud, bx0 + 22 * s, by0 + bar * 0.4f, 3 * s, bar * 0.2f, 0.8f, 0.85f, 0.9f, 1f);
        PhoneApp.box(hud, bx0 + 2 * s, by0 + bar * 0.3f + 2 * s, 18 * s, bar * 0.4f - 4 * s, 0.3f, 0.85f, 0.4f, 1f);
        Hud.fmtMoney(sb, world.money);
        hud.drawText(sb.toString(), bx0 - m, tcy, 0.8f, GOLD, 2);
        float cx = sx, cy = sy, cw = sw, chh = sh - bar;
        if (screen == HOME) kacheln(hud, cx, cy, cw, chh, m); else if (screen == MEHR) drawHome(hud, cx, cy, cw, chh, m);
        else if (screen >= APP0) {
            PhoneApp a = apps[screen - APP0];
            if (a.eigeneFormen()) hud.batch.end();
            a.render(world, hud, cx, cy, cw, chh, m);
            if (!hud.batch.isDrawing()) hud.batch.begin();
        }
        else if (screen == KEYPAD) drawKeypad(hud, cx, cy, cw, chh, m);
        else if (screen == TAXI || screen == LAWYER) drawService(hud, cx, cy, cw, chh, m);
        else if (screen == CHEATS) drawCheats(hud, cx, cy, cw, chh, m);
        else drawStats(hud, cx, cy, cw, chh, m);
        if (msgTime > 0 && (screen == HOME || screen == MEHR)) { msgTime -= Gdx.graphics.getDeltaTime(); float tb = hud.textWidth(msg, .8f) + 20 * s; hud.box(W / 2 - tb / 2, py + 14 * s, tb, 22 * s, .6f, .16f, .14f, .96f); hud.drawText(msg, W / 2, py + 25 * s + hud.textHeight(.8f) / 2, .8f, WHITE, 1); }
        if (msgTime > 0 && screen == KEYPAD) { msgTime -= Gdx.graphics.getDeltaTime(); }
        if (!lief) hud.batch.end();
    }

    /** Der längste Name würde alle anderen klein machen. */
    /** Allein braucht es die Liste der Freunde nicht, das Restaurant bleibt immer sichtbar, sonst findet es niemand. */
    private boolean reiterDa(int i) { String n = GRUPPE[gruppe][i]; return !(n.equals("FREUNDE") && !ch.blockcity.Worlds.netzErlaubt()); }
    /** Reihenfolge der grossen und der kleinen Kacheln. */
    private static final int[] GROSS = {1, 2, 0, 3, 4, 5}, KLEIN = {6, 7, 8, 9}; private static final int B_IDEE = 370, B_ANDERE = 371;
    private com.badlogic.gdx.utils.Array<Ideen.Idee> ideen; private int idee;
    private static float k(int f, int s) { return (f >> s & 255) / 255f; }
    /** Kachel mit Schatten, hellerem Kopf und Glanzkante. */
    private static void platte(Hud hud, float x, float y, float w, float h, int f, float kopf) { float s = 3 * hud.scale; PhoneApp.box(hud, x + s * .6f, y - s, w, h, 0, 0, 0, .35f); PhoneApp.box(hud, x, y, w, h, k(f, 16) * .72f, k(f, 8) * .72f, k(f, 0) * .72f, 1); PhoneApp.box(hud, x, y + h * kopf, w, h * (1 - kopf), k(f, 16), k(f, 8), k(f, 0), 1); PhoneApp.box(hud, x + 2 * s, y + h - s * 1.2f, w - 4 * s, s * .7f, 1, 1, 1, .22f); }
    /** Himmel nach Tageszeit mit Bergen, damit das Handy nicht wie ein Formular aussieht. */
    private void hintergrund(Hud hud, float x, float y, float w, float h) {
        float t = world.dayTime, tag = Math.max(0, Math.min(1, t < 12 ? (t - 5) / 3 : (21 - t) / 3)), rot = Math.max(0, 1 - Math.abs(t - 19) / 2.2f) + Math.max(0, 1 - Math.abs(t - 7) / 1.8f); int n = 10;
        for (int i = 0; i < n; i++) { float q = i / (n - 1f), r = .05f + tag * (.2f + .12f * (1 - q)) + rot * .3f * (1 - q), g = .07f + tag * (.32f + .12f * (1 - q)) + rot * .1f * (1 - q), b = .16f + tag * .4f - rot * .06f; hud.batch.setColor(r, g, b, 1); hud.batch.draw(hud.pf.weiss(), x, y + h * i / n, w, h / n + 1); }
        for (int e = 0; e < 2; e++) for (int i = 0; i < 40; i++) { float a = e == 0 ? .3f + .16f * MathUtils.sin(i * .47f + 1) + .07f * MathUtils.sin(i * 1.3f) : .14f + .07f * MathUtils.sin(i * .6f + 4) + .03f * MathUtils.sin(i * 1.9f), hell = (e == 0 ? .16f : .09f) + tag * (e == 0 ? .16f : .1f); hud.batch.setColor(hell, hell * 1.15f, hell * (e == 0 ? 1.5f : 1.05f), 1); hud.batch.draw(hud.pf.weiss(), x + w * i / 40, y, w / 40 + 1, h * a); if (e == 0 && a > .4f) { hud.batch.setColor(.8f * (.4f + .6f * tag), .85f * (.4f + .6f * tag), .95f * (.45f + .55f * tag), 1); hud.batch.draw(hud.pf.weiss(), x + w * i / 40, y + h * (a - .05f), w / 40 + 1, h * .05f); } }
        hud.batch.setColor(1, 1, 1, 1);
    }
    private String unter(int g) { if (g == 2) { int n = GeschaefteApp.summe(world); if (n > 0) return "+" + n + " PRO MINUTE"; } if (g == 6) { var e = ch.blockcity.economy.EconomySystem.get(world); if (e != null && e.bank > 0) return ch.blockcity.economy.MenuUi.chf(e.bank); } return GRUPPE[g][1]; }
    private void kacheln(Hud hud, float x, float y, float w, float h, float m) {
        hintergrund(hud, x, y, w, h); float g = m * 1.1f, lw = w * .36f, u = h * .19f, rx = x + lw + 2 * g, rw = w - lw - 3 * g, kw = (rw - 2 * g) / 3, kh = (h - u - 4 * g) / 2, qw = (rw - 3 * g) / 4;
        // Links: Was könnte ich jetzt tun?
        if (ideen == null) ideen = Ideen.liste(world, () -> setOpen(false)); Ideen.Idee d = ideen.get(idee % ideen.size); float ly = y + g, lh = h - 2 * g, kopf = lh * .4f, th = hud.textHeight(.8f); platte(hud, x + g, ly, lw - g, lh, 0x1c2536, 0); PhoneApp.box(hud, x + g, ly + lh - kopf, lw - g, kopf, k(d.farbe, 16), k(d.farbe, 8), k(d.farbe, 0), 1); hud.drawText("WAS JETZT?", x + 2 * g, ly + lh - g * .7f, .75f, WHITE, 0); float tb = lw - 3 * g, ty = ly + lh - kopf - g * .8f;
        String[] a = ch.blockcity.story.StoryHud.umbruch(hud, d.titel, tb, 1.1f); for (int i = 0; i < a.length && i < 2; i++) { PhoneApp.fit(hud, a[i], x + 2 * g, ty, tb, 1.1f, GOLD, 0); ty -= hud.textHeight(1.1f) * 1.35f; } float bh = lh * .15f, bo = ly + g + bh * 1.75f + g; String[] z = ch.blockcity.story.StoryHud.umbruch(hud, d.text, tb, .72f); float zh = hud.textHeight(.72f) * 1.45f; ty -= zh * .2f; for (int i = 0; i < z.length && ty - zh > bo; i++) { hud.drawText(z[i], x + 2 * g, ty, .72f, WHITE, 0); ty -= zh; }
        PhoneApp.box(hud, x + 2 * g, ly + g + bh * .75f, tb, bh, .16f, .58f, .32f, 1); PhoneApp.fit(hud, d.knopf, x + 2 * g + tb / 2, ly + g + bh * 1.25f + hud.textHeight(1.05f) / 2, tb - 8, 1.05f, WHITE, 1); add(x + 2 * g, ly + g + bh * .75f, tb, bh, B_IDEE); PhoneApp.fit(hud, "ANDERE IDEE  >", x + 2 * g + tb / 2, ly + g + bh * .2f + th / 2, tb, .8f, GRAY, 1); add(x + g, ly, lw - g, g + bh * .7f, B_ANDERE);
        for (int i = 0; i < 6; i++) { int q = GROSS[i]; float kx = rx + i % 3 * (kw + g), ky = y + h - g - (i / 3 + 1) * kh - i / 3 * g; platte(hud, kx, ky, kw, kh, GRUPPE_FARBE[q], .4f); PhoneApp.fit(hud, GRUPPE[q][0], kx + kw / 2, ky + kh * .34f, kw * .92f, 1.15f, WHITE, 1); PhoneApp.fit(hud, unter(q), kx + kw / 2, ky + kh * .14f, kw * .92f, .6f, WHITE, 1); add(kx, ky, kw, kh, B_GRUPPE0 + q); }
        for (int i = 0; i < 4; i++) { int q = KLEIN[i]; float kx = rx + i * (qw + g); platte(hud, kx, y + g, qw, u - g * .3f, GRUPPE_FARBE[q], .5f); PhoneApp.fit(hud, GRUPPE[q][0], kx + qw / 2 + u * .22f, y + g + (u - g * .3f) / 2 + hud.textHeight(.85f) / 2, qw - u * .72f, .85f, WHITE, 1); add(kx, y + g, qw, u, B_GRUPPE0 + q); }
        ch.blockcity.ui.Icons.start(hud); ch.blockcity.ui.Icons.draw(hud.shapes, d.bild, x + g + (lw - g) / 2, ly + lh - kopf * .54f, kopf * .72f); for (int i = 0; i < 6; i++) { int q = GROSS[i]; float cx = rx + i % 3 * (kw + g) + kw / 2, cy = y + h - g - (i / 3 + 1) * kh - i / 3 * g + kh * .7f, gr = Math.min(kh * .5f, kw * .5f); if (q == 0) karte(hud.shapes, cx, cy, gr * .9f); else ch.blockcity.ui.Icons.draw(hud.shapes, GRUPPE_BILD[q], cx, cy, gr); } for (int i = 0; i < 4; i++) ch.blockcity.ui.Icons.draw(hud.shapes, GRUPPE_BILD[KLEIN[i]], rx + i * (qw + g) + u * .36f, y + g + (u - g * .3f) / 2, u * .5f); ch.blockcity.ui.Icons.ende(hud);
    }
    /** Gefaltete Karte mit rotem Punkt. */
    private static void karte(com.badlogic.gdx.graphics.glutils.ShapeRenderer sh, float x, float y, float g) {
        float b = g * .42f; for (int i = 0; i < 3; i++) { float ax = x - b * 1.5f + i * b, v = (i % 2 == 0 ? 0 : 1) * g * .1f; sh.setColor(i % 2 == 0 ? .95f : .8f, i % 2 == 0 ? .93f : .78f, i % 2 == 0 ? .82f : .66f, 1); sh.rect(ax, y - g * .45f + v, b, g * .8f); } sh.setColor(.3f, .6f, .9f, 1); sh.rect(x - b * 1.5f, y - g * .3f, b, g * .22f); sh.rect(x - b * .5f, y - g * .2f, b, g * .16f); sh.setColor(.9f, .2f, .2f, 1); sh.rect(x + b * .55f, y + g * .02f, b * .62f, b * .62f); sh.rect(x + b * .75f, y - g * .14f, b * .22f, g * .2f);
    }
    private static final int[] GRUPPE_BILD = {ch.blockcity.ui.Icons.WEGWEISER, ch.blockcity.ui.Icons.AUFTRAG, ch.blockcity.ui.Icons.FIRMA, ch.blockcity.ui.Icons.FUSSBALL, ch.blockcity.ui.Icons.AUTO, ch.blockcity.ui.Icons.FREUNDE, ch.blockcity.ui.Icons.BANK, ch.blockcity.ui.Icons.KAMERA, ch.blockcity.ui.Icons.phoneId("SPEICHERN"), ch.blockcity.ui.Icons.TASTATUR};
    private static String kurz(String n) { return n.equals("SCHATZSUCHE") ? "SCHÄTZE" : n; }
    private float schrift, schriftW;
    private void drawHome(Hud hud, float x, float y, float w, float h, float m) {
        int total = mehr, cols = 4, rows = 2, perPage = cols * rows, pages = (total + perPage - 1) / perPage;
        if (homePage >= pages) homePage = pages - 1;
        float navH = pages > 1 ? hud.textHeight(1f) * 2.4f : 0f;
        float cellW = (w - m * 2) / cols, cellH = (h - navH - m * 2) / rows;
        if (schriftW != cellW) { // eine Grösse für alle Namen, sonst sieht es unruhig aus
            schriftW = cellW; schrift = 0.95f;
            for (String n : java.util.Arrays.copyOf(startName, mehr)) while (schrift > 0.4f && hud.textWidth(kurz(n), schrift) > cellW - 4f) schrift -= 0.05f;
        }
        float th = hud.textHeight(schrift), ic = Math.min(cellW * 0.8f, cellH - th - m * 2.2f);
        for (int k = 0; k < perPage && homePage * perPage + k < total; k++) {
            int i = homePage * perPage + k;
            float cx = x + m + (k % cols) * cellW, cy = y + h - m - (k / cols + 1) * cellH;
            float ix = cx + (cellW - ic) / 2, iy = cy + cellH - ic - m * 0.4f;
            grund(hud, startName[i], ix, iy, ic);
            hud.drawText(kurz(startName[i]), cx + cellW / 2, iy - m * 0.6f, schrift, WHITE, 1);
            add(cx, cy, cellW, cellH, startId[i]);
        }
        ch.blockcity.ui.Icons.start(hud); // alle Symbole in einem Durchgang
        for (int k = 0; k < perPage && homePage * perPage + k < total; k++)
            ch.blockcity.ui.Icons.draw(hud.shapes, ch.blockcity.ui.Icons.phoneId(startName[homePage * perPage + k]), x + m + (k % cols + 0.5f) * cellW, y + h - m - (k / cols) * cellH - ic / 2 - m * 0.4f, ic);
        ch.blockcity.ui.Icons.ende(hud);
        if (pages > 1) {
            float nw = cellW * 0.8f, ny = y + m * 0.3f;
            PhoneApp.box(hud, x + m, ny, nw, navH, 0.25f, 0.3f, 0.4f, 1f);
            hud.drawText("<", x + m + nw / 2, ny + navH / 2 + hud.textHeight(1f) / 2, 1f, WHITE, 1);
            add(x + m, ny, nw, navH, B_PREVPAGE);
            PhoneApp.box(hud, x + w - m - nw, ny, nw, navH, 0.25f, 0.3f, 0.4f, 1f);
            hud.drawText(">", x + w - m - nw / 2, ny + navH / 2 + hud.textHeight(1f) / 2, 1f, WHITE, 1);
            add(x + w - m - nw, ny, nw, navH, B_NEXTPAGE);
            sb.setLength(0); sb.append(homePage + 1).append(" / ").append(pages);
            hud.drawText(sb.toString(), x + w / 2, ny + navH / 2 + hud.textHeight(0.8f) / 2, 0.8f, GRAY, 1);
        }
    }

    /** Farbige Kachel hinter dem Symbol. */
    private static void grund(Hud hud, String nm, float x, float y, float s) {
        float cr, cg, cb;
        switch (nm) {
            case "STORY": cr = 0.55f; cg = 0.15f; cb = 0.35f; break;
            case "BERUFE": cr = 0.75f; cg = 0.35f; cb = 0.12f; break;
            case "MEHRSPIELER": cr = 0.15f; cg = 0.55f; cb = 0.45f; break;
            case "BATZEN": cr = 0.95f; cg = 0.62f; cb = 0.12f; break;
            case "WEGWEISER": cr = .1f; cg = .45f; cb = .3f; break;
            case "FLUG": cr = .95f; cg = .72f; cb = .08f; break;
            case "EINSÄTZE": cr = .1f; cg = .36f; cb = .46f; break;
            case "AGENT": cr = .12f; cg = .13f; cb = .17f; break;
            case "FIRMA": cr = .15f; cg = .35f; cb = .6f; break;
            case "POLITIK": cr = .7f; cg = .14f; cb = .18f; break;
            case "BÖRSE": cr = 0.12f; cg = 0.3f; cb = 0.4f; break;
            case "FREUNDE": cr = 0.2f; cg = 0.4f; cb = 0.85f; break;
            case "SPIELE": cr = 0.05f; cg = 0.5f; cb = 0.6f; break;
            case "AUTOS": cr = 0.85f; cg = 0.45f; cb = 0.15f; break;
            case "ÖV": cr = .78f; cg = .14f; cb = .18f; break;
            case "ANLÄSSE": cr = .55f; cg = .2f; cb = .5f; break;
            case "FUSSBALL": cr = .2f; cg = .55f; cb = .25f; break;
            case "BAUERNHÖFE": cr = .62f; cg = .5f; cb = .14f; break;
            case "RESTAURANT": cr = .7f; cg = .3f; cb = .12f; break;
            case "HAUSTIER": cr = .55f; cg = .38f; cb = .24f; break;
            case "GESTEN": cr = .1f; cg = .5f; cb = .55f; break;
            case "TAXI": cr = 0.9f; cg = 0.75f; cb = 0.1f; break;
            case "ANWALT": cr = 0.4f; cg = 0.3f; cb = 0.6f; break;
            case "AUFTRÄGE": cr = 0.85f; cg = 0.55f; cb = 0.1f; break;
            case "SPEICHERN": cr = 0.2f; cg = 0.55f; cb = 0.3f; break;
            case "WAFFEN": cr = 0.7f; cg = 0.18f; cb = 0.15f; break;
            case "ERFOLGE": cr = 0.75f; cg = 0.55f; cb = 0.1f; break;
            case "TASTATUR": cr = 0.3f; cg = 0.35f; cb = 0.45f; break;
            case "STATISTIK": cr = 0.2f; cg = 0.5f; cb = 0.75f; break;
            case "CHEATS": cr = 0.65f; cg = 0.15f; cb = 0.2f; break;
            case "BANK": cr = 0.15f; cg = 0.5f; cb = 0.3f; break;
            case "WETTER": cr = 0.3f; cg = 0.6f; cb = 0.9f; break;
            case "KAMERA": cr = 0.35f; cg = 0.35f; cb = 0.4f; break;
            case "SCHATZSUCHE": cr = 0.55f; cg = 0.4f; cb = 0.2f; break;
            case "IMMOBILIEN": cr = 0.2f; cg = 0.45f; cb = 0.6f; break;
            case "CASINO": cr = 0.1f; cg = 0.4f; cb = 0.2f; break;
            default: cr = 0.3f; cg = 0.4f; cb = 0.55f; break;
        }
        PhoneApp.box(hud, x, y, s, s, cr, cg, cb, 1f);
        PhoneApp.box(hud, x, y + s * 0.5f, s, s * 0.5f, 1f, 1f, 1f, 0.08f);
    }

    private void drawService(Hud hud, float x, float y, float w, float h, float m) {
        boolean taxi = screen == TAXI;
        sb.setLength(0);
        String l1, l2;
        if (taxi) {
            int c = taxiCost();
            l1 = "TAXI ZUM WEGPUNKT";
            l2 = c < 0 ? "KEIN WEGPUNKT GESETZT" : sb.append("PREIS: CHF ").append(c).toString();
        } else {
            l1 = "ANWALT";
            l2 = world.wantedLevel <= 0 ? "DU WIRST NICHT GESUCHT" : sb.append("PREIS: CHF ").append(world.wantedLevel * LAWYER_PER_STAR).toString();
        }
        hud.drawText(l1, x + w / 2, y + h - m * 2f, 1f, GOLD, 1);
        hud.drawText(l2, x + w / 2, y + h - m * 2f - hud.textHeight(1f) * 2f, 0.8f, WHITE, 1);
        float bh = h * 0.26f;
        float by0 = y + h * 0.18f;
        boolean geht = taxi ? taxiCost() >= 0 : world.wantedLevel > 0;
        PhoneApp.box(hud, x + m, by0, w - 2 * m, bh, geht ? 0.15f : 0.28f, geht ? 0.6f : 0.31f, geht ? 0.25f : 0.36f, 1f);
        if (!geht) PhoneApp.fit(hud, taxi ? "TIPPE AUF DIE MINIKARTE UND WÄHLE DORT EIN ZIEL" : "DER ANWALT LÖSCHT DEINE STERNE, WENN DICH DIE POLIZEI SUCHT", x + w / 2, y + h - m * 2f - hud.textHeight(1f) * 4f, w - 2 * m, 0.8f, GRAY, 1);
        hud.drawText(taxi ? "FAHREN" : "BEZAHLEN", x + w / 2, by0 + bh / 2 + hud.textHeight(1f) / 2, 1f, WHITE, 1);
        add(x + m, by0, w - 2 * m, bh, taxi ? B_DOTAXI : B_DOLAWYER);
        if (msgTime > 0) { msgTime -= Gdx.graphics.getDeltaTime(); hud.drawText(msg, x + w / 2, by0 - m, 0.85f, RED, 1); }
    }

    /** Links die Tasten, rechts die Kurzwahl. Ein Tipp auf einen Eintrag schreibt die Nummer ins Feld. */
    private void drawKeypad(Hud hud, float x, float y, float w, float h, float m) {
        float lw = w * 0.52f, dispH = h * 0.14f, dy = y + h - dispH - m * 0.8f;
        PhoneApp.box(hud, x + m, dy, lw - m, dispH, 0.02f, 0.03f, 0.05f, 1f);
        boolean leer = input.length() == 0, meldung = msgTime > 0;
        float sz = meldung || leer ? 0.8f : 1.6f;
        PhoneApp.fit(hud, meldung ? msg : leer ? "NUMMER EINGEBEN" : input.toString(), x + m + (lw - m) / 2, dy + dispH / 2 + hud.textHeight(sz) / 2, lw - 3 * m, sz, meldung ? RED : leer ? GRAY : GREEN, 1);
        float oben = dy - m * 0.8f, kw = (lw - m * 3) / 3f, kh = (oben - y - m * 0.8f - m * 3) / 4f;
        for (int r = 0; r < 4; r++) for (int c = 0; c < 3; c++) {
            int id = TASTEN[r * 3 + c];
            float kx = x + m + c * (kw + m), ky = oben - (r + 1) * kh - r * m;
            if (id == B_CALL) PhoneApp.box(hud, kx, ky, kw, kh, 0.15f, 0.6f, 0.25f, 1f);
            else if (id == B_CLEAR) PhoneApp.box(hud, kx, ky, kw, kh, 0.6f, 0.2f, 0.2f, 1f);
            else PhoneApp.box(hud, kx, ky, kw, kh, 0.25f, 0.3f, 0.4f, 1f);
            float ts = id == B_CALL ? 0.95f : 1.6f;
            PhoneApp.fit(hud, id == B_CALL ? "RUFEN" : id == B_CLEAR ? "<" : ZIFFER[id], kx + kw / 2, ky + kh / 2 + hud.textHeight(ts) / 2, kw - 8, ts, WHITE, 1);
            add(kx, ky, kw, kh, id);
        }
        float rx = x + lw + m, rw = w - lw - 2 * m, ry = y + h - m * 0.8f;
        hud.drawText("KURZWAHL", rx, ry, 1f, GOLD, 0);
        if (!ch.blockcity.Worlds.cheatsOn()) { PhoneApp.fit(hud, Cheats.gesperrt ? "ZUSAMMEN GILT: KEINE CHEATS" : "IN DIESER WELT SIND CHEATS AUS", rx, ry - hud.textHeight(1f) * 2f, rw, 0.75f, GRAY, 0); return; }
        ry -= hud.textHeight(1f) + m;
        float g = m * 0.5f, zh = (ry - y - m * 0.8f - g * (KURZWAHL.length - 1)) / KURZWAHL.length;
        for (int i = 0; i < KURZWAHL.length; i++) {
            float zy = ry - (i + 1) * zh - i * g, ty = zy + zh / 2 + hud.textHeight(0.8f) / 2, nb0 = hud.textWidth("0000", 0.8f);
            PhoneApp.box(hud, rx, zy, rw, zh, 0.17f, 0.22f, 0.3f, 1f);
            hud.drawText(KURZWAHL[i][0], rx + m, ty, 0.8f, GREEN, 0);
            PhoneApp.fit(hud, KURZWAHL[i][1], rx + 2.4f * m + nb0, ty, rw - 3.4f * m - nb0, 0.8f, WHITE, 0);
            add(rx, zy, rw, zh, B_KURZ0 + i);
        }
    }
    private static final int[] TASTEN = {1, 2, 3, 4, 5, 6, 7, 8, 9, B_CLEAR, 0, B_CALL};
    private static final String[] ZIFFER = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9"};

    /** Zwei Spalten mit Name und Wert. Die Texte baue ich einmal beim Öffnen. */
    private String[] statistik;
    private void drawStats(Hud hud, float x, float y, float w, float h, float m) {
        if (statistik == null) {
            ch.blockcity.world.Landmarks lm = ch.blockcity.world.Landmarks.get(world);
            ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(world);
            ch.blockcity.economy.EconomySystem es = ch.blockcity.economy.EconomySystem.get(world);
            int rennen = ch.blockcity.minigames.Minigames.bestRaceMs;
            statistik = new String[]{
                    "RESPEKT", "" + act.respect, "TAGE IN DER STADT", "" + (act.spieltag + 1),
                    "JOBS ERLEDIGT", "" + MissionenApp.done, "AUF DEM KONTO", "CHF " + (es == null ? 0 : es.bank),
                    "GELDKOFFER", lm == null ? "0" : lm.kfound + " / " + lm.kofferTotal(), "AUTOS IN GARAGEN", hs == null ? "0" : "" + hs.usedSlots(),
                    "STUNTSPRÜNGE", "" + act.stunts.stuntsDone, "AUTOS VERWERTET", "" + ch.blockcity.minigames.Minigames.carsSold,
                    "RENNEN", rennen > 0 ? ch.blockcity.minigames.Minigames.raceTime() : "KEINE ZEIT", "PIZZA-KURIER", "CHF " + ch.blockcity.minigames.Minigames.bestPizza,
                    "BASKETBALL", "" + ch.blockcity.minigames.Minigames.bestBasket, "BOWLING", "" + ch.blockcity.minigames.Minigames.bestBowl,
                    "SCHIESSSTAND", "" + ch.blockcity.minigames.Minigames.bestRange, "ZOMBIES", "WELLE " + ch.blockcity.minigames.Minigames.bestWave};
        }
        float g = m * 0.6f, zw = (w - 2 * m - g) / 2, oben = y + h - m * 0.6f - hud.textHeight(1f) - m, zh = (oben - y - m - 6 * g) / 7f;
        hud.drawText("DEINE ZAHLEN UND REKORDE", x + m, y + h - m * 0.6f, 1f, GOLD, 0);
        for (int i = 0; i < statistik.length / 2; i++) {
            float zx = x + m + (i & 1) * (zw + g), zy = oben - (i / 2 + 1) * zh - i / 2 * g, ty = zy + zh / 2 + hud.textHeight(0.85f) / 2;
            boolean rekord = i >= 8;
            PhoneApp.box(hud, zx, zy, zw, zh, rekord ? 0.22f : 0.17f, rekord ? 0.2f : 0.22f, rekord ? 0.32f : 0.3f, 1f);
            float vb = hud.textWidth(statistik[i * 2 + 1], 0.85f);
            hud.drawText(statistik[i * 2 + 1], zx + zw - m, ty, 0.85f, GREEN, 2);
            PhoneApp.fit(hud, statistik[i * 2], zx + m, ty, zw - vb - 3 * m, 0.85f, WHITE, 0);
        }
    }
}
