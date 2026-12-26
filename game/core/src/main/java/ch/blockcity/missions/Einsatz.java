package ch.blockcity.missions;

import ch.blockcity.city.CityMap;
import ch.blockcity.city.RoadFollower;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.netz.Truppe;
import ch.blockcity.render.RenderContext;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Winter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Polizeistreife, Abschleppdienst, Strassendienst, Stadtrundfahrt und Stadtgärtnerei. Wer mithilft, macht alles schneller. */
public final class Einsatz extends Mission {
    private static final int RASER = 0, PARKER = 1, STREIT = 2;
    private final int beruf;
    private final int zahl;
    private Car wagen, auto;
    private RoadDriver flucht;
    private int nr, verdient, fall, letzter = -1;
    private float halt, uhr, spruch, tempo0;
    private boolean haengt;
    private final Vector3 v = new Vector3();
    /** Haufen oder Beete, die noch dran sind. */
    private final Array<Vector3> punkte = new Array<>();
    private int punkteAnfang;
    private final Array<Vector3> bluehen = new Array<>();
    private final Array<CityMap.PointOfInterest> tour = new Array<>();
    private static ModelInstance schnee, laub, schild, seil, durstig, blume, tropfen;

    public Einsatz(int beruf) {
        super(Berufe.ID[beruf], Berufe.NAME[beruf]);
        this.beruf = beruf; isJob = true;
        zahl = switch (beruf) { case Berufe.STREIFE, Berufe.STADTRUNDFAHRT -> 5; case Berufe.ABSCHLEPP -> 4; case Berufe.STRASSE -> 3; default -> 10; };
        giver = switch (beruf) { case Berufe.STREIFE -> "Polizeiposten"; case Berufe.ABSCHLEPP -> "Garage Schrauber"; case Berufe.STRASSE -> "Werkhof"; case Berufe.STADTRUNDFAHRT -> "Tourismusbüro"; default -> "Stadtgärtnerei"; };
        intro = Berufe.TEXT[beruf];
    }
    private String wagenArt() { return switch (beruf) { case Berufe.STREIFE -> "police"; case Berufe.ABSCHLEPP -> "pickup"; case Berufe.STRASSE -> "truck"; case Berufe.STADTRUNDFAHRT -> "bus"; default -> null; }; }

    /** Stellt einen Dienstwagen in die Nähe auf die rechte Spur, aber nie in ein anderes Auto oder auf mich. */
    public static Car dienstwagen(Mission m, String art, Color farbe) {
        var w = m.w; Vector3 ich = w.player.pos, p = new Vector3(); float yaw = 0; boolean frei = false; ch.blockcity.city.RoadNetwork.Hit h = new ch.blockcity.city.RoadNetwork.Hit();
        for (int i = 0; i < 25 && !frei && w.city.roads != null; i++) { // zuerst gleich hier, dann in Ringen darum herum
            float r = (i + 7) / 8 * 14f, a = i * com.badlogic.gdx.math.MathUtils.PI / 4; if (!w.city.roads.nearestEdgePoint(ich.x + com.badlogic.gdx.math.MathUtils.cos(a) * r, ich.z + com.badlogic.gdx.math.MathUtils.sin(a) * r, 120, h)) continue;
            p.set(h.x - h.tz * 1.6f, 0, h.z + h.tx * 1.6f); p.y = w.city.boden(p.x, p.z); yaw = com.badlogic.gdx.math.MathUtils.atan2(h.tx, h.tz); frei = Places.dist2d(ich, p.x, p.z) > 6;
            for (var v : w.vehicles) if (v != w.player.vehicle && Places.dist2d(v.pos, p.x, p.z) < 9) frei = false; if (w.player.vehicle != null && Places.dist2d(w.player.vehicle.pos, p.x, p.z) < 10) frei = false;
        }
        if (!frei) { Places.nearestRoad(w.city, ich.x, ich.z, p); yaw = Places.roadYaw(w.city, p.x, p.z); }
        Car c = VehicleSpawner.spawnCar(w, art, p.x, p.z, yaw, farbe);
        c.dienst = true; m.ownVehicles.add(c);
        return c;
    }

    @Override protected void onStart() {
        nr = verdient = 0; wagen = null; auto = null; flucht = null; haengt = false; timer = -1;
        String art = wagenArt();
        if (art == null) { beete(); return; }
        if (VehicleSpawner.isType(w.player.vehicle, art) && beruf != Berufe.STREIFE) wagen = (Car) w.player.vehicle;
        else wagen = dienstwagen(this, art, beruf == Berufe.STRASSE || beruf == Berufe.ABSCHLEPP ? new Color(.95f, .5f, .1f, 1) : null);
        if (beruf == Berufe.STADTRUNDFAHRT) tour();
        if (w.player.vehicle == wagen) naechstes(); else { stage = 0; setTarget(wagen.pos, 5); objective = "Steig in den Dienstwagen ein"; }
    }

    private float schnelligkeit(float x, float z) {
        return Truppe.helferZahl() > 0 && Truppe.helferDistanz(w, x, z, 99) < 25 ? 2 : 1;
    }
    private void geschafft(int grund, String text) {
        int l = Berufe.lohn(beruf, grund);
        verdient += l; nr++; info = null; halt = 0;
        lohn(l, text);
        Berufe.punkt(w, beruf);
    }
    private void feierabend(int bonus) {
        int l = Berufe.lohn(beruf, bonus); verdient += l; lohn(l, "Feierabend");
        clearTarget(); extra.clear(); successText = "Schicht fertig, " + verdient + " CHF verdient."; succeed();
    }

    private void naechstes() {
        stage = 1; halt = 0; info = null; progress = nr / (float) zahl; extra.clear(); ownPeople.clear();
        Vector3 p = w.player.pos;
        targetPillar = true; targetColor.set(.3f, .8f, 1, 1);
        switch (beruf) {
            case Berufe.STREIFE -> {
                do fall = w.rnd.nextInt(3); while (fall == letzter);
                letzter = fall;
                if (!Places.randomRoadAround(w.city, w.rnd, p.x, p.z, 90, 230, v)) Places.nearestRoad(w.city, p.x + 120, p.z, v);
                if (fall == RASER) {
                    auto = spawnCar(v.x, v.z, Places.roadYaw(w.city, v.x, v.z), new Color(.85f, .12f, .3f, 1));
                    auto.dienst = true;
                    RoadDriver.makeDriver(w, auto);
                    flucht = new RoadDriver(auto); flucht.cruise = 14 + Math.min(6, Berufe.stufe(beruf) * 1.5f);
                    tempo0 = auto.health;
                    setTarget(auto.pos, 12); targetColor.set(1, .3f, .2f, 1);
                    objective = "Raser! Häng dich an sein Heck, bis er anhält";
                } else {
                    if (!Places.randomCurbAround(w.city, w.rnd, p.x, p.z, 80, 230, v)) v.set(p.x + 90, 0, p.z);
                    if (fall == PARKER) { auto = spawnCar(v.x, v.z, Places.roadYaw(w.city, v.x, v.z), null); auto.dienst = true; objective = "Falschparker auf dem Trottoir: Stell ihm eine Busse aus"; }
                    else {
                        for (int i = 0; i < 2; i++) { Character c = makePerson(v.x + i * 1.3f, v.z, i == 0 ? new Color(.8f, .3f, .3f, 1) : new Color(.3f, .4f, .8f, 1), new Color(.2f, .2f, .3f, 1)); c.yaw = i == 0 ? MathUtils.HALF_PI : -MathUtils.HALF_PI; }
                        objective = "Streit auf der Strasse: Geh dazwischen";
                    }
                    setTarget(v, 11);
                }
            }
            case Berufe.ABSCHLEPP -> {
                haengt = false;
                if (!Places.randomRoadAround(w.city, w.rnd, p.x, p.z, 90, 260, v)) Places.nearestRoad(w.city, p.x + 120, p.z, v);
                float yaw = Places.roadYaw(w.city, v.x, v.z);
                v.x -= MathUtils.cos(yaw) * 2.2f; v.z += MathUtils.sin(yaw) * 2.2f;
                auto = VehicleSpawner.spawnCar(w, new String[]{"sedan", "compact", "wagon", "suv", "van"}[w.rnd.nextInt(5)], v.x, v.z, yaw, null);
                ownVehicles.add(auto); auto.dienst = true; auto.health = auto.maxHealth * .42f;
                setTarget(auto.pos, 9); targetColor.set(1, .7f, .2f, 1);
                objective = "Panne " + (nr + 1) + " von " + zahl + ": Fahr davor und halt an";
            }
            case Berufe.STRASSE -> { strecke(); objective = (Winter.an() ? "Schnee räumen" : "Laub wegräumen") + ", Strasse " + (nr + 1) + " von " + zahl; }
            case Berufe.STADTRUNDFAHRT -> {
                CityMap.PointOfInterest o = tour.get(nr);
                Places.nearestRoad(w.city, o.pos.x, o.pos.z, v);
                setTarget(v, 16); objective = "Fahr die Gäste zu: " + o.name;
            }
            default -> { }
        }
    }

    // ---------------------------------------------------------------- Vorbereitung

    private void tour() {
        tour.clear();
        Vector3 p = new Vector3(w.player.pos);
        String[] arten = {"museum", "park", "landmark", "casino", "rocket", "minigolf", "stunt", "airport", "ski", "food"};
        while (tour.size < zahl) {
            CityMap.PointOfInterest best = null; float bd = Float.MAX_VALUE;
            for (CityMap.PointOfInterest o : w.city.pois) {
                int a = java.util.Arrays.asList(arten).indexOf(o.type);
                if (a < 0 || tour.contains(o, true)) continue;
                float d = Places.dist2d(p, o.pos.x, o.pos.z);
                if (d < 90) continue;
                Places.nearestRoad(w.city, o.pos.x, o.pos.z, v);
                if (Places.dist2d(v, o.pos.x, o.pos.z) > 45) continue;
                for (CityMap.PointOfInterest t : tour) if (t.type.equals(o.type)) d += 260; // lieber abwechseln
                if (d < bd) { bd = d; best = o; }
            }
            if (best == null) break;
            tour.add(best); p.set(best.pos);
        }
        for (int i = 0; tour.size < zahl; i++) tour.add(w.city.pois.get(i)); // auf einer kleinen Insel fehlt vielleicht etwas
    }

    private void strecke() {
        punkte.clear();
        Vector3 p = w.player.pos;
        for (int versuch = 0; versuch < 20 && punkte.size < 10; versuch++) {
            punkte.clear();
            if (!Places.randomRoadAround(w.city, w.rnd, p.x, p.z, 50 + versuch * 5, 190 + versuch * 10, v)) continue;
            RoadFollower f = new RoadFollower();
            float yaw = Places.roadYaw(w.city, v.x, v.z);
            if (!f.attach(w.city.roads, v.x, v.z, MathUtils.sin(yaw), MathUtils.cos(yaw), 40)) continue;
            float x = v.x, z = v.z;
            for (int i = 0; i < 200 && punkte.size < 14; i++) {
                f.update(w.city.roads, x, z, w.rnd, false, 0, 0); f.target(w.city.roads, 3, ch.blockcity.city.RoadNetwork.LANE);
                float dx = f.tx - x, dz = f.tz - z, l = (float) Math.hypot(dx, dz); if (l < .01f) break;
                x += dx / l * Math.min(l, 2); z += dz / l * Math.min(l, 2);
                if (punkte.size == 0 || punkte.peek().dst(x, punkte.peek().y, z) > 8.5f) punkte.add(new Vector3(x, w.groundHeight(x, z, w.city.boden(x, z) + 1), z));
            }
        }
        if (punkte.size == 0) punkte.add(new Vector3(p.x + 20, p.y, p.z));
        punkteAnfang = punkte.size;
    }

    private void beete() {
        stage = 1; punkte.clear(); bluehen.clear(); bluehT.clear();
        CityMap.PointOfInterest park = null; float bd = Float.MAX_VALUE;
        for (CityMap.PointOfInterest o : w.city.pois) if (o.name.equals("Stadtpark")) { float d = Places.dist2d(w.player.pos, o.pos.x, o.pos.z); if (d < bd) { bd = d; park = o; } }
        if (park == null) { fail("Hier gibt es keinen Stadtpark."); return; }
        float x = park.pos.x, z = park.pos.z + 17; // der Eintrag liegt am Eingang
        float[][] orte = {{-6.5f, -13}, {6.5f, -13}, {-13, -9}, {14, -14}, {-14.5f, 3}, {4.5f, 4.5f}, {4.5f, 14}, {13, 14}, {-3, 15.5f}, {16, -3.5f}};
        for (float[] o : orte) punkte.add(new Vector3(x + o[0], w.groundHeight(x + o[0], z + o[1], 9), z + o[1]));
        punkteAnfang = punkte.size;
        naechsterPunkt(1.6f); targetPillar = false; targetColor.set(.4f, .7f, 1, 1);
        objective = "Giess die Beete im Stadtpark";
        if (bd > 60) { ch.blockcity.nav.Navigator g = ch.blockcity.nav.Navigator.get(w); if (g != null) w.toast("Der nächste Stadtpark ist " + Math.round(bd) + " m weg, folge der Route", 4); }
    }
    private void naechsterPunkt(float radius) {
        extra.clear();
        Vector3 best = null; float bd = Float.MAX_VALUE;
        for (Vector3 q : punkte) { float d = playerDist(q); if (d < bd) { bd = d; best = q; } }
        for (Vector3 q : punkte) if (q != best) extra.add(q);
        if (best != null) setTarget(best, radius);
        progress = 1 - punkte.size / (float) Math.max(1, punkteAnfang);
    }

    // ---------------------------------------------------------------- Ablauf

    @Override public void update(float dt) {
        uhr += dt; if (spruch > 0) spruch -= dt;
        if (beruf == Berufe.GAERTNER) { giessen(dt); return; }
        if (wagen == null || wagen.dead || wagen.removed) { fail("Der Dienstwagen ist kaputt."); return; }
        if (stage == 0) {
            if (w.player.vehicle == wagen) naechstes(); else if (playerDist(wagen.pos) > 160) fail("Du bist weggelaufen.");
            return;
        }
        if (w.player.vehicle != wagen) {
            if (beruf == Berufe.STREIFE && playerDist(wagen.pos) < 60 && w.player.vehicle == null) { /* aussteigen gehört bei der Polizei dazu */ }
            else { successText = nr + " geschafft, " + verdient + " CHF verdient."; if (nr > 0) succeed(); else fail("Du bist ausgestiegen."); return; }
        }
        switch (beruf) {
            case Berufe.STREIFE -> streife(dt);
            case Berufe.ABSCHLEPP -> abschleppen(dt);
            case Berufe.STRASSE -> raeumen();
            default -> rundfahrt(dt);
        }
    }

    private void streife(float dt) {
        if (w.player.vehicle == wagen) wagen.sirenOn = true;
        if (fall == RASER) {
            if (auto.dead || auto.exploded || auto.removed) { w.toast("So war das nicht gemeint. Dafür gibt es keinen Lohn", 3); nr++; fertigOderWeiter(320); return; }
            boolean steht = halt >= 1;
            flucht.update(w, dt, w.player.pos, steht ? 0 : 1);
            setTarget(auto.pos, 12);
            float d = Math.min(playerDist(auto.pos), Truppe.helferDistanz(w, auto.pos.x, auto.pos.z, 99));
            if (d < 13) halt = Math.min(1, halt + dt / 5 * schnelligkeit(auto.pos.x, auto.pos.z)); else halt = Math.max(0, halt - dt / 14);
            if (auto.health < tempo0 * .5f) halt = 1; // ausgebremst
            info = steht ? "ER HÄLT AN" : "DRANBLEIBEN  " + Math.round(halt * 100) + " %";
            if (steht) { auto.speed *= Math.max(0, 1 - 3 * dt); if (Math.abs(auto.speed) < .8f && d < 16) { auto.speed = 0; w.toast("Führerausweis weg. Gute Arbeit!", 3); auto.driver = null; geschafft(260, "Raser gestoppt"); fertigOderWeiter(320); } }
            return;
        }
        boolean nah = playerAtTarget() && playerSpeed() < 2.5f;
        if (fall == STREIT) for (Character c : ownPeople) c.moveWithVelocity(w, 0, 0, dt);
        if (!nah) { halt = 0; info = null; return; }
        halt += dt * schnelligkeit(target.x, target.z);
        info = fall == PARKER ? "BUSSE SCHREIBEN ..." : "RUHE BITTE ...";
        if (halt < 2.6f) return;
        w.toast(fall == PARKER ? "Das macht 120 Franken. Schönen Tag noch!" : "Beide geben sich die Hand", 3);
        geschafft(fall == PARKER ? 120 : 150, fall == PARKER ? "Busse" : "Streit geschlichtet");
        fertigOderWeiter(320);
    }
    private void fertigOderWeiter(int bonus) { auto = null; flucht = null; if (nr >= zahl) feierabend(bonus); else naechstes(); }

    private void abschleppen(float dt) {
        if (auto.removed || auto.exploded || auto.dead) { nr++; w.toast("Das Auto ist hin, da hilft auch die Werkstatt nicht mehr", 3); haengt = false; fertigOderWeiter(300); return; }
        if (!haengt) {
            if (playerDist(auto.pos) > 10 || playerSpeed() > 2.5f) { halt = 0; return; }
            halt += dt * schnelligkeit(auto.pos.x, auto.pos.z); info = "ANHÄNGEN ...";
            if (halt < 1.8f) return;
            haengt = true; auto.zug = wagen; halt = 0; info = null;
            CityMap.PointOfInterest g = werkstatt();
            if (g != null) Places.nearestRoad(w.city, g.pos.x, g.pos.z, v); else v.set(w.city.playerSpawn);
            setTarget(v, 15); objective = "Zieh das Auto in die Werkstatt";
            w.toast("Hängt! Nicht zu eng um die Kurve", 2.5f);
            return;
        }
        ziehen(dt);
        if (!playerAtTarget() || playerSpeed() > 2.5f) { halt = 0; return; }
        halt += dt * schnelligkeit(target.x, target.z); info = "ABHÄNGEN ...";
        if (halt < 1.4f) return;
        haengt = false; auto.zug = null; auto.speed = 0;
        geschafft(210, "Auto abgeliefert"); fertigOderWeiter(300);
    }
    private CityMap.PointOfInterest werkstatt() {
        CityMap.PointOfInterest best = null; float bd = Float.MAX_VALUE;
        for (CityMap.PointOfInterest o : w.city.pois) if (o.type.equals("tuning_shop") || o.type.equals("chop") || o.type.equals("respray") || o.type.equals("gas_station")) { float d = playerDist(o.pos); if (d > 80 && d < bd) { bd = d; best = o; } }
        return best;
    }
    /** Das Auto rollt an der Stange hinterher wie ein Anhänger. */
    private void ziehen(float dt) {
        float hx = wagen.pos.x - wagen.forwardX() * (wagen.length * .5f + .5f), hz = wagen.pos.z - wagen.forwardZ() * (wagen.length * .5f + .5f);
        float dx = hx - auto.pos.x, dz = hz - auto.pos.z, l = (float) Math.sqrt(dx * dx + dz * dz), stange = auto.length * .5f + .5f;
        if (l < .1f) return;
        auto.yaw = MathUtils.atan2(dx, dz);
        auto.pos.x = hx - dx / l * stange; auto.pos.z = hz - dz / l * stange;
        auto.pos.y = w.groundHeight(auto.pos.x, auto.pos.z, wagen.pos.y + 1);
        auto.speed = wagen.speed;
    }

    private void raeumen() {
        float bx = wagen.pos.x + wagen.forwardX() * wagen.length * .45f, bz = wagen.pos.z + wagen.forwardZ() * wagen.length * .45f;
        boolean weg = false;
        for (int i = punkte.size - 1; i >= 0; i--) {
            Vector3 q = punkte.get(i);
            if (Places.dist2d(q, bx, bz) < 3.6f || playerDist(q) < 3 || Truppe.helferDistanz(w, q.x, q.z, 99) < 3.6f) { punkte.removeIndex(i); weg = true; }
        }
        if (weg) ch.blockcity.audio.AudioSystem.play(w, "schwung", .5f);
        if (punkte.size > 0) { naechsterPunkt(3.4f); targetPillar = false; info = "NOCH " + punkte.size + " HAUFEN"; return; }
        geschafft(220, "Strasse geräumt");
        if (nr >= zahl) feierabend(240); else naechstes();
    }

    private void rundfahrt(float dt) {
        if (!playerAtTarget() || playerSpeed() > 2.5f) { halt = 0; info = null; return; }
        halt += dt * schnelligkeit(target.x, target.z); info = "ALLE MACHEN FOTOS";
        if (halt < 3) return;
        w.toast(new String[]{"\"Wunderschön, wie auf der Postkarte!\"", "\"Machen Sie ein Bild von uns allen?\"", "\"Gibt es hier auch Käse?\"", "\"Das glaubt uns daheim niemand!\"", "\"Fünf Sterne für den Chauffeur!\""}[nr % 5], 3);
        geschafft(140, tour.get(nr).name);
        if (nr >= zahl) feierabend(250); else naechstes();
    }

    private static final float GIESSZEIT = 1.9f;
    private float giessYaw; private Vector3 beet; private final com.badlogic.gdx.utils.FloatArray bluehT = new com.badlogic.gdx.utils.FloatArray();
    private void giessen(float dt) {
        if (w.player.vehicle != null) { halt = 0; info = playerDist(target) < 60 ? "STEIG AUS" : null; return; }
        Vector3 da = null;
        for (Vector3 q : punkte) if (playerDist(q) < 1.7f || Truppe.helferDistanz(w, q.x, q.z, 3) < 1.7f) { da = q; break; }
        if (da == null) { halt = 0; info = null; if (((int) (uhr * 4)) != (int) ((uhr - dt) * 4)) naechsterPunkt(1.6f); return; }
        // Hinschauen, Kanne neigen, giessen. Wer weiterläuft, unterbricht
        ch.blockcity.entity.Player p = w.player;
        if (playerDist(da) < 1.9f) {
            if (halt == 0) giessYaw = MathUtils.atan2(da.x - p.pos.x, da.z - p.pos.z);
            boolean steht = Math.abs(w.controls.moveX) + Math.abs(w.controls.moveY) < .25f;
            if (!steht && halt > 0) { halt = Math.max(0, halt - dt * 2); return; }
            p.yaw = Character.lerpAngle(p.yaw, MathUtils.atan2(da.x - p.pos.x, da.z - p.pos.z), Math.min(1, 9 * dt)); p.giesst = .15f; beet = da;
        }
        if (halt == 0) ch.blockcity.audio.AudioSystem.playAt("platsch", da, .35f, 1.7f);
        halt += dt; info = "GIESSEN " + Math.min(100, Math.round(halt / GIESSZEIT * 100)) + " %";
        if (halt < GIESSZEIT) return;
        punkte.removeValue(da, true); bluehen.add(da); bluehT.add(uhr); beet = null; halt = 0;
        geschafft(25, "Beet gegossen");
        if (punkte.size == 0) feierabend(200); else naechsterPunkt(1.6f);
    }

    @Override public void cleanup() { if (auto != null) auto.zug = null; super.cleanup(); }
    @Override protected boolean keepVehicleAfter(ch.blockcity.entity.Vehicle a) { return playerDist(a.pos) < 120; }

    // ---------------------------------------------------------------- Bild

    private static void bauen() {
        Bau b = new Bau();
        java.util.Random r = new java.util.Random(3);
        schnee = new ModelInstance(b.brocken(0xf4f8fc, 0, .25f, 0, 1.2f, r).brocken(0xe8f0f8, .8f, .2f, .5f, .8f, r).brocken(0xffffff, -.8f, .2f, .3f, .9f, r).modell(Bau.matt()));
        for (int i = 0; i < 34; i++) { float a = r.nextFloat() * 6.28f, d = r.nextFloat() * 1.5f; b.q(new int[]{0xc86a20, 0xd89a28, 0x9a4a1c, 0xb8842a}[r.nextInt(4)], MathUtils.sin(a) * d, .1f + (1.5f - d) * .3f * r.nextFloat(), MathUtils.cos(a) * d, .4f, .08f, .3f); }
        laub = new ModelInstance(b.modell(Bau.matt()));
        schild = new ModelInstance(b.farbe(0xf09020).viereck(-1.5f, .15f, .2f, 1.5f, .15f, .2f, 1.5f, 1.15f, -.1f, -1.5f, 1.15f, -.1f).viereck(-1.5f, 1.15f, -.1f, 1.5f, 1.15f, -.1f, 1.5f, .15f, .2f, -1.5f, .15f, .2f)
                .q(0xf0f0f0, -1.2f, .65f, .12f, .4f, .9f, .06f).q(0xd02020, 0, .65f, .12f, .4f, .9f, .06f).q(0xf0f0f0, 1.2f, .65f, .12f, .4f, .9f, .06f).q(0x404448, 0, .6f, -.4f, 1.2f, .25f, .7f).modell(Bau.matt()));
        seil = new ModelInstance(b.q(0x303438, 0, 0, 0, .1f, .1f, 1).modell(Bau.matt()));
        b.q(0x5a3a24, 0, .06f, 0, 1.7f, .12f, 1.7f);
        for (int i = 0; i < 9; i++) b.q(0x9a8a4a, -.55f + i % 3 * .55f, .25f, -.55f + i / 3 * .55f, .07f, .3f, .07f).q(0xa89850, -.45f + i % 3 * .55f, .36f, -.55f + i / 3 * .55f, .2f, .1f, .16f);
        durstig = new ModelInstance(b.modell(Bau.matt()));
        b.q(0x3a2618, 0, .06f, 0, 1.7f, .12f, 1.7f);
        for (int i = 0; i < 9; i++) { float x = -.55f + i % 3 * .55f, z = -.55f + i / 3 * .55f, h = .5f + r.nextFloat() * .2f; b.q(0x3f9a3a, x, h / 2, z, .07f, h, .07f).q(new int[]{0xf04868, 0xffd040, 0xb060e0, 0xff8a30, 0xffffff}[i % 5], x, h + .08f, z, .3f, .2f, .3f).q(0xfff0a0, x, h + .2f, z, .12f, .06f, .12f); }
        blume = new ModelInstance(b.modell(Bau.matt()));
        b.rohr(0x3a8a5a, 0, -.16f, 0, .15f, .14f, .13f, 10).rohr(0x2f7048, 0, .13f, 0, .14f, .16f, .14f, 10).q(0x2f7048, 0, .26f, -.02f, .04f, .04f, .26f).q(0x2f7048, 0, .2f, -.14f, .04f, .14f, .04f).q(0x2f7048, 0, .2f, .1f, .04f, .14f, .04f).q(0x2f7048, 0, .08f, -.21f, .04f, .04f, .14f).q(0x2f7048, 0, -.02f, -.27f, .04f, .22f, .04f);
        for (int i = 0; i < 5; i++) b.q(0x3a8a5a, 0, -.06f + i * .055f, .16f + i * .075f, .06f, .07f, .1f); b.q(0xc8a040, 0, .2f, .5f, .15f, .13f, .05f).q(0x8a6a20, 0, .2f, .53f, .1f, .09f, .02f); kanne = new ModelInstance(b.modell(Bau.matt()));
        erde = new ModelInstance(b.q(0x2c1c12, 0, .065f, 0, 1.66f, .12f, 1.66f).modell(Bau.matt())); int[] bf = {0xf04868, 0xffd040, 0xb060e0}; for (int i = 0; i < 3; i++) blatt[i] = new ModelInstance(b.q(bf[i], 0, 0, 0, .11f, .015f, .08f).modell(Bau.matt()));
        tropfen = new ModelInstance(b.q(0x80c8ff, 0, 0, 0, .07f, .14f, .07f).modell(Bau.matt()));
    }
    /** Blumen von 0 (nichts) bis 1 (offen). Zuerst wächst der Stiel, dann geht die Blüte auf. */
    private void wachse(RenderContext ctx, Vector3 q, float k) { if (k <= .02f) return; float b = .8f + .2f * Math.min(1.3f, k); blume.transform.setToTranslation(q.x, q.y + .1f - .1f * k, q.z).scale(b, Math.max(.05f, k), b); ctx.draw(blume, q, 1.5f); }
    private static ModelInstance kanne, erde; private static final ModelInstance[] blatt = new ModelInstance[3];

    @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
        if (schnee == null) bauen();
        for (Character c : ownPeople) drawPerson(ctx, c);
        if (beruf == Berufe.STRASSE) {
            ModelInstance h = Winter.an() ? schnee : laub;
            for (Vector3 q : punkte) { h.transform.setToTranslation(q).rotate(Vector3.Y, q.x * 37 % 360); ctx.draw(h, q, 2); }
            if (wagen != null) {
                float l = wagen.length * .5f + .35f;
                v.set(wagen.pos.x + wagen.forwardX() * l, wagen.pos.y, wagen.pos.z + wagen.forwardZ() * l);
                schild.transform.setToTranslation(v).rotateRad(Vector3.Y, wagen.yaw); ctx.draw(schild, v, 2);
            }
        } else if (beruf == Berufe.GAERTNER) {
            float nass = beet == null ? 0 : Math.min(1, halt / GIESSZEIT);
            for (Vector3 q : punkte) {
                boolean hier = q == beet && nass > 0;
                durstig.transform.setToTranslation(q); if (hier) durstig.transform.scale(1, 1 - .75f * nass, 1); ctx.draw(durstig, q, 1.5f);
                if (hier) { erde.transform.setToTranslation(q.x, q.y + .008f, q.z).scale(.15f + .85f * nass, 1, .15f + .85f * nass); ctx.draw(erde, q, 1.5f); wachse(ctx, q, nass * .45f); }
            }
            for (int i = 0; i < bluehen.size; i++) { // Beim Aufblühen kurz zu gross, dann ruhig, dazu ein Schweif aus Blütenblättern
                Vector3 q = bluehen.get(i); float s = Math.min(3, uhr - bluehT.get(i)), k = Math.min(1, s / .5f), feder = s < 1.6f ? MathUtils.sin(s * 13) * .16f * (float) Math.exp(-s * 3.2f) : 0;
                erde.transform.setToTranslation(q.x, q.y + .008f, q.z); ctx.draw(erde, q, 1.5f); wachse(ctx, q, .45f + .55f * k + feder);
                if (s < 1.5f) for (int n = 0; n < 14; n++) { float a = n * 2.4f, d = .25f + s * (.5f + n % 3 * .25f); v.set(q.x + MathUtils.sin(a + s) * d, q.y + .5f + s * (1.7f + n % 4 * .25f) - 1.25f * s * s, q.z + MathUtils.cos(a + s) * d); if (v.y < q.y + .05f) continue; blatt[n % 3].transform.setToTranslation(v).rotate(Vector3.Y, s * 300 + n * 40).rotate(Vector3.X, s * 220 + n * 60); ctx.draw(blatt[n % 3], v, .5f); }
            }
            if (nass > 0) {
                Vector3 p = w.player.pos; float s = MathUtils.sin(w.player.yaw), c = MathUtils.cos(w.player.yaw), neig = 46 * MathUtils.clamp(halt / .35f, 0, 1) * MathUtils.clamp((GIESSZEIT - halt) / .2f, 0, 1) + 3 * MathUtils.sin(uhr * 9), schwenk = MathUtils.sin(halt * 3.4f) * .16f;
                float hx = p.x + s * .56f + c * schwenk, hy = p.y + .98f, hz = p.z + c * .56f - s * schwenk;
                kanne.transform.setToTranslation(hx, hy, hz).rotateRad(Vector3.Y, w.player.yaw).rotate(Vector3.X, neig); ctx.draw(kanne, v.set(hx, hy, hz), 1);
                // Brause am Ende des Rohrs: dort beginnt der Strahl, nicht am Bauch
                float ny = MathUtils.sinDeg(neig), nc = MathUtils.cosDeg(neig), vor = .52f * nc + .2f * ny, hoch = .2f * nc - .52f * ny, bx = hx + s * vor, by = hy + hoch, bz = hz + c * vor;
                if (halt > .28f) for (int i = 0; i < 30; i++) {
                    float k = (uhr * 2.3f + i * .137f) % 1, a = i * 2.399f, d = (.12f + .5f * ((i * 37) % 10) / 10f), zx = beet.x + MathUtils.sin(a) * d, zz = beet.z + MathUtils.cos(a) * d;
                    v.set(MathUtils.lerp(bx, zx, k), by + .16f * k - (by + .16f - beet.y - .1f) * k * k, MathUtils.lerp(bz, zz, k));
                    tropfen.transform.setToTranslation(v).scale(.75f, .8f + k * .7f, .75f); ctx.draw(tropfen, v, .5f);
                    if (i % 3 == 0) { float e = (k + .35f) % 1; if (e < .4f) { v.set(zx + MathUtils.sin(a * 3) * e * .5f, beet.y + .14f + e * .7f - e * e * 1.9f, zz + MathUtils.cos(a * 3) * e * .5f); tropfen.transform.setToTranslation(v).scale(.5f, .35f, .5f); ctx.draw(tropfen, v, .5f); } } // Spritzer
                }
            }
        } else if (haengt && auto != null) {
            float ax = wagen.pos.x - wagen.forwardX() * wagen.length * .5f, az = wagen.pos.z - wagen.forwardZ() * wagen.length * .5f, bx = auto.pos.x + auto.forwardX() * auto.length * .5f, bz = auto.pos.z + auto.forwardZ() * auto.length * .5f;
            v.set((ax + bx) / 2, wagen.pos.y + .6f, (az + bz) / 2);
            seil.transform.setToTranslation(v).rotateRad(Vector3.Y, MathUtils.atan2(ax - bx, az - bz)).scale(1, 1, (float) Math.hypot(ax - bx, az - bz)); ctx.draw(seil, v, 2);
        }
    }
}
