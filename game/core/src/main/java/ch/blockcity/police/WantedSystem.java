package ch.blockcity.police;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Fahndungslevel (0..5). Verbrechen erzeugen "Hitze" (in Sternen); Zeugen (Polizei/Passanten) oder schwere Taten nötig.
 * Ohne Sichtkontakt zur Polizei sinkt der Level Stern für Stern (evading = true). Garagen löschen die Fahndung (CHF 500).
 */
public class WantedSystem implements GameSystem, GameListener {
    public static final int GARAGE_PRICE = 500, GARAGE_MAX_LEVEL = 3;
    /** Spritzwerke (für Bodenringe auf der Karte). */
    public Array<CityMap.PointOfInterest> garages() { return garages; }

    /** Hitze in Sternen (0..5); Level = ceil(heat). */
    public float heat;
    /** true, solange die Polizei den Spieler nicht sieht (HUD kann blinken). */
    public boolean evading;
    public float evadeTimer;
    /** Restzeit der grossen Meldungen. */
    public float arrestNotice, lostNotice;
    /** Polizei hat den Spieler aktuell im Blick (oder gerade erst verloren). */
    public boolean contact;
    /** Suchphase: Kontakt verloren, Einheiten suchen an der letzten bekannten Position. */
    public boolean searching;
    /** Letzte bekannte Position (Zentrum des Suchkreises). */
    public float lastX, lastZ;
    /** Ziel der Einheiten: Spieler bei Kontakt, sonst letzte bekannte Position. */
    public float targetX, targetZ;
    public float searchTimer, searchNeeded, searchRadius;
    /** Spieler hat unbemerkt das Fahrzeug gewechselt: nur auf Nahdistanz erkennbar. */
    public boolean disguised;
    private float noSeeT;
    private Vehicle knownVeh;

    private final GameWorld world;
    private int lastLevel;
    private float losTimer;
    private boolean seenNow;
    private float lastCrimeTime = -100f;
    private String lastType = "";
    private float garageCd;
    private PoliceSystem police;

    private final Array<CityMap.PointOfInterest> garages = new Array<>();
    private final Array<ModelInstance> garageInst = new Array<>();
    private final Vector3 o = new Vector3(), d = new Vector3();

    private static WantedSystem cached;

    public static WantedSystem get(GameWorld w) {
        if (cached != null && cached.world == w) return cached;
        cached = w.system(WantedSystem.class);
        return cached;
    }

    public static void addHeat(GameWorld w, float amount) {
        WantedSystem s = get(w);
        if (s != null) s.add(amount, 5f);
    }

    public static void clear(GameWorld w) {
        WantedSystem s = get(w);
        if (s != null) s.reset();
        else w.wantedLevel = 0;
    }

    public WantedSystem(GameWorld w) {
        this.world = w;
        PoliceModels.ensure(w.models);
        placeGarages(w);
        if (System.getenv("BLOCKCITY_DBGPOL") != null) System.out.println("[POL] garages placed: " + garages.size);
    }

    // ---------- Garagen ----------

    private void placeGarages(GameWorld w) {
        CityMap city = w.city;
        for (CityMap.PointOfInterest ort : city.pois) {
            if (!"garage".equals(ort.type)) continue;
            garages.add(ort);
            ModelInstance halle = new ModelInstance(w.models.get("police_garage"));
            halle.transform.setToTranslation(ort.pos.x, 0, ort.pos.z - CityMap.CELL);
            garageInst.add(halle);
        }
        float c = ch.blockcity.city.CityGenerator.CX * CityMap.CELL;
        float[] angs = {40f, 130f, 220f, 310f};
        float[] rads = {330f, 420f, 360f, 450f};
        int added = 0;
        for (int k = 0; k < angs.length; k++) {
            float a = angs[k] * MathUtils.degreesToRadians;
            int cx0 = CityMap.cellOf(c + MathUtils.cos(a) * rads[k]), cz0 = CityMap.cellOf(c + MathUtils.sin(a) * rads[k]);
            boolean done = false;
            for (int r = 0; r < 24 && !done; r++) {
                for (int dz = -r; dz <= r && !done; dz++) {
                    for (int dx = -r; dx <= r && !done; dx++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        int cx = cx0 + dx, cz = cz0 + dz;
                        if (city.tile(cx, cz) != CityMap.SIDEWALK) continue;
                        int rx = 0, rz = 0;
                        if (city.tile(cx + 1, cz) == CityMap.ROAD) rx = 1;
                        else if (city.tile(cx - 1, cz) == CityMap.ROAD) rx = -1;
                        else if (city.tile(cx, cz + 1) == CityMap.ROAD) rz = 1;
                        else if (city.tile(cx, cz - 1) == CityMap.ROAD) rz = -1;
                        else continue;
                        float px = CityMap.cellCenter(cx), pz = CityMap.cellCenter(cz);
                        CityMap.PointOfInterest poi = new CityMap.PointOfInterest("garage", "Spritzwerk", px + rx * 3f, pz + rz * 3f);
                        city.pois.add(poi);
                        garages.add(poi);
                        ModelInstance mi = new ModelInstance(w.models.get("police_garage"));
                        mi.transform.setToTranslation(px - rx * 1.5f, 0, pz - rz * 1.5f)
                                .rotate(Vector3.Y, MathUtils.atan2(rx, rz) * MathUtils.radiansToDegrees);
                        garageInst.add(mi);
                        done = true;
                        added++;
                    }
                }
            }
        }
    }

    // ---------- Hitze ----------

    private void setLevel(int lvl) {
        w().wantedLevel = lvl;
        lastLevel = lvl;
    }

    private GameWorld w() { return world; }

    private int levelOf(float h) { return MathUtils.clamp((int) Math.ceil(h - 0.001f), 0, 5); }

    /** Hitze addieren, aber höchstens bis cap Sterne (nie senken). */
    private void add(float amount, float cap) {
        if (world.player.dead || ch.blockcity.activities.Cheats.noPolice) return;
        float nh = Math.min(heat + amount, cap);
        if (nh > heat) heat = nh;
        evadeTimer = 0;
        noteContact();
        int lvl = levelOf(heat);
        if (lvl > world.wantedLevel) {
            world.toast(lvl == 1 ? "Polizei ist hinter dir her!" : "Fahndungslevel " + lvl, 2.5f, new Color(1f, 0.85f, 0.2f, 1));
        }
        setLevel(lvl);
    }

    /** Polizei weiss jetzt, wo der Spieler ist (Verbrechen / Sichtung). */
    private void noteContact() {
        contact = true; searching = false; noSeeT = 0; searchTimer = 0; seenNow = true;
        lastX = world.player.pos.x; lastZ = world.player.pos.z;
        knownVeh = world.player.vehicle;
    }

    private void reset() {
        heat = 0; evadeTimer = 0; evading = false;
        contact = false; searching = false; searchTimer = 0; disguised = false; noSeeT = 0; seenNow = false;
        setLevel(0);
    }

    private boolean witnessed(GameWorld w, Vector3 where) {
        float r2 = 40f * 40f;
        for (int i = 0, n = w.npcs.size; i < n; i++) {
            Character c = w.npcs.get(i);
            if (c.dead || c.removed) continue;
            float dx = c.pos.x - where.x, dz = c.pos.z - where.z;
            if (dx * dx + dz * dz < r2) return true;
        }
        for (int i = 0, n = w.vehicles.size; i < n; i++) {
            Vehicle v = w.vehicles.get(i);
            if (!v.police || v.removed) continue;
            float dx = v.pos.x - where.x, dz = v.pos.z - where.z;
            if (dx * dx + dz * dz < r2) return true;
        }
        return false;
    }

    @Override
    public void onCrime(GameWorld w, String type, Vector3 where, int severity) {
        if (severity <= 0 || w.player.dead) return;
        if (!(severity >= 3 || w.wantedLevel > 0 || witnessed(w, where))) return;
        float amt = severity == 1 ? 0.6f : severity == 2 ? 1.0f : severity == 3 ? 1.6f : severity == 4 ? 2.2f : 3f;
        if (type.equals(lastType) && w.time - lastCrimeTime < 6f) amt *= 0.15f;
        lastType = type; lastCrimeTime = w.time;
        float cap = severity <= 2 ? 2f : severity == 3 ? 3f : 5f;
        add(amt, cap);
    }

    @Override
    public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        if (killer != w.player) return;
        if (victim instanceof Officer) add(2.2f, 5f);
        else onCrime(w, "murder", victim.pos, 3);
    }

    @Override
    public void onPlayerEnteredVehicle(GameWorld w, Vehicle v) {
        if (v.police && w.wantedLevel == 0 && w.time - lastCrimeTime > 1f) onCrime(w, "police_car", v.pos, 3);
    }

    @Override
    public void onPlayerRespawn(GameWorld w) { reset(); }

    // ---------- Update ----------

    private static final float[] SEARCH_TIME = {0, 8f, 12f, 18f, 25f, 35f};

    @Override
    public void update(GameWorld w, float dt) {
        if (ch.blockcity.activities.Cheats.noPolice && (w.wantedLevel > 0 || heat > 0)) { reset(); return; }
        if (w.wantedLevel != lastLevel) { // von aussen verändert
            heat = w.wantedLevel;
            lastLevel = w.wantedLevel;
            evadeTimer = 0;
            if (w.wantedLevel > 0) noteContact(); else { contact = false; searching = false; disguised = false; }
        }
        if (arrestNotice > 0) arrestNotice -= dt;
        if (lostNotice > 0) lostNotice -= dt;
        garageCd -= dt;
        int level = w.wantedLevel;
        if (level > 0 && !w.player.dead) {
            Vehicle pv = w.player.vehicle;
            losTimer -= dt;
            if (losTimer <= 0) { losTimer = 0.3f; seenNow = policeSees(w); }
            if (seenNow) {
                if (!contact || searching) {
                    w.toast("Die Polizei hat dich entdeckt!", 2.5f, new Color(1f, 0.5f, 0.4f, 1));
                }
                contact = true; searching = false; disguised = false; noSeeT = 0; searchTimer = 0;
                lastX = w.player.pos.x; lastZ = w.player.pos.z;
                knownVeh = pv;
                evadeTimer = 0; evading = false;
            } else {
                if (pv != knownVeh) { disguised = true; knownVeh = pv; } // unbemerkt Fahrzeug gewechselt
                if (contact) {
                    noSeeT += dt;
                    if (noSeeT >= 1.5f) {
                        contact = false; searching = true; searchTimer = 0;
                        w.toast("Sichtkontakt verloren - Polizei sucht dich", 3f, new Color(1f, 0.85f, 0.3f, 1));
                    }
                }
                if (!contact) {
                    searching = true;
                    evading = true;
                    searchRadius = 70f + 10f * level;
                    searchNeeded = SEARCH_TIME[level];
                    float dx = w.player.pos.x - lastX, dz = w.player.pos.z - lastZ;
                    boolean outside = dx * dx + dz * dz > searchRadius * searchRadius;
                    searchTimer += outside ? dt : dt * 0.35f;
                    evadeTimer = searchTimer;
                    if (searchTimer >= searchNeeded) {
                        reset();
                        lostNotice = 4f;
                        w.toast("Fahndung eingestellt", 3f, new Color(0.5f, 1f, 0.5f, 1));
                    }
                }
            }
        } else {
            evading = false; evadeTimer = 0; contact = false; searching = false;
        }
        if (contact) { targetX = w.player.pos.x; targetZ = w.player.pos.z; }
        else { targetX = lastX; targetZ = lastZ; }
        if (!contact && level > 0) evading = true; else evading = false;
        garageUpdate(w);
    }

    private void garageUpdate(GameWorld w) {
        Vehicle pv = w.player.vehicle;
        if (pv == null || garageCd > 0 || w.wantedLevel <= 0) return;
        for (int i = 0; i < garages.size; i++) {
            CityMap.PointOfInterest g = garages.get(i);
            float dx = g.pos.x - w.player.pos.x, dz = g.pos.z - w.player.pos.z;
            if (dx * dx + dz * dz > 49f || Math.abs(pv.speed) > 14f) continue;
            garageCd = 4f;
            if (w.wantedLevel > GARAGE_MAX_LEVEL) { w.toast("Zu heiss: Ab " + (GARAGE_MAX_LEVEL + 1) + " Sternen lackiert dir niemand das Auto", 3f, new Color(1f, 0.5f, 0.4f, 1)); return; }
            if (w.spendMoney(GARAGE_PRICE, "Spritzwerk: Neulackierung")) {
                Color nc = new Color(0.2f + w.rnd.nextFloat() * 0.7f, 0.2f + w.rnd.nextFloat() * 0.7f, 0.2f + w.rnd.nextFloat() * 0.7f, 1f);
                if (pv instanceof ch.blockcity.entity.Car) ((ch.blockcity.entity.Car) pv).repaint(nc); // repaint: sonst setzt das Schadensbild die alte Farbe zurück
                else if (pv.instance != null && pv.instance.getMaterial("paint") != null) pv.instance.getMaterial("paint").set(ColorAttribute.createDiffuse(nc));
                reset();
                lostNotice = 4f;
                w.toast("Fahndung gelöscht", 3f, new Color(0.5f, 1f, 0.5f, 1));
            }
            return;
        }
    }

    private boolean policeSees(GameWorld w) {
        float px = w.player.pos.x, py = w.player.pos.y + 1.2f, pz = w.player.pos.z;
        float rOff = disguised ? 25f : 60f, rCar = disguised ? 25f : 90f, rHeli = disguised ? 40f : 140f;
        rOff *= rOff; rCar *= rCar; rHeli *= rHeli;
        for (int i = 0, n = w.npcs.size; i < n; i++) {
            Character c = w.npcs.get(i);
            if (!(c instanceof Officer) || c.dead || c.vehicle != null) continue;
            if (sees(w, c.pos.x, c.pos.y + 1.6f, c.pos.z, px, py, pz, rOff)) return true;
        }
        for (int i = 0, n = w.vehicles.size; i < n; i++) {
            Vehicle v = w.vehicles.get(i);
            if (!v.police || v.removed || v.exploded || v == w.player.vehicle || !(v.driver instanceof Officer)) continue;
            if (sees(w, v.pos.x, v.pos.y + 1.6f, v.pos.z, px, py, pz, rCar)) return true;
        }
        if (police == null) police = w.system(PoliceSystem.class);
        if (police != null && police.heli != null && !police.heli.gone)
            if (sees(w, police.heli.pos.x, police.heli.pos.y, police.heli.pos.z, px, py, pz, rHeli)) return true;
        return false;
    }

    private boolean sees(GameWorld w, float x, float y, float z, float px, float py, float pz, float r2) {
        float dx = px - x, dy = py - y, dz = pz - z;
        float d2 = dx * dx + dy * dy + dz * dz;
        if (d2 > r2) return false;
        float dist = (float) Math.sqrt(d2);
        if (dist < 3f) return true;
        o.set(x, y, z);
        d.set(dx / dist, dy / dist, dz / dist);
        float hit = Math.min(w.city.raycast(o, d, dist), w.city.raycastBoxes(o.x, o.y, o.z, d.x, d.y, d.z, dist));
        return hit >= dist - 0.6f;
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        for (int i = 0; i < garageInst.size; i++) {
            CityMap.PointOfInterest g = garages.get(i);
            ctx.draw(garageInst.get(i), g.pos, 7f);
        }
    }
}
