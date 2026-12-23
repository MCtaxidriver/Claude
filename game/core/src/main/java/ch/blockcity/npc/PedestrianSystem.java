package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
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
    static final float SPAWN_MIN = 40f, SPAWN_MAX = 118f, DESPAWN = 135f;

    /** Alle von diesem System verwalteten Fussgänger. */
    public final Array<Pedestrian> peds = new Array<>();
    private float spawnTimer, densityTimer, hornCooldown;
    private int targetCount;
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
        float rdt = Math.min(0.05f, com.badlogic.gdx.Gdx.graphics.getDeltaTime());
        for (int i = 0; i < peds.size; i++) {
            Pedestrian dp = peds.get(i);
            if (dp.dogType >= 0 && ch.blockcity.ui.Settings.quality > 0) renderDog(w, ctx, dp, rdt);
        }
        schirme(w, ctx);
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

    private ModelInstance[] schirm;
    /** Bei Regen spannt gut die Hälfte der Leute einen Schirm auf. */
    private void schirme(GameWorld w, RenderContext ctx) {
        if (ch.blockcity.weather.WeatherSystem.rain < 0.3f) return;
        if (schirm == null) {
            int[] farben = {0xc03030, 0x2858a8, 0x202228, 0xe0b830, 0x3a8a50};
            schirm = new ModelInstance[farben.length];
            for (int i = 0; i < farben.length; i++) {
                com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = w.models.builder();
                mb.begin();
                var b = mb.part("schirm", com.badlogic.gdx.graphics.GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, new com.badlogic.gdx.graphics.g3d.Material(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(Color.WHITE)));
                b.setColor(0.3f, 0.3f, 0.32f, 1);
                com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(b, 0.32f, 1.55f, 0.2f, 0.04f, 1.2f, 0.04f);
                int f = farben[i];
                b.setColor((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1);
                for (int k = 0; k < 3; k++) com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(b, 0.2f, 2.1f + k * 0.08f, 0.1f, 1.25f - k * 0.36f, 0.08f, 1.25f - k * 0.36f);
                schirm[i] = new ModelInstance(mb.end());
            }
        }
        for (int i = 0; i < peds.size; i++) {
            Pedestrian p = peds.get(i);
            int h = p.hashCode() >>> 4;
            if (h % 5 > 2 || p.dead || p.knockdownTimer > 0 || p.jogger || p.vehicle != null || p.state != Pedestrian.State.WALK && p.state != Pedestrian.State.WAIT && p.state != Pedestrian.State.IDLE && p.state != Pedestrian.State.CHAT && !p.standWait) continue;
            if (p.pos.dst2(ctx.cam.position) > 70f * 70f || w.city.innen != null && w.city.innen.drin(p.pos)) continue;
            ModelInstance mi = schirm[h / 5 % schirm.length];
            mi.transform.setToTranslation(p.pos).rotate(Vector3.Y, p.yaw * MathUtils.radiansToDegrees);
            ptmp.set(p.pos).add(0, 1.8f, 0);
            ctx.draw(mi, ptmp, 1.2f);
        }
    }

    @Override
    public void update(GameWorld w, float dt) {
        float px = w.player.pos.x, pz = w.player.pos.z;
        Vehicle pv = w.player.vehicle;

        densityTimer -= dt;
        if (densityTimer <= 0) {
            densityTimer = .5f;
            int n = w.city.fusswege.dichte(CityMap.cellOf(px), CityMap.cellOf(pz));
            targetCount = Math.round(n * ch.blockcity.ui.Settings.pedScale());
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
            if (!p.persistent && p.state != Pedestrian.State.SCRIPTED &&
                    (d2 > DESPAWN * DESPAWN || peds.size > targetCount && p.isCalm()
                    && d2 > 625f && !sichtbar(w,p.pos.x,p.pos.z))) { p.removed = true; peds.removeIndex(i); continue; }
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
        if (!w.city.fusswege.erlaubt(cx,cz)) return false;
        if (sichtbar(w,CityMap.cellCenter(cx),CityMap.cellCenter(cz))) return false;
        if (w.rnd.nextFloat() < 0.2f && trySpawnSitter(w, cx, cz)) return true;
        if (w.rnd.nextFloat() < 0.15f && trySpawnBusWaiter(w, cx, cz)) return true;
        x = CityMap.cellCenter(cx) + (w.rnd.nextFloat() - 0.5f) * 5f;
        z = CityMap.cellCenter(cz) + (w.rnd.nextFloat() - 0.5f) * 5f;
        if (sichtbar(w,x,z)) return false;
        spawnAt(w, x, z);
        return true;
    }

    private boolean sichtbar(GameWorld w, float x, float z) {
        return w.camera.cam.frustum.sphereInFrustum(x,w.groundHeight(x,z,1f)+1,z,2.5f);
    }

    private final float[] benchTmp = new float[3];

    /** Sucht eine Bank in der Nähe der Zelle und setzt jemanden darauf (falls frei). */
    private boolean trySpawnSitter(GameWorld w, int cx, int cz) {
        for (int i = -5; i <= 5; i++)
            for (int j = -5; j <= 5; j++) {
                if (!ch.blockcity.render.CityRenderer.sidewalkBenchSeat(w.city, cx + i, cz + j, benchTmp)) continue;
                if (!w.city.fusswege.erlaubt(CityMap.cellOf(benchTmp[0]),CityMap.cellOf(benchTmp[1]))
                        || sichtbar(w,benchTmp[0],benchTmp[1])) continue;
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

    /** Setzt jemanden stehend an eine Bushaltestelle in der Nähe der Zelle. */
    private boolean trySpawnBusWaiter(GameWorld w, int cx, int cz) {
        for (int i = -5; i <= 5; i++)
            for (int j = -5; j <= 5; j++) {
                if (!ch.blockcity.render.CityRenderer.busStopSpot(w.city, cx + i, cz + j, benchTmp)) continue;
                if (!w.city.fusswege.erlaubt(CityMap.cellOf(benchTmp[0]),CityMap.cellOf(benchTmp[1]))
                        || sichtbar(w,benchTmp[0],benchTmp[1])) continue;
                for (int k = 0; k < peds.size; k++) {
                    Pedestrian o = peds.get(k);
                    float dx = o.pos.x - benchTmp[0], dz = o.pos.z - benchTmp[1];
                    if (dx * dx + dz * dz < 6f) return false;
                }
                Pedestrian p = spawnAt(w, benchTmp[0], benchTmp[1]);
                p.dogType = -1;
                p.startBusWait(benchTmp[0], benchTmp[1], benchTmp[2], 20f + w.rnd.nextFloat() * 40f);
                return true;
            }
        return false;
    }

    // --- Hunde ---
    private Model[] dogModels;

    private void buildDogs(GameWorld w) {
        com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = w.models.builder();
        Color[] cols = {new Color(0.5f, 0.32f, 0.16f, 1), new Color(0.93f, 0.92f, 0.88f, 1), new Color(0.1f, 0.1f, 0.11f, 1)};
        dogModels = new Model[3];
        for (int t = 0; t < 3; t++) {
            com.badlogic.gdx.graphics.g3d.Material m = Models.mat("dog" + t, cols[t]);
            com.badlogic.gdx.graphics.g3d.Material dk = Models.mat("dogdark", new Color(0.08f, 0.06f, 0.06f, 1));
            mb.begin();
            dogBox(mb, "body", m, 0, 0.36f, 0, 0, 0, 0, 0.24f, 0.22f, 0.52f);
            dogBox(mb, "head", m, 0, 0.5f, 0.3f, 0, 0.02f, 0.06f, 0.18f, 0.18f, 0.2f);
            com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder b = mb.part("nose", com.badlogic.gdx.graphics.GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, dk);
            com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(b, 0, 0, 0.17f, 0.08f, 0.07f, 0.06f);
            dogBox(mb, "tail", m, 0, 0.44f, -0.28f, 0, 0.05f, -0.05f, 0.06f, 0.06f, 0.18f);
            float[] lx = {-0.08f, 0.08f, -0.08f, 0.08f}, lz = {0.2f, 0.2f, -0.2f, -0.2f};
            for (int i = 0; i < 4; i++) dogBox(mb, "leg" + i, m, lx[i], 0.27f, lz[i], 0, -0.12f, 0, 0.07f, 0.26f, 0.07f);
            dogModels[t] = mb.end();
        }
    }

    private static void dogBox(com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb, String id, com.badlogic.gdx.graphics.g3d.Material m,
                               float px, float py, float pz, float ox, float oy, float oz, float sx, float sy, float sz) {
        Node n = mb.node();
        n.id = id;
        n.translation.set(px, py, pz);
        com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder b = mb.part(id, com.badlogic.gdx.graphics.GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, m);
        com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(b, ox, oy, oz, sx, sy, sz);
    }

    private final String[] legIds = {"leg0", "leg1", "leg2", "leg3"};

    private void renderDog(GameWorld w, RenderContext ctx, Pedestrian p, float dt) {
        if (p.dead || p.removed) { p.dogType = -1; return; }
        if (p.instance == null) return;
        float fx = MathUtils.sin(p.yaw), fz = MathUtils.cos(p.yaw);
        float tx = p.pos.x - fx * 1.5f, tz = p.pos.z - fz * 1.5f;
        if (!p.dogInit) { p.dogInit = true; p.dogX = tx; p.dogZ = tz; p.dogYaw = p.yaw; }
        float dx = tx - p.dogX, dz = tz - p.dogZ, d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d > 7f) { p.dogX = tx; p.dogZ = tz; d = 0; dx = dz = 0; }
        float sp = p.state == Pedestrian.State.FLEE ? 6.5f : 3.2f;
        float step = d > 0.15f ? Math.min(d - 0.1f, sp * dt) : 0f;
        if (step > 0f) {
            p.dogX += dx / d * step; p.dogZ += dz / d * step;
            p.dogYaw = Character.lerpAngle(p.dogYaw, MathUtils.atan2(dx, dz), Math.min(1f, 10f * dt));
            p.dogPhase += step * 9f;
        }
        float ddx = p.dogX - ctx.cam.position.x, ddz = p.dogZ - ctx.cam.position.z;
        if (ddx * ddx + ddz * ddz > 45f * 45f) return;
        if (dogModels == null) buildDogs(w);
        if (p.dogInst == null) p.dogInst = new ModelInstance(dogModels[p.dogType]);
        ModelInstance mi = p.dogInst;
        mi.transform.setToTranslation(p.dogX, p.pos.y, p.dogZ).rotate(Vector3.Y, p.dogYaw * MathUtils.radiansToDegrees);
        float sw = step > 0f ? MathUtils.sin(p.dogPhase) * 38f : 0f;
        for (int i = 0; i < 4; i++) {
            Node n = mi.getNode(legIds[i]);
            if (n != null) n.rotation.set(Vector3.X, ((i == 0 || i == 3) ? sw : -sw));
        }
        Node tail = mi.getNode("tail");
        if (tail != null) tail.rotation.set(Vector3.Z, MathUtils.sin(p.dogPhase * 0.7f + p.pos.x) * 25f);
        mi.calculateTransforms();
        ptmp.set(p.dogX, p.pos.y + 0.3f, p.dogZ);
        ctx.draw(mi, ptmp, 0.7f);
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
