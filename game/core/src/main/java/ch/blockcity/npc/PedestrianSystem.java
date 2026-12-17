package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.render.Models;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Spawnt/despawnt Fussgänger rund um den Spieler (Trottoir/Platz/Park, im Zentrum dichter), aktualisiert sie
 * (ferne seltener), lässt sie auf Verbrechen, Schüsse, Hupen und Fahrzeuge reagieren.
 * API: {@link #alarm}, {@link #peds}, {@link #spawnAt}.
 */
public class PedestrianSystem implements GameSystem, GameListener {
    public static final int MIN_COUNT = 30, MAX_COUNT = 45;
    static final float SPAWN_MIN = 40f, SPAWN_MAX = 118f, DESPAWN = 135f;

    /** Alle von diesem System verwalteten Fussgänger. */
    public final Array<Pedestrian> peds = new Array<>();
    private float spawnTimer, densityTimer, hornCooldown;
    private int targetCount = MIN_COUNT;
    private int fails;
    private ModelInstance[] acc;
    private final Vector3 ptmp = new Vector3();

    private void buildAcc(GameWorld w) {
        com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = w.models.builder();
        Color[] cols = {new Color(0.08f, 0.08f, 0.1f, 1), new Color(0.75f, 0.2f, 0.2f, 1), new Color(0.2f, 0.5f, 0.3f, 1),
                new Color(0.55f, 0.38f, 0.2f, 1), new Color(0.25f, 0.25f, 0.3f, 1)};
        float[][] dims = {{0.08f, 0.14f, 0.03f}, {0.3f, 0.3f, 0.14f}, {0.3f, 0.3f, 0.14f}, {0.3f, 0.3f, 0.14f}, {0.42f, 0.1f, 0.42f}};
        acc = new ModelInstance[5];
        for (int i = 0; i < 5; i++) {
            Model m = mb.createBox(dims[i][0], dims[i][1], dims[i][2], Models.mat("acc" + i, cols[i]), Usage.Position | Usage.Normal);
            acc[i] = new ModelInstance(m);
        }
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        if (acc == null) buildAcc(w);
        float cx = ctx.cam.position.x, cz = ctx.cam.position.z;
        for (int i = 0; i < peds.size; i++) {
            Pedestrian p = peds.get(i);
            if (p.accessory == 0 || p.dead || p.knockdownTimer > 0 || p.instance == null) continue;
            float dx = p.pos.x - cx, dz = p.pos.z - cz;
            if (dx * dx + dz * dz > 45f * 45f) continue;
            int k = p.accessory <= 1 ? 0 : p.accessory - 1;
            ModelInstance mi = acc[k];
            Node arm = p.instance.getNode(p.accessory == 1 ? "armR" : p.accessory == 5 ? "head" : "armL");
            if (arm == null) continue;
            mi.transform.set(p.instance.transform).mul(arm.globalTransform);
            if (p.accessory == 1) mi.transform.translate(0.02f, -0.62f, 0.1f);
            else if (p.accessory == 5) mi.transform.translate(0, 0.4f, 0);
            else mi.transform.translate(-0.05f, -0.68f, 0.0f);
            ptmp.set(p.pos).add(0, 1f, 0);
            ctx.draw(mi, ptmp, 1f);
        }
    }

    @Override
    public void update(GameWorld w, float dt) {
        float px = w.player.pos.x, pz = w.player.pos.z;
        Vehicle pv = w.player.vehicle;

        // Dichte (Zentrum = hohe Gebäude in der Nähe) einmal pro Sekunde schätzen
        densityTimer -= dt;
        if (densityTimer <= 0) {
            densityTimer = 1.5f;
            int tall = 0;
            for (int i = -2; i <= 2; i++)
                for (int j = -2; j <= 2; j++) {
                    int cx = CityMap.cellOf(px + i * 14f), cz = CityMap.cellOf(pz + j * 14f);
                    if (w.city.heightAt(cx, cz) > 14f) tall++;
                }
            targetCount = Math.round((MIN_COUNT + Math.round((MAX_COUNT - MIN_COUNT) * Math.min(1f, tall / 8f))) * ch.blockcity.ui.Settings.pedScale());
        }

        // Update + Despawn
        hornCooldown -= dt;
        boolean horn = pv != null && w.controls.hornPressed && hornCooldown <= 0;
        if (horn) hornCooldown = 0.6f;
        for (int i = peds.size - 1; i >= 0; i--) {
            Pedestrian p = peds.get(i);
            if (p.removed) { peds.removeIndex(i); continue; }
            float dx = p.pos.x - px, dz = p.pos.z - pz;
            float d2 = dx * dx + dz * dz;
            if (d2 > DESPAWN * DESPAWN && !p.persistent) { p.removed = true; peds.removeIndex(i); continue; }
            if (d2 < 55f * 55f) {
                p.tick(dt);
                if (!p.dead) reactToVehicles(w, p, pv, horn, d2);
            } else {
                p.lodAccum += dt;
                float step = d2 < 90f * 90f ? 0.15f : 0.4f;
                if (p.lodAccum >= step) { p.tick(Math.min(p.lodAccum, 0.5f)); p.lodAccum = 0; }
            }
        }

        // Spawn
        spawnTimer -= dt;
        if (spawnTimer <= 0 && peds.size < targetCount && !ch.blockcity.minigames.Minigames.zombieActive) { // [MINIGAMES] keine Passanten im Zombie-Modus
            spawnTimer = fails > 10 ? 0.5f : 0.08f;
            if (spawnNear(w, px, pz)) fails = 0; else fails++;
        }
    }

    private void reactToVehicles(GameWorld w, Pedestrian p, Vehicle pv, boolean horn, float d2ToPlayer) {
        if (p.state == Pedestrian.State.SCRIPTED && p.knockdownTimer > 0) return;
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            float adx = p.pos.x - v.pos.x, adz = p.pos.z - v.pos.z;
            if (adx * adx + adz * adz > 100f) continue;
            float sp = Math.abs(v.speed);
            if (v.exploded) continue;
            float fx = v.forwardX(), fz = v.forwardZ();
            float f = adx * fx + adz * fz;
            float lat = -adx * fz + adz * fx;
            float hl = v.length * 0.5f + 0.3f, hw = v.width * 0.5f + 0.3f;
            if (sp > 2.5f && Math.abs(f) < hl && Math.abs(lat) < hw && p.pos.y < v.pos.y + 1.8f) {
                p.hitByVehicle(v, sp);
                if (v == pv && !p.dead) w.reportCrime("hit_pedestrian", p.pos, 1);
                return;
            }
            if (sp > 5f && p.knockdownTimer <= 0 && !p.dead) {
                float dirSign = v.speed >= 0 ? 1 : -1;
                float ahead = f * dirSign - hl;
                if (ahead > 0 && ahead < 4f + sp * 0.7f && Math.abs(lat) < hw + 0.6f) {
                    p.tryDodge(v, lat >= 0 ? 1 : -1);
                } else if (v == pv && sp > 7f && adx * adx + adz * adz < 49f && p.isCalm()) {
                    p.onThreat(v.pos.x, v.pos.z, 1, (float) Math.sqrt(adx * adx + adz * adz));
                }
            }
            if (horn && v == pv && f * (v.speed >= 0 ? 1 : -1) > 0 && f * f < 400f && Math.abs(lat) < 6f && p.isCalm()) {
                p.startFlee(v.pos.x, v.pos.z, 2.5f);
            }
        }
    }

    private boolean spawnNear(GameWorld w, float px, float pz) {
        float ang = w.rnd.nextFloat() * MathUtils.PI2;
        float dist = SPAWN_MIN + w.rnd.nextFloat() * (SPAWN_MAX - SPAWN_MIN);
        float x = px + MathUtils.sin(ang) * dist, z = pz + MathUtils.cos(ang) * dist;
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        if (!Pedestrian.pedTile(w.city.tile(cx, cz))) return false;
        if (w.city.heightAt(cx, cz) > 0.5f) return false;
        // Nicht im Blickfeld der Kamera auftauchen, wenn nah
        if (dist < 70f) {
            float cyaw = w.camera.yaw;
            float dot = MathUtils.sin(cyaw) * (x - px) + MathUtils.cos(cyaw) * (z - pz);
            if (dot > 0) return false;
        }
        if (w.rnd.nextFloat() < 0.2f && trySpawnSitter(w, cx, cz)) return true;
        x = CityMap.cellCenter(cx) + (w.rnd.nextFloat() - 0.5f) * 5f;
        z = CityMap.cellCenter(cz) + (w.rnd.nextFloat() - 0.5f) * 5f;
        spawnAt(w, x, z);
        return true;
    }

    private final float[] benchTmp = new float[3];

    /** Sucht eine Bank in der Nähe der Zelle und setzt jemanden darauf (falls frei). */
    private boolean trySpawnSitter(GameWorld w, int cx, int cz) {
        for (int i = -5; i <= 5; i++)
            for (int j = -5; j <= 5; j++) {
                if (!ch.blockcity.render.CityRenderer.sidewalkBenchSeat(w.city, cx + i, cz + j, benchTmp)) continue;
                for (int k = 0; k < peds.size; k++) {
                    Pedestrian o = peds.get(k);
                    float dx = o.pos.x - benchTmp[0], dz = o.pos.z - benchTmp[1];
                    if (dx * dx + dz * dz < 1.2f) return false;
                }
                Pedestrian p = spawnAt(w, benchTmp[0], benchTmp[1]);
                p.startSit(benchTmp[0], benchTmp[1], benchTmp[2], 25f + w.rnd.nextFloat() * 60f);
                return true;
            }
        return false;
    }

    /** Erzeugt einen Fussgänger an (x,z) (z.B. für Missionen: danach setScripted/persistent setzen). */
    public Pedestrian spawnAt(GameWorld w, float x, float z) {
        Pedestrian p = new Pedestrian(w);
        p.placeAt(x, z);
        peds.add(p);
        w.npcs.add(p);
        return p;
    }

    /** Alarmiert Fussgänger im Umkreis (z.B. nach Schüssen oder einem Todesfall). */
    public void alarm(GameWorld world, float x, float z, float radius, int level, Pedestrian source) {
        float r2 = radius * radius;
        for (int i = 0; i < peds.size; i++) {
            Pedestrian p = peds.get(i);
            if (p == source || p.dead) continue;
            float dx = p.pos.x - x, dz = p.pos.z - z;
            float d2 = dx * dx + dz * dz;
            if (d2 > r2) continue;
            p.onThreat(x, z, level, (float) Math.sqrt(d2));
        }
    }

    @Override
    public void onCrime(GameWorld w, String type, Vector3 where, int severity) {
        if ("hit_pedestrian".equals(type) && severity <= 1) { alarm(w, where.x, where.z, 12f, 1, null); return; }
        alarm(w, where.x, where.z, 14f + severity * 11f, Math.max(1, severity), null);
    }

    @Override
    public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        // Pedestrian.onDeath alarmiert bereits selbst.
    }
}
