package ch.blockcity.story;

import static ch.blockcity.story.Person.*;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.Activities;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.netz.Netz;
import ch.blockcity.story.Schritte.*;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Die ersten zwei Minuten in einer neuen Welt: einsteigen, Gas geben, springen, die Polizei abhängen. Erklärt wird nichts, man macht es einfach. */
public final class Einstieg {
    private Einstieg() { }
    public static final String ID = "s0_start";

    static StoryMission mission() {
        return new StoryMission(ID, 0, false, "Willkommen in Block City", BENI, 2500, "Da steht ein schneller Wagen, und der Schlüssel steckt.", "So fährt man sich hier vor. Handy links: Missionen, Freunde, Läden.", (m, o) -> {
            GameWorld w = m.welt(); Vector3 ich = new Vector3(w.player.pos), start = o.fahrbahn(ich.x, ich.z, 9, 26, 5), rampe = Activities.get(w).stunts.fuerEinstieg(w, start.x, start.z);
            int[] vorher = {Activities.get(w).stunts.stuntsDone};
            m.s(new Wagen(start).halt().dazu(BENI, "He, du! Neu hier? Siehst du den Wagen? Der Schlüssel steckt.", DU, "Ist das deiner?", BENI, "Spielt das eine Rolle?"))
                .s(new Tempo())
                .s(new Bis("Mit Vollgas über die Rampe!", () -> Activities.get(w).stunts.stuntsDone > vorher[0], () -> Activities.get(w).stunts.stuntsDone++) {
                    @Override void start() { vorher[0] = Activities.get(w).stunts.stuntsDone; }
                    @Override boolean lauf(float dt) {
                        if (m.wagen != null && (m.wagen.dead || m.wagen.removed)) { m.scheitern("Der Wagen ist hin."); return false; }
                        boolean da = super.lauf(dt); if (w.player.vehicle == null && m.wagen != null) { m.objective = "Zurück zum Wagen!"; m.ziel(m.wagen.pos.x, m.wagen.pos.z, 3); } else { m.ziel(rampe.x, rampe.z, 4); if (m.weit(rampe.x, rampe.z) < 60 && m.tempo() < 16) m.objective = "Schneller! Die Rampe will 60 km/h"; } return da;
                    }
                }.halt().dazu(BENI, "Da vorne steht eine Rampe. Rein zufällig."))
                .s(new Weg(1f).dazu(BENI, "Uh, das hat jemand gesehen. Weg da! Aus dem blauen Kreis auf der Karte hinaus.", DU, "Und jetzt?", BENI, "Jetzt fährst du. Oder du versteckst dich in einer Gasse."))
                .s(new Rede(BENI, "Nicht schlecht für den ersten Tag. Hier, dein Anteil.", BENI, "Den Wagen kannst du behalten, wenn du Papiere kaufst. Und Nadia hat nach dir gefragt."));
        });
    }

    /** Da steht er. Wer lieber ein anderes Auto nimmt, bekommt halt das. */
    private static final class Wagen extends Schritt {
        private final Vector3 wo; private Vehicle v; Wagen(Vector3 wo) { this.wo = wo; }
        @Override void start() { v = VehicleSpawner.spawnCar(w, "sports", wo.x, wo.z, Places.roadYaw(w.city, wo.x, wo.z), new Color(0x20d0b0ff)); m.merke(v); var p = w.player; if (p.vehicle == null) { p.yaw = w.camera.yaw = MathUtils.atan2(v.pos.x - p.pos.x, v.pos.z - p.pos.z); w.camera.snapTo(w); } }
        @Override boolean lauf(float dt) { if (w.player.vehicle instanceof ch.blockcity.entity.Car c) { m.wagen = c; return true; } if (v.dead || v.removed) { start(); return false; } m.objective = "Steig in den Wagen"; m.ziel(v.pos.x, v.pos.y, v.pos.z, 3); return false; }
        @Override void probe(ch.blockcity.input.Controls c, float dt) { if (t < 2 || w.player.vehicle != null) return; Schritte.hin(w, v.pos.x + 2.5f, w.groundHeight(v.pos.x, v.pos.z, 0), v.pos.z); w.player.enterVehicle(w, v); }
    }
    /** Einfach einmal Gas geben. */
    private static final class Tempo extends Schritt {
        private float zeit;
        @Override boolean lauf(float dt) { m.objective = "Gib Gas!"; if (m.wagen != null && w.player.vehicle != m.wagen) { m.objective = "Zurück zum Wagen!"; m.ziel(m.wagen.pos.x, m.wagen.pos.z, 3); return false; } m.keinZiel(); if (m.tempo() > 9) zeit += dt; return zeit > 1; }
        @Override void probe(ch.blockcity.input.Controls c, float dt) { c.moveY = 1; if (t > 6) zeit = 2; }
    }

    /** In einer neuen Welt geht es sofort los, zu zweit nicht. */
    public static void los(GameWorld w) { StorySystem s = StorySystem.get(w); if (s != null && s.laeuft() == null && !s.fertig(s.einstieg) && !Netz.zusammen() && ch.blockcity.missions.MissionSystem.get(w).active == null) s.starte(s.einstieg, true); }
    public static boolean laeuft(GameWorld w) { StorySystem s = StorySystem.get(w); return s != null && s.laeuft() == s.einstieg; }
}
