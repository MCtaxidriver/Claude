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

/** Handy-Overlay: Knopf "HANDY", Tastatur mit Cheat-Codes, Notizen, Statistik. Zeichnet auch Ereignis-Anzeigen. */
public class PhoneHud implements Hud.Overlay {
    private static final int HOME = 0, KEYPAD = 1, NOTES = 2, STATS = 3, CARS = 4, TAXI = 5, LAWYER = 6, TASKS = 7, CHEATS = 8;
    private static final int B_CARS = 23, B_TAXI = 24, B_LAWYER = 25, B_ACT = 26, B_TASKS = 29, B_CHEATS = 30, B_CH0 = 31, B_DOTAXI = 27, B_DOLAWYER = 28, B_CAR0 = 100;
    public static final int CAR_PRICE = 100, TAXI_PER_100M = 2, LAWYER_PER_STAR = 500;
    private float fade; private boolean fadeTp; private float fadeX, fadeZ;
    private static final int B_CLEAR = 10, B_CALL = 11, B_BACK = 12, B_CLOSE = 13, B_KEYPAD = 20, B_NOTES = 21, B_STATS = 22;
    private static final String[] NOTES_TXT = {
            "1337  GELD +10'000 CHF",
            "4711  ALLE WAFFEN + MUNITION",
            "0800  FAHNDUNG LÖSCHEN",
            "8888  SUPERCAR",
            "7007  HELIKOPTER",
            "5150  WESTE + VOLLE GESUNDHEIT",
            "1969  MONDGRAVITATION AN/AUS",
            "2400  UHRZEIT +6 STUNDEN",
            "TIPP: Seite CHEATS mit Schaltern",
    };
    private static final Color WHITE = new Color(1, 1, 1, 1), GREEN = new Color(0.4f, 1f, 0.5f, 1),
            GOLD = new Color(1f, 0.85f, 0.25f, 1), GRAY = new Color(0.75f, 0.78f, 0.85f, 1),
            RED = new Color(1f, 0.45f, 0.4f, 1);

    private static final int APP0 = 50, B_APP0 = 400, B_PREVPAGE = 390, B_NEXTPAGE = 391;
    private int homePage;
    private final CameraApp camera = new CameraApp();
    private final Casino casino = new Casino();
    private final CarShopApp carShop = new CarShopApp();
    private final PhoneApp[] apps = {carShop, new BankApp(), new WeatherApp(), camera, casino, new TreasureApp()};
    private final TouchControls touch;
    private final Activities act;
    private boolean open, wasHeld;
    private int screen = HOME;
    private final StringBuilder input = new StringBuilder(8);
    private String msg = "";
    private float msgTime;
    private final StringBuilder sb = new StringBuilder(48);
    private final float[] bx = new float[24], by = new float[24], bw = new float[24], bh = new float[24];
    private final int[] bid = new int[24];
    private int nb;
    private float px, py, pw, ph;
    private GameWorld world;
    private final TouchControls.MenuTouchHandler handler = this::onTouch;

    private PhoneHud(TouchControls t, Activities a) {
        touch = t; act = a;
        for (PhoneApp pa : apps) pa.closePhone = () -> setOpen(false);
    }

    public static void install(GameScreen s) {
        Activities a = Activities.get(s.world);
        if (a == null) return;
        a.hud = s.hud;
        TouchControls.TouchButton b = s.touch.addButton("phone", "HANDY", -0.33f, 0.905f, 0.06f, TouchControls.ALWAYS);
        PhoneHud h = new PhoneHud(s.touch, a);
        h.world = s.world;
        Cheats.load(); Cheats.world = s.world;
        s.hud.overlays.add(h);
        last = h;
        String dbg = System.getenv("BLOCKCITY_PHONE"); // nur Desktop-Debug: Handy-Seite oeffnen (0-3)
        if (dbg != null) { try { h.setOpen(true); h.screen = Integer.parseInt(dbg); } catch (RuntimeException ignored) { } }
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

    /** Debug: App oeffnen (0 Auto kaufen, 1 Bank, 2 Wetter, 3 Kamera). */
    public static void debugApp(int i) { if (last != null && i >= 0 && i < last.apps.length) { last.setOpen(true); last.press(B_APP0 + i); } }
    /** Debug: Seite der Startseite. */
    public static void debugHomePage(int p) { if (last != null) { last.setOpen(true); last.homePage = p; } }
    public static CarShopApp debugCarShop() { return last == null ? null : last.carShop; }

    public static void debugCasino(int a) { if (last != null) { last.setOpen(true); for (int i = 0; i < last.apps.length; i++) if (last.apps[i] == last.casino) last.press(B_APP0 + i); last.casino.debugSetup(last.world, a); } }
    public static void debugHands(int n) { if (last != null) last.casino.debugHands(last.world, n); }

    public static void debugOpen() { if (last != null) last.setOpen(true); }
    /** Debug: Seite oeffnen (4 Auto, 5 Taxi, 6 Anwalt). */
    public static void debugPage(int p) { if (last != null) { last.setOpen(true); last.screen = p; } }
    /** Debug: Aktion der aktuellen Seite ausloesen (Auto 0 holen, Taxi fahren, Anwalt bezahlen). */
    public static void debugDo() {
        if (last == null) return;
        if (last.screen == CARS) last.deliver(0); else if (last.screen == TAXI) last.doTaxi(); else if (last.screen == LAWYER) last.doLawyer();
    }

    private void setOpen(boolean o) {
        open = o;
        world.paused = o;
        if (o) { screen = HOME; input.setLength(0); msg = ""; touch.menuHandler = handler; }
        else if (touch.menuHandler == handler) touch.menuHandler = null;
    }

    private void add(float x, float y, float w, float h, int id) {
        if (nb >= bx.length) return;
        bx[nb] = x; by[nb] = y; bw[nb] = w; bh[nb] = h; bid[nb] = id; nb++;
    }

    private boolean onTouch(float x, float y) {
        if (!open) return false;
        for (int i = 0; i < nb; i++) {
            if (x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i]) { press(bid[i]); return true; }
        }
        if (screen >= APP0 && apps[screen - APP0].tap(x, y)) return true;
        if (x < px || x > px + pw || y < py || y > py + ph) setOpen(false);
        return true;
    }

    private void press(int id) {
        if (id >= B_APP0 && id < B_APP0 + apps.length) { screen = APP0 + (id - B_APP0); apps[id - B_APP0].world = world; apps[id - B_APP0].onOpen(); return; }
        if (id == B_PREVPAGE) { homePage = Math.max(0, homePage - 1); return; }
        if (id == B_NEXTPAGE) { homePage++; return; }
        if (id <= 9) { if (input.length() < 8) input.append((char) ('0' + id)); return; }
        switch (id) {
            case B_CLEAR: if (input.length() > 0) input.setLength(input.length() - 1); break;
            case B_CALL: call(); break;
            case B_BACK: screen = HOME; break;
            case B_CLOSE: setOpen(false); break;
            case B_KEYPAD: screen = KEYPAD; break;
            case B_NOTES: screen = NOTES; break;
            case B_STATS: screen = STATS; break;
            case B_CARS: screen = CARS; msgTime = 0; break;
            case B_TAXI: screen = TAXI; msgTime = 0; break;
            case B_LAWYER: screen = LAWYER; msgTime = 0; break;
            case B_TASKS: screen = TASKS; break;
            case B_CHEATS: screen = CHEATS; break;
            case B_ACT: setOpen(false); ch.blockcity.minigames.Minigames.get(world).openMenu(); break;
            case B_DOTAXI: doTaxi(); break;
            case B_DOLAWYER: doLawyer(); break;
            default:
                if (id >= B_CH0 && id < B_CH0 + 10) { cheat(id - B_CH0); break; }
                if (id >= B_CAR0) deliver(id - B_CAR0); break;
        }
    }

    private final com.badlogic.gdx.math.Vector3 rp = new com.badlogic.gdx.math.Vector3();

    private void deliver(int i) {
        ch.blockcity.economy.EconomySystem eco = ch.blockcity.economy.EconomySystem.get(world);
        if (eco == null || i >= eco.myCarCount()) return;
        ch.blockcity.entity.Car c = eco.myCar(i);
        if (world.player.vehicle == c) { say("Du sitzt schon drin!", 2f); return; }
        if (!world.spendMoney(CAR_PRICE, "Auto geliefert")) { say("Zu wenig Geld", 2f); return; }
        Player p = world.player;
        ch.blockcity.missions.Places.nearestRoad(world.city, p.pos.x, p.pos.z, rp);
        c.pos.set(rp.x, world.groundHeight(rp.x, rp.z, p.pos.y + 2f) + 0.5f, rp.z);
        c.yaw = ch.blockcity.missions.Places.roadYaw(world.city, rp.x, rp.z);
        c.speed = 0f;
        setOpen(false);
        world.toast("Dein " + c.type.displayName + " steht auf der Strasse bereit.", 3f, GREEN);
    }

    private int taxiCost() {
        ch.blockcity.nav.Navigator n = ch.blockcity.nav.Navigator.get(world);
        if (n == null || !n.hasWp) return -1;
        float dx = n.wpX - world.player.pos.x, dz = n.wpZ - world.player.pos.z;
        return Math.max(TAXI_PER_100M, Math.round((float) Math.sqrt(dx * dx + dz * dz) / 100f * TAXI_PER_100M));
    }

    private void doTaxi() {
        int cost = taxiCost();
        if (cost < 0) { say("Setze zuerst einen Wegpunkt auf der Karte", 2.5f); return; }
        if (world.wantedLevel > 0) { say("Mit Fahndung fährt kein Taxi!", 2.5f); return; }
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
            if (toggle[i]) { if (on[i]) hud.box(x + m, by0, w - 2 * m, bh, 0.15f, 0.6f, 0.25f, 1f); else hud.box(x + m, by0, w - 2 * m, bh, 0.28f, 0.3f, 0.36f, 1f); }
            else hud.box(x + m, by0, w - 2 * m, bh, 0.2f, 0.35f, 0.6f, 1f);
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
        switch (code) {
            case "1337": w.addMoney(10000, "Cheat"); say("10'000 CHF überwiesen", 2.5f); break;
            case "4711":
                if (ws != null) for (int i = Weapon.BAT; i < WeaponSystem.N; i++) ws.giveWeapon(i, 150);
                say("Alle Waffen geliefert", 2.5f); break;
            case "0800": WantedSystem.clear(w); say("Fahndung gelöscht", 2.5f); break;
            case "8888": spawnCar(w, "supercar"); say("Supercar bestellt", 2.5f); break;
            case "7007": spawnHeli(w); say("Helikopter bestellt", 2.5f); break;
            case "5150": p.armor = 100f; p.health = p.maxHealth; say("Weste + volle Gesundheit", 2.5f); break;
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

    @Override
    public void draw(GameWorld w, Hud hud) {
        world = w;
        TouchControls.TouchButton b = touch.get("phone");
        boolean held = b != null && b.held;
        boolean toggle = held && !wasHeld;
        wasHeld = held;
        if (Gdx.input != null && Gdx.input.isKeyJustPressed(Input.Keys.K)) toggle = true;
        if (toggle && !w.player.dead && (open || !w.paused)) setOpen(!open);
        if (b != null) b.visible = !open && !hud.hideHud;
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
        camera.tick(hud);
        if (!open) {
            if (Cheats.any() && !hud.hideHud) hud.drawText("CHEAT", hud.W() - 8f * hud.scale, hud.H() * 0.5f, 0.6f, RED, 2);
            act.events.drawHud(w, hud);
            return;
        }
        if (w.controls.menuPressed) {
            w.controls.menuPressed = false;
            if (screen != HOME) screen = HOME; else setOpen(false);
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
        pw = W * 0.8f; ph = H * 0.88f;
        px = (W - pw) / 2; py = (H - ph) / 2;
        nb = 0;
        hud.box(0, 0, W, H, 0f, 0f, 0f, 0.6f);
        hud.box(px, py, pw, ph, 0.02f, 0.025f, 0.035f, 0.99f);
        float m = 8f * s;
        float sx = px + m, sy = py + m, sw = pw - 2 * m, sh = ph - 2 * m;
        hud.box(sx, sy, sw, sh, 0.12f, 0.15f, 0.2f, 1f);
        // Statusleiste
        float bar = 30f * s, top = sy + sh;
        float by0 = top - bar;
        hud.box(sx, by0, sw, bar, 0.06f, 0.08f, 0.11f, 1f);
        float tcy = by0 + bar / 2 + hud.textHeight(0.8f) / 2;
        if (screen == HOME) hud.drawText("HANDY", sx + m, tcy, 0.8f, GRAY, 0);
        else {
            float bkw = 90f * s;
            hud.box(sx + m * 0.5f, by0 + 3 * s, bkw, bar - 6 * s, 0.25f, 0.3f, 0.4f, 1f);
            hud.drawText("ZURÜCK", sx + m * 0.5f + bkw / 2, tcy, 0.7f, WHITE, 1);
            add(sx + m * 0.5f, by0 + 3 * s, bkw, bar - 6 * s, B_BACK);
        }
        // Uhrzeit, Geld, Akku
        int mins = (int) (world.dayTime * 60f) % 1440;
        sb.setLength(0);
        sb.append(mins / 60 < 10 ? "0" : "").append(mins / 60).append(':').append(mins % 60 < 10 ? "0" : "").append(mins % 60);
        hud.drawText(sb.toString(), sx + sw / 2, tcy, 0.8f, WHITE, 1);
        float xb = sx + sw - bar - m * 0.5f;
        hud.box(xb, by0 + 3 * s, bar - 6 * s, bar - 6 * s, 0.75f, 0.2f, 0.2f, 1f);
        hud.drawText("X", xb + (bar - 6 * s) / 2, tcy, 0.8f, WHITE, 1);
        add(xb, by0 + 3 * s, bar - 6 * s, bar - 6 * s, B_CLOSE);
        float bx0 = xb - m - 26 * s;
        hud.box(bx0, by0 + bar * 0.3f, 22 * s, bar * 0.4f, 0.8f, 0.85f, 0.9f, 1f);
        hud.box(bx0 + 22 * s, by0 + bar * 0.4f, 3 * s, bar * 0.2f, 0.8f, 0.85f, 0.9f, 1f);
        hud.box(bx0 + 2 * s, by0 + bar * 0.3f + 2 * s, 18 * s, bar * 0.4f - 4 * s, 0.3f, 0.85f, 0.4f, 1f);
        sb.setLength(0); sb.append("CHF ").append(world.money);
        hud.drawText(sb.toString(), bx0 - m, tcy, 0.8f, GOLD, 2);
        float cx = sx, cy = sy, cw = sw, chh = sh - bar;
        if (screen == HOME) drawHome(hud, cx, cy, cw, chh, m);
        else if (screen >= APP0) apps[screen - APP0].render(world, hud, cx, cy, cw, chh, m);
        else if (screen == KEYPAD) drawKeypad(hud, cx, cy, cw, chh, m);
        else if (screen == CARS) drawCars(hud, cx, cy, cw, chh, m);
        else if (screen == TAXI || screen == LAWYER) drawService(hud, cx, cy, cw, chh, m);
        else if (screen == CHEATS) drawCheats(hud, cx, cy, cw, chh, m);
        else if (screen == TASKS) drawTasks(hud, cx, cy, cw, chh, m);
        else if (screen == NOTES) drawNotes(hud, cx, cy, cw, chh, m);
        else drawStats(hud, cx, cy, cw, chh, m);
        if (msgTime > 0 && screen == KEYPAD) { msgTime -= Gdx.graphics.getDeltaTime(); }
    }

    private void drawHome(Hud hud, float x, float y, float w, float h, float m) {
        String[] names = {"AUFGABEN", "MEIN AUTO", "TAXI RUFEN", "ANWALT", "AKTIVITÄTEN", "TASTATUR", "NOTIZEN", "STATISTIK", "CHEATS"};
        int[] ids = {B_TASKS, B_CARS, B_TAXI, B_LAWYER, B_ACT, B_KEYPAD, B_NOTES, B_STATS, B_CHEATS};
        int total = names.length + apps.length, cols = 6, rows = 3, perPage = cols * rows, pages = (total + perPage - 1) / perPage;
        if (homePage >= pages) homePage = pages - 1;
        float navH = pages > 1 ? hud.textHeight(1f) * 2.4f : 0f;
        float cellW = (w - m * 2) / cols, cellH = (h - navH - m * 2) / rows;
        float ic = Math.min(cellW * 0.78f, cellH - hud.textHeight(0.7f) * 2.4f);
        for (int k = 0; k < perPage; k++) {
            int i = homePage * perPage + k;
            if (i >= total) break;
            String nm = i < names.length ? names[i] : apps[i - names.length].title();
            int id = i < names.length ? ids[i] : B_APP0 + (i - names.length);
            float cx = x + m + (k % cols) * cellW, cy = y + h - m - (k / cols + 1) * cellH;
            float ix = cx + (cellW - ic) / 2, iy = cy + cellH - ic - m * 0.4f;
            drawIcon(hud, nm, ix, iy, ic);
            float sz = 0.7f;
            while (sz > 0.4f && hud.textWidth(nm, sz) > cellW - 4f) sz -= 0.05f;
            hud.drawText(nm, cx + cellW / 2, iy - m * 0.3f, sz, WHITE, 1);
            add(cx, cy, cellW, cellH, id);
        }
        if (pages > 1) {
            float nw = cellW * 0.8f, ny = y + m * 0.3f;
            hud.box(x + m, ny, nw, navH, 0.25f, 0.3f, 0.4f, 1f);
            hud.drawText("<", x + m + nw / 2, ny + navH / 2 + hud.textHeight(1f) / 2, 1f, WHITE, 1);
            add(x + m, ny, nw, navH, B_PREVPAGE);
            hud.box(x + w - m - nw, ny, nw, navH, 0.25f, 0.3f, 0.4f, 1f);
            hud.drawText(">", x + w - m - nw / 2, ny + navH / 2 + hud.textHeight(1f) / 2, 1f, WHITE, 1);
            add(x + w - m - nw, ny, nw, navH, B_NEXTPAGE);
            sb.setLength(0); sb.append(homePage + 1).append(" / ").append(pages);
            hud.drawText(sb.toString(), x + w / 2, ny + navH / 2 + hud.textHeight(0.8f) / 2, 0.8f, GRAY, 1);
        }
    }

    /** Rechteck in relativen Koordinaten (0..1) des Symbols. */
    private static void ir(Hud hud, float x, float y, float s, float fx, float fy, float fw, float fh, float r, float g, float b) {
        hud.box(x + fx * s, y + fy * s, fw * s, fh * s, r, g, b, 1f);
    }

    private void drawIcon(Hud hud, String nm, float x, float y, float s) {
        float cr, cg, cb;
        switch (nm) {
            case "AUFGABEN": cr = 0.2f; cg = 0.6f; cb = 0.35f; break;
            case "MEIN AUTO": cr = 0.75f; cg = 0.3f; cb = 0.25f; break;
            case "AUTO KAUFEN": cr = 0.85f; cg = 0.45f; cb = 0.15f; break;
            case "TAXI RUFEN": cr = 0.9f; cg = 0.75f; cb = 0.1f; break;
            case "ANWALT": cr = 0.4f; cg = 0.3f; cb = 0.6f; break;
            case "AKTIVITÄTEN": cr = 0.85f; cg = 0.6f; cb = 0.1f; break;
            case "TASTATUR": cr = 0.3f; cg = 0.35f; cb = 0.45f; break;
            case "NOTIZEN": cr = 0.8f; cg = 0.7f; cb = 0.25f; break;
            case "STATISTIK": cr = 0.2f; cg = 0.5f; cb = 0.75f; break;
            case "CHEATS": cr = 0.65f; cg = 0.15f; cb = 0.2f; break;
            case "BANK": cr = 0.15f; cg = 0.5f; cb = 0.3f; break;
            case "WETTER": cr = 0.3f; cg = 0.6f; cb = 0.9f; break;
            case "KAMERA": cr = 0.35f; cg = 0.35f; cb = 0.4f; break;
            case "SCHATZSUCHE": cr = 0.55f; cg = 0.4f; cb = 0.2f; break;
            case "CASINO": cr = 0.1f; cg = 0.4f; cb = 0.2f; break;
            default: cr = 0.3f; cg = 0.4f; cb = 0.55f; break;
        }
        hud.box(x, y, s, s, cr, cg, cb, 1f);
        hud.box(x, y + s * 0.5f, s, s * 0.5f, 1f, 1f, 1f, 0.08f);
        switch (nm) {
            case "AUTO KAUFEN": case "MEIN AUTO":
                ir(hud, x, y, s, 0.2f, 0.32f, 0.6f, 0.22f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.32f, 0.5f, 0.36f, 0.16f, 0.9f, 0.95f, 1f);
                ir(hud, x, y, s, 0.26f, 0.24f, 0.14f, 0.14f, 0.1f, 0.1f, 0.1f);
                ir(hud, x, y, s, 0.6f, 0.24f, 0.14f, 0.14f, 0.1f, 0.1f, 0.1f);
                break;
            case "SCHATZSUCHE":
                ir(hud, x, y, s, 0.2f, 0.25f, 0.6f, 0.3f, 0.5f, 0.28f, 0.08f);
                ir(hud, x, y, s, 0.18f, 0.5f, 0.64f, 0.14f, 0.65f, 0.4f, 0.1f);
                ir(hud, x, y, s, 0.44f, 0.42f, 0.12f, 0.18f, 1f, 0.85f, 0.2f);
                ir(hud, x, y, s, 0.2f, 0.72f, 0.2f, 0.06f, 1f, 0.85f, 0.2f);
                break;
            case "CASINO":
                ir(hud, x, y, s, 0.2f, 0.25f, 0.34f, 0.5f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.28f, 0.58f, 0.1f, 0.1f, 0.85f, 0.15f, 0.15f);
                ir(hud, x, y, s, 0.5f, 0.3f, 0.3f, 0.45f, 0.95f, 0.95f, 0.8f);
                ir(hud, x, y, s, 0.58f, 0.46f, 0.14f, 0.14f, 0.1f, 0.1f, 0.1f);
                break;
            case "BANK":
                ir(hud, x, y, s, 0.22f, 0.22f, 0.56f, 0.56f, 1f, 0.85f, 0.25f);
                ir(hud, x, y, s, 0.44f, 0.3f, 0.12f, 0.4f, 0.6f, 0.45f, 0.05f);
                ir(hud, x, y, s, 0.36f, 0.6f, 0.28f, 0.08f, 0.6f, 0.45f, 0.05f);
                ir(hud, x, y, s, 0.36f, 0.32f, 0.28f, 0.08f, 0.6f, 0.45f, 0.05f);
                break;
            case "WETTER":
                ir(hud, x, y, s, 0.52f, 0.52f, 0.28f, 0.28f, 1f, 0.85f, 0.2f);
                ir(hud, x, y, s, 0.2f, 0.28f, 0.55f, 0.2f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.3f, 0.42f, 0.3f, 0.16f, 1f, 1f, 1f);
                break;
            case "KAMERA":
                ir(hud, x, y, s, 0.2f, 0.25f, 0.6f, 0.4f, 0.9f, 0.9f, 0.95f);
                ir(hud, x, y, s, 0.32f, 0.6f, 0.2f, 0.1f, 0.9f, 0.9f, 0.95f);
                ir(hud, x, y, s, 0.4f, 0.32f, 0.24f, 0.26f, 0.15f, 0.15f, 0.2f);
                ir(hud, x, y, s, 0.46f, 0.38f, 0.12f, 0.14f, 0.4f, 0.6f, 0.9f);
                break;
            case "TAXI RUFEN":
                ir(hud, x, y, s, 0.36f, 0.62f, 0.28f, 0.12f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.2f, 0.3f, 0.6f, 0.3f, 1f, 1f, 0.9f);
                ir(hud, x, y, s, 0.2f, 0.42f, 0.6f, 0.06f, 0.1f, 0.1f, 0.1f);
                ir(hud, x, y, s, 0.28f, 0.24f, 0.12f, 0.1f, 0.1f, 0.1f, 0.1f);
                ir(hud, x, y, s, 0.6f, 0.24f, 0.12f, 0.1f, 0.1f, 0.1f, 0.1f);
                break;
            case "ANWALT":
                ir(hud, x, y, s, 0.46f, 0.22f, 0.08f, 0.5f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.2f, 0.66f, 0.6f, 0.07f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.2f, 0.46f, 0.18f, 0.06f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.62f, 0.46f, 0.18f, 0.06f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.34f, 0.2f, 0.32f, 0.07f, 1f, 1f, 1f);
                break;
            case "AKTIVITÄTEN":
                ir(hud, x, y, s, 0.3f, 0.5f, 0.4f, 0.28f, 1f, 0.85f, 0.2f);
                ir(hud, x, y, s, 0.44f, 0.3f, 0.12f, 0.2f, 1f, 0.85f, 0.2f);
                ir(hud, x, y, s, 0.32f, 0.2f, 0.36f, 0.1f, 1f, 0.85f, 0.2f);
                ir(hud, x, y, s, 0.2f, 0.56f, 0.1f, 0.14f, 1f, 0.85f, 0.2f);
                ir(hud, x, y, s, 0.7f, 0.56f, 0.1f, 0.14f, 1f, 0.85f, 0.2f);
                break;
            case "AUFGABEN":
                for (int i = 0; i < 3; i++) {
                    ir(hud, x, y, s, 0.2f, 0.25f + i * 0.2f, 0.12f, 0.12f, 1f, 1f, 1f);
                    ir(hud, x, y, s, 0.4f, 0.28f + i * 0.2f, 0.4f, 0.06f, 1f, 1f, 1f);
                }
                break;
            case "CHEATS":
                ir(hud, x, y, s, 0.26f, 0.38f, 0.48f, 0.38f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.34f, 0.24f, 0.32f, 0.16f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.34f, 0.5f, 0.12f, 0.12f, 0.1f, 0.1f, 0.1f);
                ir(hud, x, y, s, 0.54f, 0.5f, 0.12f, 0.12f, 0.1f, 0.1f, 0.1f);
                break;
            case "TASTATUR":
                for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++)
                    ir(hud, x, y, s, 0.22f + c * 0.2f, 0.2f + r * 0.2f, 0.14f, 0.14f, 1f, 1f, 1f);
                break;
            case "NOTIZEN":
                ir(hud, x, y, s, 0.24f, 0.18f, 0.52f, 0.64f, 1f, 1f, 0.85f);
                for (int i = 0; i < 4; i++) ir(hud, x, y, s, 0.32f, 0.28f + i * 0.12f, 0.36f, 0.04f, 0.3f, 0.3f, 0.35f);
                break;
            case "STATISTIK":
                ir(hud, x, y, s, 0.22f, 0.2f, 0.14f, 0.2f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.43f, 0.2f, 0.14f, 0.38f, 1f, 1f, 1f);
                ir(hud, x, y, s, 0.64f, 0.2f, 0.14f, 0.55f, 1f, 1f, 1f);
                break;
            default:
                ir(hud, x, y, s, 0.3f, 0.3f, 0.4f, 0.4f, 1f, 1f, 1f);
        }
    }

    private void drawCars(Hud hud, float x, float y, float w, float h, float m) {
        ch.blockcity.economy.EconomySystem eco = ch.blockcity.economy.EconomySystem.get(world);
        int n = eco == null ? 0 : Math.min(eco.myCarCount(), 6);
        hud.drawText("MEIN AUTO: LIEFERUNG CHF " + CAR_PRICE, x + m, y + h - m * 0.5f, 0.75f, GOLD, 0);
        if (n == 0) { hud.drawText("DU BESITZT KEIN AUTO", x + w / 2, y + h / 2, 0.8f, GRAY, 1); return; }
        float bh = Math.min(hud.textHeight(1f) * 3f, (h - m * 3) / 6f);
        for (int i = 0; i < n; i++) {
            float by0 = y + h - m * 2.5f - (i + 1) * (bh + m * 0.5f);
            hud.box(x + m, by0, w - 2 * m, bh, 0.2f, 0.4f, 0.3f, 1f);
            hud.drawText(eco.myCar(i).type.displayName.toUpperCase(), x + w / 2, by0 + bh / 2 + hud.textHeight(0.8f) / 2, 0.8f, WHITE, 1);
            add(x + m, by0, w - 2 * m, bh, B_CAR0 + i);
        }
        if (msgTime > 0) { msgTime -= Gdx.graphics.getDeltaTime(); hud.drawText(msg, x + w / 2, y + m, 0.75f, RED, 1); }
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
        float bh = hud.textHeight(1f) * 3.5f;
        float by0 = y + h / 2 - bh;
        hud.box(x + m, by0, w - 2 * m, bh, 0.15f, 0.6f, 0.25f, 1f);
        hud.drawText(taxi ? "FAHREN" : "BEZAHLEN", x + w / 2, by0 + bh / 2 + hud.textHeight(1f) / 2, 1f, WHITE, 1);
        add(x + m, by0, w - 2 * m, bh, taxi ? B_DOTAXI : B_DOLAWYER);
        if (msgTime > 0) { msgTime -= Gdx.graphics.getDeltaTime(); hud.drawText(msg, x + w / 2, by0 - m * 2f, 0.75f, RED, 1); }
    }

    private void drawKeypad(Hud hud, float x, float y, float w, float h, float m) {
        float dispH = h * 0.12f;
        hud.box(x + m, y + h - dispH - m * 0.3f, w - 2 * m, dispH, 0.02f, 0.03f, 0.05f, 1f);
        String shown = input.length() == 0 ? "NUMMER EINGEBEN" : input.toString();
        hud.drawText(shown, x + w / 2, y + h - dispH * 0.5f - m * 0.3f + hud.textHeight(1.4f) * 0.5f, input.length() == 0 ? 0.8f : 1.4f,
                input.length() == 0 ? GRAY : GREEN, 1);
        if (msgTime > 0) hud.drawText(msg, x + w / 2, y + h - dispH - m * 1.0f, 0.75f, RED, 1);
        float gridTop = y + h - dispH - m * 2.2f;
        float gh = gridTop - y;
        float kw = (w - m * 4) / 3f, kh = (gh - m * 4) / 4f;
        int[][] layout = {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}, {B_CLEAR, 0, B_CALL}};
        for (int r = 0; r < 4; r++) for (int c = 0; c < 3; c++) {
            int id = layout[r][c];
            float kx = x + m + c * (kw + m), ky = gridTop - (r + 1) * kh - r * m;
            if (id == B_CALL) hud.box(kx, ky, kw, kh, 0.15f, 0.6f, 0.25f, 1f);
            else if (id == B_CLEAR) hud.box(kx, ky, kw, kh, 0.6f, 0.2f, 0.2f, 1f);
            else hud.box(kx, ky, kw, kh, 0.25f, 0.3f, 0.4f, 1f);
            String t = id == B_CALL ? "RUFEN" : id == B_CLEAR ? "<" : String.valueOf(id);
            float sz = id >= 10 ? 0.9f : 1.6f;
            hud.drawText(t, kx + kw / 2, ky + kh / 2 + hud.textHeight(sz) / 2, sz, WHITE, 1);
            add(kx, ky, kw, kh, id);
        }
    }

    private void drawTasks(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("AUFGABEN", x + m, y + h - m * 0.5f, 1f, GOLD, 0);
        Challenges c = Challenges.get(world);
        if (c == null) return;
        float rowH = Math.min(hud.textHeight(1f) * 5.2f, (h - m * 4f) / 3f);
        for (int i = 0; i < Challenges.SLOTS; i++) {
            float ry = y + h - m * 2.5f - hud.textHeight(1f) - (i + 1) * (rowH + m * 0.6f) + m;
            hud.box(x + m, ry, w - 2 * m, rowH, 0.17f, 0.22f, 0.3f, 1f);
            hud.drawText(c.text(i).toUpperCase(), x + m * 1.6f, ry + rowH - m * 0.8f, 0.55f, WHITE, 0);
            float bw0 = w - 4 * m, bh0 = rowH * 0.22f, by0 = ry + m * 0.8f;
            hud.box(x + m * 2f, by0, bw0, bh0, 0.05f, 0.06f, 0.08f, 1f);
            hud.box(x + m * 2f, by0, bw0 * c.progress(i), bh0, 0.3f, 0.8f, 0.4f, 1f);
            sb.setLength(0);
            sb.append("CHF ").append(c.reward(i));
            hud.drawText(sb.toString(), x + m * 1.6f, ry + rowH * 0.58f, 0.65f, GOLD, 0);
        }
    }

    private void drawNotes(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("NOTIZEN: KURZWAHL", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        hud.drawText("NUMMER AUF DEM TASTATUR WÄHLEN", x + m, y + h - m * 0.5f - hud.textHeight(0.9f) * 1.4f, 0.6f, GRAY, 0);
        float ly = y + h - m * 0.5f - hud.textHeight(0.9f) * 3.4f;
        float step = hud.textHeight(0.8f) * 1.9f;
        for (int i = 0; i < NOTES_TXT.length; i++) {
            hud.drawText(NOTES_TXT[i], x + m, ly - i * step, 0.8f, WHITE, 0);
        }
    }

    private void drawStats(Hud hud, float x, float y, float w, float h, float m) {
        float ly = y + h - m * 0.5f, step = hud.textHeight(0.9f) * 2f;
        line(hud, x + m, ly, "GARTENZWERGE", act.collectibles.collected, Collectibles.COUNT);
        line(hud, x + m, ly - step, "STUNTSPRÜNGE", act.stunts.stuntsDone, -1);
        line(hud, x + m, ly - step * 2, "RESPEKT", act.respect, -1);
        line(hud, x + m, ly - step * 3, "RAMPEN AUF DER KARTE", act.stunts.count, -1);
    }

    private void line(Hud hud, float x, float y, String label, int v, int of) {
        sb.setLength(0);
        sb.append(label).append(": ").append(v);
        if (of > 0) sb.append(" / ").append(of);
        hud.drawText(sb.toString(), x, y, 0.9f, WHITE, 0);
    }
}
