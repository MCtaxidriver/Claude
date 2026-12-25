package ch.blockcity.missions;

import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Missionstypen (Story und Nebenjobs). Alle Texte Deutsch (Schweizer Schreibweise). */
public final class StoryMissions {
    private StoryMissions() {}

    static void heat(ch.blockcity.GameWorld w, float amount) {
        WantedSystem.addHeat(w, amount);
    }

    // ------------------------------------------------------------------ Lieferung
    /** Abholen und ausliefern (mehrere Stationen). perDrop > 0: Job, sofortige Bezahlung pro Lieferung. */
    public static class Delivery extends Mission {
        final int stops, perDrop;
        final String item;
        final Color boxColor;
        int done;
        boolean carrying;
        final Vector3 pick = new Vector3(), drop = new Vector3();

        public Delivery(String id, String title, int stops, String item, int perDrop, Color boxColor) {
            super(id, title);
            this.stops = stops; this.item = item; this.perDrop = perDrop; this.boxColor = boxColor;
        }

        @Override protected void onStart() { done = 0; nextPickup(); }

        private void nextPickup() {
            Vector3 p = w.player.pos;
            if (!Places.randomCurbAround(w.city, w.rnd, p.x, p.z, 60, 180, pick)) pick.set(p.x + 20, 0, p.z);
            pick.y = w.groundHeight(pick.x, pick.z, 0);
            carrying = false;
            setTarget(pick, 3.5f);
            timer = -1;
            objective = "Hole " + item + " ab" + (stops > 1 ? " (" + (done + 1) + "/" + stops + ")" : "");
            progress = stops > 1 ? done / (float) stops : -1f;
        }

        @Override public void update(float dt) {
            if (!hasTarget) return;
            boolean da = teamDist(target.x, target.z) <= targetRadius; // auch wer mithilft, darf ein- und ausladen
            if (!carrying) {
                if (da) {
                    carrying = true;
                    if (!Places.randomCurbAround(w.city, w.rnd, pick.x, pick.z, 200, 460, drop)) drop.set(pick.x + 150, 0, pick.z);
                    setTarget(drop, 4.5f);
                    timer = playerDist(drop) / 7f + 35f;
                    objective = "Liefere " + item + " aus" + (stops > 1 ? " (" + (done + 1) + "/" + stops + ")" : "");
                    w.toast("Aufgeladen! Jetzt aber zackig.", 2f);
                }
            } else if (da) {
                done++;
                if (perDrop > 0) { int b = Berufe.von(id), l = perDrop + Math.max(0, (int) timer); lohn(b < 0 ? l : Berufe.lohn(b, l), "Lieferung"); Berufe.punkt(w, b); }
                if (done >= stops) { clearTarget(); timer = -1; succeed(); }
                else nextPickup();
            }
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            if (!carrying && hasTarget) mr.box(ctx, pick.x, pick.y, pick.z, elapsed, 1.3f, 1.3f, 1.3f, boxColor);
        }
    }

    // ------------------------------------------------------------------ Sammeln
    /** Sammelobjekte (Gartenzwerge, Geldsäcke) über die Karte verteilt. */
    public static class Collect extends Mission {
        final int count; final String item; final boolean gnomes; final float limit;
        final Array<Vector3> pts = new Array<>();
        boolean[] got;
        int collected;

        public Collect(String id, String title, int count, String item, boolean gnomes, float limit) {
            super(id, title);
            this.count = count; this.item = item; this.gnomes = gnomes; this.limit = limit;
        }

        @Override protected void onStart() {
            pts.clear(); got = new boolean[count]; collected = 0;
            Vector3 p = w.player.pos;
            int guard = 0;
            while (pts.size < count && guard++ < 400) {
                Vector3 v = new Vector3();
                if (!Places.randomCurbAround(w.city, w.rnd, p.x, p.z, 50, 650, v)) continue;
                boolean ok = true;
                for (Vector3 o : pts) if (o.dst2(v) < 60f * 60f) { ok = false; break; }
                if (ok) { v.y = w.groundHeight(v.x, v.z, 0); pts.add(v); }
            }
            timer = limit;
            targetPillar = false;
            refresh();
        }

        private void refresh() {
            extra.clear();
            int best = -1; float bd = 1e9f;
            for (int i = 0; i < pts.size; i++) {
                if (got[i]) continue;
                extra.add(pts.get(i));
                float d = playerDist(pts.get(i));
                if (d < bd) { bd = d; best = i; }
            }
            if (best >= 0) setTarget(pts.get(best), 2f);
            objective = item + " einsammeln: " + collected + " / " + pts.size;
            progress = collected / (float) Math.max(1, pts.size);
        }

        @Override public void update(float dt) {
            boolean changed = false;
            for (int i = 0; i < pts.size; i++) {
                if (got[i]) continue;
                if (playerDist(pts.get(i)) < 2.4f) {
                    got[i] = true; collected++; changed = true;
                    w.toast(gnomes ? "Zwerg gerettet! Er sagt danke." : "Sack gesichert!", 1.5f);
                }
            }
            if (collected >= pts.size) { clearTarget(); extra.clear(); succeed(); return; }
            if (changed || ((int) (elapsed * 4f) != (int) ((elapsed - dt) * 4f))) refresh();
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            for (int i = 0; i < pts.size; i++) {
                if (got[i]) continue;
                Vector3 p = pts.get(i);
                if (gnomes) mr.gnome(ctx, p.x, p.y, p.z, elapsed + i); else mr.moneyBag(ctx, p.x, p.y, p.z, elapsed + i);
                mr.pillar(ctx, p.x, p.y, p.z, 0.5f, 22f, targetColor);
            }
        }
    }

    // ------------------------------------------------------------------ Auto klauen
    public static class StealCar extends Mission {
        final String typeId; final Color paint; final String carName;
        Car car;
        final Vector3 garage = new Vector3();

        public StealCar(String id, String title, String typeId, Color paint, String carName) {
            super(id, title);
            this.typeId = typeId; this.paint = paint; this.carName = carName;
        }

        @Override protected boolean keepVehicleAfter(Vehicle v) { return v == car; }

        @Override protected void onStart() {
            Vector3 p = w.player.pos;
            if (!Places.randomRoadAround(w.city, w.rnd, p.x, p.z, 150, 300, tmp)) tmp.set(p.x + 100, 0, p.z);
            car = VehicleSpawner.spawnCar(w, typeId, tmp.x, tmp.z, Places.roadYaw(w.city, tmp.x, tmp.z), paint);
            ownVehicles.add(car);
            setTarget(tmp.x, tmp.z, 2f);
            targetPillar = true;
            objective = "Klaue den " + carName;
            stage = 0;
        }

        @Override public void onPlayerEnteredVehicle(Vehicle v) {
            if (stage == 0 && v == car) {
                stage = 1;
                heat(w, 1.5f);
                if (!Places.randomRoadAround(w.city, w.rnd, car.pos.x, car.pos.z, 300, 600, garage)) garage.set(car.pos.x - 200, 0, car.pos.z);
                setTarget(garage, 7f);
                objective = "Bring ihn in die Hinterhof-Garage";
                w.toast("Alarmanlage! Ach, egal.", 2f);
            }
        }

        @Override public void update(float dt) {
            if (car.dead || car.exploded) { fail("Das Auto ist Schrott. Der Besitzer ist trotzdem sauer."); return; }
            if (stage == 0) {
                setTarget(car.pos.x, car.pos.z, 2f);
            } else if (stage == 1) {
                if (w.player.vehicle != car) {
                    objective = "Steig wieder in den " + carName;
                    setTarget(car.pos.x, car.pos.z, 2f);
                } else {
                    objective = "Bring ihn in die Hinterhof-Garage";
                    setTarget(garage, 7f);
                    if (playerAtTarget() && Math.abs(car.speed) < 12f) succeed();
                }
            }
        }
    }

    // ------------------------------------------------------------------ Verfolgung
    /** Zielauto jagen und ausschalten (flüchtend oder als langsamer Geldtransporter mit Beute). */
    public static class Chase extends Mission {
        final String kind; final boolean armored; final String name; final Color paint;
        Car car; RoadDriver drv; Character driverChar;
        final Array<Vector3> bags = new Array<>();
        int lastDist = -1;

        public Chase(String id, String title, String kind, boolean armored, String name, Color paint) {
            super(id, title);
            this.kind = kind; this.armored = armored; this.name = name; this.paint = paint;
        }

        @Override protected void onStart() {
            Vector3 p = w.player.pos;
            if (!Places.randomRoadAround(w.city, w.rnd, p.x, p.z, 110, 200, tmp)) tmp.set(p.x + 100, 0, p.z);
            car = VehicleSpawner.spawnCar(w, kind, tmp.x, tmp.z, Places.roadYaw(w.city, tmp.x, tmp.z), paint);
            ownVehicles.add(car);
            driverChar = RoadDriver.makeDriver(w, car);
            drv = new RoadDriver(car);
            drv.cruise = armored ? 12f : 18f;
            timer = armored ? 300f : 240f;
            targetPillar = false;
            setTarget(car.pos, 1f);
            objective = armored ? "Halte den " + name + " an (ausschalten)" : "Schalte den " + name + " aus";
            stage = 0;
        }

        @Override public void update(float dt) {
            if (stage == 0) {
                if (car.dead || car.exploded) {
                    car.driver = null; driverChar.vehicle = null;
                    if (!armored) { clearTarget(); succeed(); return; }
                    // Beute
                    stage = 1; timer = 120f; heat(w, 2f);
                    for (int i = 0; i < 4; i++) {
                        Vector3 b = new Vector3(car.pos.x + MathUtils.cosDeg(i * 90 + 45) * 4f, 0, car.pos.z + MathUtils.sinDeg(i * 90 + 45) * 4f);
                        b.y = w.groundHeight(b.x, b.z, 0);
                        bags.add(b); extra.add(b);
                    }
                    objective = "Sammle die Geldsäcke ein!";
                    targetPillar = true;
                    return;
                }
                drv.update(w, dt, armored ? null : w.player.pos, 1f);
                setTarget(car.pos.x, car.pos.z, 1f);
                float d = playerDist(car.pos);
                if (d > 600f) { fail("Du hast den " + name + " aus den Augen verloren."); return; }
                int di = (int) d;
                if (di != lastDist) { lastDist = di; info = "Abstand: " + di + " m"; }
            } else {
                int left = 0;
                Vector3 nearest = null; float bd = 1e9f;
                for (int i = bags.size - 1; i >= 0; i--) {
                    Vector3 b = bags.get(i);
                    if (playerDist(b) < 2.5f) { bags.removeIndex(i); extra.removeValue(b, true); w.toast("Geldsack!", 1.2f); }
                }
                for (Vector3 b : bags) { left++; float d = playerDist(b); if (d < bd) { bd = d; nearest = b; } }
                if (nearest == null) { clearTarget(); succeed(); return; }
                setTarget(nearest, 2f);
                objective = "Sammle die Geldsäcke ein! (" + left + " übrig)";
            }
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            for (Vector3 b : bags) mr.moneyBag(ctx, b.x, b.y, b.z, elapsed * 2f);
        }
    }

    // ------------------------------------------------------------------ Polizei abschütteln
    public static class Escape extends Mission {
        boolean seen; float clean;
        public Escape(String id, String title) { super(id, title); }

        @Override protected void onStart() {
            timer = 300f;
            hasTarget = false;
            if (w.player.vehicle == null) {
                Places.nearestRoad(w.city, w.player.pos.x, w.player.pos.z, tmp);
                Car c = VehicleSpawner.spawnCar(w, "sport", tmp.x, tmp.z, Places.roadYaw(w.city, tmp.x, tmp.z), new Color(0.1f, 0.1f, 0.12f, 1));
                ownVehicles.add(c);
                w.toast("Dein Fluchtauto steht auf der Strasse.", 3f);
            }
            heat(w, 3.4f);
            seen = false; clean = 0;
            objective = "Mach Rabatz und schüttle die Polizei ab!";
        }

        @Override protected boolean keepVehicleAfter(Vehicle v) { return true; }

        @Override public void update(float dt) {
            if (w.wantedLevel > 0) { seen = true; clean = 0; objective = "Schüttle die Polizei ab! (" + w.wantedLevel + " Sterne)"; }
            else if (!seen) { if (elapsed > 2f) heat(w, 3.4f); }
            else { clean += dt; objective = "Geschafft? Bleib unauffällig..."; if (clean > 2f) succeed(); }
        }
    }

    // ------------------------------------------------------------------ Rennen
    /** Zufälliger Rennkurs durch Kontrollpunkte gegen die Zeit. */
    public static class Race extends Mission {
        final int cps; final float avgSpeed; final boolean job;
        final Array<Vector3> pts = new Array<>();
        int idx;
        int lastSec = -1;

        public Race(String id, String title, int cps, float avgSpeed, boolean job) {
            super(id, title);
            this.cps = cps; this.avgSpeed = avgSpeed; this.job = job;
        }

        @Override protected void onStart() {
            pts.clear(); idx = 0;
            float px = w.player.pos.x, pz = w.player.pos.z, total = 0;
            for (int i = 0; i < cps; i++) {
                Vector3 v = new Vector3();
                if (!Places.randomRoadAround(w.city, w.rnd, px, pz, 110, 240, v)) v.set(px + 120, 0, pz);
                v.y = w.groundHeight(v.x, v.z, 0);
                total += Places.dist2d(v, px, pz) * 1.3f;
                px = v.x; pz = v.z;
                pts.add(v);
            }
            timer = total / avgSpeed + 12f;
            stage = 0;
            targetColor.set(0.3f, 0.8f, 1f, 1);
            setTarget(pts.get(0), 7f);
            objective = "Steig in ein Auto, das Rennen läuft!";
            progress = 0;
        }

        @Override public void update(float dt) {
            if (idx < pts.size) {
                if (!inCar()) objective = "Steig in ein Auto! Die Uhr tickt.";
                else objective = "Kontrollpunkt " + (idx + 1) + " / " + pts.size;
            }
            if (playerAtTarget() && inCar()) {
                idx++;
                timer += 3f;
                progress = idx / (float) pts.size;
                if (idx >= pts.size) {
                    clearTarget();
                    payout = reward + (int) (Math.max(0, timer) * 2);
                    succeed();
                } else setTarget(pts.get(idx), 7f);
            }
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            if (idx + 1 < pts.size) {
                Vector3 n = pts.get(idx + 1);
                mr.ring(ctx, n.x, n.y + 3f, n.z, 0f, 4f, targetColor);
            }
            if (idx < pts.size) {
                Vector3 c = pts.get(idx);
                Vector3 prev = idx > 0 ? pts.get(idx - 1) : w.player.pos;
                mr.ring(ctx, c.x, c.y + 3.5f, c.z, MathUtils.atan2(c.x - prev.x, c.z - prev.z), 5.5f, targetColor);
            }
        }
    }

    // ------------------------------------------------------------------ Bankraub
    public static class Heist extends Mission {
        final Array<Vector3> bags = new Array<>();
        final Vector3 bank = new Vector3(), hide = new Vector3();
        Car getaway;

        public Heist(String id, String title) { super(id, title); }

        @Override protected boolean keepVehicleAfter(Vehicle v) { return v == getaway; }

        @Override protected void onStart() {
            CityMap.PointOfInterest b = w.city.nearestPoi("bank", w.player.pos);
            if (b != null) bank.set(b.pos); else bank.set(w.player.pos);
            bank.y = 0;
            bags.clear();
            Places.nearestRoad(w.city, bank.x, bank.z, tmp);
            getaway = VehicleSpawner.spawnCar(w, "supercar", tmp.x, tmp.z, Places.roadYaw(w.city, tmp.x, tmp.z), new Color(0.08f, 0.08f, 0.1f, 1));
            ownVehicles.add(getaway);
            stage = 0;
            setTarget(bank, 7f);
            objective = "Geh zur Kantonalbank (mit Sonnenbrille)";
            w.toast("Fluchtwagen steht vor der Bank.", 3f);
        }

        @Override public void update(float dt) {
            switch (stage) {
                case 0:
                    if (playerAtTarget()) {
                        stage = 1; heat(w, 4.2f); timer = 150f;
                        for (int i = 0; i < 5; i++) {
                            Vector3 v = new Vector3(bank.x + MathUtils.cosDeg(i * 72) * 5f, 0, bank.z + MathUtils.sinDeg(i * 72) * 5f);
                            v.y = w.groundHeight(v.x, v.z, 0);
                            bags.add(v); extra.add(v);
                        }
                        w.toast("ALARM! Schnapp dir die Säcke!", 3f, Color.RED);
                    }
                    break;
                case 1: {
                    for (int i = bags.size - 1; i >= 0; i--) {
                        Vector3 b = bags.get(i);
                        if (playerDist(b) < 2.6f) { bags.removeIndex(i); extra.removeValue(b, true); w.toast("Sack im Sack!", 1.2f); }
                    }
                    Vector3 nearest = null; float bd = 1e9f;
                    for (Vector3 b : bags) { float d = playerDist(b); if (d < bd) { bd = d; nearest = b; } }
                    objective = "Sammle die Geldsäcke (" + bags.size + " übrig)";
                    if (nearest == null) {
                        stage = 2; timer = 260f;
                        CityMap.PointOfInterest g = w.city.nearestPoi("hospital", bank);
                        float hx = w.city.playerSpawn.x * 0.6f + 120f, hz = w.city.playerSpawn.z * 1.5f;
                        hz = MathUtils.clamp(hz, 150f, CityMap.WORLD_SIZE - 150f);
                        Places.nearestRoad(w.city, hx, hz, hide);
                        setTarget(hide, 8f);
                        objective = "Flieh zum Versteck (Fahndung loswerden)";
                    } else setTarget(nearest, 2f);
                    break;
                }
                default:
                    if (playerAtTarget()) {
                        if (w.wantedLevel == 0) { clearTarget(); succeed(); }
                        else objective = "Versteck erreicht, aber die Polizei klebt dir am Hintern!";
                    } else objective = "Flieh zum Versteck (Fahndung loswerden)";
            }
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            for (Vector3 b : bags) mr.moneyBag(ctx, b.x, b.y, b.z, elapsed * 2f);
        }
    }

    // ------------------------------------------------------------------ Liste
    /** Erzeugt die Story-Kette. */
    public static Mission[] createStory() {
        Delivery m1 = new Delivery("m_paket", "Das Pakettli von Tante Frieda", 1, "das Pakettli", 0, new Color(0.7f, 0.5f, 0.25f, 1));
        m1.giver = "Tante Frieda";
        m1.intro = "Grüezi! Mein Pakettli muss dringend zu meiner Freundin. Es enthält angeblich nur Käse. Es riecht nach mehr. Frag nicht.";
        m1.successText = "Ausgeliefert! Frieda ist begeistert. Der Käse weniger.";
        m1.reward = 150;

        Collect m2 = new Collect("m_zwerge", "Loser Geldtransport", 6, "Geldsäcke", false, 330f);
        m2.giver = "Herr Zumbach";
        m2.intro = "Mein Geldtransporter hatte die Hecktür offen. Sechs Säcke liegen jetzt irgendwo in der Stadt. Hol sie, bevor es jemand anderes tut.";
        m2.successText = "Alle sechs Säcke zurück. Herr Zumbach zählt zweimal nach.";
        m2.reward = 250;

        StealCar m3 = new StealCar("m_klau", "Leihgabe ohne Leih", "supercar", new Color(1f, 0.45f, 0.75f, 1), "pinken Supersportwagen");
        m3.giver = "Gino 'Der Zahnstocher'";
        m3.intro = "Ein Banker parkt seinen pinken Flitzer vor der Bar. Ich nenne es 'Umverteilung'. Bring ihn heil in meine Garage. Kratzer kosten extra.";
        m3.successText = "Wunderbar! Pink steht dem Wagen. Gino zückt die Scheine.";
        m3.reward = 400;

        Race m4 = new Race("m_rennen", "Der grosse Gemüse-Grand-Prix", 8, 15f, false);
        m4.giver = "Rennleiterin Rosi";
        m4.intro = "Der Gemüsemarkt veranstaltet ein Rennen. Preis: ein Zentner Rüebli und Bargeld. Acht Kontrollpunkte, keine Regeln, ausser: Rüebli nicht überfahren.";
        m4.successText = "Rosi überreicht Rüebli und Cash. Du riechst nach Gummi.";
        m4.reward = 500;

        Chase m5 = new Chase("m_jagd", "Der flüchtige Käsehändler", "car", false, "Käsehändler", new Color(0.95f, 0.85f, 0.2f, 1));
        m5.giver = "Kommissar Bärtschi (inoffiziell)";
        m5.intro = "Ein Käsehändler hat mir einen schimmligen Emmentaler als Gouda verkauft. Er flüchtet im gelben Auto. Schalte sein Fahrzeug aus!";
        m5.successText = "Der Käsehändler hat verstanden. Bärtschi zahlt aus der Kaffeekasse.";
        m5.reward = 600;

        Delivery m6 = new Delivery("m_pizza", "Pizza Hawaii Express", 3, "die Pizza", 0, new Color(0.9f, 0.3f, 0.2f, 1));
        m6.giver = "Pizzeria Mamma Mia";
        m6.intro = "Drei Kunden, drei Ananas-Pizzas, null Verständnis für Verspätung. Und ja: Ananas auf Pizza. Diskutier nicht mit mir.";
        m6.successText = "Drei hungrige Kunden glücklich. Zwei Italiener beleidigt.";
        m6.reward = 750;

        Chase m7 = new Chase("m_tresor", "Der Blechbüchsen-Coup", "armored", true, "Geldtransporter", new Color(0.55f, 0.58f, 0.62f, 1));
        m7.giver = "Muskel-Marcel";
        m7.intro = "Jeden Dienstag fährt ein Geldtransporter durch die Stadt. Knack die Büchse, nimm die Säcke. Die Polizei wird kurz interessiert sein.";
        m7.successText = "Die Säcke sind weg, wir auch. Marcel küsst dich auf die Stirn.";
        m7.reward = 1200;

        Escape m8 = new Escape("m_flucht", "Polizei? Nein danke!");
        m8.giver = "Anwalt Dr. Schlauberger";
        m8.intro = "Für meine Statistik brauche ich einen Beweis, dass man der Polizei entkommen kann. Du wirst gleich gesucht. Tipp: Garage, Gassen, Gebet.";
        m8.successText = "Frei wie ein Vogel! Schlauberger schickt dir eine Rechnung. Für sich selbst.";
        m8.reward = 1500;

        Race m9 = new Race("m_gp2", "Das Rennen der Wahrheit", 12, 17f, false);
        m9.giver = "Rennleiterin Rosi";
        m9.intro = "Zwölf Kontrollpunkte. Der Gemüse-Grand-Prix war nur Aufwärmen. Jetzt gilt's. Wer verliert, putzt die Rüebli-Gruben.";
        m9.successText = "Legende! Rosi widmet dir einen Kürbis.";
        m9.reward = 2000;

        Heist m10 = new Heist("m_bank", "Der Jahrhundert-Bankraub");
        m10.giver = "Muskel-Marcel & Gino";
        m10.intro = "Letzter Job, grosse Kasse: die Kantonalbank. Rein, Säcke schnappen, ins Versteck am Stadtrand. Denk dran: sei höflich zum Kassierer.";
        m10.successText = "DAS war der Coup des Jahrhunderts. Du bist jetzt offiziell eine Legende von Block City.";
        m10.reward = 5000;

        return new Mission[] { m1, m2, m3, m4, m5, m6, m7, m8, m9, m10 };
    }
}
