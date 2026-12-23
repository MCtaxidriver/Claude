package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

import java.util.Random;

/** 50 versteckte goldene Gartenzwerge (Dächer, Parks, Strand, Gassen). */
public class Collectibles {
    public static final int COUNT = 50;
    private static final int GNOME_RED = Boxes.rgba(0.85f, 0.1f, 0.1f), GNOME_BLUE = Boxes.rgba(0.15f, 0.3f, 0.8f),
            GNOME_SKIN = Boxes.rgba(0.95f, 0.75f, 0.6f), GNOME_WHITE = Boxes.rgba(0.95f, 0.95f, 0.95f),
            GOLD = Boxes.rgba(1f, 0.8f, 0.15f);
    private static final int[] MILESTONES = {10, 25, 50};

    private final Activities act;
    final float[] x = new float[COUNT], y = new float[COUNT], z = new float[COUNT];
    final boolean[] got = new boolean[COUNT];
    public int collected;
    private int rewardsClaimed; // Bitmaske der Meilensteine

    Collectibles(Activities a, GameWorld w) {
        act = a;
        generate(w);
        Preferences p = Activities.prefs();
        if (p != null) {
            String s = p.getString("gnomes", "");
            for (int i = 0; i < COUNT && i < s.length(); i++) if (s.charAt(i) == '1') { got[i] = true; collected++; }
            rewardsClaimed = p.getInteger("gnomeRewards", 0);
        }
    }

    void save(Preferences p) {
        StringBuilder sb = new StringBuilder(COUNT);
        for (int i = 0; i < COUNT; i++) sb.append(got[i] ? '1' : '0');
        p.putString("gnomes", sb.toString());
        p.putInteger("gnomeRewards", rewardsClaimed);
    }

    private void generate(GameWorld w) {
        CityMap c = w.city;
        Random r = new Random(c.seed * 31 + 4711);
        int n = 0;
        // Kategorie: 0 Dach (14), 1 Park (12), 2 Strand (8), 3 Gasse/Hof (10), 4 sonstiges (6)
        int[] quota = {14, 12, 8, 10, 6};
        for (int cat = 0; cat < 5; cat++) {
            int placed = 0, tries = 0;
            while (placed < quota[cat] && tries++ < 20000 && n < COUNT) {
                if (cat == 0) {
                    if (c.buildings.size == 0) break;
                    CityMap.Building b = c.buildings.get(r.nextInt(c.buildings.size));
                    if (b.height < 8f || b.kind == CityMap.D_AIRPORT || "Rock".equals(b.name) || "Ship".equals(b.name) || "Crane".equals(b.name)) continue;
                    float bx = (b.x0 + b.x1) * 0.5f * CityMap.CELL + (r.nextFloat() - 0.5f) * (b.x1 - b.x0 - 1) * CityMap.CELL * 0.6f;
                    float bz = (b.z0 + b.z1) * 0.5f * CityMap.CELL + (r.nextFloat() - 0.5f) * (b.z1 - b.z0 - 1) * CityMap.CELL * 0.6f;
                    if (!place(n, bx, b.height, bz)) continue;
                } else {
                    int cx = 10 + r.nextInt(CityMap.SIZE - 20), cz = 10 + r.nextInt(CityMap.SIZE - 20);
                    byte t = c.tile(cx, cz);
                    boolean ok;
                    switch (cat) {
                        case 1: ok = t == CityMap.PARK; break;
                        case 2: ok = t == CityMap.BEACH; break;
                        case 3: ok = t == CityMap.LOT; break;
                        default: ok = t == CityMap.GRASS || t == CityMap.SIDEWALK || t == CityMap.PLAZA;
                    }
                    if (!ok || c.districtAt(CityMap.cellCenter(cx), CityMap.cellCenter(cz)) == CityMap.D_AIRPORT) continue;
                    float px = CityMap.cellCenter(cx) + (r.nextFloat() - 0.5f) * 4f, pz = CityMap.cellCenter(cz) + (r.nextFloat() - 0.5f) * 4f;
                    if (!place(n, px, c.heightAt(cx, cz), pz)) continue;
                }
                n++; placed++;
            }
        }
        // Rest auffüllen (Fallback), falls eine Kategorie zu wenig Orte hatte
        int guard = 0;
        while (n < COUNT && guard++ < 50000) {
            int cx = 10 + r.nextInt(CityMap.SIZE - 20), cz = 10 + r.nextInt(CityMap.SIZE - 20);
            byte t = c.tile(cx, cz);
            if (t != CityMap.GRASS && t != CityMap.PARK && t != CityMap.SIDEWALK && t != CityMap.LOT) continue;
            if (place(n, CityMap.cellCenter(cx), c.heightAt(cx, cz), CityMap.cellCenter(cz))) n++;
        }
        for (; n < COUNT; n++) { x[n] = 0; y[n] = -999; z[n] = 0; got[n] = true; collected++; }
    }

    private boolean place(int i, float px, float py, float pz) {
        for (int k = 0; k < i; k++) { float dx = x[k] - px, dz = z[k] - pz; if (dx * dx + dz * dz < 40f * 40f) return false; }
        x[i] = px; y[i] = py; z[i] = pz;
        return true;
    }

    private boolean gehoben;
    void update(GameWorld w, float dt) {
        Player p = w.player;
        if (!gehoben) { // die Zwerge habe ich verteilt, bevor es Hügel gab
            gehoben = true;
            for (int i = 0; i < COUNT; i++) if (y[i] == 0) y[i] = w.city.boden(x[i], z[i]);
        }
        if (p.dead) return;
        float r = p.vehicle != null ? 2.8f : 1.5f;
        for (int i = 0; i < COUNT; i++) {
            if (got[i]) continue;
            float dx = x[i] - p.pos.x, dz = z[i] - p.pos.z, dy = y[i] - p.pos.y;
            float d2 = dx * dx + dz * dz;
            if (d2 < r * r && dy < 3f && dy > -3f) { collect(w, i); continue; }
            if (d2 < 45f * 45f) act.markerMini(x[i], z[i], 1f, 0.85f, 0.1f);
        }
    }

    private void collect(GameWorld w, int i) {
        got[i] = true; collected++;
        act.markDirty();
        w.addMoney(100, null);
        w.toast("Gartenzwerg " + collected + "/" + COUNT + "  +100 CHF", 3f, new Color(1f, 0.85f, 0.2f, 1));
        for (int m = 0; m < MILESTONES.length; m++) {
            if (collected >= MILESTONES[m] && (rewardsClaimed & (1 << m)) == 0) {
                rewardsClaimed |= 1 << m;
                reward(w, m);
            }
        }
    }

    private void reward(GameWorld w, int m) {
        WeaponSystem ws = WeaponSystem.get(w);
        Color gold = new Color(1f, 0.9f, 0.3f, 1);
        if (m == 0) {
            if (ws != null) ws.giveWeapon(Weapon.SHOTGUN, 40);
            w.addMoney(800, null);
            w.toast("10 Zwerge! Belohnung: Schrotflinte + 800 CHF", 4f, gold);
        } else if (m == 1) {
            if (ws != null) { ws.giveWeapon(Weapon.SMG, 200); ws.giveWeapon(Weapon.RIFLE, 120); }
            w.player.armor = 100f;
            w.addMoney(2500, null);
            w.toast("25 Zwerge! Belohnung: Sturmwaffen, Weste + 2500 CHF", 4f, gold);
        } else {
            if (ws != null) ws.giveWeapon(Weapon.ROCKET_LAUNCHER, 20);
            w.addMoney(15000, null);
            w.toast("ALLE 50 ZWERGE! Raketenwerfer + 15000 CHF. Du bist eine Legende!", 6f, gold);
        }
    }

    void render(GameWorld w, RenderContext ctx) {
        Boxes b = act.boxes;
        Player p = w.player;
        float t = w.time;
        for (int i = 0; i < COUNT; i++) {
            if (got[i]) continue;
            float dx = x[i] - p.pos.x, dz = z[i] - p.pos.z;
            if (dx * dx + dz * dz > 110f * 110f) continue;
            float bob = MathUtils.sin(t * 2f + i) * 0.1f;
            float by = y[i] + 0.25f + bob, deg = (t * 90f + i * 37f) % 360f;
            b.draw(ctx, w, GNOME_BLUE, false, x[i], by, z[i], 0.34f, 0.34f, 0.26f, deg);          // Körper
            b.draw(ctx, w, GNOME_SKIN, false, x[i], by + 0.34f, z[i], 0.24f, 0.2f, 0.22f, deg);   // Kopf
            b.draw(ctx, w, GNOME_WHITE, false, x[i], by + 0.3f, z[i], 0.26f, 0.08f, 0.24f, deg);  // Bart
            b.draw(ctx, w, GNOME_RED, false, x[i], by + 0.54f, z[i], 0.22f, 0.22f, 0.2f, deg);    // Mütze
            b.draw(ctx, w, GNOME_RED, false, x[i], by + 0.74f, z[i], 0.1f, 0.14f, 0.1f, deg);
            // goldenes Leuchten (Lichtsäule + Schwebe-Diamant)
            b.draw(ctx, w, GOLD, true, x[i], y[i] + 1.4f + bob * 2f, z[i], 0.22f, 0.22f, 0.22f, deg * 2f);
            if (dx * dx + dz * dz < 60f * 60f) b.draw(ctx, w, GOLD, true, x[i], y[i], z[i], 0.07f, 3.2f, 0.07f, 0f);
        }
    }
}
