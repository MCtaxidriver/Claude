package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import ch.blockcity.entity.Player;
import ch.blockcity.npc.Sprueche.Anlass;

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
    public enum State { WALK, WAIT, IDLE, CHAT, SIT, FLEE, COWER, FIGHT, RETURN, DEAD, SCRIPTED,
        /** Hände hoch, telefoniert mit der Polizei, gafft, läuft in der Gruppe mit, geht durch eine Haustür, streift abseits der Trottoirs, liegt am Strand. */
        HAENDE, ANRUF, GAFFEN, FOLGE, TUER, STREIFEN, LIEGEN,
        /** Ärgert sich nach einem Blechschaden, geht zurück zum Auto, redet mit mir, steht am Essensstand an. */
        AERGER, ZUM_AUTO, REDEN, ANSTEHEN }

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
    /** Wird nicht automatisch despawnt (z.B. Missionsziel). */
    public boolean persistent;
    /** Wer zuletzt Schaden zugefügt hat (kann null sein). */
    public Actor attacker;
    /** Sekunden, bis eine Leiche verschwindet. */
    public float deadTimer;
    public final NpcNav nav = new NpcNav();
    /** Was er dabei hat, siehe {@link Handsachen}: 0 nichts, 1 Telefon, 5 Hut, 6 Becher, 7 Wurst, 8 Karte. */
    public int accessory;
    /** Jogger: schneller, auffällige Sportkleidung, bleibt kaum stehen. */
    public boolean jogger;
    /** Hund (-1 = keiner, sonst Rasse 0 bis 4), gezeichnet in {@link Handsachen}. */
    public int dogType = -1;
    public float dogX, dogZ, dogYaw, dogPhase;
    public boolean dogInit;
    public ModelInstance dogInst;
    /** SIT-Zustand ohne Sitzpose (wartet stehend an der Haltestelle). */
    public boolean standWait;

    // --- Gitter-Läufer (Trottoir) ---
    int cellX, cellZ, dir, tCellX, tCellZ;
    float lane;
    boolean crossing;
    int crossLen;
    float waitTotal;
    // --- Bedrohung/Kampf ---
    float threatX, threatZ;
    float hitCooldown, dodgeCooldown, punchCooldown;
    // --- Diverses ---
    float lodAccum;
    float lookYaw, lookTimer, headTurn, gesture;
    Pedestrian partner;
    float stuckTimer, lastX, lastZ;
    boolean hasReturnCell;
    // --- Skript-Steuerung ---
    private boolean scriptMove;
    private float scriptX, scriptZ, scriptSpeed;

    // --- Rolle und Gruppe ---
    public Rolle rolle;
    /** Kinder sind unverwundbar, niemand kann sie anvisieren oder umfahren. Sie rennen bei Gefahr weg. */
    public final int nummer;
    /** Mit wem jemand unterwegs ist. Der Chef gibt den Weg vor. */
    Pedestrian chef;
    int platz;
    /** Hat einen Schirm offen (setzt das PedestrianSystem bei Regen). */
    boolean schirm;
    /** Will etwas: 0 nichts, 1 kennt den Weg, 2 weiss von einem Koffer, 3 verkauft etwas. */
    public int anliegen;
    // --- Gesten im Stehen ---
    static final int G_SCHAUEN = 0, G_HANDY = 1, G_ARME = 2, G_HUEFTE = 3, G_KOPF = 4, G_UHR = 5, G_FOTO = 6, G_ARBEIT = 7, G_DEHNEN = 8, G_KARTE = 9;
    int geste;
    /** Läuft beim Gehen mit dem Handy in der Hand. */
    boolean handyGang;
    /** Läuft ab, solange er winkt. */
    float winken;
    boolean gegruesst;
    float rempelPause, blickPause;
    // --- Tür, Streifzug, Auto ---
    ch.blockcity.innen.Tuer tuer;
    boolean hinaus;
    float zielX, zielZ, basisX, basisZ;
    ch.blockcity.entity.Car auto;
    boolean foto;
    int essen;

    public Pedestrian(GameWorld world) { this(world, null); }

    /** rolle null = irgendein Erwachsener aus der Stadt (für Missionen und Ereignisse). */
    public Pedestrian(GameWorld world, Rolle wer) {
        this.world = world;
        Random r = world.rnd;
        nummer = r.nextInt(1 << 20);
        boolean regen = ch.blockcity.weather.WeatherSystem.rain > 0.3f;
        rolle = wer != null ? wer : Rolle.PASSANT;
        anziehen(Aussehen.fuer(world, rolle, Tageslauf.variante(rolle, world.dayTime, regen, r)));
        kind = look.kind;
        walkSpeed = 1.15f + r.nextFloat() * 0.6f;
        runSpeed = 4.6f + r.nextFloat() * 1.4f;
        brave = !kind && r.nextFloat() < (rolle == Rolle.BAU || rolle == Rolle.BAUER ? 0.45f : 0.2f);
        float ar = r.nextFloat();
        accessory = kind ? (ar < 0.12f ? Handsachen.GLACE : 0) : ar < 0.34f ? Handsachen.HANDY : ar < 0.42f ? Handsachen.BECHER : 0;
        cash = r.nextFloat() < 0.1f ? 60 + r.nextInt(160) : 5 + r.nextInt(50);
        maxHealth = health = 70f;
        lane = 0.8f + r.nextFloat() * 2.4f;
        lastX = pos.x; lastZ = pos.z;
        switch (rolle) {
            case JOGGER -> { jogger = true; walkSpeed = 2.9f + r.nextFloat() * 0.8f; accessory = 0; }
            case SENIOR -> { walkSpeed = 0.75f + r.nextFloat() * 0.3f; runSpeed = 3f; accessory = 0; }
            case KIND -> { walkSpeed = 1.5f + r.nextFloat() * 0.5f; runSpeed = 6f; cash = 0; }
            case TOURIST -> accessory = ar < 0.5f ? Handsachen.KARTE : Handsachen.HANDY;
            case POST -> accessory = Handsachen.BRIEF;
            case BAUER -> accessory = ar < 0.5f ? Handsachen.HACKE : 0;
            case STRAND -> accessory = ar < 0.25f ? Handsachen.GLACE : 0;
            case KOCH, PFLEGE, BAU, GAERTNER, VERKAUF -> { if (accessory == Handsachen.HANDY && ar > 0.15f) accessory = 0; }
            default -> { }
        }
        if (nummer % 8 == 0 && !kind && !jogger && rolle != Rolle.RAEUBER) anliegen = 1 + nummer / 8 % 3;
        if (look.stock && accessory != Handsachen.HANDY) accessory = 0; // die Hand hält schon den Stock
        handyGang = accessory == Handsachen.HANDY && r.nextFloat() < 0.4f;
        if ((rolle == Rolle.PASSANT || rolle == Rolle.SENIOR || rolle == Rolle.JUGEND) && r.nextFloat() < 0.09f) dogType = r.nextInt(Aussehen.HUNDE);
    }

    /** Andere Module färben hier Räuber ein. Ich ziehe ihnen dafür dunkle Kleider und eine Maske an. */
    @Override public void setColors(Color shirt, Color pants, Color skin) { umziehen(Rolle.RAEUBER, nummer); }

    public void umziehen(Rolle r, int variante) { rolle = r; anziehen(Aussehen.fuer(world, r, variante)); kind = look.kind; }

    private float streifen;
    /** So hoch darf der Boden bei einem Neuen höchstens über null liegen: ich suche das Gelände, kein Dach. */
    static final float BODEN = 0.5f;

    /** Stellt den Fussgänger an (x,z) und lässt ihn loslaufen. */
    public void placeAt(float x, float z) {
        pos.set(x, world.groundHeight(x, z, BODEN), z);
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
        if (rempelPause > 0) rempelPause -= dt;
        if (winken > 0) winken -= dt;
        if (kind) { health = maxHealth; knockdownTimer = 0; }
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
        blicken(dt);
        think(dt);
        sitPose = state == State.SIT && !dead && !standWait;
        if (state != State.SIT) standWait = false;
        // Ins Wasser gefallen
        if (world.city.tileAt(pos.x, pos.z) == CityMap.WATER && pos.y < world.groundHeight(pos.x, pos.z, pos.y) + 0.1f && pos.y < 0f) { if (kind) removed = true; else damage(10f * dt, null); }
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
            case HAENDE: updateHaende(dt); break;
            case ANRUF: updateAnruf(dt); break;
            case GAFFEN: updateGaffen(dt); break;
            case FOLGE: updateFolge(dt); break;
            case TUER: updateTuer(dt); break;
            case STREIFEN: updateStreifen(dt); break;
            case LIEGEN: updateLiegen(dt); break;
            case AERGER: updateAerger(dt); break;
            case ZUM_AUTO: updateZumAuto(dt); break;
            case REDEN: updateReden(dt); break;
            case ANSTEHEN: updateAnstehen(dt); break;
            default: moveWithVelocity(world, 0, 0, dt);
        }
    }

    protected void getUp() {
        knockdownTimer = 0;
        if (state == State.SCRIPTED) return;
        if (geklaut) {
            geklaut = false; sag(Anlass.BEKLAUT, true);
            if (world.rnd.nextFloat() < 0.6f) { auto = null; state = State.AERGER; stateTimer = 4f; } else startFlee(threatX, threatZ, 7f);
            return;
        }
        if (gestolpert) { gestolpert = false; sag(Anlass.UMGERANNT, true); startIdle(2.5f); geste = G_HUEFTE; lookYaw = MathUtils.atan2(threatX - pos.x, threatZ - pos.z); return; }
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
        waehleGeste();
    }

    /** Steht eine Weile und tut dabei, was man so tut. */
    private void waehleGeste() {
        float z = world.rnd.nextFloat();
        geste = rolle == Rolle.TOURIST && z < 0.6f ? accessory == Handsachen.KARTE ? G_KARTE : G_FOTO : accessory == Handsachen.HANDY && z < 0.6f ? G_HANDY
                : jogger ? G_DEHNEN : rolle == Rolle.BAUER || rolle == Rolle.GAERTNER || rolle == Rolle.BAU ? (z < 0.6f ? G_ARBEIT : G_HUEFTE)
                : kind ? G_SCHAUEN : look.stock ? G_SCHAUEN : z < 0.2f ? G_ARME : z < 0.35f ? G_HUEFTE : z < 0.45f ? G_KOPF : z < 0.55f ? G_UHR : G_SCHAUEN;
    }

    private final float[] wts = new float[4];
    private final int[] crossCells = new int[4];

    /** An einem Wegpunkt angekommen: nächstes Teilstück wählen. */
    void decideNext() {
        Random r = world.rnd;
        CityMap m = world.city;
        if (rolle == Rolle.STRAND && m.tile(cellX, cellZ) != CityMap.SIDEWALK) { startStreifen(); return; }
        if (r.nextFloat() < (jogger ? 0.01f : 0.09f)) { startIdle(3f + r.nextFloat() * 6f); return; }
        if (chef == null && !fuehrt && !jogger && dogType < 0) { PedestrianSystem ps = world.system(PedestrianSystem.class); if (ps != null && ps.tuerSuchen(this)) return; }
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
            if (Math.abs(v.speed) < 2.5f || Math.abs(v.pos.y - pos.y) > 3f) continue;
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
            if (geste != G_SCHAUEN && geste != G_HUEFTE) lookYaw = yaw;
        }
        yaw = lerpAngle(yaw, lookYaw, Math.min(1, 2 * dt));
        if (stateTimer <= 0) {
            cellX = CityMap.cellOf(pos.x); cellZ = CityMap.cellOf(pos.z);
            if (!world.city.fusswege.erlaubt(cellX, cellZ)) { enterReturn(); return; }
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
        // Die Bank selber ist fest. Ich sitze darauf und stehe nicht auf ihr, darum zählt der Boden davor
        pos.set(x, world.groundHeight(x + MathUtils.sin(faceYaw) * 1.1f, z + MathUtils.cos(faceYaw) * 1.1f, world.city.boden(x, z) + .5f), z);
        yaw = faceYaw;
        state = State.SIT;
        stateTimer = seconds;
        lookTimer = 1f;
        waehleGeste();
        if (geste != G_HANDY && geste != G_KARTE) geste = G_SCHAUEN;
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
        headTurn = MathUtils.sin(gesture * 0.9f) * 15f;
        if (world.rnd.nextFloat() < dt * 0.06f) sag(Anlass.PLAUDERN, false);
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
        if (state != State.FLEE) { nav.reset(); stateTimer = 0; if (world.rnd.nextFloat() < 0.12f) sag(kind ? Anlass.KIND_WEG : Anlass.FLUCHT, false); }
        auto = null; anliegen = 0;
        state = State.FLEE;
        stateTimer = Math.max(stateTimer, seconds);
        partner = null;
    }

    public void startCower(float fromX, float fromZ, float seconds) {
        if (dead || state == State.SCRIPTED) return;
        if (kind) { startFlee(fromX, fromZ, 8f); return; }
        threatX = fromX; threatZ = fromZ;
        state = State.COWER;
        stateTimer = seconds;
        partner = null;
    }

    public void startFight(Actor target) {
        if (dead || state == State.SCRIPTED || target == null) return;
        if (kind) { startFlee(target.pos.x, target.pos.z, 8f); return; }
        if (state != State.FIGHT) sag(Anlass.KAMPF, true);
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
        if (state == State.COWER || state == State.HAENDE) return;
        if (state == State.TUER && hinaus) return;
        if (dist < 14f && severity >= 2 && world.rnd.nextFloat() < 0.3f) startCower(x, z, 2.5f + world.rnd.nextFloat() * 4f);
        else startFlee(x, z, 6f + world.rnd.nextFloat() * 6f + severity);
    }

    private void updateFlee(float dt) {
        stateTimer -= dt;
        float d = nav.fleeFrom(world, this, threatX, threatZ, runSpeed, dt);
        if (kind && d > 32f && !sichtbar()) { removed = true; return; } // daheim angekommen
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
                schlagen(ch.blockcity.activities.Gangster.NAHKAMPF[world.rnd.nextInt(4)]);
                if (world.rnd.nextFloat() < 0.75f) t.damage(4f + world.rnd.nextFloat() * 4f, this);
            }
        }
    }

    /** Zurück zur nächsten Trottoir-/Platzzelle laufen, dann normal weiter. */
    void enterReturn() {
        state = State.RETURN;
        nav.reset();
        chef = null; tuer = null;
        if (draussen) { startStreifen(); return; }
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
        if (on) { chef = null; tuer = null; auto = null; anliegen = 0; dogType = -1; state = State.SCRIPTED; scriptMove = false; nav.reset(); persistent = true; }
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
        if (kind) { if (source != null) startFlee(source.pos.x, source.pos.z, 10f); return; }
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
        if (kind) { zurSeite(v); return; }
        hitCooldown = 0.9f;
        faelltVor = v.forwardX() * MathUtils.sin(yaw) + v.forwardZ() * MathUtils.cos(yaw) > 0;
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
        if (state != State.SCRIPTED) state = State.FLEE;
        float dmg = (speed - 2.5f) * 4.2f;
        super.damage(dmg, src); // ohne onHurt-Reaktion (liegt am Boden)
        if (src != null && src != this) attacker = src;
    }

    /** Versucht, einem heranrasenden Auto auszuweichen. side = +1/-1 relativ zum Auto (rechts/links). */
    public void tryDodge(Vehicle v, float side) {
        if (dodgeCooldown > 0 || dead || knockdownTimer > 0) return;
        dodgeCooldown = kind ? 0.8f : 2.5f;
        if (state == State.SCRIPTED) return;
        if (!kind && world.rnd.nextFloat() > 0.75f) return; // zu langsam reagiert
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

    // ---------------------------------------------------------------- Miteinander

    /** Streift abseits der Trottoirs umher: Wald, Feld, Strand oder Park. */
    boolean draussen;
    /** Liegt, weil ich ihn umgerannt habe. */
    boolean gestolpert;
    private float pause, schrittWunsch;

    void sag(Anlass a, boolean wichtig) { Sprechblasen.sag(world, this, Sprueche.fuer(a, world.rnd), wichtig); }

    boolean sichtbar() { return world.camera.cam.frustum.sphereInFrustum(pos.x, pos.y + 1f, pos.z, 2.5f); }

    /** Der Kopf folgt mir, wenn ich nahe vorbeigehe. Dabei grüsst ab und zu jemand. */
    private void blicken(float dt) {
        Player p = world.player;
        float dx = p.pos.x - pos.x, dz = p.pos.z - pos.z, d2 = dx * dx + dz * dz;
        if (blickPause > 0) blickPause -= dt;
        boolean liest = state == State.ANRUF || handyGang && state == State.WALK || (state == State.IDLE || state == State.SIT) && (geste == G_HANDY || geste == G_KARTE);
        nickZiel = liest && state != State.ANRUF ? 26f : 0f;
        blickZiel = 0f;
        if (liest) return;
        boolean ruhig = isCalm() || state == State.REDEN || state == State.HAENDE || state == State.AERGER || state == State.SCRIPTED;
        if (ruhig && d2 < 49f && !p.dead) {
            float w = (lerpAngle(yaw, MathUtils.atan2(dx, dz), 1f) - yaw) * MathUtils.radiansToDegrees;
            if (Math.abs(w) < 95f && (blickPause <= 0 || state == State.REDEN || state == State.HAENDE)) {
                blickZiel = MathUtils.clamp(w, -68f, 68f);
                if (d2 < 9f && !gegruesst && p.vehicle == null && isCalm() && !p.aiming) gruessen();
                // Niemand starrt ewig
                if (world.rnd.nextFloat() < dt * 0.25f) blickPause = 2f + world.rnd.nextFloat() * 4f;
                return;
            }
        }
        if (state == State.IDLE || state == State.CHAT || state == State.SIT || state == State.LIEGEN || state == State.STREIFEN && pause > 0) blickZiel = headTurn;
    }

    private void gruessen() {
        gegruesst = true;
        if (jogger || world.wantedLevel > 1 || world.rnd.nextFloat() > 0.4f) return;
        boolean regen = ch.blockcity.weather.WeatherSystem.rain > 0.3f;
        Anlass a = dogType >= 0 && world.rnd.nextFloat() < 0.6f ? Anlass.HUND : Sprueche.alltag(rolle, world.dayTime, regen, world.rnd);
        if (Sprechblasen.sag(world, this, Sprueche.fuer(a, world.rnd), false) && world.rnd.nextFloat() < 0.6f) winken = 1.6f;
    }

    /** Ich bin in jemanden hineingelaufen. */
    void anrempeln(float vonX, float vonZ, float tempo) {
        if (rempelPause > 0 || dead || knockdownTimer > 0) return;
        rempelPause = 2.5f;
        threatX = vonX; threatZ = vonZ;
        if (state == State.SCRIPTED || kind || state == State.FLEE || state == State.HAENDE) { if (kind && tempo > 4.5f) startFlee(vonX, vonZ, 2.5f); return; }
        if (tempo > 4.5f && world.rnd.nextFloat() < 0.45f) {
            gestolpert = true;
            float yawZu = MathUtils.atan2(pos.x - vonX, pos.z - vonZ);
            faelltVor = Math.abs(lerpAngle(yaw, yawZu, 1f) - yaw) < MathUtils.HALF_PI;
            knockdownTimer = 1.3f;
            vel.x += MathUtils.sin(yawZu) * 3f; vel.z += MathUtils.cos(yawZu) * 3f;
        } else if (tempo > 2.2f) {
            stolperTimer = 0.7f;
            if (!Sprechblasen.redet(this) && world.rnd.nextFloat() < 0.7f) sag(Anlass.ANGEREMPELT, true);
        }
    }

    /** Ein Kind steht nie im Weg eines Autos: ich schiebe es sofort neben die Karosserie. */
    void zurSeite(Vehicle v) {
        float fx = v.forwardX(), fz = v.forwardZ(), ax = pos.x - v.pos.x, az = pos.z - v.pos.z;
        float lat = -ax * fz + az * fx, soll = v.width * 0.5f + 0.75f, seite = lat >= 0 ? 1f : -1f, schub = soll - Math.abs(lat);
        if (schub > 0) { pos.x += -fz * seite * schub; pos.z += fx * seite * schub; world.city.resolveCircle(pos, radius, null); }
        vel.set(-fz * seite * 4.5f, vel.y, fx * seite * 4.5f);
        startFlee(v.pos.x, v.pos.z, 5f);
    }

    // --- Hände hoch, Telefon, Gaffen ---

    /** Jemand zielt auf ihn. */
    public void bedroht(Character von) {
        if (dead || knockdownTimer > 0 || state == State.SCRIPTED || state == State.FIGHT || state == State.TUER) return;
        Character p = drohtIhm = von;
        if (kind) { startFlee(p.pos.x, p.pos.z, 8f); return; }
        if (state == State.HAENDE) { stateTimer = 1.6f; return; }
        if (state == State.FLEE && pos.dst2(p.pos) > 100f) return;
        if (brave && world.rnd.nextFloat() < 0.35f && pos.dst2(p.pos) < 36f) { sag(Anlass.MUTIG, true); startFight(p); return; }
        state = State.HAENDE; stateTimer = 1.6f; partner = null; chef = null; anliegen = 0;
        sag(Anlass.HAENDE, true);
    }

    /** Wer ihn gerade bedroht, ich oder ein Mitspieler. */
    private Character drohtIhm;
    private void updateHaende(float dt) {
        Character p = drohtIhm == null ? world.player : drohtIhm;
        stateTimer -= dt;
        moveWithVelocity(world, 0, 0, dt);
        zuwenden(p.pos.x, p.pos.z, 7f, dt);
        if (stateTimer <= 0) startFlee(p.pos.x, p.pos.z, 8f);
    }

    private void zuwenden(float x, float z, float tempo, float dt) { yaw = lerpAngle(yaw, MathUtils.atan2(x - pos.x, z - pos.z), Math.min(1f, tempo * dt)); }

    /** Ruft die Polizei. Erst wenn er fertig telefoniert hat, wissen die Streifen Bescheid. */
    void anrufen(float x, float z, float dauer) {
        state = State.ANRUF; stateTimer = dauer; partner = null; chef = null; anliegen = 0;
        threatX = x; threatZ = z;
        sag(Anlass.POLIZEI, true);
    }

    private void updateAnruf(float dt) {
        stateTimer -= dt;
        // Mit dem Handy am Ohr geht er ein paar Schritte auf Abstand
        float dx = pos.x - world.player.pos.x, dz = pos.z - world.player.pos.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 9f && d > 0.1f && NpcNav.walkableAt(world.city, pos.x + dx / d * 2f, pos.z + dz / d * 2f)) moveWithVelocity(world, dx / d * walkSpeed, dz / d * walkSpeed, dt);
        else { moveWithVelocity(world, 0, 0, dt); zuwenden(world.player.pos.x, world.player.pos.z, 4f, dt); }
        if (stateTimer > 0) return;
        PedestrianSystem ps = world.system(PedestrianSystem.class);
        if (ps != null) ps.anrufFertig(this);
        startFlee(threatX, threatZ, 5f);
    }

    void gaffen(float x, float z, float dauer) {
        state = State.GAFFEN; stateTimer = dauer; zielX = x; zielZ = z; partner = null; chef = null;
        schrittWunsch = 4.5f + world.rnd.nextFloat() * 3f;
        foto = world.rnd.nextFloat() < 0.45f; nav.reset();
    }

    private void updateGaffen(float dt) {
        stateTimer -= dt;
        float dx = zielX - pos.x, dz = zielZ - pos.z, d2 = dx * dx + dz * dz;
        if (d2 > schrittWunsch * schrittWunsch) nav.moveTo(world, this, zielX, zielZ, walkSpeed * 1.5f, schrittWunsch - 0.2f, dt);
        else {
            moveWithVelocity(world, 0, 0, dt); zuwenden(zielX, zielZ, 4f, dt);
            if (world.rnd.nextFloat() < dt * 0.12f) sag(Anlass.GAFFEN, false);
        }
        if (stateTimer <= 0) { foto = false; enterReturn(); }
    }

    // --- Gruppe ---

    /** Führt eine Gruppe an und verschwindet darum nicht allein in einem Haus. */
    boolean fuehrt;

    void folge(Pedestrian c, int nr) { c.fuehrt = true; chef = c; platz = nr; state = State.FOLGE; dogType = -1; handyGang = false; walkSpeed = c.walkSpeed; gesture = world.rnd.nextFloat() * 10f; }

    private void updateFolge(float dt) {
        Pedestrian c = chef;
        if (c == null || c.removed) { enterReturn(); return; }
        if (c.dead || c.knockdownTimer > 0 || c.state == State.FLEE || c.state == State.COWER || c.state == State.FIGHT || c.state == State.HAENDE) { startFlee(c.threatX, c.threatZ, 6f); return; }
        gesture += dt;
        float fx = MathUtils.sin(c.yaw), fz = MathUtils.cos(c.yaw), seite = platz == 1 ? 0.95f : platz == 2 ? -0.95f : 0f, vor = platz == 3 ? -1.2f : -0.15f;
        float dx = c.pos.x + fx * vor - fz * seite - pos.x, dz = c.pos.z + fz * vor + fx * seite - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        float ct = (float) Math.sqrt(c.vel.x * c.vel.x + c.vel.z * c.vel.z);
        if (d > 7f) { nav.moveTo(world, this, c.pos.x, c.pos.z, c.walkSpeed * 1.8f, 1.5f, dt); return; }
        if (ct < 0.3f && d < 1.4f) { // Der Chef steht: im Kreis plaudern
            moveWithVelocity(world, 0, 0, dt); zuwenden(c.pos.x, c.pos.z, 4f, dt);
        } else {
            float t = Math.min(d * 1.8f, Math.max(1.2f, c.walkSpeed * 1.1f)), gx = c.vel.x + (d > 0.05f ? dx / d * t : 0), gz = c.vel.z + (d > 0.05f ? dz / d * t : 0);
            float l = (float) Math.sqrt(gx * gx + gz * gz), max = c.walkSpeed * 1.7f;
            if (l > max) { gx *= max / l; gz *= max / l; }
            moveWithVelocity(world, gx, gz, dt);
        }
        if (world.rnd.nextFloat() < dt * 0.05f) (world.rnd.nextBoolean() && !c.kind ? c : this).sag(kind ? Anlass.KIND : Anlass.PLAUDERN, false);
    }

    /** Redet er gerade in seiner Gruppe? Abwechselnd hat jemand das Wort. */
    private boolean amWort() { return ((int) (animT * 0.33f + nummer % 7) & 1) == 0; }

    // --- Haustüren ---

    void durchTuer(ch.blockcity.innen.Tuer t, boolean raus) {
        tuer = t; hinaus = raus; state = State.TUER; stateTimer = 20f; nav.reset(); partner = null;
        if (raus) { pos.set(t.x + t.nx * 0.7f, 0, t.z + t.nz * 0.7f); pos.y = world.groundHeight(t.x - t.nx * 1.5f, t.z - t.nz * 1.5f, BODEN); yaw = t.yaw() + MathUtils.PI; }
    }

    private void updateTuer(float dt) {
        ch.blockcity.innen.Tuer t = tuer;
        stateTimer -= dt;
        if (t == null || stateTimer <= 0) { enterReturn(); return; }
        float v = (pos.x - t.x) * t.nx + (pos.z - t.z) * t.nz, u = (pos.x - t.x) * t.tx + (pos.z - t.z) * t.tz;
        if (!hinaus && (v < -1.5f || Math.abs(u) > 0.35f)) { // zuerst gerade vor die Tür
            nav.moveTo(world, this, t.x - t.nx * 1.4f, t.z - t.nz * 1.4f, walkSpeed, 0.25f, dt);
            if (Math.abs(v + 1.4f) < 0.35f && Math.abs(u) < 0.6f) { pos.x -= t.tx * u * Math.min(1f, 6f * dt); pos.z -= t.tz * u * Math.min(1f, 6f * dt); }
            return;
        }
        float s = hinaus ? -1.2f : 1.2f;
        vel.set(t.nx * s, 0, t.nz * s); pos.mulAdd(vel, dt); onGround = true;
        yaw = lerpAngle(yaw, MathUtils.atan2(vel.x, vel.z), Math.min(1f, 8f * dt));
        walkPhase += 1.2f * dt * 3.6f / groesse;
        if (!hinaus && v > 0.6f) removed = true;
        if (hinaus && v < -1.6f) enterReturn();
    }

    // --- Abseits der Trottoirs ---

    void startStreifen() {
        draussen = true; state = State.STREIFEN; nav.reset();
        if (basisX == 0 && basisZ == 0) { basisX = pos.x; basisZ = pos.z; }
        pause = 0; neuesZiel();
    }

    /** Sucht ein Ziel im Umkreis, das ich ohne Umweg, ohne Strasse, Wasser oder steilen Hang erreiche. */
    private void neuesZiel() {
        Random r = world.rnd;
        float weit = rolle == Rolle.WANDERER || jogger ? 45f : 18f;
        for (int i = 0; i < 6; i++) {
            float a = r.nextFloat() * MathUtils.PI2, d = 5f + r.nextFloat() * weit;
            float x = pos.x + MathUtils.sin(a) * d, z = pos.z + MathUtils.cos(a) * d;
            if ((x - basisX) * (x - basisX) + (z - basisZ) * (z - basisZ) > weit * weit * 1.7f || !freiesLand(world, x, z) || !NpcNav.lineClear(world.city, pos.x, pos.z, x, z)) continue;
            boolean strasse = false;
            for (int k = 1; k < 5 && !strasse; k++) strasse = world.city.isRoad(CityMap.cellOf(pos.x + (x - pos.x) * k / 5f), CityMap.cellOf(pos.z + (z - pos.z) * k / 5f));
            if (strasse || Math.abs(world.groundHeight(x, z, pos.y + d) - pos.y) > d * 0.5f) continue;
            zielX = x; zielZ = z; stateTimer = d / walkSpeed + 6f;
            return;
        }
        zielX = pos.x; zielZ = pos.z; stateTimer = 4f; pause = 3f; waehleGeste();
    }

    static boolean freiesLand(GameWorld w, float x, float z) {
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        byte t = w.city.tile(cx, cz);
        return (t == CityMap.GRASS || t == CityMap.PARK || t == CityMap.BEACH || t == CityMap.BADESTRAND || t == CityMap.PLAZA || t == CityMap.SIDEWALK) && w.city.isWalkable(cx, cz) && w.groundHeight(x, z, BODEN) > -0.2f;
    }

    private void updateStreifen(float dt) {
        if (pause > 0) {
            pause -= dt; moveWithVelocity(world, 0, 0, dt);
            lookTimer -= dt;
            if (lookTimer <= 0) { lookTimer = 1.5f + world.rnd.nextFloat() * 2f; headTurn = (world.rnd.nextFloat() - 0.5f) * 90f; }
            if (pause <= 0) neuesZiel();
            return;
        }
        stateTimer -= dt;
        float dx = zielX - pos.x, dz = zielZ - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 0.7f || stateTimer <= 0) {
            byte t = world.city.tileAt(pos.x, pos.z);
            if (rolle == Rolle.STRAND && (t == CityMap.BEACH || t == CityMap.BADESTRAND) && world.rnd.nextFloat() < 0.45f) { hinlegen(); return; }
            if (jogger || world.rnd.nextFloat() < 0.25f) neuesZiel();
            else { pause = 3f + world.rnd.nextFloat() * (rolle.arbeitet() ? 14f : 7f); waehleGeste(); }
            return;
        }
        moveWithVelocity(world, dx / d * walkSpeed, dz / d * walkSpeed, dt);
    }

    void hinlegen() { state = State.LIEGEN; stateTimer = 40f + world.rnd.nextFloat() * 60f; accessory = 0; vel.setZero(); geste = world.rnd.nextInt(3); headTurn = 0; }

    private void updateLiegen(float dt) {
        stateTimer -= dt; moveWithVelocity(world, 0, 0, dt);
        if (stateTimer <= 0 || ch.blockcity.weather.WeatherSystem.rain > 0.3f) startStreifen();
    }

    // --- Blechschaden ---

    public void aergern(ch.blockcity.entity.Car a) { auto = a; state = State.AERGER; stateTimer = 6.5f; nav.reset(); sag(Anlass.BLECH, true); }

    /** Ich habe ihm das Auto weggenommen. Sobald er wieder steht, ruft er mir nach oder rennt davon. */
    private boolean geklaut;
    public void beklaut() { geklaut = true; if (knockdownTimer <= 0) getUp(); }

    private void updateAerger(float dt) {
        stateTimer -= dt;
        Player p = world.player;
        float d2 = pos.dst2(p.pos);
        if (d2 > 2.6f * 2.6f && d2 < 400f && p.vehicle == null || d2 > 25f && d2 < 400f) nav.moveTo(world, this, p.pos.x, p.pos.z, walkSpeed * 1.7f, p.vehicle == null ? 2.2f : 4.2f, dt);
        else { moveWithVelocity(world, 0, 0, dt); zuwenden(p.pos.x, p.pos.z, 8f, dt); }
        if (stateTimer < 3f && stateTimer + dt >= 3f && d2 < 400f) sag(Anlass.BLECH, true);
        if (stateTimer > 0) return;
        if (auto != null && !auto.removed && !auto.dead && auto.driver == null) { state = State.ZUM_AUTO; stateTimer = 14f; nav.reset(); }
        else { auto = null; enterReturn(); }
    }

    private final com.badlogic.gdx.math.Vector3 einstieg = new com.badlogic.gdx.math.Vector3();

    private void updateZumAuto(float dt) {
        stateTimer -= dt;
        if (auto == null || auto.removed || auto.dead || auto.driver != null || stateTimer <= 0) { auto = null; enterReturn(); return; }
        auto.exitPosition(einstieg);
        float d = nav.moveTo(world, this, einstieg.x, einstieg.z, walkSpeed * 1.6f, 0.5f, dt);
        if (d < 0.9f) { ch.blockcity.vehicles.TrafficSystem ts = world.system(ch.blockcity.vehicles.TrafficSystem.class); if (ts != null && ts.einsteigen(world, auto)) removed = true; else { auto = null; enterReturn(); } }
    }

    // --- Gespräch und Essensstand ---

    void reden(float sekunden) { state = State.REDEN; stateTimer = sekunden; partner = null; gesture = 0; }

    private void updateReden(float dt) {
        stateTimer -= dt; gesture += dt;
        moveWithVelocity(world, 0, 0, dt); zuwenden(world.player.pos.x, world.player.pos.z, 6f, dt);
        if (stateTimer <= 0 || pos.dst2(world.player.pos) > 36f) enterReturn();
    }

    /** Stellt sich an einen Stand und isst danach, was es dort gibt. */
    void anstehen(float x, float z, float blick, int was, float sekunden) {
        startBusWait(x, z, blick, sekunden); standWait = false; dogType = -1; accessory = 0; handyGang = false;
        state = State.ANSTEHEN; lookYaw = blick; essen = was; geste = G_SCHAUEN;
    }

    private void updateAnstehen(float dt) {
        stateTimer -= dt; moveWithVelocity(world, 0, 0, dt); yaw = lerpAngle(yaw, lookYaw, Math.min(1f, 5f * dt));
        if (stateTimer < 9f && accessory == 0) { accessory = essen; lookYaw += MathUtils.PI * 0.6f; }
        if (world.rnd.nextFloat() < dt * 0.04f) sag(Anlass.STAND, false);
        if (stateTimer <= 0) { accessory = 0; enterReturn(); }
    }

    // --- Mehrspieler ---
    private static final State[] ZUSTAENDE = State.values();
    public int netzZustand() { return state.ordinal(); }
    public int netzGeste() { return geste; }
    public boolean netzHandy() { return handyGang; }
    protected final void netzGang(boolean handy) { handyGang = handy; }
    public int netzMerker() { return (schirm ? 32 : 0) | (foto ? 64 : 0) | (pause > 0 ? 128 : 0) | (standWait ? 256 : 0) | (winken > 0 ? 512 : 0); }
    /** Übernimmt die Haltung vom Gerät, das diese Figur rechnet. */
    protected final void netzSetzen(int zustand, int g, int zubehoer, int m) {
        state = ZUSTAENDE[MathUtils.clamp(zustand, 0, ZUSTAENDE.length - 1)]; geste = g; accessory = zubehoer;
        schirm = (m & 32) != 0; foto = (m & 64) != 0; pause = (m & 128) != 0 ? 1 : 0; standWait = (m & 256) != 0;
        if ((m & 512) != 0 && winken <= 0) winken = 1.6f;
    }
    /** Ich übernehme jemanden von einem Mitspieler, der weggefahren ist. */
    public void netzUebernehmen(ch.blockcity.npc.Aussehen a, com.badlogic.gdx.math.Vector3 wo, float blick) {
        anziehen(a); kind = look.kind;
        placeAt(wo.x, wo.z); pos.y = wo.y; yaw = blick;
    }

    // --- Prüfläufe ---
    public void startIdleDebug() { startIdle(60f); geste = G_SCHAUEN; }
    /** Hält für den Musterbogen eine bestimmte Haltung fest. */
    public void debugPose(int nr, float x, float z, float blick) {
        pos.set(x, world.groundHeight(x, z, BODEN), z); yaw = blick; headTurn = 0; onGround = true; stateTimer = 100f; pause = 1f; lookTimer = 9f; vel.setZero(); partner = null;
        if (nr < 10) { state = State.IDLE; geste = nr; accessory = nr == G_KARTE ? Handsachen.KARTE : 0; return; }
        nr -= 10;
        State[] s = {State.HAENDE, State.ANRUF, State.COWER, State.FIGHT, State.AERGER, State.CHAT, State.SIT, State.ANSTEHEN, State.LIEGEN, State.WALK, State.FLEE, State.WALK, State.IDLE, State.WALK};
        state = s[nr % s.length]; geste = 0;
        if (state == State.ANSTEHEN) accessory = Handsachen.WURST;
        if (nr == 6) sitPose = true;
        if (nr == 9) vel.set(MathUtils.sin(blick) * 1.5f, 0, MathUtils.cos(blick) * 1.5f);
        if (nr == 10 || nr == 11) vel.set(MathUtils.sin(blick) * 5.5f, 0, MathUtils.cos(blick) * 5.5f);
        if (nr == 12) knockdownTimer = 1f;
        if (nr == 13) { schirm = true; vel.set(MathUtils.sin(blick) * 1.5f, 0, MathUtils.cos(blick) * 1.5f); }
        walkPhase += 0.03f * (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
    }

    // ---------------------------------------------------------------- Darstellung

    /** Was er gerade sichtbar in der Hand hält. */
    int inDerHand() {
        return switch (state) {
            case ANRUF -> Handsachen.HANDY;
            case GAFFEN -> foto && geschwindigkeit() < 0.4f ? Handsachen.HANDY : 0;
            case SCRIPTED -> accessory == Handsachen.HUT || accessory == Handsachen.BECHER ? accessory : 0;
            case WALK, WAIT, STREIFEN, IDLE, SIT, FOLGE, CHAT, REDEN, ANSTEHEN, RETURN -> {
                boolean steht = state == State.IDLE || state == State.SIT || state == State.STREIFEN && pause > 0;
                if (steht && (geste == G_HANDY || geste == G_FOTO)) yield Handsachen.HANDY;
                if (accessory == Handsachen.HANDY) yield handyGang && state == State.WALK ? Handsachen.HANDY : 0;
                if (accessory == Handsachen.KARTE) yield steht && geste == G_KARTE ? Handsachen.KARTE : 0;
                yield accessory;
            }
            default -> 0;
        };
    }

    /** So weit ist das Handy gekippt: beim Lesen liegt es flach, beim Fotografieren und Telefonieren steht es. */
    float handyNeigung() { return state == State.ANRUF || state == State.GAFFEN || geste == G_FOTO && state != State.WALK ? 0f : 42f; }

    private float geschwindigkeit() { return (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z); }

    @Override
    protected int haltung() {
        int h = super.haltung();
        if (h != 0) return h;
        boolean steht = geschwindigkeit() < 0.4f;
        return switch (state) {
            case IDLE -> EIGENE + 1 + geste;
            case STREIFEN -> pause > 0 ? EIGENE + 1 + geste : 0;
            case WALK -> handyGang ? EIGENE + 20 : 0;
            case CHAT, REDEN -> EIGENE + 21;
            case FOLGE -> steht ? EIGENE + 21 : 0;
            case COWER -> EIGENE + 22;
            case FIGHT -> EIGENE + 23;
            case FLEE -> eigenart < 0.35f && !kind ? EIGENE + 24 : 0;
            case HAENDE -> EIGENE + 25;
            case ANRUF -> EIGENE + 26;
            case GAFFEN -> steht ? EIGENE + (foto ? 27 : 28) : 0;
            case LIEGEN -> EIGENE + 29;
            case AERGER -> EIGENE + 30;
            default -> 0;
        };
    }

    @Override
    protected void stellen(float t, float tempo) {
        boolean still = state == State.IDLE || state == State.SIT || state == State.STREIFEN && pause > 0;
        if (still) gesteStellen(geste, t);
        switch (state) {
            case WALK -> { if (handyGang) lesen(); }
            case CHAT, REDEN -> { if (state == State.REDEN ? gesture % 5f < 3f : amWort()) sprechen(t); else zuhoeren(t); }
            case FOLGE -> { if (amWort()) { if (tempo < 0.4f) sprechen(t); else { pose[ARM_R] = -28f + 12f * MathUtils.sin(t * 4f); pose[ELL_R] = -70f + 18f * MathUtils.sin(t * 5.3f); pose[SEIT_R] = 14f; } } }
            case COWER -> {
                pose[BEIN_L] = -104f; pose[BEIN_R] = -96f; pose[KNIE_L] = 136f; pose[KNIE_R] = 132f; pose[HOCH] = -0.53f; pose[BEUGE] = 38f + 2f * MathUtils.sin(t * 17f);
                pose[ARM_L] = -158f; pose[ARM_R] = -154f; pose[ELL_L] = -96f; pose[ELL_R] = -100f; pose[SEIT_L] = pose[SEIT_R] = -16f; pose[NICK] = 22f; pose[KIPP] = 0f;
            }
            case FIGHT -> {
                pose[ARM_L] = -62f + 5f * MathUtils.sin(t * 6f); pose[ELL_L] = -78f; pose[ARM_R] = -48f + 5f * MathUtils.cos(t * 6f); pose[ELL_R] = -95f; pose[DREH] += -10f; pose[BEUGE] = 9f;
                if (tempo < 0.4f) { pose[BEIN_L] = -20f; pose[BEIN_R] = 14f; pose[KNIE_L] = 24f; pose[KNIE_R] = 18f; pose[HOCH] = -0.06f + 0.03f * Math.abs(MathUtils.sin(t * 6f)); }
            }
            case FLEE -> { if (eigenart < 0.35f && !kind) { float z = MathUtils.sin(walkPhase * 2f) * 16f; pose[ARM_L] = -156f + z; pose[ARM_R] = -156f - z; pose[ELL_L] = pose[ELL_R] = -28f; pose[SEIT_L] = pose[SEIT_R] = 16f; } }
            case HAENDE -> { float z = 4f * MathUtils.sin(t * 9f); pose[ARM_L] = -158f + z; pose[ARM_R] = -160f - z; pose[ELL_L] = pose[ELL_R] = -18f; pose[SEIT_L] = pose[SEIT_R] = 16f; pose[KNIE_L] = pose[KNIE_R] = 8f; pose[BEIN_L] = pose[BEIN_R] = -4f; }
            case ANRUF -> { pose[ARM_R] = -42f; pose[SEIT_R] = 24f; pose[ELL_R] = -138f; pose[ARM_L] = -18f + 14f * MathUtils.sin(t * 2.6f); pose[ELL_L] = -48f + 22f * MathUtils.sin(t * 3.7f); }
            case GAFFEN -> { if (tempo < 0.4f) { if (foto) fotografieren(t); else if (eigenart > 0.5f) { pose[ARM_R] = -88f; pose[ELL_R] = -8f; } else { pose[ARM_L] = pose[ARM_R] = -70f; pose[ELL_L] = pose[ELL_R] = -128f; } } }
            case LIEGEN -> {
                java.util.Arrays.fill(pose, 0f);
                pose[KIPP] = -90f; pose[HOCH] = -0.74f; pose[SEIT_L] = pose[SEIT_R] = 12f;
                if (geste == 1) { pose[ARM_L] = pose[ARM_R] = -170f; pose[SEIT_L] = pose[SEIT_R] = 26f; } // Arme hinter dem Kopf
                if (geste == 2) { pose[BEIN_R] = -48f; pose[KNIE_R] = 92f; }
            }
            case AERGER -> {
                float z = MathUtils.sin(t * 9f);
                if (((int) (t * 0.6f) & 1) == 0) { pose[ARM_R] = -92f + 12f * z; pose[ELL_R] = -14f + 10f * z; pose[ARM_L] = -18f; pose[SEIT_L] = 30f; pose[ELL_L] = -88f; }
                else { pose[ARM_L] = pose[ARM_R] = -48f + 16f * z; pose[SEIT_L] = pose[SEIT_R] = 32f; pose[ELL_L] = pose[ELL_R] = -46f; }
                pose[BEUGE] = 8f; pose[NICK] = 4f * z;
            }
            case ANSTEHEN -> { if (accessory != 0) { float b = Math.max(0f, MathUtils.sin(t * 1.3f)); pose[ARM_R] = -46f - 16f * b; pose[ELL_R] = -92f - 34f * b; pose[SEIT_R] = 4f; pose[NICK] = 8f * b; } }
            default -> { }
        }
        if (look != null && look.stock && state != State.FLEE && state != State.COWER && state != State.HAENDE && state != State.LIEGEN && state != State.SIT) { pose[ARM_R] = -16f + pose[ARM_R] * 0.35f; pose[ELL_R] = -14f; pose[SEIT_R] = 8f; }
        if (accessory == Handsachen.BECHER || accessory == Handsachen.GLACE || accessory == Handsachen.BRIEF) if (state == State.WALK || state == State.WAIT || state == State.STREIFEN || state == State.IDLE && geste == G_SCHAUEN || state == State.FOLGE) {
            float s = accessory == Handsachen.BRIEF ? 0f : Math.max(0f, MathUtils.sin(t * 0.8f) * 3f - 2f);
            pose[ARM_R] = -30f - 32f * s; pose[ELL_R] = -78f - 40f * s; pose[SEIT_R] = 5f;
        }
        if (dogType >= 0 && state != State.FLEE && state != State.COWER) { pose[ARM_L] = -30f + pose[ARM_L] * 0.2f; pose[ELL_L] = -22f; }
        if (schirm) { pose[ARM_L] = -40f; pose[ELL_L] = -92f; pose[SEIT_L] = 6f; }
        if (winken > 0f && inDerHand() == 0) {
            float k = Math.min(1f, Math.min(winken * 4f, (1.6f - winken) * 5f));
            pose[ARM_R] += (-150f - pose[ARM_R]) * k; pose[SEIT_R] += (24f + 14f * MathUtils.sin(t * 13f) - pose[SEIT_R]) * k; pose[ELL_R] += (-30f - pose[ELL_R]) * k;
        }
    }

    private void lesen() { pose[ARM_R] = -34f; pose[ELL_R] = -82f; pose[SEIT_R] = -8f; }
    private void fotografieren(float t) { pose[ARM_L] = -84f; pose[ARM_R] = -86f + MathUtils.sin(t) * 2f; pose[ELL_L] = pose[ELL_R] = -28f; pose[SEIT_L] = pose[SEIT_R] = -16f; }
    private void sprechen(float t) {
        pose[ARM_R] = -34f + 16f * MathUtils.sin(t * 3.1f); pose[ELL_R] = -72f + 26f * MathUtils.sin(t * 4.3f); pose[SEIT_R] = 14f + 8f * MathUtils.sin(t * 2.2f);
        pose[ARM_L] = -18f + 10f * MathUtils.sin(t * 2.4f + 1f); pose[ELL_L] = -46f + 22f * MathUtils.sin(t * 3.3f + 2f); pose[NICK] = 5f * MathUtils.sin(t * 5f); pose[DREH] = 5f * MathUtils.sin(t * 1.7f);
    }
    private void zuhoeren(float t) {
        if (eigenart > 0.5f) verschraenkt(); else haendeInDieHuefte();
        pose[NICK] = 7f * Math.max(0f, MathUtils.sin(t * 2.7f));
    }
    private void verschraenkt() { pose[ARM_L] = -40f; pose[ARM_R] = -30f; pose[SEIT_L] = pose[SEIT_R] = -46f; pose[ELL_L] = -50f; pose[ELL_R] = -58f; }
    private void haendeInDieHuefte() { pose[ARM_L] = pose[ARM_R] = 24f; pose[SEIT_L] = pose[SEIT_R] = 40f; pose[ELL_L] = pose[ELL_R] = -76f; }

    private void gesteStellen(int g, float t) {
        switch (g) {
            case G_HANDY -> { lesen(); pose[ELL_R] += 3f * MathUtils.sin(t * 7f) * Math.max(0f, MathUtils.sin(t * 0.7f)); }
            case G_ARME -> { if (!sitPose) verschraenkt(); }
            case G_HUEFTE -> { if (!sitPose) haendeInDieHuefte(); }
            case G_KOPF -> { float k = Math.max(0f, MathUtils.sin(t * 0.9f)); pose[ARM_R] = -120f * k; pose[ELL_R] = -8f - 112f * k + 8f * MathUtils.sin(t * 16f) * k; pose[SEIT_R] = 5f + 18f * k; }
            case G_UHR -> { float k = MathUtils.clamp(MathUtils.sin(t * 0.8f) * 3f, 0f, 1f); pose[ARM_L] = -58f * k; pose[ELL_L] = -8f - 78f * k; pose[SEIT_L] = 5f - 25f * k; pose[NICK] = 24f * k; }
            case G_FOTO -> fotografieren(t);
            case G_KARTE -> { pose[ARM_R] = pose[ARM_L] = -38f; pose[ELL_R] = pose[ELL_L] = -62f; pose[SEIT_R] = pose[SEIT_L] = -6f; }
            case G_ARBEIT -> { float z = MathUtils.sin(t * 3f); pose[BEUGE] = 26f + 8f * z; pose[ARM_L] = -62f + 22f * z; pose[ARM_R] = -58f + 22f * z; pose[ELL_L] = -38f; pose[ELL_R] = -30f; pose[SEIT_L] = -10f; pose[KNIE_L] = pose[KNIE_R] = 18f; pose[BEIN_L] = pose[BEIN_R] = -10f; pose[HOCH] = -0.03f; }
            case G_DEHNEN -> { if (((int) (t * 0.3f) & 1) == 0) { pose[BEIN_L] = 12f; pose[KNIE_L] = 118f; pose[ARM_L] = 40f; pose[ELL_L] = -8f; } else { pose[ARM_L] = pose[ARM_R] = -172f; pose[SEIT_L] = pose[SEIT_R] = 8f; pose[DREH] = 16f * MathUtils.sin(t * 2f); } }
            default -> { }
        }
    }

    /** Lebt, steht und läuft normal herum (nicht in Panik, nicht am Boden). */
    public boolean isCalm() {
        return !dead && knockdownTimer <= 0 && (state == State.WALK || state == State.WAIT || state == State.IDLE || state == State.CHAT || state == State.SIT
                || state == State.FOLGE || state == State.STREIFEN || state == State.LIEGEN || state == State.ANSTEHEN);
    }
}
