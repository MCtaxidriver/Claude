package ch.blockcity.missions;

import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;

/** Wiederholbare Nebenjobs. */
public final class Jobs {
    private Jobs() {}

    /** Taxi (Fahrgäste) oder Ambulanz (Patienten ins Spital). Läuft, bis man das Fahrzeug verlässt oder zu langsam ist. */
    public static class Shuttle extends Mission {
        final boolean ambulance;
        Character person;
        final Vector3 spot = new Vector3(), dest = new Vector3();
        int fares, earned;
        float legTime, startHp, fare;
        int lastFare = -1;
        final StringBuilder sbi = new StringBuilder();
        static final String[] HI = {"Danke fürs Abholen!", "Bitte nicht trödeln!", "Schönes Wetter heute, oder?", "Zum Ziel, aber hurtig!"};
        static final String[] BYE = {"Super gefahren!", "Stimmt so, danke!", "Hui, das war wild...", "Bis zum nächsten Mal!"};
        final Color[] shirts = { new Color(0.9f, 0.3f, 0.3f, 1), new Color(0.3f, 0.7f, 0.4f, 1), new Color(0.9f, 0.8f, 0.2f, 1), new Color(0.5f, 0.4f, 0.85f, 1) };

        public Shuttle(boolean ambulance) {
            super(ambulance ? "j_ambulanz" : "j_taxi", ambulance ? "Ambulanz-Dienst" : "Taxi-Schicht");
            this.ambulance = ambulance;
            isJob = true;
            giver = ambulance ? "Rettungsleitstelle" : "Taxizentrale";
            intro = ambulance ? "Patienten ins Spital bringen. Je schneller, desto mehr Dank (und Geld)." : "Fahrgäste abholen und hinbringen. Je schneller, desto mehr Trinkgeld.";
        }

        private boolean rightVehicle() {
            return ambulance ? VehicleSpawner.isAmbulance(w.player.vehicle) : VehicleSpawner.isTaxi(w.player.vehicle);
        }

        @Override protected void onStart() {
            fares = 0; earned = 0;
            if (rightVehicle()) { nextPassenger(); return; }
            // Den Wagen bekomme ich gestellt
            stage = -1; wagen = Einsatz.dienstwagen(this, ambulance ? "ambulance" : "taxi", null);
            setTarget(wagen.pos, 5f); objective = "Steig in den Dienstwagen ein";
        }
        private Car wagen;
        private int beruf() { return ambulance ? Berufe.AMBULANZ : Berufe.TAXI; }
        @Override protected boolean keepVehicleAfter(ch.blockcity.entity.Vehicle v) { return playerDist(v.pos) < 120; }

        private void nextPassenger() {
            stage = 0; info = null;
            Vector3 p = w.player.pos;
            if (!Places.randomCurbAround(w.city, w.rnd, p.x, p.z, 80, 300, spot)) spot.set(p.x + 60, 0, p.z);
            spot.y = w.groundHeight(spot.x, spot.z, 0);
            ownPeople.clear();
            person = makePerson(spot.x, spot.z, shirts[w.rnd.nextInt(shirts.length)], new Color(0.2f, 0.2f, 0.3f, 1));
            setTarget(spot, 6f);
            timer = -1;
            targetColor.set(ambulance ? 1f : 0.3f, ambulance ? 0.3f : 1f, 0.4f, 1);
            objective = ambulance ? "Hole den Patienten ab (Notfall!)" : "Fahrgast wartet am Strassenrand";
        }

        @Override public void update(float dt) {
            if (stage < 0) {
                if (wagen.dead || wagen.removed) fail("Der Dienstwagen ist kaputt."); else if (rightVehicle()) nextPassenger(); else if (playerDist(wagen.pos) > 160) fail("Du bist weggelaufen.");
                return;
            }
            if (!rightVehicle()) {
                w.toast("Schicht beendet: " + fares + " Fahrten, " + earned + " CHF", 4f);
                successText = fares + " Fahrten, " + earned + " CHF verdient.";
                if (fares > 0) succeed(); else fail("Du hast das Fahrzeug verlassen.");
                return;
            }
            if (ambulance && w.player.vehicle instanceof Car) ((Car) w.player.vehicle).sirenOn = true;
            if (stage == 0) {
                if (playerAtTarget() && playerSpeed() < 7f) {
                    stage = 1;
                    ownPeople.clear(); person = null;
                    if (ambulance) {
                        CityMap.PointOfInterest h = w.city.nearestPoi("hospital", w.player.pos);
                        if (h != null) dest.set(h.pos); else dest.set(w.city.playerSpawn);
                    } else if (!Places.randomCurbAround(w.city, w.rnd, spot.x, spot.z, 250, 650, dest)) dest.set(spot.x + 300, 0, spot.z);
                    legTime = playerDist(dest) / 13f + 25f;
                    startHp = w.player.vehicle instanceof Car ? ((Car) w.player.vehicle).health : 0f;
                    lastFare = -1;
                    if (!ambulance) w.toast("Fahrgast: " + HI[w.rnd.nextInt(HI.length)], 2.5f);
                    timer = legTime;
                    setTarget(dest, ambulance ? 9f : 6f);
                    objective = ambulance ? "Bring den Patienten ins Spital!" : "Fahre den Fahrgast zum Ziel";
                    w.toast(ambulance ? "Aua aua! Bitte schnell!" : "Zum Bahnhof, aber hurtig!", 2f);
                }
            } else {
                if (stage == 1) liveFare();
                if (playerAtTarget() && playerSpeed() < 7f) {
                int pay = fareNow();
                if (!ambulance) w.toast("Fahrgast: " + BYE[w.rnd.nextInt(BYE.length)] + " +" + pay + " CHF", 3f);
                lohn(pay, ambulance ? "Patient geliefert" : "Fahrt");
                earned += pay; fares++; Berufe.punkt(w, beruf()); if (!ambulance) ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.TAXI);
                nextPassenger();
                }
            }
        }

        private int fareNow() {
            float d = Places.dist2d(spot, dest.x, dest.z);
            int base = Berufe.lohn(beruf(), (ambulance ? 150 : 80) + (int) (d * 0.3f));
            int bonus = (int) (Math.max(0, timer) * 0.5f);
            int pen = 0;
            if (w.player.vehicle instanceof Car) { Car c = (Car) w.player.vehicle; pen = (int) Math.max(0f, (startHp - c.health) / Math.max(1f, c.maxHealth) * base * 1.5f); }
            return Math.max(20, base + bonus - Math.min(pen, base));
        }

        private void liveFare() {
            int f = fareNow();
            if (f == lastFare) return;
            lastFare = f;
            sbi.setLength(0);
            sbi.append("FAHRPREIS ").append(f).append(" CHF  (SCHNELL = BONUS)");
            info = sbi.toString();
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            if (person != null) drawPerson(ctx, person);
        }
    }

    public static Mission taxi() { return new Shuttle(false); }
    public static Mission ambulance() { return new Shuttle(true); }

    public static Mission parcel() {
        StoryMissions.Delivery d = new StoryMissions.Delivery("j_paket", "Paketdienst", 5, "das Paket", 120, new Color(0.75f, 0.55f, 0.3f, 1)) {
            private Car wagen;
            @Override protected void onStart() {
                wagen = null;
                if (VehicleSpawner.isVan(w.player.vehicle)) { super.onStart(); return; }
                wagen = Einsatz.dienstwagen(this, "van", new Color(.95f, .8f, .15f, 1));
                setTarget(wagen.pos, 5f); objective = "Steig in den Lieferwagen ein";
            }
            @Override public void update(float dt) {
                if (wagen == null) { super.update(dt); return; }
                if (wagen.dead || wagen.removed) fail("Der Lieferwagen ist kaputt.");
                else if (w.player.vehicle == wagen) { wagen = null; super.onStart(); }
                else if (playerDist(wagen.pos) > 160) fail("Du bist weggelaufen.");
            }
            @Override protected boolean keepVehicleAfter(ch.blockcity.entity.Vehicle v) { return playerDist(v.pos) < 120; }
        };
        d.isJob = true; d.reward = 400;
        d.giver = "Paketdienst Schnäggli";
        d.intro = "Fünf Pakete mit dem Lieferwagen. Schneller liefern gibt mehr Trinkgeld.";
        d.successText = "Alle Pakete ausgeliefert. Der Kunde hat 'Danke' gesagt!";
        return d;
    }

    public static Mission streetRace() {
        StoryMissions.Race r = new StoryMissions.Race("j_rennen", "Strassenrennen", 6, 17f, true);
        r.isJob = true; r.reward = 200;
        r.giver = "Strassen-Rosi";
        r.intro = "Sechs Kontrollpunkte gegen die Uhr. Jede Sekunde übrig bringt Geld.";
        r.successText = "Neue Bestzeit! Die Reifen weinen.";
        return r;
    }
}
