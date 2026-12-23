package ch.blockcity.minigames;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuPanel;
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
    public static int bestBasket, bestBowl, bestWave, bestKills, carsSold, strikesTotal, basketsTotal, bestRaceMs, bestPizza, bestRange;

    /** Ein pausierendes Overlay-Spiel. */
    interface Game {
        void begin();
        void layout(float W, float H);
        void update(float dt);
        void draw(Hud hud);
        void render3d(RenderContext ctx);
        void onBack();
    }

    public static Minigames get(GameWorld w) { return w.system(Minigames.class); }

    /** true, wenn ein Minispiel/Aktivität läuft (für Zufallsereignisse). */
    public boolean isBusy() { return active != null || zombies.active || race.active || pizza.active || range.active; }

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
    final Pizza pizza;
    final Range range;
    final Color tmpC = new Color();

    // Standorte (Mitte in Weltmetern); site*Ok = gefunden
    final float[] courtPos = new float[2], lanePos = new float[2];
    boolean courtOk, laneOk;
    // Mehrere Standorte pro Ort: courtPos/lanePos zeigen jeweils auf den naechsten
    static final int MAX_SITES = 3;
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
    private ModelInstance casI;

    // GPS
    int gpsType = -1; // 0 Taxi(Fahrzeug) 1 Autoverwertung 2 Basketball 3 Bowling
    Vehicle gpsVehicle;
    private final float[][] markerPool = new float[16][5];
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
    boolean mainDown, mainPressed, mainReleased, altPressed, leftDown, rightDown, exitPressed;
    private boolean mainWasDown;
    /** Horizontale Wischbewegung (Pixel) ausserhalb der Knoepfe seit dem letzten Poll. */
    float dragDx;
    private final float[] ptxPrev = new float[MAXP];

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
            bestPizza = prefs.getInteger("pizza", 0);
            bestRange = prefs.getInteger("range", 0);
        }
        zombieActive = false;
        Sites.build();

        CityMap city = world.city;
        Vector3 anchor = new Vector3(city.playerSpawn);
        CityMap.PointOfInterest sp = city.nearestPoi("spawn", anchor);
        if (sp != null) anchor.set(sp.pos);
        float[] o = new float[2];
        float[][] an = anchors(city, anchor);
        for (int i = 0; i < an.length && nCourt < MAX_SITES; i++) {
            if (!Sites.find(city, an[i][0], an[i][1], 3, 3, i == 0 ? 3 : 2, 140, -1, o) || tooClose(courtXs, courtZs, nCourt, o)) continue;
            Sites.belegen(city,o,3,3,false);
            int k = nCourt++;
            courtXs[k] = o[0]; courtZs[k] = o[1];
            city.pois.add(new CityMap.PointOfInterest("basketball", "Basketballplatz", o[0], o[1]));
            courtI[k] = new ModelInstance(Sites.court); hoopI[k] = new ModelInstance(Sites.hoop);
            courtI[k].transform.setToTranslation(o[0], Sites.ground(w, o[0], o[1]), o[1]);
            hoopI[k].transform.set(courtI[k].transform);
        }
        for (int i = 0; i < an.length && nLane < MAX_SITES; i++) {
            if (!Sites.find(city, an[i][0], an[i][1], 3, 3, 4, 160, -1, o) || tooClose(laneXs, laneZs, nLane, o)) continue;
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
            Sites.belegen(city,o,3,3,false);
            casOk = true; casX = o[0]; casZ = o[1] + 1f;
            city.pois.add(new CityMap.PointOfInterest("casino", "Casino Goldklee", casX, casZ - Sites.CAS_D / 2f));
            float gy = Sites.ground(w, casX, casZ);
            casI = new ModelInstance(Sites.casino);
            casI.transform.setToTranslation(casX, gy, casZ);
            Sites.casinoColliders(city, casX, gy, casZ);
        }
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
        basketball = new Basketball(this);
        bowling = new Bowling(this);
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
        prefs.putInteger("pizza", bestPizza);
        prefs.putInteger("range", bestRange);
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
        for (int i = 0; i < MAXP; i++) { pd[i] = pdPrev[i] = Gdx.input.isTouched(i); }
        mainWasDown = false;
        g.begin();
    }

    void endGame() {
        if (active == null) return;
        active = null;
        w.paused = false;
        w.player.aiming = false;
        if (screen != null) {
            if (screen.touch.menuHandler == handler) screen.touch.menuHandler = null;
            screen.hud.hideHud = false;
        }
        w.camera.override = false;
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
                zb.visible = (zombies.active || race.active || pizza.active || range.active) && active == null && !resultOpen;
                // Im Auto liegt oben rechts der Tacho: dort wäre das X verdeckt, darum links neben die Lenkung
                if (w.player.vehicle != null) screen.touch.moveButton("zombieEnd", 0.3f, 0.5f);
                else screen.touch.moveButton("zombieEnd", -0.07f, 0.76f);
                boolean h = zb.held && zb.visible;
                if (h && !wasZEnd) { if (race.active) race.end(true); else if (pizza.active) pizza.end(); else if (range.active) range.end(); else zombies.end(false); }
                wasZEnd = h;
            }
        }
        zombies.update(dt);
        race.update(dt);
        pizza.update(dt);
        range.update(dt);
        chop.update(dt);
        if (active == null) pickNearest();
        if (w.player.dead || w.player.vehicle != null || zombies.active || active != null) { checkTaxi(); return; }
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

    public void debugRaceFinish() { race.debugFinish(); }
    public void debugRaceStart() { race.start(); }

    private void startJob(ch.blockcity.missions.Mission m, String msg) {
        MissionSystem ms = MissionSystem.get(w);
        MenuUi.close();
        if (ms != null) { ms.begin(m); w.toast(msg, 3.5f); }
    }

    // ---------------- Menue ----------------
    public void openMenu() {
        if (zombies.active || race.active || pizza.active || range.active) { w.toast("Aktivität läuft: Der X-Knopf beendet sie", 2.5f); return; }
        MenuPanel p = new MenuPanel("Aktivitäten");
        p.text = "Verdiene Geld und kaufe damit Autos im Autohaus und Waffen im Waffenladen. Wähle eine Aktivität:";
        p.add("Taxi fahren", "ca. CHF 100 bis 400 pro Fahrt", pp -> detail(0)).highlight = VehicleSpawner.isTaxi(w.player.vehicle);
        Vehicle pv = w.player.vehicle;
        if (VehicleSpawner.isAmbulance(pv)) p.add("Ambulanz-Dienst", "Schicht starten", pp -> startJob(Jobs.ambulance(), "Ambulanz: Patienten ins Spital bringen")).highlight = true;
        if (VehicleSpawner.isVan(pv)) p.add("Paketdienst", "Schicht starten", pp -> startJob(Jobs.parcel(), "Paketdienst: Pakete ausliefern")).highlight = true;
        p.add("Autos stehlen & verkaufen", chop.ok ? distStr(chop.x, chop.z) + "  bis ca. CHF 500" : "–", pp -> detail(1)).enabled = chop.ok;
        p.add("Basketball", courtOk ? distStr(courtPos[0], courtPos[1]) + "  bis CHF 300" : "–", pp -> detail(2)).enabled = courtOk;
        p.add("Bowling", laneOk ? distStr(lanePos[0], lanePos[1]) + "  bis CHF 300" : "–", pp -> detail(3)).enabled = laneOk;
        p.add("Strassenrennen", "Gold CHF 400, Auto nötig", pp -> detail(5));
        p.add("Pizza-Kurier", "ca. CHF 400 pro Runde", pp -> detail(6));
        p.add("Schiessstand", range.ok ? distStr(range.x, range.z) + "  Rekord " + bestRange : "Gratis Pistole", pp -> detail(7));
        p.add("Zombie-Modus", "Rekord Welle " + bestWave, pp -> detail(4));
        MenuUi.open(p);
    }

    void detailPublic(int t) { detail(t); }

    private final StringBuilder dsb = new StringBuilder();
    private String distStr(float x, float z) {
        float dx = x - w.player.pos.x, dz = z - w.player.pos.z;
        dsb.setLength(0);
        ch.blockcity.nav.Navigator.fmtDist(dsb, (float) Math.sqrt(dx * dx + dz * dz));
        return dsb.toString();
    }

    private void detail(int type) {
        MenuPanel p;
        if (type >= 1 && type <= 3 && (type != 1 || chop.ok) && (type != 2 || courtOk) && (type != 3 || laneOk)) {
            String[] n = {"", "Autoverwertung", "Basketballplatz", "Bowlingbahn"};
            ch.blockcity.nav.Navigator nv0 = ch.blockcity.nav.Navigator.get(w);
            if (nv0 == null || !nv0.hasWp || !n[type].equals(nv0.wpName)) setGps(type, null);
        }
        switch (type) {
            case 0:
                p = new MenuPanel("Taxi fahren");
                p.text = "Steige in ein Taxi und starte hier die Schicht: Fahrgäste am Strassenrand abholen und zum Ziel bringen. Je schneller, desto mehr Trinkgeld.";
                p.add("Taxi rufen", "Marker setzen", pp -> { callTaxi(); MenuUi.close(); });
                if (VehicleSpawner.isTaxi(w.player.vehicle)) p.add("Schicht jetzt starten", "Los!", pp -> {
                    MissionSystem ms = MissionSystem.get(w);
                    MenuUi.close();
                    if (ms != null) { ms.begin(Jobs.taxi()); w.toast("Taxi-Job: Fahrgäste abholen", 3.5f); }
                });
                break;
            case 1:
                p = new MenuPanel("Autos stehlen & verkaufen");
                p.text = chop.menuText();
                p.onRefresh = () -> { p.text = chop.menuText(); };
                p.add("GPS-Route zur Autoverwertung", chop.ok ? distStr(chop.x, chop.z) : "–", pp -> { setGps(1, null); MenuUi.close(); }).enabled = chop.ok;
                break;
            case 2:
                p = new MenuPanel("Basketball");
                p.text = "60 Sekunden Körbe werfen. Halte den Wurf-Knopf, lass im grünen Bereich los. Nahe Würfe geben 2 Punkte, von weit weg 3. Belohnung: Punkte mal 5 CHF.\nRekord: " + bestBasket + " Punkte";
                p.add("GPS-Route zum Basketballplatz", courtOk ? distStr(courtPos[0], courtPos[1]) : "–", pp -> { setGps(2, null); MenuUi.close(); }).enabled = courtOk;
                break;
            case 3:
                p = new MenuPanel("Bowling");
                p.text = "5 Runden. Ziele mit den Pfeilen, wähle Drall und Kraft mit je einem Tipp. Strike und Spare geben Bonus. Belohnung: 1 CHF pro Punkt.\nRekord: " + bestBowl + " Punkte";
                p.add("GPS-Route zur Bowlingbahn", laneOk ? distStr(lanePos[0], lanePos[1]) : "–", pp -> { setGps(3, null); MenuUi.close(); }).enabled = laneOk;
                break;
            case 5:
                p = new MenuPanel("Strassenrennen");
                p.text = "Rennen gegen die Uhr in deinem Auto: 7 Checkpoints auf echten Strassen. Gold CHF 400, Silber 250, Bronze 120. Oben siehst du die Zeit und bis wann es noch Gold, Silber oder Bronze gibt. Der nächste Checkpoint ist dein GPS-Ziel.\nBestzeit: " + (bestRaceMs > 0 ? Race.fmt(bestRaceMs / 1000f) : "–");
                p.add("Rennen starten", "Los!", pp -> race.start());
                break;
            case 6:
                p = new MenuPanel("Pizza-Kurier");
                p.text = "5 Pizzen an Adressen in der Stadt liefern, jede mit Zeitlimit. Fahre langsam in den orangen Kreis. CHF 60 pro Pizza plus bis CHF 40 Trinkgeld. Du bekommst eine Vespina.\nRekord: CHF " + bestPizza;
                p.add("Schicht starten", "Los!", pp -> pizza.start());
                break;
            case 7:
                p = new MenuPanel("Schiessstand");
                p.text = "60 Sekunden Scheiben treffen: Mitte 3 Punkte, sonst 1. Zielen mit dem Fadenkreuz, FEUER drücken. Gratis Pistole mit unendlich Munition. CHF 8 pro Punkt.\nRekord: " + bestRange + " Punkte";
                p.add("GPS-Route zum Schiessstand", range.ok ? distStr(range.x, range.z) : "–", pp -> {
                    ch.blockcity.nav.Navigator n3 = ch.blockcity.nav.Navigator.get(w);
                    if (n3 != null) { n3.setWaypoint(range.x, range.z, "Schiessstand"); n3.refresh(w); }
                    MenuUi.close();
                }).enabled = range.ok;
                p.add("Sofort starten", "Los!", pp -> range.start());
                break;
            default:
                p = new MenuPanel("Zombie-Modus");
                p.text = "Im Zombie-Labor drückst du den roten Knopf am Pult. Dann bricht eine Zombie-Welle aus, die du bekämpfen musst. Erst schleichen sie, später rennen sie. Du bekommst eine Pistole mit Munition, Geld pro Zombie und pro Welle.\nRekord: Welle " + bestWave + ", " + bestKills + " Zombies";
                p.add("GPS-Route zum Zombie-Labor", labOk ? distStr(labX, labZ) : "–", pp -> { routeToLab(); MenuUi.close(); }).enabled = labOk;
                break;
        }
        ch.blockcity.nav.Navigator nv = ch.blockcity.nav.Navigator.get(w);
        if (gpsType >= 0 || (nv != null && nv.hasWp)) p.add("Route entfernen", null, pp -> { gpsType = -1; gpsVehicle = null; ch.blockcity.nav.Navigator n2 = ch.blockcity.nav.Navigator.get(w); if (n2 != null) n2.clearWaypoint(); MenuUi.close(); });
        p.add("Zurück", null, pp -> openMenu());
        MenuUi.open(p);
    }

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
        if (w.wantedLevel > 0) return "Mit Fahndung fährt kein Taxi!";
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
        boolean anyMain = false, pressMain = false, anyLeft = false, anyRight = false;
        altPressed = false; exitPressed = false; dragDx = 0f;
        for (int i = 0; i < MAXP; i++) {
            pdPrev[i] = pd[i];
            pd[i] = Gdx.input.isTouched(i);
            if (pd[i]) { ptx[i] = Gdx.input.getX(i); pty[i] = H - Gdx.input.getY(i); }
            if (!pd[i]) continue;
            boolean fresh = !pdPrev[i];
            float x = ptx[i], y = pty[i];
            if (!pdPrev[i] || inRect(rMain, x, y) || inRect(rLeft, x, y) || inRect(rRight, x, y) || inRect(rAlt, x, y) || inRect(rExit, x, y)) { /* kein Wischen */ }
            else dragDx += x - ptxPrev[i];
            ptxPrev[i] = x;
            if (inRect(rMain, x, y)) { anyMain = true; if (fresh) pressMain = true; }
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
        if (casOk) {
            ctx.draw(casI, tmp3(casX, casZ), 16f);
            marker(hud, casX, casZ - Sites.CAS_D / 2f, 1f, 0.8f, 0.2f);
        }
        if (labOk) {
            ctx.draw(labI, tmp3(labX, labZ), 12f);
            if (!zombies.active) marker(hud, labX, labZ, 0.3f, 1f, 0.35f);
        }
        for (int i = 0; i < nLane; i++) {
            ctx.draw(hallI[i], tmp3(hallX[i], hallZ[i] + Sites.HALL_D / 2f), 18f);
            marker(hud, laneXs[i], laneZs[i], 0.9f, 0.3f, 0.5f);
        }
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
