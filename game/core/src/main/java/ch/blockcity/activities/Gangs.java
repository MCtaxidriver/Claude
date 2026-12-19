package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Player;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * Drei Banden mit eigenem Revier (Bezirk). Gruppen stehen herum, solange man sie nicht provoziert.
 * Provokation: zielen/schiessen in der Nähe, Mitglied verletzen oder zu lange im Revier bleiben.
 */
public class Gangs {
    public static class Def {
        final String name;
        final byte district;
        final Color shirt, pants, bandana;
        float territoryTime, toastCooldown;
        Def(String n, byte d, Color s, Color p, Color b) { name = n; district = d; shirt = s; pants = p; bandana = b; }
    }

    public static class Group {
        Def def;
        final Array<Gangster> members = new Array<>(6);
        boolean hostile, announced, countedKills, war;
        int killed;
        float cx, cz, lastSeen, calmTimer;
    }

    private final Activities act;
    /** Für die Karte: Reviere der Banden (gleiche Reihenfolge wie defs), Name und Kartenfarbe (RGB). */
    public static final String[] MAP_NAMES = {"Rostraben", "Nebelwölfe", "Strandhaie", "Moosbande", "Dünenreiter", "Palmenclan"};
    public static final byte[] MAP_DISTRICTS = {CityMap.D_INDUSTRIAL, CityMap.D_SUBURB, CityMap.D_BEACH, CityMap.D_FOREST, CityMap.D_DESERT, CityMap.D_RESORT};
    public static final int[] MAP_COLORS = {0xd02020, 0x1aa0a0, 0xf08020, 0xd8e030, 0xa01818, 0xf04d99};

    /** Bandenindex des Bezirks oder -1. */
    public static int gangOfDistrict(byte d) { for (int i = 0; i < MAP_DISTRICTS.length; i++) if (MAP_DISTRICTS[i] == d) return i; return -1; }

    private final Def[] defs = {
            new Def("Rostraben", CityMap.D_INDUSTRIAL, new Color(0.5f, 0.08f, 0.08f, 1), new Color(0.08f, 0.08f, 0.1f, 1), new Color(0.9f, 0.15f, 0.1f, 1)),
            new Def("Nebelwölfe", CityMap.D_SUBURB, new Color(0.1f, 0.5f, 0.52f, 1), new Color(0.35f, 0.36f, 0.4f, 1), new Color(0.95f, 0.85f, 0.2f, 1)),
            new Def("Strandhaie", CityMap.D_BEACH, new Color(0.95f, 0.5f, 0.1f, 1), new Color(0.92f, 0.92f, 0.88f, 1), new Color(0.15f, 0.35f, 0.85f, 1)),
            // Inselbanden (neue Biome)
            new Def("Moosbande", CityMap.D_FOREST, new Color(0.18f, 0.42f, 0.14f, 1), new Color(0.3f, 0.22f, 0.12f, 1), new Color(0.85f, 0.9f, 0.2f, 1)),
            new Def("Dünenreiter", CityMap.D_DESERT, new Color(0.8f, 0.65f, 0.3f, 1), new Color(0.35f, 0.25f, 0.15f, 1), new Color(0.7f, 0.1f, 0.1f, 1)),
            new Def("Palmenclan", CityMap.D_RESORT, new Color(0.95f, 0.95f, 0.9f, 1), new Color(0.15f, 0.55f, 0.6f, 1), new Color(0.95f, 0.3f, 0.6f, 1)),
    };
    private final Array<Group> groups = new Array<>();
    private float spawnTimer = 2f, hostTimer;
    private static final int MAX_MEMBERS = 16;

    Gangs(Activities a) { act = a; }

    public Def defAt(GameWorld w, float x, float z) {
        byte d = w.city.districtAt(x, z);
        for (Def df : defs) if (df.district == d) return df;
        return null;
    }

    private int memberCount() {
        int n = 0;
        for (int i = 0; i < groups.size; i++) n += groups.get(i).members.size;
        return n;
    }

    void update(GameWorld w, float dt) {
        Player p = w.player;
        Def here = p.dead ? null : defAt(w, p.pos.x, p.pos.z);
        for (Def df : defs) {
            if (df == here) {
                if (df.toastCooldown <= 0 && df.territoryTime == 0) w.toast("Revier der " + df.name + "!", 3f, df.bandana);
                df.territoryTime += dt;
                df.toastCooldown = 90f;
            } else {
                df.territoryTime = Math.max(0, df.territoryTime - dt * 2f);
                df.toastCooldown -= dt;
            }
        }
        // Spawnen
        spawnTimer -= dt;
        if (spawnTimer <= 0) {
            spawnTimer = 1.5f;
            if (here != null && memberCount() <= MAX_MEMBERS - 4) {
                int cnt = 0;
                for (int i = 0; i < groups.size; i++) if (groups.get(i).def == here) cnt++;
                if (cnt < 2) trySpawn(w, here);
            }
        }
        // Mitglieder
        for (int g = groups.size - 1; g >= 0; g--) {
            Group gr = groups.get(g);
            for (int i = gr.members.size - 1; i >= 0; i--) {
                Gangster m = gr.members.get(i);
                if (m.removed) { gr.members.removeIndex(i); continue; }
                float dx = m.pos.x - p.pos.x, dz = m.pos.z - p.pos.z;
                if (dx * dx + dz * dz > 150f * 150f) { m.removed = true; gr.members.removeIndex(i); continue; }
                m.update(w, dt);
            }
            if (gr.members.size == 0) { groups.removeIndex(g); }
        }
        hostTimer -= dt;
        if (hostTimer <= 0) { hostTimer = 0.25f; updateHostility(w); }
    }

    private void trySpawn(GameWorld w, Def def) {
        Player p = w.player;
        for (int t = 0; t < 10; t++) {
            float a = w.rnd.nextFloat() * MathUtils.PI2, d = 35f + w.rnd.nextFloat() * 40f;
            float x = p.pos.x + MathUtils.cos(a) * d, z = p.pos.z + MathUtils.sin(a) * d;
            if (!spotOk(w, def, x, z)) continue;
            Group gr = new Group();
            gr.def = def; gr.cx = x; gr.cz = z;
            int n = 3 + w.rnd.nextInt(2);
            for (int k = 0; k < n; k++) {
                float mx = x, mz = z;
                boolean ok = false;
                for (int q = 0; q < 6 && !ok; q++) {
                    mx = x + (w.rnd.nextFloat() - 0.5f) * 5f; mz = z + (w.rnd.nextFloat() - 0.5f) * 5f;
                    ok = spotOk(w, def, mx, mz);
                }
                if (!ok) continue;
                Gangster m = new Gangster().init(w, def);
                m.group = gr;
                m.pos.set(mx, w.groundHeight(mx, mz, 1f), mz);
                gr.members.add(m);
                w.npcs.add(m);
            }
            if (gr.members.size > 0) groups.add(gr);
            return;
        }
    }

    private boolean spotOk(GameWorld w, Def def, float x, float z) {
        if (w.city.districtAt(x, z) != def.district) return false;
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        byte t = w.city.tile(cx, cz);
        return t == CityMap.SIDEWALK || t == CityMap.PLAZA || t == CityMap.LOT || t == CityMap.BEACH || t == CityMap.GRASS;
    }

    /** true, solange eine Bande gerade Streit mit dem Spieler hat (auch Bandenkrieg). */
    public boolean anyHostile() {
        for (int g = 0; g < groups.size; g++) {
            Group gr = groups.get(g);
            if (gr.hostile && gr.members.size > 0) return true;
        }
        return false;
    }

    private void updateHostility(GameWorld w) {
        Player p = w.player;
        WeaponSystem ws = WeaponSystem.get(w);
        boolean shooting = ws != null && (ws.firing || ws.hitMarker > 0) && !p.dead;
        for (int g = 0; g < groups.size; g++) {
            Group gr = groups.get(g);
            if (gr.members.size == 0) continue;
            if (gr.war) { gr.hostile = true; gr.lastSeen = w.time; continue; }
            float dBest = 1e9f;
            boolean damaged = false, aimed = false;
            for (int i = 0; i < gr.members.size; i++) {
                Gangster m = gr.members.get(i);
                float dx = m.pos.x - p.pos.x, dz = m.pos.z - p.pos.z;
                float d2 = dx * dx + dz * dz;
                if (!m.dead && d2 < dBest) dBest = d2;
                if (m.health < m.maxHealth - 0.5f) damaged = true;
                if (ws != null && ws.target == m) aimed = true;
            }
            float d = (float) Math.sqrt(dBest);
            if (!gr.hostile) {
                boolean provoke = damaged || aimed && ws.crosshair && d < 35f
                        || shooting && d < 40f
                        || gr.def.territoryTime > 40f && d < 22f;
                if (provoke && !p.dead) makeHostile(w, gr);
            } else {
                if (p.dead || d > 90f && w.time - gr.lastSeen > 8f || w.time - gr.lastSeen > 30f && d > 25f) {
                    gr.hostile = false; gr.announced = false;
                    if (!p.dead && gr.def.territoryTime > 40f) gr.def.territoryTime = 10f;
                }
            }
        }
    }

    private void makeHostile(GameWorld w, Group src) {
        if (!src.hostile) {
            src.hostile = true; src.lastSeen = w.time;
            if (!src.announced) { src.announced = true; w.toast("Die " + src.def.name + " greifen an!", 3f, src.def.bandana); }
        }
        for (int i = 0; i < groups.size; i++) {
            Group o = groups.get(i);
            if (o != src && !o.hostile && o.def == src.def) {
                float dx = o.cx - src.cx, dz = o.cz - src.cz;
                if (dx * dx + dz * dz < 70f * 70f) { o.hostile = true; o.lastSeen = w.time; }
            }
        }
    }

    // ---- Missions-API (Bandenkrieg) ----
    public static final int N_DEFS = 3; // Missions-Banden (die 3 Stadtbanden); defs hat zusätzlich Inselbanden

    public String defName(int i) { return defs[i % defs.length].name; }

    /** Sucht einen begehbaren Punkt im Revier der Bande i, möglichst nahe an (nx, nz). */
    public boolean findTerritory(GameWorld w, int i, float nx, float nz, com.badlogic.gdx.math.Vector3 out) {
        Def def = defs[i % defs.length];
        float best = 1e12f; boolean found = false;
        for (int t = 0; t < 1500; t++) {
            int cx = 8 + w.rnd.nextInt(CityMap.SIZE - 16), cz = 8 + w.rnd.nextInt(CityMap.SIZE - 16);
            float x = CityMap.cellCenter(cx), z = CityMap.cellCenter(cz);
            if (!spotOk(w, def, x, z)) continue;
            float d = (x - nx) * (x - nx) + (z - nz) * (z - nz);
            if (d < best) { best = d; found = true; out.set(x, w.groundHeight(x, z, 1f), z); }
        }
        return found;
    }

    /** Spawnt n feindliche, bewaffnete Mitglieder der Bande i um (x, z). Bleiben feindlich bis tot. */
    public Array<Gangster> spawnWar(GameWorld w, int i, float x, float z, int n) {
        Def def = defs[i % defs.length];
        Group gr = new Group();
        gr.def = def; gr.cx = x; gr.cz = z; gr.hostile = true; gr.announced = true; gr.war = true; gr.lastSeen = w.time;
        Array<Gangster> out = new Array<>(n);
        for (int k = 0; k < n; k++) {
            float mx = x, mz = z;
            for (int q = 0; q < 10; q++) {
                float a = w.rnd.nextFloat() * MathUtils.PI2, d = 2f + w.rnd.nextFloat() * 5f;
                mx = x + MathUtils.cos(a) * d; mz = z + MathUtils.sin(a) * d;
                if (w.city.isWalkable(CityMap.cellOf(mx), CityMap.cellOf(mz))) break;
                mx = x; mz = z;
            }
            Gangster m = new Gangster().init(w, def);
            m.armed = true; m.group = gr;
            m.pos.set(mx, w.groundHeight(mx, mz, 1f), mz);
            gr.members.add(m); w.npcs.add(m); out.add(m);
        }
        groups.add(gr);
        return out;
    }

    void onKilled(GameWorld w, Gangster m) {
        int cash = 30 + w.rnd.nextInt(60);
        w.addMoney(cash, "Bandenmitglied");
        act.addRespect(5);
        Group gr = m.group;
        if (gr == null) return;
        makeHostile(w, gr);
        boolean allDead = true;
        for (int i = 0; i < gr.members.size; i++) if (!gr.members.get(i).dead) { allDead = false; break; }
        if (allDead && !gr.countedKills) {
            gr.countedKills = true;
            w.toast("BANDENKRIEG: " + gr.def.name + " ausgeschaltet! +1000 CHF, Respekt +20", 4f, new Color(1f, 0.85f, 0.2f, 1));
            w.addMoney(1000, null);
            act.addRespect(20);
            gr.hostile = false;
        }
    }

}
