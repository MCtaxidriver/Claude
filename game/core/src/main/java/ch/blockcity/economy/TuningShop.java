package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.input.TouchControls;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;

import java.util.IdentityHashMap;

/**
 * Tuning-Werkstatt (tuning_shop): mit dem Auto hineinfahren, Aktion drücken -> Menü.
 * Reparatur, Motor 1-3, Panzerung 1-3, Nitro (2 s Schub, 12 s Pause).
 */
public class TuningShop implements GameSystem {
    static final float RADIUS = 10f;
    static final int[] MOTOR_PRICE = {2500, 6000, 12000};
    static final int[] ARMOR_PRICE = {2000, 5000, 10000};
    static final int NITRO_PRICE = 500;
    static final float[] MOTOR_SPEED = {1f, 1.08f, 1.16f, 1.25f};
    static final float[] MOTOR_ACC = {1f, 1.1f, 1.22f, 1.38f};
    static final float[] ARMOR_HP = {1f, 1.3f, 1.6f, 2f};
    private static final String[] NAMES = {"Weiss", "Rot", "Blau", "Grün", "Gelb", "Schwarz", "Pink", "Orange", "Violett", "Türkis"};
    private static final Color[] COLORS = {
            new Color(0.9f, 0.9f, 0.95f, 1), new Color(0.85f, 0.15f, 0.15f, 1), new Color(0.15f, 0.4f, 0.85f, 1),
            new Color(0.2f, 0.7f, 0.3f, 1), new Color(0.95f, 0.8f, 0.1f, 1), new Color(0.1f, 0.1f, 0.12f, 1),
            new Color(0.95f, 0.45f, 0.7f, 1), new Color(0.95f, 0.5f, 0.1f, 1), new Color(0.5f, 0.2f, 0.7f, 1), new Color(0.1f, 0.7f, 0.75f, 1)};

    static final class Tune {
        int motor, armor; boolean nitro;
        float baseMax, baseAcc, baseHp;
    }

    private final GameWorld world;
    private final IdentityHashMap<Car, Tune> tunes = new IdentityHashMap<>();
    private final Array<CityMap.PointOfInterest> shops = new Array<>();
    private boolean scanned;
    private Car boostCar;
    private float boostT, cooldown;
    private int lastLabelSec = -1;
    private static final boolean DEBUG_NITRO = System.getenv("BLOCKCITY_NITRO") != null;

    public static TuningShop get(GameWorld w) { return w.system(TuningShop.class); }

    public TuningShop(GameWorld w) { this.world = w; }

    private Tune tuneOf(Car c) {
        Tune t = tunes.get(c);
        if (t == null) { t = new Tune(); t.baseMax = c.maxSpeed; t.baseAcc = c.accel; t.baseHp = c.maxHealth; tunes.put(c, t); }
        return t;
    }

    private void apply(Car c, Tune t, boolean keepHpFrac) {
        float frac = c.maxHealth > 0 ? c.health / c.maxHealth : 1f;
        c.maxSpeed = t.baseMax * MOTOR_SPEED[t.motor];
        c.accel = t.baseAcc * MOTOR_ACC[t.motor];
        float oldMax = c.maxHealth;
        c.maxHealth = t.baseHp * ARMOR_HP[t.armor];
        if (keepHpFrac) c.health = Math.min(c.maxHealth, c.health + (c.maxHealth - oldMax)); else c.health = c.maxHealth * frac;
    }

    // ---------- Speichern ----------
    /** "motor,panzer,nitro" oder null, wenn nichts getunt ist. */
    public String csv(Car c) {
        Tune t = tunes.get(c);
        if (t == null || (t.motor == 0 && t.armor == 0 && !t.nitro)) return null;
        return t.motor + "," + t.armor + "," + (t.nitro ? 1 : 0);
    }

    public void debugTune(Car c) { applyCsv(c, "2,1,1"); }

    public void applyCsv(Car c, String s) {
        if (s == null) return;
        String[] p = s.split(",");
        if (p.length != 3) return;
        try {
            Tune t = tuneOf(c);
            t.motor = Math.max(0, Math.min(3, Integer.parseInt(p[0])));
            t.armor = Math.max(0, Math.min(3, Integer.parseInt(p[1])));
            t.nitro = p[2].equals("1");
            apply(c, t, false);
        } catch (RuntimeException e) { /* ignorieren */ }
    }

    // ---------- Update ----------
    @Override
    public void update(GameWorld w, float dt) {
        if (!scanned) {
            scanned = true;
            for (CityMap.PointOfInterest p : w.city.pois) if (p.type.equals("tuning_shop")) shops.add(p);
        }
        Car car = w.player.vehicle instanceof Car ? (Car) w.player.vehicle : null;
        updateNitro(w, car, dt);
        if (car == null && w.player.vehicle == null && !w.player.dead) { // zu Fuss: erklären, wie es geht
            for (int i = 0; i < shops.size; i++) {
                CityMap.PointOfInterest p = shops.get(i);
                float dx = p.pos.x - w.player.pos.x, dz = p.pos.z - w.player.pos.z;
                if (dx * dx + dz * dz < 14f * 14f) {
                    EconomySystem es = EconomySystem.get(w);
                    if (es != null && !Robbery.blocks(w, p)) es.hint = p.name + ": mit dem Auto hineinfahren";
                    if (dx * dx + dz * dz < 6f * 6f && !MenuUi.isOpen() && !Robbery.blocks(w, p)) {
                        w.player.claimAction("TUNING");
                        if (w.controls.actionPressed) {
                            w.controls.actionPressed = false;
                            w.toast("Fahr mit deinem Auto hier hinein und tippe dann TUNING: Reparieren, Motor, Panzerung, Nitro.", 4f, new Color(1f, 0.75f, 0.3f, 1));
                        }
                    }
                    break;
                }
            }
        }
        if (car == null || w.player.dead || MenuUi.isOpen()) return;
        if (Math.abs(car.speed) > 6f) return;
        CityMap.PointOfInterest near = null;
        float bd = RADIUS * RADIUS;
        for (int i = 0; i < shops.size; i++) {
            CityMap.PointOfInterest p = shops.get(i);
            float dx = p.pos.x - car.pos.x, dz = p.pos.z - car.pos.z, d = dx * dx + dz * dz;
            if (d < bd) { bd = d; near = p; }
        }
        if (near == null) return;
        w.player.claimAction("TUNING");
        EconomySystem es = EconomySystem.get(w);
        if (es != null) es.hint = "Tippe: " + near.name;
        if (w.controls.actionPressed) { w.controls.actionPressed = false; openMenu(car); }
    }

    private final Color ringCol = new Color(1f, 0.5f, 0.05f, 1f);

    /** Einfahrt jeder Werkstatt: orange Säule (von weitem sichtbar) und Bodenring (hier anhalten). */
    @Override
    public void render3d(GameWorld w, ch.blockcity.render.RenderContext ctx) {
        ch.blockcity.missions.MarkerRenderer mr = ch.blockcity.missions.MarkerRenderer.get();
        if (mr == null) return;
        if (!scanned) { scanned = true; for (CityMap.PointOfInterest p : w.city.pois) if (p.type.equals("tuning_shop")) shops.add(p); }
        for (int i = 0; i < shops.size; i++) {
            CityMap.PointOfInterest p = shops.get(i);
            float dx = p.pos.x - w.player.pos.x, dz = p.pos.z - w.player.pos.z;
            if (dx * dx + dz * dz > 260f * 260f) continue;
            mr.pillar(ctx, p.pos.x, 0f, p.pos.z, 0.9f, 24f, ringCol);
            mr.groundRing(ctx, p.pos.x, 0f, p.pos.z, 4.5f, ringCol);
        }
    }

    private void updateNitro(GameWorld w, Car car, float dt) {
        if (boostCar != null && (boostT <= 0f || boostCar != car || boostCar.removed || boostCar.dead)) {
            Tune t = tunes.get(boostCar);
            if (t != null) apply(boostCar, t, false);
            boostCar = null; boostT = 0;
        }
        if (cooldown > 0f) cooldown -= dt;
        if (boostCar != null) boostT -= dt;
        if (car != null && DEBUG_NITRO) tuneOf(car).nitro = true;
        TouchControls.TouchButton b = null;
        if (GameScreenHook.touch() != null) b = GameScreenHook.touch().get("nitro");
        EconomySystem es = EconomySystem.get(w);
        Tune tuning = tunes.get(car);
        boolean bereit = car != null && ((es != null && es.isMine(car)) || (tuning != null && tuning.nitro));
        if (car != null && w.controls.nitroPressed) {
            Tune t = bereit ? tuneOf(car) : null;
            if (t == null) w.toast("Hier fehlt Nitro. Ich kann es in der Werkstatt einbauen lassen.", 2.5f);
            else if (cooldown > 0f) w.toast("Nitro lädt noch...", 1f);
            else {
                boostCar = car; boostT = 2f; cooldown = 12f;
                car.maxSpeed = t.baseMax * MOTOR_SPEED[t.motor] * 1.35f;
                car.accel = t.baseAcc * MOTOR_ACC[t.motor] * 2.4f;
                w.toast("NITRO!", 1.2f, new Color(0.4f, 0.8f, 1f, 1));
            }
        }
        if (b != null) {
            b.visible = bereit;
            b.progress = cooldown > 0f ? Math.max(0f, Math.min(1f, 1f - cooldown / 12f)) : 1f;
        }
    }

    // ---------- Menü ----------
    private int repairPrice(Car c) {
        float dmg = c.maxHealth > 0 ? 1f - c.health / c.maxHealth : 0f;
        return repairPrice(c.type != null ? c.type.price : 10000, dmg);
    }

    /** Reparatur in der Werkstatt: bis 12 % vom Neupreis (mindestens CHF 1'500 bei Totalschaden). */
    public static int repairPrice(int carPrice, float dmg) {
        if (dmg < 0.02f) return 0;
        float full = Math.max(1500f, carPrice * 0.12f);
        return Math.max(100, Math.round(dmg * full / 10f) * 10);
    }

    /** Lebensenergie-Faktor der Panzerung aus dem gespeicherten Tuning ("motor,panzer,nitro"). */
    public static float armorMult(String csv) {
        if (csv == null) return 1f;
        String[] p = csv.split(",");
        try { return ARMOR_HP[Math.max(0, Math.min(3, Integer.parseInt(p[1])))]; } catch (RuntimeException e) { return 1f; }
    }

    void openMenu(Car car) {
        Tune t = tuneOf(car);
        MenuPanel m = new MenuPanel("Tuning-Werkstatt");
        m.text = "Rüste dein Auto auf. Gilt für das Auto, in dem du sitzt.";
        int rp = repairPrice(car);
        MenuPanel.Item it = m.add("Reparieren", rp == 0 ? "OK" : MenuUi.chf(rp), pp -> repair(car));
        it.sub = rp == 0 ? "Dein Auto ist heil." : "Zustand " + (int) (100 * car.health / car.maxHealth) + " %";
        if (rp == 0) it.enabled = false; else { MenuUi.priceTag(it, world.money, rp); }
        // Motor
        if (t.motor < 3) {
            int pr = MOTOR_PRICE[t.motor];
            it = m.add("Motor Stufe " + (t.motor + 1), MenuUi.chf(pr), pp -> buy(car, pr, "Motor Stufe " + (t.motor + 1), () -> t.motor++));
            it.sub = "Tempo +" + (int) ((MOTOR_SPEED[t.motor + 1] - 1) * 100) + " %, Beschleunigung +" + (int) ((MOTOR_ACC[t.motor + 1] - 1) * 100) + " %";
            MenuUi.priceTag(it, world.money, pr);
            if (!it.enabled) it.sub = it.sub + " (fehlen " + MenuUi.chf(pr - world.money) + ")";
        } else { it = m.add("Motor Stufe 3", null, null); it.owned = true; it.sub = "Maximal ausgebaut"; }
        // Panzerung
        if (t.armor < 3) {
            int pr = ARMOR_PRICE[t.armor];
            it = m.add("Panzerung Stufe " + (t.armor + 1), MenuUi.chf(pr), pp -> buy(car, pr, "Panzerung Stufe " + (t.armor + 1), () -> { t.armor++; }));
            it.sub = "Lebensenergie +" + (int) ((ARMOR_HP[t.armor + 1] - 1) * 100) + " %";
            MenuUi.priceTag(it, world.money, pr);
            if (!it.enabled) it.sub = it.sub + " (fehlen " + MenuUi.chf(pr - world.money) + ")";
        } else { it = m.add("Panzerung Stufe 3", null, null); it.owned = true; it.sub = "Maximal ausgebaut"; }
        if (EconomySystem.get(world).isMine(car) || t.nitro) {
            it = m.add("Nitro", null, null);
            it.owned = true;
            it.sub = "2 s Schub, 12 s Pause";
        } else {
            it = m.add("Nitro", MenuUi.chf(NITRO_PRICE),
                    pp -> buy(car, NITRO_PRICE, "Nitro", () -> t.nitro = true));
            it.sub = "Nur für dieses Auto. 2 s Schub, 12 s Pause.";
            MenuUi.priceTag(it, world.money, NITRO_PRICE);
        }
        MenuUi.open(m);
    }

    private void repair(Car car) {
        int rp = repairPrice(car);
        if (rp <= 0 || !world.spendMoney(rp, "Reparatur")) return;
        car.health = car.maxHealth;
        world.toast("Auto repariert!", 2f, new Color(0.5f, 1f, 0.6f, 1));
        openMenu(car);
    }

    private void buy(Car car, int price, String what, Runnable doIt) {
        if (!world.spendMoney(price, what)) return;
        doIt.run(); ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.TUNING);
        apply(car, tuneOf(car), true);
        world.toast(what + " eingebaut!", 2f, new Color(0.5f, 1f, 0.6f, 1));
        SaveSystem s = SaveSystem.get(world);
        if (s != null) s.save();
        openMenu(car);
    }

    public void openPaint(Car car, int preis) {
        MenuPanel m = new MenuPanel("Spritzwerk");
        m.text = world.wantedLevel > 0 ? "Mit dem neuen Lack erlischt die Fahndung." : "Wähle eine Farbe.";
        for (int i = 0; i < COLORS.length; i++) {
            Color farbe = COLORS[i];
            MenuPanel.Item it = m.add(NAMES[i], MenuUi.chf(preis), pp -> {
                if (world.player.vehicle != car || !world.spendMoney(preis, "Lackierung")) return;
                car.repaint(farbe);
                EconomySystem.get(world).repainted(car, Color.rgba8888(farbe));
                if (world.wantedLevel > 0) {
                    ch.blockcity.police.WantedSystem.clear(world);
                    world.toast("Fahndung gelöscht", 3f);
                }
                MenuUi.close();
            });
            it.swatch = farbe;
            MenuUi.priceTag(it, world.money, preis);
        }
        MenuUi.open(m);
    }

    /** Debug: Menü fürs aktuelle Auto öffnen. */
    public void debugOpen() {
        if (world.player.vehicle instanceof Car) openMenu((Car) world.player.vehicle);
    }

    /** Zugriff auf TouchControls ohne Abhängigkeit zur GameScreen-Struktur. */
    static final class GameScreenHook {
        static TouchControls touch() { return ch.blockcity.GameScreen.current != null ? ch.blockcity.GameScreen.current.touch : null; }
    }
}
