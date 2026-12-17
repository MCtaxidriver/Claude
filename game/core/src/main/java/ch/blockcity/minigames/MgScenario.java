package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Car;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.Gdx;

/** Nur Desktop-Tests: BLOCKCITY_SCENARIO=mg_bb|mg_bowl|mg_zombie|mg_chop|mg_menu|mg_taxi. Laeuft als Overlay (auch bei pausierter Welt). */
final class MgScenario implements Hud.Overlay {
    final Minigames mg;
    final String name;
    float t;
    int step;
    boolean pressNext;
    float zt;

    static MgScenario create(Minigames mg) {
        try {
            if (Gdx.app == null || Gdx.app.getType() != com.badlogic.gdx.Application.ApplicationType.Desktop) return null;
            String s = System.getenv("BLOCKCITY_SCENARIO");
            if (s != null && s.startsWith("mg_")) return new MgScenario(mg, s);
        } catch (Throwable ignored) { }
        return null;
    }

    MgScenario(Minigames mg, String n) { this.mg = mg; this.name = n; System.out.println("[MG] scenario " + n); }

    private void tp(float x, float z) { GameWorld w = mg.w; w.player.pos.set(x, 0, z); w.camera.snapTo(w); }

    @Override
    public void draw(GameWorld w, Hud hud) {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        t += dt;
        if (mg.active != null) { mg.scripted = true; mg.mainPressed = mg.mainReleased = mg.altPressed = mg.exitPressed = false; mg.leftDown = mg.rightDown = false; }
        switch (name) {
            case "mg_bb": bb(w); break;
            case "mg_bowl": bowl(w); break;
            case "mg_zombie": zombie(w); break;
            case "mg_chop": chop(w); break;
            case "mg_race": race(w); break;
            case "mg_raceslow": race(w); break;
            case "mg_racefull": race(w); break;
            case "mg_pizza": if (step == 0 && t > 1.5f) { mg.pizza.start(); step = 1; } else if (step == 1 && mg.pizza.active && !mg.pizza.done && w.player.vehicle != null && t > 4f + mg.pizza.idx * 2f) { w.player.vehicle.pos.set(mg.pizza.tx, w.player.vehicle.pos.y, mg.pizza.tz); w.player.vehicle.speed = 2f; } break;
            case "mg_pizzat": if (step == 0 && t > 1.5f) { mg.pizza.start(); step = 1; } else if (step == 1 && t > 3f) { mg.pizza.left = 1f; step = 2; } break;
            case "mg_zwave": zwave(w); break;
            case "mg_rangeaim": if (step == 0 && t > 1.5f) { mg.range.start(); step = 1; } else if (step == 1) { mg.range.debugAimFire(); if (t > 9f) System.out.println("[RANGE] final hits=" + mg.range.hits + " shots=" + mg.range.shots + " score=" + mg.range.score); } break;
            case "mg_range": if (step == 0 && t > 1.5f) { mg.range.start(); step = 1; zt = t; } else if (step == 1 && t > zt + 3f && mg.range.active) { mg.range.autoHit(); zt = t; } if (step == 1 && mg.range.active && t > 12f && mg.range.left > 5f) mg.range.left = 0.5f; break;
            case "mg_taxij": if (step == 0 && t > 1.5f) { Car c = VehicleFactory.create(w, "taxi", w.player.pos.x + 3f, w.player.pos.z + 3f, 0f); w.player.enterVehicle(w, c); ch.blockcity.missions.MissionSystem.get(w).begin(ch.blockcity.missions.Jobs.taxi()); step = 1; zt = t; } else if (step == 1 && t > zt + 2f) { ch.blockcity.missions.Mission m = ch.blockcity.missions.MissionSystem.get(w).active; if (m != null && m.hasTarget && w.player.vehicle != null) { w.player.vehicle.speed = 0; w.player.vehicle.pos.set(m.target.x, w.player.vehicle.pos.y, m.target.z); w.player.pos.set(m.target.x, 0, m.target.z); zt = t; step = 2; } } break;
            case "mg_bowl0": if (step == 0 && t > 1.5f) { tp(mg.lanePos[0], mg.lanePos[1] - 1f); mg.startBowling(); step = 1; } break;
            case "mg_menu": if (step == 0 && t > 1.5f) { step = 1; mg.openMenu(); } break;
            case "mg_taxi": taxi(w); break;
            case "mg_gps": if (step == 0 && t > 1.5f) { tp(mg.courtPos[0] - 40f, mg.courtPos[1] - 10f); mg.setGps(2, null); step = 1; } break;
            case "mg_zend": if (step == 0 && t > 1.5f) { mg.startZombies(); step = 1; } else if (step == 1 && t > 3f) { mg.zombies.kills = 7; mg.zombies.end(true); step = 2; } break;
            case "mg_callt": if (step == 0 && t > 1.5f) { mg.callTaxi(); step = 1; System.out.println("[MG] gps=" + mg.gpsType + " veh=" + mg.gpsVehicle); } break;
            default: break;
        }
        if (((int) (t * 2)) % 2 == 0 && ((int) ((t - dt) * 2)) % 2 != 0) {
            System.out.println("[MG] t=" + (int) t + " money=" + w.money + " bb=" + mg.basketball.score + " bph=" + mg.basketball.phase + " m=" + mg.basketball.meter + " id=" + mg.basketball.ideal + " act=" + (mg.active != null) + " sc=" + mg.scripted + " md=" + mg.mainDown + " bowl=" + mg.bowling.score + " ph=" + mg.bowling.phase + " zw=" + mg.zombies.wave + " zk=" + mg.zombies.kills + " hp=" + w.player.health + " " + mg.zombies.debug());
        }
    }

    private void bb(GameWorld w) {
        if (step == 0 && t > 1.5f) { tp(mg.courtPos[0], mg.courtPos[1]); mg.startBasketball(); step = 1; return; }
        Basketball b = mg.basketball;
        if (step == 1 && mg.active == b) {
            if (b.phase == Basketball.RESULT) { System.out.println("[MG] BB result score=" + b.score + " baskets=" + b.baskets + " reward=" + b.reward); step = 2; return; }
            if (b.phase == Basketball.READY && t > 2.5f) { mg.mainDown = true; }
            else if (b.phase == Basketball.CHARGE) {
                mg.mainDown = true;
                if (Math.abs(b.meter - b.ideal) < 0.05f * (1 + (b.baskets % 3))) { mg.mainDown = false; mg.mainReleased = true; }
            } else mg.mainDown = false;
            if (b.phase == Basketball.READY && b.flightT == 0 && ((int) (t * 3) % 17 == 0)) mg.altPressed = true;
        }
        if (step == 2 && t > 4f) { mg.mainPressed = true; step = 3; }
    }

    private void bowl(GameWorld w) {
        if (step == 0 && t > 1.5f) { tp(mg.lanePos[0], mg.lanePos[1] - 1f); mg.startBowling(); step = 1; return; }
        Bowling b = mg.bowling;
        if (step == 1 && mg.active == b) {
            switch (b.phase) {
                case Bowling.AIM: mg.mainDown = true; break;
                case Bowling.POWER: if (Math.abs(b.meter - 0.85f) < 0.04f) { mg.mainDown = false; mg.mainReleased = true; } break;
                case Bowling.RESULT: System.out.println("[MG] BOWL result score=" + b.score + " reward=" + b.reward + " rolls=" + b.nRolls); step = 2; break;
                default: break;
            }
        }
    }

    private void zombie(GameWorld w) {
        if (step == 0 && t > 1.5f) { mg.startZombies(); step = 1; }
        if (step == 1 && t > 3f) {
            int k = 0;
            for (int i = 0; i < w.npcs.size; i++) if (w.npcs.get(i) instanceof Zombie) { ch.blockcity.entity.Character c = w.npcs.get(i); c.pos.set(w.player.pos.x + 4f + k * 1.3f, c.pos.y, w.player.pos.z + 5f - k * 1.5f); k++; }
            step = 2; zt = t;
        }
        if (step == 2 && t > zt + 5f) {
            // Autoshooter: auf naechsten Zombie schiessen -> Zombies in Nahe sterben lassen
            for (int i = 0; i < w.npcs.size; i++) {
                ch.blockcity.entity.Character c = w.npcs.get(i);
                if (c instanceof Zombie && !c.dead && c.pos.dst2(w.player.pos) < 6f * 6f && w.rnd.nextFloat() < 0.04f)
                    ch.blockcity.combat.CombatUtil.applyDamage(w, c, 200f, w.player);
            }
            w.player.health = Math.max(w.player.health, 40f);
        }
    }

    private void zwave(GameWorld w) {
        if (step == 0 && t > 1.5f) { mg.startZombies(); step = 1; }
        if (step == 1 && t > 3f) {
            for (int i = 0; i < w.npcs.size; i++) { ch.blockcity.entity.Character c = w.npcs.get(i); if (c instanceof Zombie && !c.dead) ch.blockcity.combat.CombatUtil.applyDamage(w, c, 500f, w.player); }
            if (mg.zombies.pkN > 0) { step = 2; zt = t; System.out.println("[MG] wave cleared, pickups=" + mg.zombies.pkN); }
        }
        if (step == 2 && t > zt + 1.5f) { w.player.health = 30f; w.player.pos.set(mg.zombies.pkx[0], 0, mg.zombies.pkz[0]); step = 3; }
        if (step == 3) System.out.println("[MG] hp=" + w.player.health + " pk=" + mg.zombies.pkN);
    }

    private void chop(GameWorld w) {
        if (step == 0 && t > 1.5f) {
            Car c = VehicleFactory.create(w, "sports", mg.chop.x, mg.chop.z + 9f, 0f);
            w.player.pos.set(mg.chop.x, 0, mg.chop.z + 9f);
            w.player.enterVehicle(w, c);
            w.camera.snapTo(w);
            step = 1;
        }
    }

    private void taxi(GameWorld w) {
        if (step == 0 && t > 1.5f) {
            Car c = VehicleFactory.create(w, "taxi", w.player.pos.x + 3f, w.player.pos.z + 3f, 0f);
            w.player.enterVehicle(w, c);
            step = 1;
        }
    }

    private void race(GameWorld w) {
        if (step == 0 && t > 1.5f) {
            Car c = VehicleFactory.create(w, "sports", w.player.pos.x + 3f, w.player.pos.z + 3f, 0f);
            w.player.enterVehicle(w, c);
            w.camera.snapTo(w);
            mg.race.start();
            step = 1;
        }
        if (step == 1 && mg.race.active && mg.race.phase == Race.RUN && w.player.vehicle != null && !"mg_raceslow".equals(name)) {
            if ("mg_racefull".equals(name)) {
                int lead = 0; boolean fin = false;
                for (int i = 0; i < Race.NR; i++) if (mg.race.rv[i] != null) { lead = Math.max(lead, mg.race.rv[i].cp); if (mg.race.rv[i].finishT >= 0) fin = true; }
                int cpn = mg.race.cp;
                if (cpn < Race.N && (cpn < Race.N - 1 ? (lead > cpn || t > 20f + cpn * 15f) : (fin || t > 110f))) w.player.vehicle.pos.set(mg.race.cx[cpn], w.player.vehicle.pos.y, mg.race.cz[cpn]);
                return;
            }
            // Test: zum naechsten Checkpoint teleportieren
            if (t > 6f + mg.race.cp * 0.8f && mg.race.cp < Race.N) { w.player.vehicle.pos.set(mg.race.cx[mg.race.cp], w.player.vehicle.pos.y, mg.race.cz[mg.race.cp]); }
        }
    }
}
