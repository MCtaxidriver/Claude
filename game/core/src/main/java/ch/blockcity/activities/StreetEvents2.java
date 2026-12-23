package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.RoadDriver;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.npc.Pedestrian;
import ch.blockcity.npc.PedestrianSystem;
import ch.blockcity.npc.PickupSystem;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Weitere Strassen-Ereignisse: Verfolgungsjagd, Bankräuber, Strassenmusiker, Unfall. Wird von StreetEvents gesteuert. */
final class StreetEvents2 {
    static final int NONE = 0, CHASE = 1, ROBBERS = 2, BUSKER = 3, CRASH = 4, DIEB = 5;
    private static final Color GOLD = new Color(1f, 0.85f, 0.2f, 1), RED = new Color(1f, 0.4f, 0.35f, 1), WHITEC = new Color(1, 1, 1, 1);
    private static final int NOTE = Boxes.rgba(1f, 0.9f, 0.3f);

    private final Activities act;
    int state = NONE;
    float time;
    private final Vector3 tmp = new Vector3(), tmp2 = new Vector3();
    private final StringBuilder sb = new StringBuilder(40);
    // Verfolgungsjagd
    private Car getaway, cop1, cop2;
    private RoadDriver gDrv, c1Drv, c2Drv;
    private float stillT;
    // Räuber
    private final Pedestrian[] rob = new Pedestrian[2];
    private final boolean[] robDone = new boolean[2];
    private final float[] robFire = new float[2];
    private Car robCar;
    private RoadDriver robDrv;
    private float fx, fz, escapeT;
    // Musiker / Unfall
    private Pedestrian npc;
    private Car crash1, crash2;
    private float helpT, ex, ez;
    private boolean helping;

    StreetEvents2(Activities a) { act = a; }

    boolean active() { return state != NONE; }

    private void end() {
        System.out.println("[EV] end state=" + state + " t=" + time + " money=" + dbgMoney);
        state = NONE; time = 0;
        if (getaway != null) { getaway.driver = null; if (getaway != vehOf()) getaway.removed = true; }
        for (Car c : new Car[] {cop1, cop2}) if (c != null) { c.driver = null; if (c != vehOf()) c.removed = true; }
        getaway = cop1 = cop2 = null;
        for (int i = 0; i < 2; i++) { if (rob[i] != null && !rob[i].dead) rob[i].removed = true; rob[i] = null; }
        if (robCar != null) { robCar.driver = null; if (robCar != vehOf()) robCar.removed = true; robCar = null; }
        if (npc != null) { if (!npc.dead) npc.removed = true; npc = null; }
        crash1 = crash2 = null;
        helping = false; helpT = 0;
    }

    private Object vehOf() { return act == null ? null : curVeh; }
    private Object curVeh;

    /** @return true, wenn gestartet. */
    boolean start(GameWorld w, int kind) {
        Player p = w.player;
        time = 0; helping = false; helpT = 0;
        switch (kind) {
            case CHASE: {
                if (!Places.randomRoadAround(w.city, w.rnd, p.pos.x, p.pos.z, 70, 110, tmp)) return false;
                float yaw = Places.roadYaw(w.city, tmp.x, tmp.z);
                getaway = VehicleFactory.create(w, "sports", tmp.x, tmp.z, yaw, new Color(0.55f, 0.08f, 0.08f, 1));
                getaway.displayName = "Fluchtwagen";
                RoadDriver.makeDriver(w, getaway);
                gDrv = new RoadDriver(getaway); gDrv.cruise = 19f;
                float fx = MathUtils.sin(yaw), fz = MathUtils.cos(yaw);
                cop1 = VehicleFactory.create(w, "police", tmp.x - fx * 16f, tmp.z - fz * 16f, yaw, null);
                cop2 = VehicleFactory.create(w, "police", tmp.x - fx * 30f, tmp.z - fz * 30f, yaw, null);
                cop1.sirenOn = cop2.sirenOn = true;
                RoadDriver.makeDriver(w, cop1); RoadDriver.makeDriver(w, cop2);
                c1Drv = new RoadDriver(cop1); c1Drv.cruise = 21f;  c1Drv.chase = getaway.pos;
                c2Drv = new RoadDriver(cop2); c2Drv.cruise = 20f;  c2Drv.chase = getaway.pos;
                stillT = 0;
                state = CHASE;
                w.toast("VERFOLGUNGSJAGD! Stoppe den Fluchtwagen: +150 CHF", 5f, GOLD);
                return true;
            }
            case ROBBERS: {
                ch.blockcity.city.CityMap.PointOfInterest bank = w.city.nearestPoi("bank", p.pos);
                if (bank == null || bank.pos.dst2(p.pos) > 160f * 160f) {
                    if (!Places.randomCurbAround(w.city, w.rnd, p.pos.x, p.pos.z, 35, 60, tmp)) return false;
                } else Places.nearestWalkable(w.city, bank.pos.x, bank.pos.z, tmp);
                if (!Places.randomCurbAround(w.city, w.rnd, tmp.x, tmp.z, 60, 100, tmp2)) return false;
                fx = tmp2.x; fz = tmp2.z;
                PedestrianSystem ps = w.system(PedestrianSystem.class);
                if (ps == null) return false;
                for (int i = 0; i < 2; i++) {
                    Pedestrian r = ps.spawnAt(w, tmp.x + i * 1.2f, tmp.z);
                    r.setScripted(true);
                    r.cash = 0;
                    r.setColors(new Color(0.1f, 0.1f, 0.12f, 1), new Color(0.12f, 0.12f, 0.14f, 1), null);
                    r.scriptMoveTo(fx, fz, 5.4f);
                    rob[i] = r; robDone[i] = false; robFire[i] = 1.5f + i * 0.7f;
                }
                robCar = VehicleFactory.create(w, "sedan", fx + 4f, fz, Places.roadYaw(w.city, fx, fz), new Color(0.1f, 0.1f, 0.1f, 1));
                robCar.displayName = "Fluchtauto";
                robDrv = null; escapeT = 0;
                state = ROBBERS;
                w.toast("BANKRAUB! Zwei Räuber fliehen mit der Beute: +800 CHF", 5f, GOLD);
                return true;
            }
            case BUSKER: {
                if (!Places.randomCurbAround(w.city, w.rnd, p.pos.x, p.pos.z, 25, 55, tmp)) return false;
                PedestrianSystem ps = w.system(PedestrianSystem.class);
                if (ps == null) return false;
                npc = ps.spawnAt(w, tmp.x, tmp.z);
                npc.setScripted(true);
                npc.accessory = 5;
                ex = tmp.x; ez = tmp.z;
                state = BUSKER;
                w.toast("Ein Strassenmusiker spielt in der Nähe. Gib ihm Trinkgeld!", 5f, GOLD);
                return true;
            }
            case DIEB: {
                if (!Places.randomCurbAround(w.city, w.rnd, p.pos.x, p.pos.z, 22, 45, tmp) || !Places.randomCurbAround(w.city, w.rnd, tmp.x, tmp.z, 130, 200, tmp2)) return false;
                PedestrianSystem ps = w.system(PedestrianSystem.class);
                if (ps == null) return false;
                npc = ps.spawnAt(w, tmp.x, tmp.z);
                npc.setScripted(true); npc.dogType = -1;
                Pedestrian r = ps.spawnAt(w, tmp.x + 1.4f, tmp.z);
                r.setScripted(true); r.cash = 0; r.dogType = -1; r.accessory = 3; // die gestohlene Tasche
                r.setColors(new Color(0.15f, 0.17f, 0.15f, 1), new Color(0.12f, 0.12f, 0.14f, 1), null);
                r.scriptMoveTo(tmp2.x, tmp2.z, 4.3f);
                rob[0] = r;
                state = DIEB;
                w.toast("\"Haltet den Dieb!\" Stell den Taschendieb: +120 CHF", 5f, GOLD);
                return true;
            }
            default: {
                if (!Places.randomRoadAround(w.city, w.rnd, p.pos.x, p.pos.z, 45, 90, tmp)) return false;
                float yaw = Places.roadYaw(w.city, tmp.x, tmp.z);
                crash1 = VehicleFactory.create(w, "sedan", tmp.x, tmp.z, yaw + 0.5f, new Color(0.2f, 0.4f, 0.8f, 1));
                crash2 = VehicleFactory.create(w, "compact", tmp.x + MathUtils.cos(yaw) * 4f, tmp.z - MathUtils.sin(yaw) * 4f, yaw + 1.9f, new Color(0.9f, 0.8f, 0.2f, 1));
                crash1.displayName = crash2.displayName = "Unfallauto";
                crash1.health = crash1.maxHealth * 0.18f; crash2.health = crash2.maxHealth * 0.18f;
                PedestrianSystem ps = w.system(PedestrianSystem.class);
                if (ps == null) return false;
                ex = tmp.x + MathUtils.sin(yaw) * 0.0f + MathUtils.cos(yaw) * 2f; ez = tmp.z - MathUtils.sin(yaw) * 2f + 3f;
                npc = ps.spawnAt(w, ex, ez);
                npc.setScripted(true);
                state = CRASH;
                w.toast("UNFALL! Jemand ist verletzt. Hilf ihm (+100 CHF).", 5f, RED);
                return true;
            }
        }
    }

    void update(GameWorld w, float dt) {
        if (state == NONE) return;
        time += dt;
        Player p = w.player;
        curVeh = p.vehicle;
        switch (state) {
            case CHASE: updateChase(w, dt); break;
            case ROBBERS: updateRobbers(w, dt); break;
            case BUSKER: updateBusker(w, dt); break;
            case DIEB: updateDieb(w); break;
            default: updateCrash(w, dt); break;
        }
    }

    private void updateChase(GameWorld w, float dt) {
        Player p = w.player;
        if (getaway == null || getaway.removed) { end(); return; }
        boolean won = p.vehicle == getaway || getaway.dead || getaway.exploded;
        float d = Places.dist2d(getaway.pos, p.pos.x, p.pos.z);
        if (!won && Math.abs(getaway.speed) < 2f && time > 5f) { stillT += dt; if (stillT > 1.5f && d < 25f) won = true; } else stillT = 0;
        if (won) {
            w.addMoney(150, null);
            w.toast("Fluchtwagen gestoppt! +150 CHF", 4f, GOLD);
            if (w.wantedLevel == 0) WantedSystem.clear(w);
            end(); return;
        }
        gDrv.update(w, dt, null, 1f);
        if (cop1 != null && !cop1.removed && !cop1.dead) c1Drv.update(w, dt, null, 1f);
        if (cop2 != null && !cop2.removed && !cop2.dead) c2Drv.update(w, dt, null, 1f);
        if (d > 320f || time > 110f) { w.toast("Der Fluchtwagen ist entkommen.", 3f); end(); return; }
        act.marker(getaway.pos.x, getaway.pos.z, 1f, 0.25f, 0.25f);
    }

    private void updateRobbers(GameWorld w, float dt) {
        Player p = w.player;
        int alive = 0, gone = 0;
        for (int i = 0; i < 2; i++) {
            Pedestrian r = rob[i];
            if (r == null) { gone++; continue; }
            if (r.dead) {
                if (!robDone[i]) {
                    robDone[i] = true;
                    PickupSystem.spawn(w, "cash", r.pos.x, r.pos.z, 400);
                    if (w.wantedLevel <= 1) WantedSystem.clear(w);
                    w.toast("Räuber ausgeschaltet, Beutesack liegt am Boden!", 3f, GOLD);
                }
                continue;
            }
            if (r.removed) { gone++; continue; }
            alive++;
            float d = Places.dist2d(r.pos, p.pos.x, p.pos.z);
            robFire[i] -= dt;
            if (robFire[i] <= 0f && d < 32f && !p.dead) {
                robFire[i] = 1.2f + w.rnd.nextFloat();
                CombatUtil.shootAt(w, r, p, 3.5f, 0.06f + d * 0.002f);
            }
            if (r.scriptDistance() < 2f) r.removed = true; // im Fluchtauto verschwunden
            act.marker(r.pos.x, r.pos.z, 1f, 0.3f, 0.3f);
        }
        if (alive == 0) {
            if (gone == 0) { w.toast("Beide Räuber erledigt!", 3f, GOLD); end(); return; }
            // mindestens einer geflohen: Auto fährt weg
            if (robCar != null && robDrv == null) { RoadDriver.makeDriver(w, robCar); robDrv = new RoadDriver(robCar); robDrv.cruise = 20f; w.toast("Die Räuber sind entkommen.", 3f); }
            if (robDrv != null) { robDrv.update(w, dt, null, 1f); escapeT += dt; }
            if (escapeT > 8f || (robCar != null && Places.dist2d(robCar.pos, p.pos.x, p.pos.z) > 150f)) end();
            return;
        }
        if (time > 90f) { w.toast("Die Räuber sind weg.", 3f); end(); }
    }

    private void updateBusker(GameWorld w, float dt) {
        Player p = w.player;
        if (npc == null || npc.removed || npc.dead) { end(); return; }
        npc.yaw = MathUtils.atan2(p.pos.x - npc.pos.x, p.pos.z - npc.pos.z) + MathUtils.sin(time * 7f) * 0.18f;
        float d = Places.dist2d(npc.pos, p.pos.x, p.pos.z);
        act.marker(npc.pos.x, npc.pos.z, 1f, 0.85f, 0.2f);
        if (d < 3.2f && p.vehicle == null && !p.dead) {
            p.claimAction("TRINKGELD");
            if (w.controls.actionPressed && w.spendMoney(10, null)) {
                float r = w.rnd.nextFloat();
                if (r < 0.5f) { p.health = Math.min(p.maxHealth, p.health + 25f); w.toast("\"Danke!\" Das Lied heilt dich ein bisschen.", 3f, GOLD); }
                else if (r < 0.8f) { w.addMoney(30, null); w.toast("\"Danke!\" Er schenkt dir 30 CHF zurück.", 3f, GOLD); }
                else w.toast("\"Danke!\" Schönes Lied.", 3f, GOLD);
            }
        }
        if (time > 150f || d > 160f) end();
    }

    private void updateDieb(GameWorld w) {
        Player p = w.player;
        Pedestrian r = rob[0];
        if (npc == null || npc.removed || r == null || r.removed) { end(); return; }
        npc.yaw = MathUtils.atan2(r.pos.x - npc.pos.x, r.pos.z - npc.pos.z);
        float d = Places.dist2d(r.pos, p.pos.x, p.pos.z);
        act.marker(r.pos.x, r.pos.z, 1f, 0.3f, 0.3f);
        if (r.dead || r.knockdownTimer > 0 || d < 1.9f && p.vehicle == null && !p.dead) {
            if (!r.dead && r.knockdownTimer <= 0) r.knockdownTimer = 3f;
            r.accessory = 0;
            w.addMoney(120, null);
            act.addRespect(5);
            if (w.wantedLevel <= 1) WantedSystem.clear(w); // wer einen Dieb stellt, bekommt keinen Ärger
            w.toast("Tasche zurück! Finderlohn +120 CHF", 4f, GOLD);
            rob[0] = null; // er rappelt sich auf und rennt davon
            if (!r.dead) r.setScripted(false);
            npc.setScripted(false); npc = null;
            end(); return;
        }
        if (r.scriptDistance() < 2f || time > 60f || d > 170f) { w.toast("Der Taschendieb ist entwischt.", 3f); end(); }
    }

    private void updateCrash(GameWorld w, float dt) {
        Player p = w.player;
        if (npc == null || npc.removed) { end(); return; }
        npc.knockdownTimer = 3f;
        float d = Places.dist2d(npc.pos, p.pos.x, p.pos.z);
        act.marker(npc.pos.x, npc.pos.z, 1f, 0.3f, 0.3f);
        boolean amb = p.vehicle != null && VehicleSpawner.isAmbulance(p.vehicle);
        if (amb && d < 12f) { reward(w); return; }
        if (d < 4f && p.vehicle == null && !p.dead) {
            p.claimAction("HELFEN");
            if (w.controls.actionPressed) helping = true;
            if (helping) { helpT += dt; if (helpT >= 5f) { reward(w); return; } }
        } else if (d > 6f) { helping = false; helpT = 0; }
        if (time > 150f || d > 200f) { w.toast("Der Verletzte wurde abgeholt.", 3f); end(); }
    }

    private void reward(GameWorld w) {
        w.addMoney(100, null);
        w.toast("Verletzten versorgt! +100 CHF", 4f, GOLD);
        end();
    }

    void render(GameWorld w, RenderContext ctx) {
        if (state == BUSKER && npc != null) {
            Boxes b = act.boxes;
            for (int i = 0; i < 2; i++) {
                float ph = time * 1.6f + i * 0.5f, f = ph - (int) ph;
                b.draw(ctx, w, NOTE, true, npc.pos.x + (i == 0 ? 0.6f : -0.6f), 2.0f + f * 1.2f, npc.pos.z, 0.18f, 0.18f, 0.18f, time * 90f);
            }
        }
    }

    void drawHud(GameWorld w, Hud hud) {
        if (state == CRASH && helping) {
            sb.setLength(0);
            sb.append("HELFEN  ").append((int) Math.max(0, 5f - helpT) + 1).append(" S");
            float tw = hud.textWidth(sb.toString(), 1f), th = hud.textHeight(1f), pad = 8 * hud.scale;
            hud.box(hud.W() / 2 - tw / 2 - pad, hud.H() - 70 * hud.scale - th - pad * 0.6f, tw + 2 * pad, th + 1.6f * pad, 0f, 0f, 0f, 0.6f);
            hud.drawText(sb.toString(), hud.W() / 2, hud.H() - 70 * hud.scale, 1f, WHITEC, 1);
        }
    }

    // ---- Debug-Szenario: Ereignis in den Blick holen und Erfolgspfad simulieren ----
    private float dbgT; private int dbgMoney;
    boolean dbgWin; private int dbgKind;
    void debugFocus(GameWorld w) {
        if (state == NONE) return;
        dbgKind = state;
        Player p = w.player;
        float fx2, fz2, yaw;
        if (state == CHASE && getaway != null) {
            yaw = getaway.yaw; fx2 = getaway.pos.x; fz2 = getaway.pos.z;
            float px = fx2 + MathUtils.sin(yaw) * 28f, pz = fz2 + MathUtils.cos(yaw) * 28f;
            p.pos.set(px, w.groundHeight(px, pz, 0), pz); p.yaw = yaw + MathUtils.PI;
        } else {
            Object o = state == ROBBERS ? rob[0] : state == CRASH ? (Object) crash1 : npc;
            if (state == ROBBERS) { fx2 = rob[0].pos.x; fz2 = rob[0].pos.z; }
            else if (state == CRASH) { fx2 = crash1.pos.x; fz2 = crash1.pos.z; }
            else { fx2 = npc.pos.x; fz2 = npc.pos.z; }
            float dx = p.pos.x - fx2, dz = p.pos.z - fz2, l = Math.max(0.1f, (float) Math.sqrt(dx * dx + dz * dz));
            Places.nearestWalkable(w.city, fx2 + dx / l * 12f, fz2 + dz / l * 12f, tmp);
            p.pos.set(tmp.x, w.groundHeight(tmp.x, tmp.z, 0), tmp.z);
            p.yaw = MathUtils.atan2(fx2 - p.pos.x, fz2 - p.pos.z);
        }
        w.camera.snapTo(w);
        System.out.println("[EV] focus kind=" + state + " ev=(" + fx2 + "," + fz2 + ") player=" + p.pos);
    }

    void debugTick(GameWorld w, float dt) {
        dbgT += dt; dbgMoney = w.money;
        Player p = w.player;
        if (dbgT > 14.9f && dbgT - dt <= 14.9f) System.out.println("[EV] t=15 state=" + state + " money=" + w.money + " wanted=" + w.wantedLevel);
        if (!dbgWin) return;
        if (state == NONE) {
            if (dbgKind == ROBBERS && dbgT > 8f) for (ch.blockcity.npc.PickupSystem.Pickup pk : w.system(PickupSystem.class).all()) if (pk.active && "cash".equals(pk.type) && pk.amount == 400) { p.pos.set(pk.pos.x, p.pos.y, pk.pos.z); break; }
            return;
        }
        if (dbgT >= 7f && dbgT - dt < 7f) System.out.println("[EV] win-step state=" + state + " money=" + w.money);
        if (dbgT < 7f) return;
        switch (state) {
            case CHASE: if (getaway != null) getaway.dead = true; break;
            case ROBBERS:
                for (int i = 0; i < 2; i++) if (rob[i] != null && !rob[i].dead) { rob[i].health = 0; rob[i].dead = true; }
                if (dbgT > 9f && rob[0] != null) { p.pos.set(rob[0].pos.x, rob[0].pos.y, rob[0].pos.z); }
                break;
            case DIEB: { // so schnell hinterher, wie ich im Spiel rennen kann
                float hx = rob[0].pos.x - p.pos.x, hz = rob[0].pos.z - p.pos.z, hl = Math.max(0.1f, (float) Math.sqrt(hx * hx + hz * hz));
                p.pos.add(hx / hl * 6.5f * dt, 0, hz / hl * 6.5f * dt);
                break;
            }
            case BUSKER: if (npc != null) { p.pos.set(npc.pos.x + 1.5f, npc.pos.y, npc.pos.z); w.controls.actionPressed = dbgT > 7.3f && dbgT < 7.4f; } break;
            default: if (npc != null) { p.pos.set(npc.pos.x + 1.5f, npc.pos.y, npc.pos.z); w.controls.actionPressed = dbgT > 7.3f && dbgT < 7.5f; } break;
        }
    }
}
