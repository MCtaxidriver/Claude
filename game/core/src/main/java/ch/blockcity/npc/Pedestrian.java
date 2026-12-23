package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

import java.util.Random;

/**
 * Fussgänger. Läuft auf Trottoirs/Plätzen/Parks von Ecke zu Ecke (Rechtsverkehr auf dem Trottoir),
 * wartet an Ecken und überquert Strassen, bleibt stehen, plaudert. Reagiert auf Verbrechen (Flucht, Ducken),
 * wehrt sich teilweise mit Fäusten, wird von Autos umgefahren und lässt beim Tod Geld fallen.
 *
 * Wird vom {@link PedestrianSystem} gespawnt und aktualisiert. Missionen können einen Fussgänger übernehmen:
 * {@link #setScripted(boolean)} + {@link #scriptMoveTo(float, float, float)}.
 */
public class Pedestrian extends Character {
    public enum State { WALK, WAIT, IDLE, CHAT, SIT, FLEE, COWER, FIGHT, RETURN, DEAD, SCRIPTED }

    static final int[] DX = {1, 0, -1, 0};
    static final int[] DZ = {0, 1, 0, -1};

    public final GameWorld world;
    public State state = State.WALK;
    public float stateTimer;
    /** Bargeld in CHF, fällt beim Tod als Pickup auf den Boden. */
    public int cash;
    /** Wehrt sich mit Fäusten, wenn angegriffen. */
    public boolean brave;
    public float walkSpeed = 1.4f, runSpeed = 5.2f;
    /** Körpergrösse (Skalierung des Modells). */
    public float scale = 1f;
    /** Wird nicht automatisch despawnt (z.B. Missionsziel). */
    public boolean persistent;
    /** Wer zuletzt Schaden zugefügt hat (kann null sein). */
    public Actor attacker;
    /** Sekunden, bis eine Leiche verschwindet. */
    public float deadTimer;
    public final NpcNav nav = new NpcNav();
    /** 0 nichts, 1 Telefon, 2-4 Tasche (Farbvarianten), 5 Hut. */
    public int accessory;
    /** Jogger: schneller, auffällige Sportkleidung, bleibt kaum stehen. */
    public boolean jogger;
    /** Hund (-1 = keiner, sonst 0 braun, 1 weiss, 2 schwarz); Position/Animation werden im PedestrianSystem gerendert. */
    public int dogType = -1;
    public float dogX, dogZ, dogYaw, dogPhase;
    public boolean dogInit;
    public ModelInstance dogInst;
    /** SIT-Zustand ohne Sitzpose (wartet stehend an der Haltestelle). */
    public boolean standWait;
    private static final Color[] JOG_SHIRTS = {new Color(1f, 0.35f, 0.1f, 1), new Color(0.2f, 0.9f, 0.4f, 1), new Color(1f, 0.9f, 0.1f, 1), new Color(0.1f, 0.8f, 1f, 1)};

    // --- Gitter-Läufer (Trottoir) ---
    int cellX, cellZ, dir, tCellX, tCellZ;
    float lane;
    boolean crossing;
    int crossLen;
    float waitTotal;
    // --- Bedrohung/Kampf ---
    float threatX, threatZ;
    float hitCooldown, dodgeCooldown, punchCooldown, punchAnim;
    // --- Diverses ---
    float lodAccum;
    float lookYaw, lookTimer, headTurn, gesture;
    boolean headDirty;
    Pedestrian partner;
    float stuckTimer, lastX, lastZ;
    boolean hasReturnCell;
    // --- Skript-Steuerung ---
    private boolean scriptMove;
    private float scriptX, scriptZ, scriptSpeed;

    private static final Color[] SHIRTS = {
            new Color(0.85f, 0.2f, 0.2f, 1), new Color(0.2f, 0.45f, 0.85f, 1), new Color(0.95f, 0.85f, 0.3f, 1),
            new Color(0.3f, 0.7f, 0.35f, 1), new Color(0.95f, 0.95f, 0.95f, 1), new Color(0.15f, 0.15f, 0.18f, 1),
            new Color(0.6f, 0.3f, 0.7f, 1), new Color(0.95f, 0.55f, 0.2f, 1), new Color(0.4f, 0.75f, 0.85f, 1),
            new Color(0.85f, 0.45f, 0.6f, 1), new Color(0.55f, 0.5f, 0.45f, 1), new Color(0.2f, 0.3f, 0.45f, 1),
            new Color(0.7f, 0.15f, 0.3f, 1), new Color(0.45f, 0.55f, 0.2f, 1)};
    private static final Color[] PANTS = {
            new Color(0.18f, 0.25f, 0.45f, 1), new Color(0.12f, 0.12f, 0.14f, 1), new Color(0.75f, 0.68f, 0.5f, 1),
            new Color(0.4f, 0.4f, 0.42f, 1), new Color(0.35f, 0.25f, 0.18f, 1), new Color(0.3f, 0.4f, 0.62f, 1),
            new Color(0.25f, 0.3f, 0.2f, 1), new Color(0.55f, 0.15f, 0.2f, 1)};
    private static final Color[] SKINS = {
            new Color(0.98f, 0.84f, 0.7f, 1), new Color(0.93f, 0.76f, 0.6f, 1), new Color(0.82f, 0.62f, 0.46f, 1),
            new Color(0.64f, 0.45f, 0.3f, 1), new Color(0.45f, 0.3f, 0.2f, 1), new Color(0.33f, 0.22f, 0.15f, 1)};
    private static final Color[] HAIRS = {
            new Color(0.1f, 0.07f, 0.05f, 1), new Color(0.3f, 0.18f, 0.08f, 1), new Color(0.85f, 0.7f, 0.35f, 1),
            new Color(0.6f, 0.25f, 0.1f, 1), new Color(0.65f, 0.65f, 0.65f, 1), new Color(0.92f, 0.92f, 0.9f, 1),
            new Color(0.18f, 0.12f, 0.08f, 1)};

    public Pedestrian(GameWorld world) {
        this.world = world;
        initModel(world, null, null, null);
        Random r = world.rnd;
        randomizeLook(r);
        walkSpeed = 1.15f + r.nextFloat() * 0.6f;
        runSpeed = 4.6f + r.nextFloat() * 1.4f;
        scale = 0.92f + r.nextFloat() * 0.14f;
        brave = r.nextFloat() < 0.22f;
        float ar = r.nextFloat();
        accessory = ar < 0.2f ? 1 : ar < 0.4f ? 2 + r.nextInt(3) : ar < 0.5f ? 5 : 0;
        cash = r.nextFloat() < 0.1f ? 60 + r.nextInt(160) : 5 + r.nextInt(50);
        maxHealth = health = 70f;
        lane = 0.8f + r.nextFloat() * 2.4f;
        lastX = pos.x; lastZ = pos.z;
        if (r.nextFloat() < 0.09f) {
            jogger = true;
            walkSpeed = 2.9f + r.nextFloat() * 0.8f;
            accessory = 0;
            tint(instance, "shirt", JOG_SHIRTS[r.nextInt(JOG_SHIRTS.length)], r, 0.02f);
            tint(instance, "pants", PANTS[1], r, 0.02f);
        } else if (r.nextFloat() < 0.06f) {
            dogType = r.nextInt(3);
        }
    }

    /** Zufälliges Aussehen (Hemd, Hose, Haut, Haare). Keine neuen Objekte: Farben werden in den Materialien gesetzt. */
    public void randomizeLook(Random r) {
        Color skin = SKINS[r.nextInt(SKINS.length)];
        tint(instance, "shirt", SHIRTS[r.nextInt(SHIRTS.length)], r, 0.06f);
        tint(instance, "pants", PANTS[r.nextInt(PANTS.length)], r, 0.04f);
        tint(instance, "skin", skin, r, 0.02f);
        if (r.nextFloat() < 0.12f) tint(instance, "hair", skin, r, 0.0f); // Glatze
        else tint(instance, "hair", HAIRS[r.nextInt(HAIRS.length)], r, 0.03f);
        ch.blockcity.entity.HumanLook.randomize(instance, r);
    }

    /** Setzt die Diffusfarbe eines Materials der Instanz (mit leichter Zufallsabweichung). */
    public static void tint(ModelInstance mi, String id, Color c, Random r, float jitter) {
        if (mi == null) return;
        Material m = mi.getMaterial(id);
        if (m == null) return;
        ColorAttribute ca = (ColorAttribute) m.get(ColorAttribute.Diffuse);
        if (ca == null) { m.set(ColorAttribute.createDiffuse(c)); return; }
        float j = jitter > 0 ? (r.nextFloat() * 2 - 1) * jitter : 0;
        ca.color.set(MathUtils.clamp(c.r + j + (r.nextFloat() - 0.5f) * jitter, 0, 1),
                MathUtils.clamp(c.g + j + (r.nextFloat() - 0.5f) * jitter, 0, 1),
                MathUtils.clamp(c.b + j + (r.nextFloat() - 0.5f) * jitter, 0, 1), 1);
    }

    private float streifen;

    /** Stellt den Fussgänger an (x,z) und lässt ihn loslaufen. */
    public void placeAt(float x, float z) {
        pos.set(x, world.groundHeight(x, z, 0.5f), z);
        vel.setZero();
        cellX = CityMap.cellOf(x); cellZ = CityMap.cellOf(z);
        lastX = x; lastZ = z;
        if (world.city.fusswege.erlaubt(cellX, cellZ)) {
            int start = world.rnd.nextInt(4);
            for (int i = 0; i < 4; i++) {
                int d = (start + i) & 3;
                if (world.city.fusswege.erlaubt(cellX + DX[d], cellZ + DZ[d])) { startRun(d); yaw = MathUtils.atan2(DX[d], DZ[d]); return; }
            }
            dir = start;
            startIdle(3f);
        } else {
            enterReturn();
        }
    }

    // ---------------------------------------------------------------- Update

    /** Ein Schritt des Gehirns. Wird vom PedestrianSystem aufgerufen (bei fernen NPCs seltener mit grösserem dt). */
    public void tick(float dt) {
        if (hitCooldown > 0) hitCooldown -= dt;
        if (dodgeCooldown > 0) dodgeCooldown -= dt;
        if (punchCooldown > 0) punchCooldown -= dt;
        if (punchAnim > 0) punchAnim -= dt;
        if (dead) {
            deadTimer -= dt;
            if (deadTimer <= 0) removed = true;
            if (deadTimer > 20f || !onGround) moveWithVelocity(world, 0, 0, dt);
            return;
        }
        if (knockdownTimer > 0) {
            knockdownTimer -= dt;
            moveWithVelocity(world, 0, 0, dt);
            if (knockdownTimer <= 0) getUp();
            return;
        }
        if (headTurn != 0 && state != State.IDLE && state != State.CHAT && state != State.SIT) {
            headTurn = MathUtils.lerp(headTurn, 0, Math.min(1, 6 * dt));
            if (Math.abs(headTurn) < 1f) headTurn = 0;
        }
        think(dt);
        sitPose = state == State.SIT && !dead && !standWait;
        if (state != State.SIT) standWait = false;
        // Ins Wasser gefallen
        if (pos.y < -0.3f) damage(10f * dt, null);
    }

    /** Zustandsmaschine. Unterklassen (z.B. Gangster) können erweitern. */
    protected void think(float dt) {
        switch (state) {
            case WALK: updateWalk(dt); break;
            case WAIT: updateWait(dt); break;
            case IDLE: updateIdle(dt); break;
            case CHAT: updateChat(dt); break;
            case SIT: updateSit(dt); break;
            case FLEE: updateFlee(dt); break;
            case COWER: updateCower(dt); break;
            case FIGHT: updateFight(dt); break;
            case RETURN: updateReturn(dt); break;
            case SCRIPTED: updateScripted(dt); break;
            default: moveWithVelocity(world, 0, 0, dt);
        }
    }

    protected void getUp() {
        knockdownTimer = 0;
        if (state == State.SCRIPTED) return;
        if (brave && attacker instanceof Character && ((Character) attacker).vehicle == null && !attacker.dead
                && attacker.pos.dst2(pos) < 100f && world.rnd.nextFloat() < 0.5f) {
            startFight(attacker);
        } else {
            startFlee(threatX, threatZ, 6f + world.rnd.nextFloat() * 5f);
        }
    }

    // --- Laufen auf dem Trottoir ---

    void startRun(int d) {
        dir = d;
        crossing = false;
        CityMap m = world.city;
        int max = 2 + world.rnd.nextInt(9);
        int k = 0;
        while (k < max && m.fusswege.erlaubt(cellX + DX[d] * (k + 1), cellZ + DZ[d] * (k + 1))) k++;
        tCellX = cellX + DX[d] * k;
        tCellZ = cellZ + DZ[d] * k;
        state = State.WALK;
        stuckTimer = 0;
    }

    void startIdle(float seconds) {
        state = State.IDLE;
        stateTimer = seconds;
        lookYaw = yaw;
        lookTimer = 0.5f;
    }

    private final float[] wts = new float[4];
    private final int[] crossCells = new int[4];

    /** An einem Wegpunkt angekommen: nächstes Teilstück wählen. */
    void decideNext() {
        Random r = world.rnd;
        CityMap m = world.city;
        if (r.nextFloat() < (jogger ? 0.01f : 0.07f)) { startIdle(2f + r.nextFloat() * 5f); return; }
        int back = (dir + 2) & 3;
        float total = 0;
        for (int d = 0; d < 4; d++) {
            wts[d] = 0; crossCells[d] = 0;
            if (d == back) continue;
            byte t = m.tile(cellX + DX[d], cellZ + DZ[d]);
            if (m.fusswege.erlaubt(cellX + DX[d], cellZ + DZ[d])) wts[d] = d == dir ? 2.2f : 1f;
            else if (t == CityMap.ROAD && m.fusswege.querung(cellX+DX[d],cellZ+DZ[d],DX[d]!=0)>=0) {
                int k = 1;
                while (k <= 3 && m.tile(cellX + DX[d] * k, cellZ + DZ[d] * k) == CityMap.ROAD) k++;
                if (m.fusswege.erlaubt(cellX + DX[d] * k, cellZ + DZ[d] * k)) {
                    wts[d] = 0.9f;
                    crossCells[d] = k;
                }
            }
            total += wts[d];
        }
        if (total <= 0) {
            if (m.fusswege.erlaubt(cellX + DX[back], cellZ + DZ[back])) startRun(back);
            else { dir = back; startIdle(1.5f); }
            return;
        }
        float pick = r.nextFloat() * total;
        int sel = -1;
        for (int d = 0; d < 4; d++) {
            if (wts[d] <= 0) continue;
            sel = d;
            pick -= wts[d];
            if (pick < 0) break;
        }
        if (crossCells[sel] > 0) {
            dir = sel;
            crossLen = crossCells[sel];
            streifen = m.fusswege.querung(cellX+DX[dir],cellZ+DZ[dir],DX[dir]!=0);
            state = State.WAIT;
            stateTimer = 0.5f + r.nextFloat() * 1.8f;
            waitTotal = 0;
        } else startRun(sel);
    }

    private void updateWalk(float dt) {
        int d = dir;
        float fx = DX[d], fz = DZ[d];
        float tx = CityMap.cellCenter(tCellX) - fz * lane, tz = CityMap.cellCenter(tCellZ) + fx * lane;
        if (crossing) {
            if (DX[dir]!=0) tz=streifen;
            else tx=streifen;
        }
        float dx = tx - pos.x, dz = tz - pos.z;
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        if (dist < 0.6f) {
            cellX = tCellX; cellZ = tCellZ;
            crossing = false;
            decideNext();
            return;
        }
        float sp = crossing ? walkSpeed * 1.4f : walkSpeed;
        moveWithVelocity(world, dx / dist * sp, dz / dist * sp, dt);
        // Feststecken erkennen (Baum, Auto, anderer NPC)
        stuckTimer += dt;
        if (stuckTimer > 2.5f) {
            float mx = pos.x - lastX, mz = pos.z - lastZ;
            if (mx * mx + mz * mz < 0.5f) {
                cellX = CityMap.cellOf(pos.x); cellZ = CityMap.cellOf(pos.z);
                if (world.city.fusswege.erlaubt(cellX, cellZ)) {
                    dir = (dir + 2) & 3; // umdrehen
                    decideNext();
                } else enterReturn();
            }
            stuckTimer = 0; lastX = pos.x; lastZ = pos.z;
        }
    }

    private void updateWait(float dt) {
        stateTimer -= dt;
        waitTotal += dt;
        // Ich richte mich noch auf dem Trottoir am Übergang aus.
        float versatz = streifen - (DX[dir]!=0 ? pos.z : pos.x);
        if (Math.abs(versatz) > .22f) {
            float tempo = MathUtils.clamp(versatz/dt,-walkSpeed,walkSpeed);
            moveWithVelocity(world, DX[dir]==0 ? tempo : 0, DX[dir]!=0 ? tempo : 0, dt);
            if (waitTotal > 8f) startIdle(1f);
            return;
        }
        moveWithVelocity(world, 0, 0, dt);
        yaw = lerpAngle(yaw, MathUtils.atan2(DX[dir], DZ[dir]), Math.min(1, 5 * dt));
        if (stateTimer > 0) return;
        if (trafficNear()) { stateTimer = 0.4f; return; }
        tCellX = cellX + DX[dir] * crossLen;
        tCellZ = cellZ + DZ[dir] * crossLen;
        crossing = true;
        state = State.WALK;
        stuckTimer = 0;
        lastX = pos.x; lastZ = pos.z;
    }

    /** Fährt ein Auto in der Nähe der Überquerung? */
    private boolean trafficNear() {
        float mx = DX[dir]==0 ? streifen : CityMap.cellCenter(cellX)+DX[dir]*crossLen*CityMap.CELL*.5f;
        float mz = DZ[dir]==0 ? streifen : CityMap.cellCenter(cellZ)+DZ[dir]*crossLen*CityMap.CELL*.5f;
        for (int i = 0; i < world.vehicles.size; i++) {
            Vehicle v = world.vehicles.get(i);
            if (Math.abs(v.speed) < 2.5f || v.pos.y - pos.y > 3f) continue;
            float dx = v.pos.x - mx, dz = v.pos.z - mz;
            float d2 = dx * dx + dz * dz;
            if (d2 > 26f * 26f) continue;
            if (d2 < 7f * 7f) return true;
            // nähert sich das Fahrzeug?
            float vx = v.forwardX() * v.speed, vz = v.forwardZ() * v.speed;
            if (vx * -dx + vz * -dz > 0) return true;
        }
        return false;
    }

    private void updateIdle(float dt) {
        stateTimer -= dt;
        moveWithVelocity(world, 0, 0, dt);
        lookTimer -= dt;
        if (lookTimer <= 0) {
            lookTimer = 1.2f + world.rnd.nextFloat() * 2f;
            lookYaw = yaw + (world.rnd.nextFloat() - 0.5f) * 2.2f;
            headTurn = (world.rnd.nextFloat() - 0.5f) * 80f;
        }
        headDirty = true;
        yaw = lerpAngle(yaw, lookYaw, Math.min(1, 2 * dt));
        if (stateTimer <= 0) {
            cellX = CityMap.cellOf(pos.x); cellZ = CityMap.cellOf(pos.z);
            if (!world.city.fusswege.erlaubt(cellX, cellZ)) { enterReturn(); return; }
            // nicht gleich wieder stehen bleiben
            float keep = 0.07f;
            decideNextNoIdle();
        }
    }

    private void decideNextNoIdle() {
        for (int i = 0; i < 3; i++) {
            decideNext();
            if (state != State.IDLE) return;
        }
    }

    /** Zwei Fussgänger plaudern miteinander (vom System beim Spawnen gesetzt). */
    public void startChat(Pedestrian other, float seconds) {
        partner = other;
        state = State.CHAT;
        stateTimer = seconds;
        gesture = world.rnd.nextFloat() * 10f;
    }

    /** Setzt sich auf eine Bank (x,z = Sitzposition, faceYaw = Blickrichtung). */
    public void startSit(float x, float z, float faceYaw, float seconds) {
        pos.set(x, world.groundHeight(x, z, 0.5f), z);
        yaw = faceYaw;
        state = State.SIT;
        stateTimer = seconds;
        lookTimer = 1f;
    }

    /** Wartet stehend an der Bushaltestelle (x,z = Standort, faceYaw = Blick zur Strasse). */
    public void startBusWait(float x, float z, float faceYaw, float seconds) {
        startSit(x, z, faceYaw, seconds);
        standWait = true;
    }

    private void updateSit(float dt) {
        stateTimer -= dt;
        vel.setZero();
        lookTimer -= dt;
        if (lookTimer <= 0) { lookTimer = 1.5f + world.rnd.nextFloat() * 2.5f; headTurn = (world.rnd.nextFloat() - 0.5f) * 70f; }
        headDirty = true;
        if (stateTimer <= 0) {
            cellX = CityMap.cellOf(pos.x); cellZ = CityMap.cellOf(pos.z);
            dir = world.rnd.nextInt(4);
            decideNextNoIdle();
        }
    }

    private void updateChat(float dt) {
        stateTimer -= dt;
        moveWithVelocity(world, 0, 0, dt);
        if (partner != null) {
            if (partner.dead || partner.removed || partner.state != State.CHAT) { partner = null; stateTimer = Math.min(stateTimer, 0.5f); }
            else yaw = lerpAngle(yaw, MathUtils.atan2(partner.pos.x - pos.x, partner.pos.z - pos.z), Math.min(1, 4 * dt));
        }
        gesture += dt;
        headDirty = true;
        headTurn = MathUtils.sin(gesture * 0.9f) * 15f;
        if (stateTimer <= 0) {
            partner = null;
            cellX = CityMap.cellOf(pos.x); cellZ = CityMap.cellOf(pos.z);
            if (!world.city.fusswege.erlaubt(cellX, cellZ)) { enterReturn(); return; }
            dir = world.rnd.nextInt(4);
            decideNextNoIdle();
        }
    }

    // --- Reaktionen ---

    /** Flucht vor einem Punkt für seconds Sekunden. */
    public void startFlee(float fromX, float fromZ, float seconds) {
        if (dead || state == State.SCRIPTED) return;
        threatX = fromX; threatZ = fromZ;
        if (state != State.FLEE) nav.reset();
        state = State.FLEE;
        stateTimer = Math.max(stateTimer, seconds);
        partner = null;
    }

    public void startCower(float fromX, float fromZ, float seconds) {
        if (dead || state == State.SCRIPTED) return;
        threatX = fromX; threatZ = fromZ;
        state = State.COWER;
        stateTimer = seconds;
        partner = null;
    }

    public void startFight(Actor target) {
        if (dead || state == State.SCRIPTED || target == null) return;
        attacker = target;
        state = State.FIGHT;
        stateTimer = 12f + world.rnd.nextFloat() * 8f;
        nav.reset();
        partner = null;
    }

    /**
     * Bedrohung in der Nähe (Schüsse, Verbrechen, Leiche). Wird vom PedestrianSystem bei onCrime aufgerufen.
     */
    public void onThreat(float x, float z, int severity, float dist) {
        if (dead || knockdownTimer > 0 || state == State.SCRIPTED) return;
        if (state == State.FIGHT && severity < 3) return;
        if (state == State.FLEE) { threatX = x; threatZ = z; stateTimer = Math.max(stateTimer, 5f); return; }
        if (state == State.COWER) return;
        if (dist < 14f && severity >= 2 && world.rnd.nextFloat() < 0.3f) startCower(x, z, 2.5f + world.rnd.nextFloat() * 4f);
        else startFlee(x, z, 6f + world.rnd.nextFloat() * 6f + severity);
    }

    private void updateFlee(float dt) {
        stateTimer -= dt;
        float d = nav.fleeFrom(world, this, threatX, threatZ, runSpeed, dt);
        if (stateTimer <= 0 && d > 18f) enterReturn();
        else if (stateTimer < -12f) enterReturn();
    }

    private void updateCower(float dt) {
        stateTimer -= dt;
        moveWithVelocity(world, 0, 0, dt);
        yaw = lerpAngle(yaw, MathUtils.atan2(threatX - pos.x, threatZ - pos.z) + MathUtils.PI, Math.min(1, 3 * dt));
        if (stateTimer <= 0) startFlee(threatX, threatZ, 6f + world.rnd.nextFloat() * 4f);
    }

    private void updateFight(float dt) {
        stateTimer -= dt;
        Actor t = attacker;
        boolean gone = t == null || t.dead || t.removed || (t instanceof Character && ((Character) t).vehicle != null);
        if (gone || stateTimer <= 0) {
            if (t != null && !t.dead) startFlee(t.pos.x, t.pos.z, 5f);
            else enterReturn();
            return;
        }
        float dx = t.pos.x - pos.x, dz = t.pos.z - pos.z;
        float d2 = dx * dx + dz * dz;
        if (d2 > 30f * 30f) { enterReturn(); return; }
        if (d2 > 1.25f * 1.25f) {
            nav.moveTo(world, this, t.pos.x, t.pos.z, runSpeed * 0.85f, 1.0f, dt);
        } else {
            moveWithVelocity(world, 0, 0, dt);
            yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1, 10 * dt));
            if (punchCooldown <= 0) {
                punchCooldown = 0.75f + world.rnd.nextFloat() * 0.5f;
                punchAnim = 0.25f;
                if (world.rnd.nextFloat() < 0.75f) t.damage(4f + world.rnd.nextFloat() * 4f, this);
            }
        }
    }

    /** Zurück zur nächsten Trottoir-/Platzzelle laufen, dann normal weiter. */
    void enterReturn() {
        state = State.RETURN;
        nav.reset();
        hasReturnCell = findPedCellNear(CityMap.cellOf(pos.x), CityMap.cellOf(pos.z), 10);
        stateTimer = 25f;
    }

    private boolean findPedCellNear(int cx, int cz, int maxR) {
        CityMap m = world.city;
        if (m.fusswege.erlaubt(cx, cz)) { tCellX = cx; tCellZ = cz; return true; }
        for (int r = 1; r <= maxR; r++) {
            for (int i = -r; i <= r; i++) {
                if (check(m, cx + i, cz - r) || check(m, cx + i, cz + r) || check(m, cx - r, cz + i) || check(m, cx + r, cz + i))
                    return true;
            }
        }
        return false;
    }

    private boolean check(CityMap m, int x, int z) {
        if (!m.fusswege.erlaubt(x, z)) return false;
        tCellX = x; tCellZ = z;
        return true;
    }

    private void updateReturn(float dt) {
        stateTimer -= dt;
        if (!hasReturnCell) {
            moveWithVelocity(world, 0, 0, dt);
            if (stateTimer <= 0) enterReturn();
            return;
        }
        float d = nav.moveTo(world, this, CityMap.cellCenter(tCellX), CityMap.cellCenter(tCellZ), walkSpeed * 1.15f, 0.8f, dt);
        if (d < 1.5f || stateTimer <= 0) {
            cellX = CityMap.cellOf(pos.x); cellZ = CityMap.cellOf(pos.z);
            if (!world.city.fusswege.erlaubt(cellX, cellZ)) { enterReturn(); return; }
            dir = world.rnd.nextInt(4);
            decideNextNoIdle();
        }
    }

    // --- Skript (Missionen) ---

    /** Übernimmt (true) bzw. gibt (false) die Steuerung ab. Im Skriptmodus reagiert der Fussgänger nicht selbst. */
    public void setScripted(boolean on) {
        if (dead) return;
        if (on) { state = State.SCRIPTED; scriptMove = false; nav.reset(); persistent = true; }
        else if (state == State.SCRIPTED) { persistent = false; enterReturn(); }
    }

    /** Im Skriptmodus zu (x,z) laufen (speed in m/s, z.B. walkSpeed oder runSpeed). */
    public void scriptMoveTo(float x, float z, float speed) {
        scriptMove = true; scriptX = x; scriptZ = z; scriptSpeed = speed;
    }

    public void scriptStop() { scriptMove = false; }

    /** Distanz zum Skriptziel (xz). */
    public float scriptDistance() {
        float dx = scriptX - pos.x, dz = scriptZ - pos.z;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    private void updateScripted(float dt) {
        if (scriptMove) {
            float d = nav.moveTo(world, this, scriptX, scriptZ, scriptSpeed, 0.6f, dt);
            if (d <= 0.6f) scriptMove = false;
        } else moveWithVelocity(world, 0, 0, dt);
    }

    // --- Schaden ---

    @Override
    public void damage(float amount, Actor source) {
        if (dead) return;
        super.damage(amount, source);
        if (source != null && source != this) attacker = source;
        if (!dead && source == world.player && !ch.blockcity.minigames.Minigames.zombieActive) world.reportCrime("assault", pos, 1);
        if (dead) return;
        onHurt(source);
    }

    /** Reaktion auf Schaden (nicht tödlich). */
    protected void onHurt(Actor source) {
        if (state == State.SCRIPTED || knockdownTimer > 0) return;
        if (source != null) { threatX = source.pos.x; threatZ = source.pos.z; }
        else { threatX = pos.x + world.rnd.nextFloat() - 0.5f; threatZ = pos.z + world.rnd.nextFloat() - 0.5f; }
        boolean melee = source instanceof Character && ((Character) source).vehicle == null && source.pos.dst2(pos) < 9f;
        if (melee && brave && health > 20f) {
            if (state != State.FIGHT) startFight(source);
        } else if (melee && state == State.FIGHT && health > 12f) {
            // weiterkämpfen
        } else {
            if (state == State.FIGHT) state = State.WALK;
            startFlee(threatX, threatZ, 8f + world.rnd.nextFloat() * 5f);
        }
    }

    /** Von einem Fahrzeug erfasst (vom PedestrianSystem aufgerufen). */
    public void hitByVehicle(Vehicle v, float speed) {
        if (dead || hitCooldown > 0) return;
        hitCooldown = 0.9f;
        Actor src = v.driver != null ? (Actor) v.driver : v;
        float fx = v.forwardX() * Math.signum(v.speed), fz = v.forwardZ() * Math.signum(v.speed);
        float rx = -fz, rz = fx;
        float side = (pos.x - v.pos.x) * rx + (pos.z - v.pos.z) * rz >= 0 ? 1 : -1;
        vel.set(fx * speed * 0.75f + rx * side * 2.5f, 2.5f + speed * 0.12f, fz * speed * 0.75f + rz * side * 2.5f);
        onGround = false;
        pos.y += 0.05f;
        threatX = v.pos.x; threatZ = v.pos.z;
        partner = null;
        knockdownTimer = 2.2f + world.rnd.nextFloat() * 1.5f;
        if (state == State.FIGHT || state == State.CHAT) state = State.FLEE;
        float dmg = (speed - 2.5f) * 4.2f;
        super.damage(dmg, src); // ohne onHurt-Reaktion (liegt am Boden)
        if (src != null && src != this) attacker = src;
    }

    /** Versucht, einem heranrasenden Auto auszuweichen. side = +1/-1 relativ zum Auto (rechts/links). */
    public void tryDodge(Vehicle v, float side) {
        if (dodgeCooldown > 0 || dead || knockdownTimer > 0) return;
        dodgeCooldown = 2.5f;
        if (state == State.SCRIPTED) return;
        if (world.rnd.nextFloat() > 0.75f) return; // zu langsam reagiert
        float fx = v.forwardX(), fz = v.forwardZ();
        float rx = -fz * side, rz = fx * side;
        vel.set(rx * 6.5f, 3.2f, rz * 6.5f);
        onGround = false;
        pos.y += 0.05f;
        startFlee(v.pos.x, v.pos.z, 3f + world.rnd.nextFloat() * 3f);
    }

    @Override
    protected void onDeath(Actor source) {
        state = State.DEAD;
        deadTimer = 25f + world.rnd.nextFloat() * 10f;
        partner = null;
        if (knockdownTimer <= 0) { vel.x *= 0.3f; vel.z *= 0.3f; }
        knockdownTimer = 0;
        dropLoot();
        world.onActorKilled(this, source);
        PedestrianSystem ps = world.system(PedestrianSystem.class);
        if (ps != null) ps.alarm(world, pos.x, pos.z, 22f, 2, this);
    }

    /** Lässt Geld (und bei Unterklassen evtl. mehr) fallen. */
    protected void dropLoot() {
        if (cash > 0) {
            PickupSystem.spawn(world, "cash", pos.x + (world.rnd.nextFloat() - 0.5f), pos.z + (world.rnd.nextFloat() - 0.5f), cash);
            cash = 0;
        }
    }

    // ---------------------------------------------------------------- Darstellung

    @Override
    public void syncInstance() {
        super.syncInstance();
        if (instance == null) return;
        boolean posed = false;
        if (!dead && knockdownTimer <= 0) {
            switch (state) {
                case COWER:
                    rotX("legL", 80f); rotX("legR", 80f);
                    rotX("armL", -165f); rotX("armR", -160f);
                    instance.transform.translate(0, -0.5f, 0);
                    posed = true;
                    break;
                case FIGHT:
                    rotX("armL", -70f);
                    rotX("armR", punchAnim > 0 ? -95f : -55f);
                    posed = true;
                    break;
                case CHAT:
                    rotX("armR", -25f - 30f * Math.abs(MathUtils.sin(gesture * 2.3f)));
                    posed = true;
                    break;
                case FLEE:
                    // panisch: Arme hoch
                    float s = MathUtils.sin(walkPhase * 2f) * 20f;
                    rotX("armL", -150f + s); rotX("armR", -150f - s);
                    posed = true;
                    break;
                default:
                    posed = posePose();
            }
        }
        if (headDirty || headTurn != 0) {
            rotY("head", headTurn); rotY("hair", headTurn);
            posed = true;
            headDirty = headTurn != 0;
        }
        if (posed) instance.calculateTransforms();
        if (scale != 1f) instance.transform.scale(scale, scale, scale);
    }

    /** Für Unterklassen: zusätzliche Pose setzen. true = Knoten verändert. */
    protected boolean posePose() { return false; }

    protected void rotX(String node, float deg) {
        Node n = instance.getNode(node);
        if (n != null) n.rotation.set(Vector3.X, deg);
    }

    protected void rotY(String node, float deg) {
        Node n = instance.getNode(node);
        if (n != null) n.rotation.set(Vector3.Y, deg);
    }

    /** Lebt, steht und läuft normal herum (nicht in Panik, nicht am Boden). */
    public boolean isCalm() {
        return !dead && knockdownTimer <= 0 && (state == State.WALK || state == State.WAIT || state == State.IDLE || state == State.CHAT || state == State.SIT);
    }
}
