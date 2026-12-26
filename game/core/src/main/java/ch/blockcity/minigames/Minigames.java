package ch.blockcity.minigames;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.TouchControls;
import ch.blockcity.missions.Jobs;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Aktivitaeten statt Story-Missionen: Taxi, Autoverwertung, Basketball, Bowling, Zombie-Modus.
 * Basketball/Bowling laufen als Overlay-Spiele bei pausierter Welt (eigener Update im Overlay-Zeichnen),
 * Zombie-Modus laeuft in der normalen Welt.
 */
public class Minigames implements GameSystem, GameListener, Hud.Overlay {
    public static final String PREFS = "blockcity-minigames";
    /** Wird vom PedestrianSystem (und sollte vom TrafficSystem) gelesen: waehrend des Zombie-Modus keine Passanten. */
    public static boolean zombieActive;
    // Rekorde / Statistik (auch fuer Achievements)
    public static int bestBasket, bestBowl, bestWave, bestKills, carsSold, strikesTotal, basketsTotal, bestRaceMs, bestRundeMs, bestInselMs, bestPizza, bestRange;

    /** Ein pausierendes Overlay-Spiel. */
    interface Game {
        void begin();
        void layout(float W, float H);
        void update(float dt);
        void draw(Hud hud);
        void render3d(RenderContext ctx);
        void onBack();
        /** Kennung für den Vergleich mit Mitspielern, null = dieses Spiel zählt keine Punkte. */
        default String kennung() { return null; }
        /** Je grösser, desto besser. */
        default int wert() { return 0; }
        default String stand() { return ""; }
        default boolean zuEnde() { return false; }
    }

    public static Minigames get(GameWorld w) { return w.system(Minigames.class); }

    /** true, wenn ein Minispiel/Aktivität läuft (für Zufallsereignisse). */
    public boolean isBusy() { return active != null || zombies.active || zombies.hilft != 0 || race.active || pizza.active || range.active; }

    /** Debug/Szenarien: Position des Rennstart-Rings i (x,z) oder false. */
    public boolean raceStart(int i, com.badlogic.gdx.math.Vector3 out) {
        if (!race.startsInit) race.initStarts();
        if (i >= race.nStart) return false;
        out.set(race.sx[i], 0, race.sz[i]); return true;
    }

    final GameWorld w;
    GameScreen screen;
    Preferences prefs;
    Game active;
    Basketball basketball;
    Bowling bowling;
    final ZombieMode zombies;
    final ChopShop chop;
    final Race race;
    /** Test: Stand des Rennens in einer Zeile. */
    public String rennstand() { return "aktiv " + race.active + ", Checkpoint " + race.cp + "/" + race.N + ", Platz " + race.place + ", Medaille " + race.medal; }
    final Pizza pizza;
    final Range range;
    public final Freizeit freizeit;
    final Color tmpC = new Color();

    // Standorte (Mitte in Weltmetern); site*Ok = gefunden
    final float[] courtPos = new float[2], lanePos = new float[2];
    boolean courtOk, laneOk;
    // Mehrere Standorte pro Ort: courtPos/lanePos zeigen jeweils auf den naechsten
    static final int MAX_SITES = 9, HAUPT = 3;
    final float[] courtXs = new float[MAX_SITES], courtZs = new float[MAX_SITES], laneXs = new float[MAX_SITES], laneZs = new float[MAX_SITES];
    int nCourt, nLane;
    private final ModelInstance[] courtI = new ModelInstance[MAX_SITES], hoopI = new ModelInstance[MAX_SITES], hallI = new ModelInstance[MAX_SITES];
    private final float[] hallX = new float[MAX_SITES], hallZ = new float[MAX_SITES];
    // Zombie-Labor: hier werden die Zombie-Wellen ausgeloest
    boolean labOk;
    float labX, labZ;
    private ModelInstance labI;
    // Casino-Gebaeude (Spiele wie in der Handy-App)
    boolean casOk;
    float casX, casZ;
    int nCas;
    final float[] casXs = new float[3], casZs = new float[3];
    private final ModelInstance[] casI = new ModelInstance[3];

    // GPS
    int gpsType = -1; // 0 Taxi(Fahrzeug) 1 Autoverwertung 2 Basketball 3 Bowling
    Vehicle gpsVehicle;
    private final float[][] markerPool = new float[40][5];
    private int markerUsed;
    private final Color gpsColor = new Color(1f, 0.85f, 0.1f, 1);
    private boolean wasZEnd;
    private float menuCd;

    // Eingabe (Overlay-Spiele)
    static final int MAXP = 4;
    private final float[] ptx = new float[MAXP], pty = new float[MAXP];
    private final boolean[] pd = new boolean[MAXP], pdPrev = new boolean[MAXP];
    /** Rechtecke {x0,y0,x1,y1} in Pixeln (y oben = gross), vom Spiel in layout() gesetzt. */
    final float[] rMain = new float[4], rAlt = new float[4], rLeft = new float[4], rRight = new float[4], rExit = new float[4];
    /** Debug: so lange halte ich den grossen Knopf noch. */
    public float debugMain;
    boolean mainDown, mainPressed, mainReleased, altPressed, altDown, leftDown, rightDown, exitPressed;
    private boolean mainWasDown;
    /** Horizontale Wischbewegung (Pixel) ausserhalb der Knoepfe seit dem letzten Poll. */
    float dragDx, dragDy;
    private final float[] ptxPrev = new float[MAXP], ptyPrev = new float[MAXP];

    float settleDummy;
    private final TouchControls.MenuTouchHandler handler = (x, y) -> active != null;

    public Minigames(GameWorld world) {
        this.w = world;
        try { prefs = Gdx.app != null ? Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS)) : null; } catch (Throwable ignored) { }
        if (prefs != null) {
            bestBasket = Math.max(bestBasket, prefs.getInteger("bb", 0)); bestBowl = Math.max(bestBowl, prefs.getInteger("bowl", 0)); bestWave = Math.max(bestWave, prefs.getInteger("wave", 0));
            bestKills = prefs.getInteger("kills", 0); carsSold = prefs.getInteger("sold", 0); strikesTotal = prefs.getInteger("strikes", 0);
            basketsTotal = prefs.getInteger("baskets", 0);
            bestRaceMs = prefs.getInteger("race", 0);
            bestRundeMs = prefs.getInteger("runde", 0); bestInselMs = prefs.getInteger("insel", 0);
            bestPizza = prefs.getInteger("pizza", 0);
            bestRange = prefs.getInteger("range", 0);
            Freizeit.laden(prefs);
        }
        zombieActive = false;
        Sites.build();

        CityMap city = world.city;
        Vector3 anchor = new Vector3(city.playerSpawn);
        CityMap.PointOfInterest sp = city.nearestPoi("spawn", anchor);
        if (sp != null) anchor.set(sp.pos);
        float[] o = new float[2];
        float[][] an = anchors(city, anchor);
        for (int i = 0; i < an.length && nCourt < HAUPT; i++) {
            if (!Sites.find(city, an[i][0], an[i][1], 3, 3, i == 0 ? 3 : 2, 140, -1, o) || tooClose(courtXs, courtZs, nCourt, o)) continue;
            platzBauen(city, o);
        }
        for (int i = 0; i < an.length && nLane < HAUPT; i++) {
            if (!Sites.find(city, an[i][0], an[i][1], 3, 3, 4, 160, -1, o) || tooClose(laneXs, laneZs, nLane, o)) continue;
            halleBauen(city, o);
        }
        for (int i = 0; i < an.length && !labOk; i++) {
            int i3 = (i + 3) % an.length;
            if (!(Sites.find(city, an[i3][0], an[i3][1], 2, 2, 6, 200, CityMap.D_INDUSTRIAL, o) || Sites.find(city, an[i3][0], an[i3][1], 2, 2, 6, 200, -1, o))) continue;
            Sites.belegen(city,o,2,2,false);
            labOk = true; labX = o[0]; labZ = o[1];
            city.pois.add(new CityMap.PointOfInterest("lab", "Zombie-Labor", labX, labZ - Sites.LAB_S / 2f));
            float gy = Sites.ground(w, labX, labZ);
            labI = new ModelInstance(Sites.lab);
            labI.transform.setToTranslation(labX, gy, labZ);
            Sites.labColliders(city, labX, gy, labZ);
        }
        // Casino: im Zentrum (Downtown), sonst nahe Start
        if (Sites.find(city, anchor.x, anchor.z, 3, 3, 3, 200, CityMap.D_DOWNTOWN, o) || Sites.find(city, anchor.x, anchor.z, 3, 3, 3, 200, -1, o)) {
            casinoBauen(city, o, "Casino Goldklee");
        }
        inseln(city, o);
        courtOk = nCourt > 0; laneOk = nLane > 0;
        if (courtOk) { courtPos[0] = courtXs[0]; courtPos[1] = courtZs[0]; }
        if (laneOk) { lanePos[0] = laneXs[0]; lanePos[1] = laneZs[0]; }
        chop = new ChopShop(this);
        zombies = new ZombieMode(this);
        race = new Race(this);
        pizza = new Pizza(this);
        range = new Range(this);
        CityMap.PointOfInterest ws0 = city.nearestPoi("weapon_shop", anchor);
        if (ws0 != null) range.init(ws0.pos.x, ws0.pos.z); else range.init(anchor.x, anchor.z);
        for (int[] p : new int[][]{{444, 808}, {620, 210}, {804, 474}}) range.init(CityMap.cellCenter(p[0]), CityMap.cellCenter(p[1]));
        if (System.getenv("BLOCKCITY_SCENARIO") != null) for (CityMap.PointOfInterest q : city.pois)
            if ("basketball bowling casino range lab".contains(q.type)) System.out.println("[ORT] " + q.type + " " + CityMap.cellOf(q.pos.x) + "," + CityMap.cellOf(q.pos.z));
        basketball = new Basketball(this);
        bowling = new Bowling(this);
        freizeit = new Freizeit(this);
    }

    private void platzBauen(CityMap city, float[] o) {
        Sites.belegen(city,o,3,3,false);
        int k = nCourt++;
        courtXs[k] = o[0]; courtZs[k] = o[1];
        city.pois.add(new CityMap.PointOfInterest("basketball", "Basketballplatz", o[0], o[1]));
        courtI[k] = new ModelInstance(Sites.court); hoopI[k] = new ModelInstance(Sites.hoop);
        courtI[k].transform.setToTranslation(o[0], Sites.ground(w, o[0], o[1]), o[1]);
        hoopI[k].transform.set(courtI[k].transform);
    }
    private void halleBauen(CityMap city, float[] o) {
        Sites.belegen(city,o,3,3,false);
        int k = nLane++;
        float hx = o[0], hz = o[1] - Sites.HALL_D / 2f; // Halle fuellt den Block (24 m), Eingang bei -Z
        hallX[k] = hx; hallZ[k] = hz;
        laneXs[k] = hx + Sites.HALL_LANE_X; laneZs[k] = hz + Sites.HALL_FOUL;
        city.pois.add(new CityMap.PointOfInterest("bowling", "Bowlinghalle", laneXs[k], laneZs[k]));
        float gy = Sites.ground(w, hx, o[1]);
        hallI[k] = new ModelInstance(Sites.hall);
        hallI[k].transform.setToTranslation(hx, gy, hz);
        Sites.hallColliders(city, hx, gy, hz);
    }
    private void casinoBauen(CityMap city, float[] o, String name) {
        Sites.belegen(city,o,3,3,false);
        int k = nCas++;
        casXs[k] = o[0]; casZs[k] = o[1] + 1f;
        if (k == 0) { casOk = true; casX = casXs[0]; casZ = casZs[0]; }
        city.pois.add(new CityMap.PointOfInterest("casino", name, casXs[k], casZs[k] - Sites.CAS_D / 2f));
        float gy = Sites.ground(w, casXs[k], casZs[k]);
        casI[k] = new ModelInstance(Sites.casino);
        casI[k].transform.setToTranslation(casXs[k], gy, casZs[k]);
        Sites.casinoColliders(city, casXs[k], gy, casZs[k]);
    }

    /** Auf den äusseren Inseln stelle ich die gleichen Orte nochmals auf, damit ich nicht immer zurück in die Stadt muss. */
    private void inseln(CityMap city, float[] o) {
        for (int[] p : new int[][]{{650, 655}, {170, 690}, {830, 190}, {810, 456}, {592, 440}, {400, 415}})
            if (nCourt < MAX_SITES && frei(city, p, o) && !tooClose(courtXs, courtZs, nCourt, o)) platzBauen(city, o);
        for (int[] p : new int[][]{{660, 640}, {180, 676}, {820, 160}, {815, 462}})
            if (nLane < MAX_SITES && frei(city, p, o) && !tooClose(laneXs, laneZs, nLane, o)) halleBauen(city, o);
        if (frei(city, new int[]{640, 180}, o)) casinoBauen(city, o, "Casino Seerose");
        if (frei(city, new int[]{836, 170}, o)) casinoBauen(city, o, "Casino Hochwil");
    }
    private static boolean frei(CityMap city, int[] p, float[] o) {
        return Sites.find(city, CityMap.cellCenter(p[0]), CityMap.cellCenter(p[1]), 3, 3, 1, 70, -1, o);
    }

    /** Ankerpunkte fuer mehrere Standorte: Start, dann Autohaeuser und Spitaeler (verteilt ueber Stadt und Inseln). */
    static float[][] anchors(CityMap city, Vector3 spawn) {
        com.badlogic.gdx.utils.Array<float[]> a = new com.badlogic.gdx.utils.Array<>();
        a.add(new float[]{spawn.x, spawn.z});
        a.add(new float[]{610*CityMap.CELL,173*CityMap.CELL});
        a.add(new float[]{427*CityMap.CELL,630*CityMap.CELL});
        a.add(new float[]{595*CityMap.CELL,432*CityMap.CELL});
        for (CityMap.PointOfInterest p : city.pois) if ("car_shop".equals(p.type) || "hospital".equals(p.type)) a.add(new float[]{p.pos.x, p.pos.z});
        return a.toArray(float[].class);
    }

    /** true, wenn o naeher als 400 m an einem schon gesetzten Standort liegt. */
    static boolean tooClose(float[] xs, float[] zs, int n, float[] o) {
        for (int i = 0; i < n; i++) { float dx = xs[i] - o[0], dz = zs[i] - o[1]; if (dx * dx + dz * dz < 400f * 400f) return true; }
        return false;
    }

    /** Waehlt fuer Basketball/Bowling jeweils den naechsten Standort. */
    private void pickNearest() {
        float px = w.player.pos.x, pz = w.player.pos.z, best = Float.MAX_VALUE;
        for (int i = 0; i < nCas; i++) { float dx = casXs[i] - px, dz = casZs[i] - pz, d = dx * dx + dz * dz; if (d < best) { best = d; casX = casXs[i]; casZ = casZs[i]; } }
        best = Float.MAX_VALUE;
        for (int i = 0; i < nCourt; i++) { float dx = courtXs[i] - px, dz = courtZs[i] - pz, d = dx * dx + dz * dz; if (d < best) { best = d; courtPos[0] = courtXs[i]; courtPos[1] = courtZs[i]; } }
        best = Float.MAX_VALUE;
        for (int i = 0; i < nLane; i++) { float dx = laneXs[i] - px, dz = laneZs[i] - pz, d = dx * dx + dz * dz; if (d < best) { best = d; lanePos[0] = laneXs[i]; lanePos[1] = laneZs[i]; } }
    }

    // ---------------- Installation ----------------
    public static void install(GameScreen s) {
        Minigames mg = get(s.world);
        if (mg == null) return;
        mg.screen = s;
        s.hud.overlays.add(mg);
        MgScenario sc = MgScenario.create(mg);
        if (sc != null) s.hud.overlays.add(sc);
        TouchControls.TouchButton b = s.touch.addButton("zombieEnd", "ENDE", -0.07f, 0.76f, 0.055f, TouchControls.ALWAYS);
        b.visible = false;
    }

    // ---------------- Prefs ----------------
    void save() {
        if (prefs == null) return;
        prefs.putInteger("bb", bestBasket); prefs.putInteger("bowl", bestBowl); prefs.putInteger("wave", bestWave);
        prefs.putInteger("kills", bestKills); prefs.putInteger("sold", carsSold); prefs.putInteger("strikes", strikesTotal);
        prefs.putInteger("baskets", basketsTotal);
        prefs.putInteger("race", bestRaceMs);
        prefs.putInteger("runde", bestRundeMs); prefs.putInteger("insel", bestInselMs);
        prefs.putInteger("pizza", bestPizza);
        prefs.putInteger("range", bestRange);
        Freizeit.sichern(prefs);
        prefs.flush();
    }

    // ---------------- Spiele starten / beenden ----------------
    void startGame(Game g) {
        if (active != null || screen == null) return;
        MenuUi.close();
        active = g;
        w.paused = true;
        screen.touch.menuHandler = handler;
        screen.hud.hideHud = true;
        screen.hud.showBigMap = false;
        for (TouchControls.TouchButton b : screen.touch.buttons) { b.held = false; }
        screen.touch.joyPointer = -1;
        w.camera.override = true;
        for (int i = 0; i < MAXP; i++) { pd[i] = pdPrev[i] = Gdx.input.isTouched(i); ptxPrev[i] = ptx[i] = Gdx.input.getX(i); ptyPrev[i] = pty[i] = Gdx.graphics.getHeight() - Gdx.input.getY(i); }
        mainWasDown = false;
        g.begin();
        if (g.kennung() != null) ch.blockcity.netz.Truppe.spielBeginnt();
    }

    boolean laeuft(Game g) { return active == g; }

    // ---------------- Zusammen spielen ----------------
    public static String spielName(String k) {
        return switch (k) { case "basketball" -> "Basketball"; case "bowling" -> "Bowling"; case "minigolf" -> "Minigolf"; case "ski" -> "Skirennen"; case "angeln" -> "Wettangeln"; case "pizza" -> "Pizza-Kurier"; case "stand" -> "Schiessstand";
            case "billard" -> "Billard"; case "darts" -> "Darts"; case "vierer" -> "Viererreihe"; case "zombies" -> "Zombies"; default -> k; };
    }
    /** Laufendes Spiel um Punkte oder null. */
    public String spiel() { return active != null ? active.kennung() : pizza.active ? "pizza" : range.active ? "stand" : null; }
    public int spielWert() { return active != null ? active.wert() : pizza.active ? pizza.earned : range.score; }
    public String spielText() { return active != null ? active.stand() : pizza.active ? pizza.delivered + " PIZZEN, " + pizza.earned + " CHF" : range.score + " PUNKTE"; }
    public boolean spielEnde() { return active != null ? active.zuEnde() : pizza.active ? pizza.done : range.done; }
    /** Ein Mitspieler hat ein Spiel begonnen, ich spiele am gleichen Ort dasselbe. */
    public boolean mitspielen(String k, float x, float z) {
        if (isBusy() || w.player.dead) return false;
        if (w.player.vehicle != null && !k.equals("pizza")) w.player.exitVehicle(w);
        switch (k) {
            case "basketball" -> { int i = nah(courtXs, courtZs, nCourt, x, z); if (i < 0) return false; courtPos[0] = courtXs[i]; courtPos[1] = courtZs[i]; startGame(basketball); }
            case "bowling" -> { int i = nah(laneXs, laneZs, nLane, x, z); if (i < 0) return false; lanePos[0] = laneXs[i]; lanePos[1] = laneZs[i]; startGame(bowling); }
            case "minigolf", "ski", "angeln" -> { if (!freizeit.starte(k, x, z)) return false; }
            case "pizza" -> { if (w.player.vehicle instanceof ch.blockcity.netz.Geist) w.player.exitVehicle(w); pizza.start(); }
            case "stand" -> { w.player.pos.set(x, w.groundHeight(x, z, 2), z); range.naechster(); range.start(); }
            default -> { return false; }
        }
        return isBusy();
    }
    private static int nah(float[] xs, float[] zs, int n, float x, float z) {
        int best = -1; float bd = 200 * 200;
        for (int i = 0; i < n; i++) { float d = (xs[i] - x) * (xs[i] - x) + (zs[i] - z) * (zs[i] - z); if (d < bd) { bd = d; best = i; } }
        return best;
    }
    public boolean partieStarten(String k) {
        if (isBusy() || w.player.dead) return false;
        if (w.player.vehicle != null) w.player.exitVehicle(w);
        startGame(k.equals("darts") ? freizeit.darts : freizeit.billard);
        return active != null;
    }
    public boolean zombiesLaufen() { return zombies.active; }
    public void zombiesHelfen(int chef) { zombies.helfen(chef); }
    public boolean rennenWartet() { return race.wartet(); }
    public boolean inselrunde() { return race.active && race.insel; }
    public String rennenDaten() { return race.daten(); }
    public boolean rennenMit(String daten, float x, float z, int nr) { return race.mitfahren(daten, x, z, nr); }
    /** Nachricht eines Mitspielers zu Zombies oder Rennen. */
    public void post(ch.blockcity.netz.Mitspieler m, String[] p) { if (p[1].startsWith("Z")) zombies.post(m, p); else race.post(m, p); }
    public void chefWeg() { if (zombies.hilft != 0) zombies.hilfeEnde("Der Gastgeber ist gegangen"); }
    void endGame() {
        if (active == null) return;
        active = null;
        if (ch.blockcity.netz.Netz.inst != null && !"vierer".equals(ch.blockcity.netz.Netz.inst.truppe.partie)) ch.blockcity.netz.Netz.inst.truppe.partieEnde(true);
        w.paused = false;
        w.player.aiming = false;
        if (screen != null) {
            if (screen.touch.menuHandler == handler) screen.touch.menuHandler = null;
            screen.hud.hideHud = false;
        }
        w.camera.override = false;
        w.camera.overrideUp.set(Vector3.Y);
        w.camera.snapTo(w);
        save();
    }

    public void startBasketball() { if (courtOk) startGame(basketball); }
    public void startBowling() { if (laneOk) startGame(bowling); }
    public void startZombies() { MenuUi.close(); zombies.start(); }
    /** Setzt die GPS-Route zum Zombie-Labor (die Wellen startet man dort am Pult). */
    public void routeToLab() {
        if (!labOk) return;
        ch.blockcity.nav.Navigator n = ch.blockcity.nav.Navigator.get(w);
        if (n != null) { n.setWaypoint(labX, labZ - Sites.LAB_S / 2f - 2f, "Zombie-Labor"); n.refresh(w); }
        w.toast("GPS: Zombie-Labor. Dort den roten Knopf drücken.", 3f, new Color(0.4f, 1f, 0.4f, 1f));
    }

    // ---------------- Update (Welt laeuft) ----------------
    @Override
    public void update(GameWorld world, float dt) {
        if (menuCd > 0) menuCd -= dt;
        // Zombie-Ende-Knopf (Rising Edge, da TouchButton.pressed vor update zurueckgesetzt wird)
        if (screen != null) {
            TouchControls.TouchButton zb = screen.touch.get("zombieEnd");
            if (zb != null) {
                boolean resultOpen = race.active && race.phase == Race.DONE || pizza.active && pizza.done || range.active && range.done; // Ergebnis hat FERTIG
                zb.visible = (zombies.active || zombies.hilft != 0 || race.active || pizza.active || range.active) && active == null && !resultOpen;
                // Im Auto liegt oben rechts der Tacho: dort wäre das X verdeckt, darum links neben die Lenkung
                if (w.player.vehicle != null) screen.touch.moveButton("zombieEnd", 0.3f, 0.5f);
                else screen.touch.moveButton("zombieEnd", -0.07f, 0.76f);
                boolean h = zb.held && zb.visible;
                if (h && !wasZEnd) { if (race.active) race.end(true); else if (pizza.active) pizza.end(); else if (range.active) range.end(); else if (zombies.hilft != 0) zombies.hilfeEnde(null); else zombies.end(false); }
                wasZEnd = h;
            }
        }
        zombies.update(dt);
        race.update(dt);
        pizza.update(dt);
        range.update(dt);
        chop.update(dt);
        if (active == null) pickNearest();
        if (w.player.dead || w.player.vehicle != null || zombies.active || zombies.hilft != 0 || active != null) { checkTaxi(); return; }
        if (freizeit.update(dt)) return;
        float px = w.player.pos.x, pz = w.player.pos.z;
        if (courtOk) {
            float dx = px - courtPos[0], dz = pz - courtPos[1];
            if (Math.abs(dx) < 7.5f && Math.abs(dz) < 10.5f) {
                w.player.claimAction("BASKETBALL");
                if (w.controls.actionPressed) { w.controls.actionPressed = false; startBasketball(); return; }
            }
        }
        if (casOk) {
            float dx = px - casX, dz = pz - casZ;
            if (Math.abs(dx) < Sites.CAS_W / 2f - 0.5f && Math.abs(dz) < Sites.CAS_D / 2f - 0.5f && amSpieltisch(dx, dz)) {
                w.player.claimAction("CASINO");
                if (w.controls.actionPressed) { w.controls.actionPressed = false; ch.blockcity.activities.PhoneHud.openCasino(); return; }
            }
        }
        if (labOk) {
            float dx = px - labX, dz = pz - (labZ + Sites.LAB_CONSOLE_Z);
            if (Math.abs(dx) < 2.2f && dz > -2.4f && dz < 0f) {
                w.player.claimAction("ZOMBIES");
                if (w.controls.actionPressed) { w.controls.actionPressed = false; startZombies(); return; }
            }
        }
        if (laneOk) {
            float dx = px - lanePos[0], dz = pz - lanePos[1];
            if (Math.abs(dx) < 3.5f && dz > -4.5f && dz < 2.5f) {
                w.player.claimAction("BOWLING");
                if (w.controls.actionPressed) { w.controls.actionPressed = false; startBowling(); return; }
            }
        }
    }

    private void checkTaxi() {
        // Marker auf ein gerufenes Taxi entfernen, sobald man drin sitzt
        if (gpsType == 0 && (gpsVehicle == null || gpsVehicle.removed || w.player.vehicle == gpsVehicle)) { gpsType = -1; gpsVehicle = null; }
    }

    // ---------------- Ereignisse ----------------
    @Override
    public void onActorKilled(GameWorld world, Actor victim, Actor killer) {
        zombies.onKilled(victim, killer);
    }

    @Override
    public void onPlayerEnteredVehicle(GameWorld world, Vehicle v) {
        if (zombies.active || active != null) return;
        // Taxi-Job startet nicht mehr automatisch beim Einsteigen, nur noch über das Handy (Aktivitäten)
    }

    @Override
    public void onPlayerRespawn(GameWorld world) { }

    /** Startpunkt der grossen Inselrunde. */
    public void inselStart(com.badlogic.gdx.math.Vector3 out) { race.inselStart(out); }
    public static com.badlogic.gdx.utils.FloatArray debugPfad() { return Race.pfad; }
    public boolean debugTor(com.badlogic.gdx.math.Vector3 o) { return race.debugTor(o); }
    public static String inselZeit() { return bestInselMs == 0 ? "noch nie gefahren" : Race.fmt(bestInselMs / 1000f); }
    public void debugRaceFinish() { race.debugFinish(); }
    public void debugRaceStart() { race.start(); }
    public void debugZombieStart() { zombies.start(); }

    private void startJob(ch.blockcity.missions.Mission m, String msg) {
        MissionSystem ms = MissionSystem.get(w);
        MenuUi.close();
        if (ms != null) { ms.begin(m); w.toast(msg, 3.5f); }
    }

    // ---------------- Für die Handy-App AUFTRÄGE ----------------
    public static final int A_TAXI = 0, A_CHOP = 1, A_BASKET = 2, A_BOWL = 3, A_ZOMBIE = 4, A_RENNEN = 5, A_PIZZA = 6, A_STAND = 7, A_GOLF = 8, A_ANGELN = 9, A_RUMMEL = 10;

    /** Taste M: Die Aktivitäten stehen jetzt in der Handy-App AUFTRÄGE. */
    public void openMenu() {
        if (isBusy()) { w.toast("Aktivität läuft: Der X-Knopf beendet sie", 2.5f); return; }
        ch.blockcity.activities.PhoneHud.openAuftraege();
    }

    /** Nächster Standort einer Aktivität, false wenn sie überall geht. */
    public boolean ort(int typ, float[] xz) {
        if (active == null) pickNearest();
        switch (typ) {
            case A_CHOP: xz[0] = chop.x; xz[1] = chop.z; return chop.ok;
            case A_BASKET: xz[0] = courtPos[0]; xz[1] = courtPos[1]; return courtOk;
            case A_BOWL: xz[0] = lanePos[0]; xz[1] = lanePos[1]; return laneOk;
            case A_ZOMBIE: xz[0] = labX; xz[1] = labZ - Sites.LAB_S / 2f - 2f; return labOk;
            case A_STAND: xz[0] = range.x; xz[1] = range.z; return range.ok;
            case A_GOLF: { int i = freizeit.golfNah(); if (i < 0) return false; xz[0] = freizeit.golf[i][0]; xz[1] = freizeit.golf[i][1] - 10; return true; }
            case A_ANGELN: { int i = freizeit.uferNah(); if (i < 0) return false; xz[0] = freizeit.ufer[i][0]; xz[1] = freizeit.ufer[i][1]; return true; }
            case A_RUMMEL: xz[0] = freizeit.rummel.x; xz[1] = freizeit.rummel.z - 27; return freizeit.rummel.da;
            default: return false;
        }
    }

    /** Beschriftung des Startknopfs oder null, wenn ich zuerst hinfahren muss. */
    public String startText(int typ) {
        switch (typ) {
            case A_TAXI: return VehicleSpawner.isTaxi(w.player.vehicle) ? "STARTEN" : "TAXI SUCHEN";
            case A_RENNEN: return w.player.vehicle != null && !w.player.vehicle.isAircraft() ? "STARTEN" : null;
            case A_PIZZA: case A_STAND: return "STARTEN";
            case A_BASKET: case A_BOWL: return ort(typ, naehe) && w.player.vehicle == null && Vector3.dst2(naehe[0], 0, naehe[1], w.player.pos.x, 0, w.player.pos.z) < 20f * 20f ? "STARTEN" : null;
            default: return null;
        }
    }
    private final float[] naehe = new float[2];

    public void starte(int typ) {
        ch.blockcity.verkehr.Netzplan.frei(w);
        switch (typ) {
            case A_TAXI:
                if (VehicleSpawner.isTaxi(w.player.vehicle)) startJob(Jobs.taxi(), "Taxi-Job: Fahrgäste abholen"); else callTaxi();
                break;
            case A_RENNEN: race.start(); break;
            case A_PIZZA: pizza.start(); break;
            case A_STAND: range.start(); break;
            case A_BASKET: startBasketball(); break;
            case A_BOWL: startBowling(); break;
            default: break;
        }
    }

    /** Welche Autos die Autoverwertung gerade besonders gut bezahlt. */
    public String wunschliste() {
        StringBuilder b = new StringBuilder();
        for (String id : chop.wish) {
            ch.blockcity.vehicles.VehicleType t = ch.blockcity.vehicles.VehicleType.get(id);
            if (b.length() > 0) b.append(", ");
            b.append(t != null ? t.displayName : id);
        }
        return b.toString();
    }
    public static String raceTime() { return Race.fmt(bestRaceMs / 1000f); }

    void setGps(int type, Vehicle v) {
        String[] n = {"Taxi", "Autoverwertung", "Basketballplatz", "Bowlingbahn"};
        ch.blockcity.nav.Navigator nav = ch.blockcity.nav.Navigator.get(w);
        if (type > 0 && nav != null) { // GPS-Route ueber den Navigator
            float gx = type == 1 ? chop.x : type == 2 ? courtPos[0] : lanePos[0], gz = type == 1 ? chop.z : type == 2 ? courtPos[1] : lanePos[1];
            nav.setWaypoint(gx, gz, n[type]);
            nav.refresh(w);
            gpsType = -1; gpsVehicle = null;
            w.toast("GPS-Route: " + n[type], 2.5f, gpsColor);
            return;
        }
        gpsType = type; gpsVehicle = v;
        w.toast("Marker gesetzt: " + n[type], 2.5f, gpsColor);
    }

    /** Grund, warum gerade kein Taxi kommt, sonst null: Fahndung, Bandenstreit oder Zombie-Apokalypse. */
    public static String taxiBlock(GameWorld w) {
        if (w.wantedLevel > 0) return "Mit Fahndung fährt kein Taxi!"; String kn = ch.blockcity.knast.Gefaengnis.sperre(w); if (kn != null) return kn;
        ch.blockcity.activities.Activities a = ch.blockcity.activities.Activities.get(w);
        if (a != null && a.gangs.anyHostile()) return "Du hast Streit mit einer Bande, kein Taxi!";
        Minigames m = get(w);
        if (m != null && m.zombies.active) return "Zombie-Apokalypse: Taxis fahren nicht!";
        return null;
    }

    void callTaxi() {
        String no = taxiBlock(w);
        if (no != null) { w.toast(no, 2.5f); return; }
        Vector3 p = w.player.pos;
        float yaw = 0;
        boolean ok = false;
        float x = p.x, z = p.z;
        for (int i = 0; i < 60 && !ok; i++) {
            float a = w.rnd.nextFloat() * MathUtils.PI2, d = 35f + w.rnd.nextFloat() * 70f;
            x = p.x + MathUtils.cos(a) * d; z = p.z + MathUtils.sin(a) * d;
            int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
            if (w.city.tile(cx, cz) != CityMap.ROAD) continue;
            boolean ew = w.city.isRoad(cx - 1, cz) && w.city.isRoad(cx + 1, cz);
            boolean ns = w.city.isRoad(cx, cz - 1) && w.city.isRoad(cx, cz + 1);
            if (!ew && !ns) continue;
            yaw = ew ? MathUtils.PI / 2f : 0f;
            x = CityMap.cellCenter(cx); z = CityMap.cellCenter(cz);
            ok = true;
        }
        if (!ok) { w.toast("Kein Taxi in der Nähe frei.", 2.5f); return; }
        Vehicle t = VehicleSpawner.spawnCar(w, "taxi", x, z, yaw, null);
        setGps(0, t);
    }

    // ---------------- Eingabe-Poll ----------------
    private static boolean inRect(float[] r, float x, float y) { return x >= r[0] && x <= r[2] && y >= r[1] && y <= r[3]; }

    private void poll(float H) {
        boolean anyAlt = false, anyMain = false, pressMain = false, anyLeft = false, anyRight = false;
        altPressed = false; exitPressed = false; dragDx = dragDy = 0f;
        for (int i = 0; i < MAXP; i++) {
            pdPrev[i] = pd[i];
            pd[i] = Gdx.input.isTouched(i);
            if (pd[i]) { ptx[i] = Gdx.input.getX(i); pty[i] = H - Gdx.input.getY(i); }
            if (!pd[i]) continue;
            boolean fresh = !pdPrev[i];
            float x = ptx[i], y = pty[i];
            if (!pdPrev[i] || inRect(rMain, x, y) || inRect(rLeft, x, y) || inRect(rRight, x, y) || inRect(rAlt, x, y) || inRect(rExit, x, y)) { /* kein Wischen */ }
            else { dragDx += x - ptxPrev[i]; dragDy += y - ptyPrev[i]; }
            ptxPrev[i] = x; ptyPrev[i] = y;
            if (inRect(rMain, x, y)) { anyMain = true; if (fresh) pressMain = true; }
            if (inRect(rAlt, x, y)) anyAlt = true;
            if (inRect(rLeft, x, y)) anyLeft = true;
            if (inRect(rRight, x, y)) anyRight = true;
            if (fresh && inRect(rAlt, x, y)) altPressed = true;
            if (fresh && inRect(rExit, x, y)) exitPressed = true;
        }
        Input in = Gdx.input;
        if (in.isKeyPressed(Input.Keys.SPACE)) { anyMain = true; if (in.isKeyJustPressed(Input.Keys.SPACE)) pressMain = true; }
        if (in.isKeyJustPressed(Input.Keys.TAB) || in.isKeyJustPressed(Input.Keys.O)) altPressed = true;
        if (in.isKeyPressed(Input.Keys.LEFT) || in.isKeyPressed(Input.Keys.A)) anyLeft = true;
        if (in.isKeyPressed(Input.Keys.RIGHT) || in.isKeyPressed(Input.Keys.D)) anyRight = true;
        altDown = anyAlt || in.isKeyPressed(Input.Keys.TAB) || in.isKeyPressed(Input.Keys.O);
        if (debugMain > 0) { if (!mainWasDown) pressMain = true; anyMain = true; debugMain -= Gdx.graphics.getDeltaTime(); }
        mainPressed = pressMain;
        mainReleased = mainWasDown && !anyMain;
        mainWasDown = anyMain;
        mainDown = anyMain;
        leftDown = anyLeft; rightDown = anyRight;
    }

    /** Fuer Skripttests: Eingaben direkt setzen (ueberschreibt naechsten poll nicht, daher separat genutzt). */
    boolean scripted;

    // ---------------- Overlay (Zeichnen + pausierte Spiele) ----------------
    @Override
    public void draw(GameWorld world, Hud hud) {
        if (active != null) {
            float W = hud.W(), H = hud.H();
            if (world.controls.menuPressed) { world.controls.menuPressed = false; active.onBack(); }
            if (active == null) return;
            active.layout(W, H);
            if (!scripted) poll(H);
            float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
            world.paused = true;
            active.update(dt);
            if (active != null) active.draw(hud);
            return;
        }
        ch.blockcity.world.Gipfel.get(world).rennen.drawHud(world, hud);
        zombies.drawHud(hud);
        race.drawHud(hud);
        pizza.drawHud(hud);
        range.drawHud(hud);
        chop.drawHud(hud);
    }

    // ---------------- 3D + Karte ----------------
    private void marker(Hud hud, float x, float z, float r, float g, float b) {
        if (hud == null || markerUsed >= markerPool.length) return;
        float[] m = markerPool[markerUsed++];
        m[0] = x; m[1] = z; m[2] = r; m[3] = g; m[4] = b;
        hud.markers.add(m);
    }

    @Override
    public void render3d(GameWorld world, RenderContext ctx) {
        markerUsed = 0;
        Hud hud = screen != null ? screen.hud : null;
        for (int i = 0; i < nCourt; i++) {
            ctx.draw(courtI[i], tmp3(courtXs[i], courtZs[i]), 20f);
            ctx.draw(hoopI[i], tmp3(courtXs[i], courtZs[i] + 8f), 8f);
            marker(hud, courtXs[i], courtZs[i], 1f, 0.55f, 0.15f);
        }
        for (int i = 0; i < nCas; i++) {
            ctx.draw(casI[i], tmp3(casXs[i], casZs[i]), 16f);
            marker(hud, casXs[i], casZs[i] - Sites.CAS_D / 2f, 1f, 0.8f, 0.2f);
        }
        if (labOk) {
            ctx.draw(labI, tmp3(labX, labZ), 12f);
            if (!zombies.active) marker(hud, labX, labZ, 0.3f, 1f, 0.35f);
        }
        for (int i = 0; i < nLane; i++) {
            ctx.draw(hallI[i], tmp3(hallX[i], hallZ[i] + Sites.HALL_D / 2f), 18f);
            marker(hud, laneXs[i], laneZs[i], 0.9f, 0.3f, 0.5f);
        }
        freizeit.render3d(ctx);
        chop.render3d(ctx, hud);
        if (active != null) active.render3d(ctx);
        zombies.render3d(ctx);
        race.render3d(ctx);
        pizza.render3d(ctx);
        range.render3d(ctx);
        // GPS
        if (gpsType >= 0 && active == null) {
            float gx, gz;
            if (gpsType == 0) {
                if (gpsVehicle == null || gpsVehicle.removed) { gpsType = -1; return; }
                gx = gpsVehicle.pos.x; gz = gpsVehicle.pos.z;
            } else if (gpsType == 1) { gx = chop.x; gz = chop.z; }
            else if (gpsType == 2) { gx = courtPos[0]; gz = courtPos[1]; }
            else { gx = lanePos[0]; gz = lanePos[1]; }
            float dx = gx - world.player.pos.x, dz = gz - world.player.pos.z;
            if (dx * dx + dz * dz < 10f * 10f && gpsType != 0) { gpsType = -1; return; }
            MarkerRenderer mr = MarkerRenderer.get();
            float gy = world.groundHeight(gx, gz, 0f);
            mr.pillar(ctx, gx, gy, gz, 1.5f, 90f, gpsColor);
            mr.arrow(ctx, gx, gy + 6f, gz, 1.5f, gpsColor);
            marker(hud, gx, gz, 1f, 0.9f, 0.1f);
        }
    }

    private final Vector3 t3 = new Vector3();
    Vector3 tmp3(float x, float z) { return t3.set(x, 0, z); }

    /** Stehe ich an einem Tisch, an den Automaten oder an der Kasse des Casinos? */
    private static boolean amSpieltisch(float x, float z) {
        if (z > Sites.CAS_D / 2f - 3f && Math.abs(x) < 9.5f) return true;
        if (Math.abs(x) < 3.2f && z > 4.3f && z < 7.6f) return true;
        float ax = Math.abs(x) - 5.5f;
        return Math.abs(ax) < 3f && (Math.abs(z + 2.5f) < 2.3f || Math.abs(z - 3f) < 2.2f);
    }
}
