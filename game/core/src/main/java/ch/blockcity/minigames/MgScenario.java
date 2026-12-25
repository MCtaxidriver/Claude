package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;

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

    private float st, letzt;
    /** Autopilot für die Freizeitspiele: BLOCKCITY_SPIEL=billard|darts|boxen|golf|angeln, BLOCKCITY_STUFE=Gegner oder Bahn. */
    private void spiel(GameWorld w, float dt) {
        String n = System.getenv("BLOCKCITY_SPIEL"), stufe = System.getenv("BLOCKCITY_STUFE");
        if (stufe != null && stufe.isEmpty()) stufe = null;
        Freizeit f = mg.freizeit;
        mg.mainDown = mg.altDown = false; st += dt;
        if (n.equals("ski")) {
            Ski k = f.ski;
            if (step == 0 && t > 1.5f) { step = 1; tp(f.skiX, f.skiZ - 6); if (System.getenv("BLOCKCITY_NUR_ORT") != null) { step = 9; return; } mg.startGame(k); }
            if (mg.active == null) return;
            float ziel = k.linie(k.s + 11), soll = MathUtils.atan2(ziel - k.x, 11);
            if (k.phase == Ski.FAHRT) { boolean gerade = Math.abs(soll - k.winkel) < .1f; mg.leftDown = gerade || soll > k.winkel; mg.rightDown = gerade || soll < k.winkel; }
            if (t - letzt > 5) { letzt = t; System.out.println("[SPIEL] ski phase=" + k.phase + " s=" + k.s + " v=" + k.v + " tor=" + k.getroffen + "/" + k.tor + " zeit=" + k.zeit + " chf=" + w.money); }
            return;
        }
        if (step == 0 && t > 1.5f) {
            step = 1;
            if (n.equals("golf") || n.equals("angeln")) {
                float[] o = n.equals("golf") ? f.golf[0] : f.ufer[stufe == null ? 0 : Integer.parseInt(stufe)];
                tp(o[0], o[1]); System.out.println("[SPIEL] Ort " + CityMap.cellOf(o[0]) + "," + CityMap.cellOf(o[1])); w.controls.actionPressed = true; if (System.getenv("BLOCKCITY_NUR_ORT") != null) step = 9; return;
            }
            if (n.equals("boxen") && stufe != null) Freizeit.boxStufe = Integer.parseInt(stufe);
            f.starte(n.equals("billard") ? 0 : n.equals("darts") ? 1 : 2);
        }
        if (step == 1 && (n.equals("golf") || n.equals("angeln")) && mg.active == null) { w.controls.actionPressed = true; f.update(0); w.controls.actionPressed = false; }
        if (mg.active == null) return;
        if (step == 1) { step = 2; if (n.equals("golf") && stufe != null) f.minigolf.bahn = Integer.parseInt(stufe); }
        if (t - letzt > 2) { letzt = t; System.out.println("[SPIEL] " + zustand(f, n) + " chf=" + w.money); }
        switch (n) {
            case "billard" -> { Billard b = f.billard; if (b.phase == Billard.ZIEL) { if (st > 1) { mg.mainPressed = mg.mainDown = true; st = 0; } } else if (b.phase == Billard.KRAFT) { mg.mainDown = b.kraft < .5f; st = 0; } else st = 0; }
            case "darts" -> { Darts d = f.darts; if (d.phase == Darts.ZIEL) { int p = d.punkteIch; int i = 0; float r = .145f; if (p < 60) { int z = p <= 20 ? p : p <= 40 && p % 2 == 0 ? p / 2 : Math.min(20, p - 1); while (Darts.ZAHLEN[i] != z) i++; r = p <= 20 || p > 40 || p % 2 == 1 ? .19f : .232f; }
                d.zx = (float) Math.sin(i * Math.PI / 10) * r; d.zy = (float) Math.cos(i * Math.PI / 10) * r; if (d.ruhe > 1.4f) mg.mainPressed = true; } }
            case "boxen" -> { Boxen b = f.boxen; if (b.zustand == Boxen.AUSHOLEN && b.zt < .2f && !b.finte) { if (b.seite > 0) mg.rightDown = true; else mg.leftDown = true; } if (b.zustand == Boxen.OFFEN && b.schlagT <= 0) mg.mainPressed = true; }
            case "golf" -> { Minigolf g = f.minigolf; if (g.phase == Minigolf.ZIEL) { if (st > .6f) { g.winkel += (w.rnd.nextFloat() - .5f) * (g.bahn == 0 || g.bahn == 1 ? .5f : .12f); mg.mainPressed = mg.mainDown = true; st = 0; } } else if (g.phase == Minigolf.KRAFT) { float d = Vector2dist(g); mg.mainDown = g.kraft < Math.min(.85f, .05f + d * .075f + (g.bahn == 3 && g.z < 4 ? .15f : 0)); st = 0; } else st = 0; }
            default -> { Angeln a = f.angeln; switch (a.phase) { case Angeln.BEREIT -> { if (st > .6f) { mg.mainPressed = mg.mainDown = true; st = 0; } } case Angeln.KRAFT -> { mg.mainDown = a.kraft < .7f; st = 0; } case Angeln.BISS -> { mg.mainPressed = st > .3f; mg.mainDown = true; } case Angeln.DRILL -> { mg.mainDown = a.spannung < .6f && a.ruck < .3f || a.spannung < .2f; st = 0; } case Angeln.FANG -> { if (st > 3) { mg.mainPressed = mg.mainDown = true; st = 0; } } default -> st = 0; } }
        }
    }
    private static float Vector2dist(Minigolf g) { return (float) Math.hypot(g.x - Minigolf.ZIELE[g.bahn][0], g.z - Minigolf.ZIELE[g.bahn][1]); }
    private static String zustand(Freizeit f, String n) {
        return switch (n) {
            case "billard" -> "phase=" + f.billard.phase + " ich=" + f.billard.ich + " rot=" + f.billard.rest(true) + " blau=" + f.billard.rest(false) + " weiss=" + f.billard.x[0] + "," + f.billard.z[0];
            case "darts" -> "phase=" + f.darts.phase + " " + f.darts.punkteIch + ":" + f.darts.punkteEr + " runde=" + f.darts.runde;
            case "boxen" -> "zustand=" + f.boxen.zustand + " ich=" + f.boxen.ich + " er=" + f.boxen.er + " fertig=" + f.boxen.fertig;
            case "golf" -> "bahn=" + f.minigolf.bahn + " phase=" + f.minigolf.phase + " schlaege=" + f.minigolf.schlaege + " x=" + f.minigolf.x + " z=" + f.minigolf.z + " " + java.util.Arrays.toString(f.minigolf.karte);
            default -> "phase=" + f.angeln.phase + " faenge=" + f.angeln.faenge + " art=" + f.angeln.art + " kg=" + f.angeln.kg + " spannung=" + f.angeln.spannung + " ab=" + f.angeln.ab;
        };
    }

    private void tp(float x, float z) { GameWorld w = mg.w; w.player.pos.set(x, 0, z); w.camera.snapTo(w); }

    @Override
    public void draw(GameWorld w, Hud hud) {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        t += dt;
        if (mg.active != null) { mg.scripted = true; mg.mainPressed = mg.mainReleased = mg.altPressed = mg.exitPressed = false; mg.leftDown = mg.rightDown = false; }
        switch (name) {
            case "mg_spiel": spiel(w, dt); break;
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
            Car c = VehicleFactory.create(w, "sports", mg.chop.x, mg.chop.z + 4f, 0f);
            w.player.pos.set(mg.chop.x, 0, mg.chop.z + 4f);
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
                for (int i = 0; i < mg.race.NR; i++) if (mg.race.rv[i] != null) { lead = Math.max(lead, mg.race.rv[i].cp); if (mg.race.rv[i].finishT >= 0) fin = true; }
                int cpn = mg.race.cp;
                if (cpn < mg.race.N && (cpn < mg.race.N - 1 ? (lead > cpn || t > 20f + cpn * 15f) : (fin || t > 110f))) w.player.vehicle.pos.set(mg.race.cx[cpn], w.player.vehicle.pos.y, mg.race.cz[cpn]);
                return;
            }
            // Test: zum naechsten Checkpoint teleportieren
            if (t > 6f + mg.race.cp * 0.8f && mg.race.cp < mg.race.N) { w.player.vehicle.pos.set(mg.race.cx[mg.race.cp], w.player.vehicle.pos.y, mg.race.cz[mg.race.cp]); }
        }
    }
}
