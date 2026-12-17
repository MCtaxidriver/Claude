package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Aufsammelbare Gegenstände am Boden (Geld, Gesundheit, Schutzweste, Munition ...).
 * Gezeichnet als kleine, drehende, wippende Klötze. Der Spieler sammelt sie ein, indem er darüber läuft/fährt.
 *
 * Spawnen (von überall): {@code PickupSystem.spawn(world, "cash", x, z, 50);}
 * Eingebaute Typen: "cash" (world.addMoney), "health" (+Leben), "armor" (+Weste).
 * Für alle anderen Typen (z.B. "ammo", "weapon") muss ein Modul einen Handler registrieren:
 * {@code PickupSystem ps = world.system(PickupSystem.class); ps.setHandler("ammo", (w, p) -> { ...; return true; });}
 * p.data (optional, String) kann z.B. den Waffen-Key tragen. Gibt der Handler false zurück, bleibt der Pickup liegen.
 * Ohne Handler werden unbekannte Typen nicht eingesammelt.
 */
public class PickupSystem implements GameSystem {
    /** Reaktion auf das Einsammeln. true = eingesammelt (Pickup verschwindet). */
    public interface Handler {
        boolean onPickup(GameWorld w, Pickup p);
    }

    public static class Pickup {
        public String type;
        public int amount;
        /** Zusatzinfo (z.B. Waffen-Key bei "ammo"/"weapon"), darf null sein. */
        public String data;
        public final Vector3 pos = new Vector3();
        /** Restlebensdauer in s (< 0 = bleibt für immer). */
        public float life;
        public float age;
        public boolean active;
        /** Wird bei Ablauf/Einsammeln automatisch wieder aufgetaucht? (Respawn-Pickups, z.B. Weste im Park). */
        public float respawnTime;
        float respawnTimer;
        float phase;
    }

    public static final int MAX = 96;
    private final Pickup[] pool = new Pickup[MAX];
    private final ObjectMap<String, Handler> handlers = new ObjectMap<>();
    private final ObjectMap<String, ModelInstance> visuals = new ObjectMap<>();
    private final Vector3 tmp = new Vector3();
    private int next;
    private static final Color CASH = new Color(0.25f, 0.85f, 0.3f, 1);
    private static final Color HEALTH = new Color(0.95f, 0.2f, 0.25f, 1);
    private static final Color ARMOR = new Color(0.25f, 0.45f, 0.95f, 1);
    private static final Color AMMO = new Color(0.85f, 0.75f, 0.2f, 1);
    private static final Color OTHER = new Color(0.9f, 0.9f, 0.9f, 1);
    private static final Color TOAST_GREEN = new Color(0.4f, 1f, 0.4f, 1);
    private static final Color TOAST_BLUE = new Color(0.5f, 0.7f, 1f, 1);

    public PickupSystem() {
        for (int i = 0; i < MAX; i++) pool[i] = new Pickup();
    }

    /** Statischer Zugang: spawnt einen Pickup, falls das System registriert ist (sonst null). */
    public static Pickup spawn(GameWorld world, String type, float x, float z, int amount) {
        PickupSystem ps = world.system(PickupSystem.class);
        return ps == null ? null : ps.spawn(world, type, x, z, amount, null, 90f);
    }

    /**
     * Spawnt einen Pickup. life in Sekunden (< 0 = dauerhaft). Bei vollem Pool wird der älteste ersetzt.
     */
    public Pickup spawn(GameWorld world, String type, float x, float z, int amount, String data, float life) {
        Pickup p = null;
        for (int i = 0; i < MAX; i++) {
            Pickup c = pool[(next + i) % MAX];
            if (!c.active && c.respawnTime <= 0) { p = c; next = (next + i + 1) % MAX; break; }
        }
        if (p == null) { // ältesten nicht-dauerhaften überschreiben
            float oldest = -1;
            for (Pickup c : pool) if (c.life >= 0 && c.age > oldest) { oldest = c.age; p = c; }
            if (p == null) return null;
        }
        p.type = type; p.amount = amount; p.data = data;
        p.pos.set(x, world.groundHeight(x, z, 0.5f), z);
        p.life = life; p.age = 0; p.active = true;
        p.respawnTime = 0; p.respawnTimer = 0;
        p.phase = world.rnd.nextFloat() * MathUtils.PI2;
        return p;
    }

    /** Fester Pickup, der nach dem Einsammeln nach respawnSeconds wieder erscheint (z.B. Westen-Verstecke). */
    public Pickup spawnPermanent(GameWorld world, String type, float x, float z, int amount, String data, float respawnSeconds) {
        Pickup p = spawn(world, type, x, z, amount, data, -1f);
        if (p != null) p.respawnTime = respawnSeconds;
        return p;
    }

    public void setHandler(String type, Handler h) { handlers.put(type, h); }

    /** Alle Pickups (aktive und inaktive). Nur lesen. */
    public Pickup[] all() { return pool; }

    public void remove(Pickup p) { p.active = false; p.respawnTime = 0; }

    private boolean seeded;

    /** Feste Pickups: Gesundheit beim Spital und in Parks, Westen bei der Polizei (respawnen nach dem Einsammeln). */
    private void seedWorld(GameWorld world) {
        seeded = true;
        for (ch.blockcity.city.CityMap.PointOfInterest poi : world.city.pois) {
            if ("hospital".equals(poi.type)) {
                spawnPermanent(world, "health", poi.pos.x - 2.5f, poi.pos.z + 1f, 50, null, 90f);
                spawnPermanent(world, "health", poi.pos.x + 2.5f, poi.pos.z + 1f, 50, null, 90f);
            } else if ("police".equals(poi.type)) {
                spawnPermanent(world, "armor", poi.pos.x + 2.5f, poi.pos.z + 1f, 50, null, 180f);
            }
        }
        java.util.Random r = new java.util.Random(world.city.seed ^ 0x5eedL);
        int placed = 0;
        for (int tries = 0; tries < 4000 && placed < 10; tries++) {
            int cx = r.nextInt(ch.blockcity.city.CityMap.SIZE), cz = r.nextInt(ch.blockcity.city.CityMap.SIZE);
            if (world.city.tile(cx, cz) != ch.blockcity.city.CityMap.PARK) continue;
            spawnPermanent(world, placed % 3 == 2 ? "armor" : "health", ch.blockcity.city.CityMap.cellCenter(cx), ch.blockcity.city.CityMap.cellCenter(cz), placed % 3 == 2 ? 40 : 35, null, 120f);
            placed++;
        }
    }

    @Override
    public void update(GameWorld world, float dt) {
        if (!seeded) seedWorld(world);
        Player pl = world.player;
        boolean inCar = pl.vehicle != null;
        float r = inCar ? 2.8f : 1.3f;
        float r2 = r * r;
        for (int i = 0; i < MAX; i++) {
            Pickup p = pool[i];
            if (!p.active) {
                if (p.respawnTime > 0) {
                    p.respawnTimer -= dt;
                    if (p.respawnTimer <= 0) { p.active = true; p.age = 0; }
                }
                continue;
            }
            p.age += dt;
            if (p.life >= 0 && p.age >= p.life) { p.active = false; continue; }
            if (pl.dead) continue;
            float dx = p.pos.x - pl.pos.x, dz = p.pos.z - pl.pos.z, dy = p.pos.y - pl.pos.y;
            if (dx * dx + dz * dz < r2 && dy < 2.5f && dy > -2.5f) collect(world, p);
        }
    }

    private void collect(GameWorld world, Pickup p) {
        boolean taken;
        Handler h = handlers.get(p.type);
        if (h != null) taken = h.onPickup(world, p);
        else {
            Player pl = world.player;
            switch (p.type) {
                case "cash":
                    world.addMoney(p.amount, "aufgehoben");
                    taken = true;
                    break;
                case "health":
                    if (pl.health >= pl.maxHealth) { taken = false; break; }
                    int hpAdd = (int) (p.amount * pl.maxHealth / 100f);
                    pl.health = Math.min(pl.maxHealth, pl.health + hpAdd);
                    world.toast("+" + hpAdd + " Gesundheit", 2f, TOAST_GREEN);
                    taken = true;
                    break;
                case "armor":
                    if (pl.armor >= 100) { taken = false; break; }
                    pl.armor = Math.min(100, pl.armor + p.amount);
                    world.toast("Schutzweste +" + p.amount, 2f, TOAST_BLUE);
                    taken = true;
                    break;
                default:
                    taken = false;
            }
        }
        if (taken) {
            p.active = false;
            if (p.respawnTime > 0) p.respawnTimer = p.respawnTime;
        }
    }

    private ModelInstance visual(GameWorld world, String type) {
        ModelInstance mi = visuals.get(type);
        if (mi == null) {
            mi = new ModelInstance(world.models.get("box"));
            Color c;
            switch (type) {
                case "cash": c = CASH; break;
                case "health": c = HEALTH; break;
                case "armor": c = ARMOR; break;
                case "ammo": c = AMMO; break;
                default: c = OTHER;
            }
            mi.getMaterial("color").set(ColorAttribute.createDiffuse(c));
            mi.getMaterial("color").set(ColorAttribute.createEmissive(c.r * 0.35f, c.g * 0.35f, c.b * 0.35f, 1f));
            visuals.put(type, mi);
        }
        return mi;
    }

    @Override
    public void render3d(GameWorld world, RenderContext ctx) {
        float max2 = 90f * 90f;
        for (int i = 0; i < MAX; i++) {
            Pickup p = pool[i];
            if (!p.active) continue;
            if (p.pos.dst2(ctx.cam.position) > max2) continue;
            // kurz vor Ablauf blinken
            if (p.life >= 0 && p.life - p.age < 5f && ((int) (p.age * 8f) & 1) == 0) continue;
            ModelInstance mi = visual(world, p.type);
            float t = world.time + p.phase;
            float y = p.pos.y + 0.35f + MathUtils.sin(t * 3f) * 0.12f;
            float sx, sy, sz;
            switch (p.type) {
                case "cash": sx = 0.55f; sy = 0.22f; sz = 0.32f; break;
                case "health": sx = 0.5f; sy = 0.5f; sz = 0.5f; break;
                case "armor": sx = 0.6f; sy = 0.6f; sz = 0.18f; break;
                default: sx = 0.42f; sy = 0.3f; sz = 0.42f;
            }
            mi.transform.setToTranslation(p.pos.x, y, p.pos.z).rotate(0, 1, 0, (t * 140f) % 360f).scale(sx, sy, sz);
            tmp.set(p.pos.x, y, p.pos.z);
            ctx.draw(mi, tmp, 0.8f);
        }
    }
}
