package ch.blockcity.missions;

import ch.blockcity.activities.Activities;
import ch.blockcity.activities.CameraApp;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

import java.util.Random;

/** Laufender Auftrag aus der MISSIONEN-App (alle 6 Vorlagen). Wird ueber MissionSystem.begin gestartet. */
public final class AppJob extends Mission {
    public final MissionGen.Offer o;
    private Character person;
    private Car car;
    private Character debtor;
    private final Array<Character> guards = new Array<>();
    private final Vector3[] items = new Vector3[3];
    private final boolean[] got = new boolean[3];
    private int gotN;
    private boolean spawned, bag, ended;
    private final Vector3 bagPos = new Vector3();
    private float prevSpeed, outTimer, cheerT, hp0;
    private int shots0;
    private String objA, objB, objC;
    private int lastLeft = -1;
    private final Color boxCol = new Color(0.8f, 0.6f, 0.3f, 1), itemCol = new Color(1f, 0.9f, 0.3f, 1);

    public AppJob(MissionGen.Offer o) {
        super("app_" + o.seed, o.title);
        this.o = o;
        this.reward = o.reward;
        isJob = true;
        giver = o.person;
        intro = o.desc;
        successText = "Auftrag erledigt: CHF " + o.reward;
    }

    @Override protected void onStart() {
        timer = o.limit > 0f ? o.limit : -1f;
        stage = 0; spawned = false; bag = false; gotN = 0; prevSpeed = 0; outTimer = 0;
        objA = "Hole bei " + o.aName + " ab"; objB = "Bring es zu " + o.bName;
        targetColor.set(1f, 0.85f, 0.1f, 1);
        switch (o.template) {
            case MissionGen.LIEFERUNG:
                objA = "Hole " + o.item + " ab: " + o.aName;
                objB = (o.hot ? "Noch heiss! " : "") + "Liefere nach " + o.bName;
                setTarget(o.a, 5f); objective = objA;
                if (o.hot) boxCol.set(1f, 0.55f, 0.2f, 1);
                break;
            case MissionGen.FAHRGAST:
                objA = "Fahrgast abholen (mit Auto): " + o.aName; objB = "Fahre zu " + o.bName;
                person = makePerson(o.a.x, o.a.z, new Color(0.9f, 0.4f, 0.3f, 1), new Color(0.2f, 0.2f, 0.35f, 1));
                setTarget(o.a, 7f); objective = objA;
                targetColor.set(0.3f, 1f, 0.4f, 1);
                break;
            case MissionGen.AUTO:
                objA = "Gehe zum " + o.item + ": " + o.aName; objB = "Bring den " + o.item + " zu " + o.bName;
                objC = o.count > 0 ? "Wachen ausschalten und Auto nehmen" : "Steig ins Auto";
                setTarget(o.a, 6f); objective = objA;
                break;
            case MissionGen.SAMMELN: {
                Random r = new Random(o.seed ^ 0x5bd1e995L);
                for (int i = 0; i < 3; i++) {
                    items[i] = new Vector3(); got[i] = false;
                    if (!Places.randomCurbAround(w.city, r, o.a.x, o.a.z, 10f, 70f, items[i])) items[i].set(o.a.x + (i - 1) * 12f, 0, o.a.z + 8f);
                    items[i].y = w.groundHeight(items[i].x, items[i].z, 0);
                }
                nextItem();
                break;
            }
            case MissionGen.SCHULDNER:
                objA = "Finde " + o.item + " bei " + o.aName; objB = "Bring das Geld zu " + o.bName;
                setTarget(o.a, 30f); targetPillar = false; objective = objA;
                targetColor.set(1f, 0.4f, 0.3f, 1);
                break;
            default:
                objA = "Geh zu " + o.aName; objB = "Öffne die KAMERA-App und mach ein Foto";
                setTarget(o.a, 14f); objective = objA;
                targetColor.set(0.5f, 0.8f, 1f, 1);
                shots0 = CameraApp.shots;
        }
    }

    private void nextItem() {
        int best = -1; float bd = 1e18f;
        extra.clear();
        for (int i = 0; i < 3; i++) {
            if (got[i]) continue;
            float d = playerDist(items[i]);
            if (d < bd) { bd = d; best = i; }
        }
        if (best < 0) { succeed(); return; }
        for (int i = 0; i < 3; i++) if (!got[i] && i != best) extra.add(items[i]);
        setTarget(items[best], 2.5f);
        targetPillar = true;
        progress = gotN / 3f;
        objective = o.item + " einsammeln " + gotN + "/3";
    }

    private void crashCheck(float dt) {
        Vehicle v = w.player.vehicle;
        if (v == null) { prevSpeed = 0; return; }
        float s = Math.abs(v.speed);
        if (prevSpeed > 10f && prevSpeed - s > 9f) {
            if (o.template == MissionGen.LIEFERUNG && o.fragile && stage == 1) fail(o.item + " ist kaputt!");
            else if (o.template == MissionGen.FAHRGAST && o.careful && stage == 1) fail("Der Fahrgast ist erschrocken ausgestiegen.");
        }
        prevSpeed = s;
    }

    private void spawnAt(float x, float z) {
        spawned = true;
        Activities act = Activities.get(w);
        if (o.template == MissionGen.AUTO) {
            car = spawnCar(x, z, o.yaw, new Color(0.15f + (o.seed & 7) * 0.1f, 0.3f, 0.7f - (o.seed & 3) * 0.12f, 1));
            if (o.count > 0 && act != null) {
                Array<ch.blockcity.activities.Gangster> g = act.gangs.spawnWar(w, o.gang, x, z, o.count);
                for (int i = 0; i < g.size; i++) guards.add(g.get(i));
            }
        } else if (o.template == MissionGen.SCHULDNER && act != null) {
            Array<ch.blockcity.activities.Gangster> g = act.gangs.spawnWar(w, o.gang, x, z, 1);
            if (g.size > 0) { debtor = g.get(0); g.get(0).armed = false; }
        }
    }

    @Override public void update(float dt) {
        float pd = playerDist(o.a);
        switch (o.template) {
            case MissionGen.LIEFERUNG:
                if (stage == 0 && teamDist(o.a.x, o.a.z) <= 5f) {
                    stage = 1; setTarget(o.b, 6f); objective = objB; w.toast(o.item + " aufgeladen", 2f); targetColor.set(0.3f, 1f, 0.4f, 1);
                    prevSpeed = 0;
                } else if (stage == 1) { crashCheck(dt); if (teamDist(o.b.x, o.b.z) <= 6f) succeed(); }
                break;
            case MissionGen.FAHRGAST:
                if (stage == 0) {
                    Vehicle v = w.player.vehicle;
                    if (!inCar()) objective = objA;
                    if (inCar() && pd <= 8f && Math.abs(v.speed) < 7f) {
                        stage = 1; setTarget(o.b, 9f); objective = objB; w.toast("Fahrgast eingestiegen", 2f);
                        targetColor.set(0.3f, 1f, 0.4f, 1); prevSpeed = 0;
                    }
                } else {
                    crashCheck(dt);
                    if (!inCar()) { outTimer += dt; if (outTimer > 8f) fail("Du hast den Fahrgast sitzen lassen."); } else outTimer = 0;
                    if (inCar() && playerDist(o.b) <= 9f) succeed();
                }
                break;
            case MissionGen.AUTO:
                if (!spawned && pd < 150f) spawnAt(o.a.x, o.a.z);
                if (stage == 0) {
                    if (car != null && (car.dead || car.removed)) fail("Das Auto ist zerstört.");
                    else if (car != null && w.player.vehicle == car) { stage = 1; setTarget(o.b, 10f); objective = objB; targetColor.set(0.3f, 1f, 0.4f, 1); }
                    else if (spawned) {
                        int alive = 0; for (int i = 0; i < guards.size; i++) if (!guards.get(i).dead && !guards.get(i).removed) alive++;
                        objective = alive > 0 ? objC + " (" + alive + ")" : "Steig ins Auto";
                        if (car != null) setTarget(car.pos.x, car.pos.z, 6f);
                    }
                } else {
                    if (car == null || car.dead || car.health <= 0f) fail("Das Auto ist zerstört.");
                    else if (w.player.vehicle != car) { objective = "Steig wieder ins Auto"; setTarget(car.pos.x, car.pos.z, 6f); }
                    else { objective = objB; setTarget(o.b, 10f); if (playerDist(o.b) <= 10f) succeed(); }
                }
                break;
            case MissionGen.SAMMELN:
                for (int i = 0; i < 3; i++) if (!got[i] && teamDist(items[i].x, items[i].z) <= 2.6f) { got[i] = true; gotN++; w.toast(o.item + " " + gotN + "/3", 1.5f); nextItem(); break; }
                break;
            case MissionGen.SCHULDNER:
                if (!spawned && pd < 140f) spawnAt(o.a.x, o.a.z);
                if (stage == 0) {
                    if (debtor != null) {
                        if (debtor.removed && !debtor.dead) { fail("Der Schuldner ist entkommen."); break; }
                        if (pd < 60f) { setTarget(debtor.pos.x, debtor.pos.z, 3f); targetPillar = true; objective = "Hau " + o.item + " um"; }
                        if (debtor.dead || debtor.knockdownTimer > 0f || debtor.health < debtor.maxHealth * 0.6f) {
                            stage = 1; bag = true; bagPos.set(debtor.pos); setTarget(bagPos, 2.5f); objective = "Nimm den Geldsack";
                        }
                    }
                } else if (stage == 1) {
                    if (teamDist(bagPos.x, bagPos.z) <= 2.5f) { stage = 2; bag = false; setTarget(o.b, 7f); objective = objB; targetColor.set(0.3f, 1f, 0.4f, 1); w.toast("Geldsack eingesteckt", 2f); }
                } else if (teamDist(o.b.x, o.b.z) <= 7f) succeed();
                break;
            default:
                if (stage == 0 && pd <= 14f) { stage = 1; objective = objB; w.toast("Am Ziel. Jetzt Foto machen", 2.5f); }
                else if (stage == 1 && CameraApp.shots != shots0) { if (pd <= 25f) succeed(); else shots0 = CameraApp.shots; }
        }
    }

    @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
        switch (o.template) {
            case MissionGen.LIEFERUNG:
                if (stage == 0) mr.box(ctx, o.a.x, w.groundHeight(o.a.x, o.a.z, 0) + 0.4f, o.a.z, 0f, 0.8f, 0.8f, 0.8f, boxCol);
                break;
            case MissionGen.FAHRGAST:
                if (stage == 0) drawPerson(ctx, person);
                break;
            case MissionGen.SAMMELN:
                for (int i = 0; i < 3; i++) if (!got[i] && items[i] != null) mr.box(ctx, items[i].x, items[i].y + 0.35f, items[i].z, 0.6f * i, 0.5f, 0.5f, 0.5f, itemCol);
                break;
            case MissionGen.SCHULDNER:
                if (bag) mr.moneyBag(ctx, bagPos.x, bagPos.y, bagPos.z, 0f);
                break;
            default:
        }
    }

    @Override protected boolean keepVehicleAfter(Vehicle v) { return o.template == MissionGen.AUTO; }

    @Override public void cleanup() {
        // Wachen und Schuldner bleiben, loesen sich von selbst auf (Gangs entfernt sie in der Ferne)
        super.cleanup();
        guards.clear(); debtor = null; car = null;
        if (ended) return;
        ended = true;
        if (state == State.SUCCESS) { ch.blockcity.activities.MissionenApp.done++; }
        else if (state == State.FAILED) w.toast("Auftrag gescheitert: " + failReason, 4f, new Color(1f, 0.4f, 0.35f, 1));
        ch.blockcity.activities.MissionenApp.dirty = true;
    }
}
