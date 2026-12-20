package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Player;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.ObjectFloatMap;

/**
 * Überfälle: mit Waffe in der Hand am Eingang den Knopf halten.
 * Bank: 12 s, sofort 5 Sterne, CHF 500-1500, 20 min Sperrfrist.
 * Polizeiposten: Häftling befreien, 8 s, sofort 5 Sterne, CHF 500-1000, 20 min Sperrfrist.
 * Läden (Kleider, Tankstelle, Autohändler, Werkstatt): 5 s, 1-2 Sterne, CHF 100-500, 10 min Sperrfrist.
 */
public class Robbery implements GameSystem {
    static final float RADIUS = 4.5f, COOLDOWN = 600f, COOLDOWN_BIG = 1200f;
    private static final Color BAR = new Color(1f, 0.35f, 0.3f, 1f), TXT = new Color(1f, 0.9f, 0.5f, 1f);

    private final GameWorld world;
    private final ObjectFloatMap<CityMap.PointOfInterest> lastRob = new ObjectFloatMap<>();
    private CityMap.PointOfInterest target;
    private float progress, grace;
    private boolean started;
    /** Fuer Anzeige: 0..1, sonst < 0. */
    public float shown = -1f;
    private boolean armed;

    public static Robbery get(GameWorld w) { return w.system(Robbery.class); }
    public Robbery(GameWorld w) { world = w; }

    private static boolean robbable(String t) {
        switch (t) {
            case "bank": case "police": case "clothes_shop": case "gas_station": case "car_shop": case "luxury_shop":
            case "bike_shop": case "boat_shop": case "plane_shop": case "tuning_shop": return true;
            default: return false;
        }
    }
    /** Bank und Polizeiposten: grosser Coup mit sofort 5 Sternen. */
    private static boolean big(CityMap.PointOfInterest p) { return p.type.equals("bank") || p.type.equals("police"); }
    private static float duration(CityMap.PointOfInterest p) { return p.type.equals("bank") ? 12f : p.type.equals("police") ? 8f : 5f; }
    public static String label(CityMap.PointOfInterest p) { return p != null && p.type.equals("police") ? "BEFREIEN" : "AUSRAUBEN"; }

    private boolean ready(CityMap.PointOfInterest p) {
        return !lastRob.containsKey(p) || world.time - lastRob.get(p, 0f) >= (big(p) ? COOLDOWN_BIG : COOLDOWN);
    }

    /** True, wenn an diesem Ort statt des Ladenmenues ein Ueberfall moeglich ist (Waffe in der Hand, keine Sperrfrist). */
    public static boolean blocks(GameWorld w, CityMap.PointOfInterest p) {
        Robbery r = get(w);
        return r != null && p != null && robbable(p.type) && r.armed && r.ready(p);
    }

    @Override
    public void update(GameWorld w, float dt) {
        Player p = w.player;
        WeaponSystem ws = WeaponSystem.get(w);
        armed = ws != null && ws.current != Weapon.FISTS && !p.dead && p.vehicle == null;
        CityMap.PointOfInterest near = null;
        if (armed && w.city != null) {
            float bd = RADIUS * RADIUS;
            for (int i = 0; i < w.city.pois.size; i++) {
                CityMap.PointOfInterest q = w.city.pois.get(i);
                if (!robbable(q.type)) continue;
                float dx = q.pos.x - p.pos.x, dz = q.pos.z - p.pos.z, d = dx * dx + dz * dz;
                if (d < bd && ready(q)) { bd = d; near = q; }
            }
        }
        if (near == null || near != target) { progress = 0f; started = false; target = near; shown = -1f; }
        if (near == null) return;
        p.claimAction(label(near));
        if (w.controls.actionHeld || w.controls.actionPressed) grace = 0.3f;
        if (grace > 0f) {
            grace -= dt;
            if (!started) {
                started = true;
                if (big(near)) { // Bank / Gefangenenbefreiung: sofort Grossalarm
                    WantedSystem.addHeat(w, 5f);
                    w.toast(near.type.equals("police") ? "GEFANGENENBEFREIUNG! 5 Sterne" : "BANKÜBERFALL! 5 Sterne", 3f, BAR);
                } else { WantedSystem.addHeat(w, 1f); w.toast("Überfall: " + near.name, 2f, BAR); }
            }
            progress += dt;
            if (progress >= duration(near)) finish(w, near);
        } else if (progress > 0f) progress = Math.max(0f, progress - dt * 2f);
        shown = progress > 0f && target != null ? progress / duration(target) : -1f;
    }

    private void finish(GameWorld w, CityMap.PointOfInterest q) {
        boolean bank = q.type.equals("bank"), police = q.type.equals("police");
        int reward = bank ? MathUtils.random(50, 150) * 10 : police ? MathUtils.random(50, 100) * 10 : MathUtils.random(10, 50) * 10;
        lastRob.put(q, w.time);
        if (!big(q)) WantedSystem.addHeat(w, 1f);
        if (police) w.addMoney(reward, "Der befreite Häftling bedankt sich");
        else w.addMoney(reward, "Überfall " + q.name);
        System.out.println("[ROB] " + q.type + " " + q.name + " reward=" + reward + " wanted=" + w.wantedLevel);
        progress = 0f; started = false; target = null; shown = -1f;
    }

    /** Fortschrittsbalken (Batch laeuft). */
    public static void draw(Hud hud, GameWorld w) {
        Robbery r = get(w);
        if (r == null || r.shown < 0f) return;
        float W = hud.W(), H = hud.H(), bw = W * 0.3f, bh = H * 0.03f, x = (W - bw) / 2, y = H * 0.3f;
        hud.drawText(label(r.target), W / 2, y + bh + hud.textHeight(0.8f) + 6f, 0.8f, TXT, 1);
        hud.box(x - 3, y - 3, bw + 6, bh + 6, 0f, 0f, 0f, 0.7f);
        hud.box(x, y, Math.max(2f, bw * Math.min(1f, r.shown)), bh, 1f, 0.3f, 0.25f, 1f);
    }
}
