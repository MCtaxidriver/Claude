package ch.blockcity.story;

import static ch.blockcity.story.Person.*;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.netz.Netz;
import ch.blockcity.story.Schritte.*;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Der grosse Coup in drei Teilen: ausspionieren, Fluchtauto parkieren, rein und raus. Zu zweit knackt einer den Tresor, der andere wartet im Auto. */
public final class Coup {
    private Coup() { }
    public static final java.util.List<String> IDS = java.util.List.of("e_coup1", "e_coup2", "e_coup3");

    /** Zum Fluchtauto. Ist es weg oder kaputt, tut es jedes andere. */
    static final class Einsteigen extends Schritt {
        @Override boolean lauf(float dt) { Vehicle v = m.wagen; boolean gut = v != null && !v.dead && !v.removed && v.driver == null; m.objective = gut ? "Zum Fluchtauto!" : "Das Fluchtauto ist weg. Nimm irgendein Auto!"; if (gut) m.ziel(v.pos.x, v.pos.y, v.pos.z, 4); else m.keinZiel(); return w.player.vehicle != null; }
        @Override void probe(Controls c, float dt) { if (t < 2 || m.wagen == null) return; Schritte.hin(w, m.wagen.pos.x + 2.5f, m.wagen.pos.y, m.wagen.pos.z); w.player.enterVehicle(w, m.wagen); }
    }
    /** Mit einem beliebigen Auto ins Versteck, auch als Beifahrer. Zuerst muss die Polizei weg sein. */
    static final class Flucht extends Schritt {
        private final java.util.function.Supplier<Vector3> wo; private Vector3 z; Flucht(java.util.function.Supplier<Vector3> wo) { this.wo = wo; }
        @Override void start() { z = wo.get(); }
        @Override boolean lauf(float dt) { if (w.wantedLevel > 0) { m.objective = "Häng die Polizei ab"; m.keinZiel(); return false; } m.objective = "Bring die Beute ins Versteck"; m.ziel(z.x, z.z, 9); return m.weit(z.x, z.z) < 9; }
        @Override void probe(Controls c, float dt) { w.player.health = w.player.maxHealth; if (t < 2) return; ch.blockcity.police.WantedSystem.clear(w); if (t > 3) Schritte.hin(w, z.x, w.groundHeight(z.x, z.z, 0), z.z); }
    }
    private static Vector3 parkplatz(Orte o) { return o.fahrbahn(o.turm.x, o.turm.z, 28, 90, 91); }
    private static Vehicle auto(GameWorld w, Vector3 v) { return VehicleSpawner.spawnCar(w, "sports", v.x, v.z, Places.roadYaw(w.city, v.x, v.z), null); }
    private static boolean zusammen() { return Netz.zusammen(); }

    static void alle(Array<StoryMission> a) {
        a.add(new StoryMission("e_coup1", 12, false, "Coup, Teil 1: Schau dich um", TRUDI, 4000, "Zuoberst in diesem Turm steht der Tresor der Goldwaage AG. Drin liegt ein Fondue-Caquelon aus purem Gold. Zuerst schaust du dich nur um.", "Du kennst jetzt jeden Winkel. Auch die Toilette. Die ist sehr schön.", (m, o) -> m
                .s(new Gehe(() -> new Vector3(o.turm.x - o.turm.nx * 4, 0, o.turm.z - o.turm.nz * 4), 7, "Geh zum Turm der Goldwaage AG").dazu(TRUDI, "Heute wird nichts gestohlen, Schätzeli. Heute wird nur geschaut. Mit den Augen, nicht mit den Fingern."))
                .s(new Haus(o.turm, o.turmStock, "Fahr ganz nach oben").halt())
                .s(new Foto(() -> { Vector3 z = new Vector3(); ch.blockcity.innen.InnenSystem.get(m.welt()).punkt(.6f, z); return z; }, 9, "die Vitrine mit dem Caquelon").statue())
                .s(new Rede(TRUDI, "Ist es schön?", DU, "Es ist ein goldener Kochtopf.", TRUDI, "Also ist es schön."))
                .s(new Wahl("coup_raus", "Der Rückweg", "Wie kommst du morgen Nacht wieder hinunter?", "Mit dem Lift", "Bequem, aber alle warten unten", "lift", "Vom Dach springen", "Mit Fallschirm, mit Stil", "dach"))
                .s(new Dach(o.turm, "Schau dir auch das Dach an").halt().dazu(TRUDI, "Und jetzt noch das Dach. Falls es einmal pressiert."))
                .s(new Foto(() -> parkplatz(o), 220, "die Strasse, wo das Fluchtauto stehen soll"))
                .s(new Rede(TRUDI, "Perfekt. Als Nächstes brauchen wir ein Auto. Ein schnelles. Deines ist zu auffällig, das kennt die Polizei beim Vornamen."))).baum(0, 5));
        a.add(new StoryMission("e_coup2", 12, false, "Coup, Teil 2: Das Fluchtauto", LUCA, 6000, "Ohne Auto keine Flucht. Luca weiss, wo ein schneller Wagen steht, der gerade niemandem fehlt.", "Das Auto steht bereit. Luca hat noch ein Duftbäumchen hineingehängt. Tanne.", (m, o) -> m
                .s(new Hol(() -> auto(o.w, o.fahrbahn(o.werkstatt.x, o.werkstatt.z, 60, 200, 17)), "Hol dir den schnellen Wagen").dazu(LUCA, "Der Besitzer ist in den Ferien. Sein Auto langweilt sich. Du tust also etwas Gutes."))
                .s(new Weg(45).dazu(LUCA, "Ups. Es hat eine Alarmanlage. Das stand nicht im Inserat."))
                .s(new Gehe(() -> parkplatz(o), 5, "Parkier den Wagen beim Turm").wagen().halt())
                .s(new Rede(LUCA, "Schnauze nach vorn, Schlüssel steckt, Radio leise. Morgen Nacht gilt es.")).s(new Rede(LUCA, "Zu zweit ist es leichter: Einer knackt den Tresor, der andere lässt den Motor laufen.").falls(Coup::zusammen))).baum(1, 5, "e_coup1"));
        a.add(new StoryMission("e_coup3", 12, true, "Coup, Teil 3: Rein und raus", TRUDI, 90000, "Es ist Nacht, das Auto steht bereit. Hinauf, Tresor auf, Caquelon hinaus. Und dann sehr schnell sehr weit weg.", "Das goldene Caquelon ist im Versteck. Trudi hat darin Fondue gemacht. Es schmeckt nach Metall.", (m, o) -> m
                .s(new Tu(() -> { if (!zusammen()) o.w.dayTime = 23; m.merke(auto(o.w, parkplatz(o))); }))
                .s(new Gehe(() -> new Vector3(o.turm.x - o.turm.nx * 3, 0, o.turm.z - o.turm.nz * 3), 5, "Geh zum Turm der Goldwaage AG").dazu(TRUDI, "Handschuhe an, Handy auf lautlos. Und falls jemand fragt: Du bist der Kaminfeger."))
                .s(new Knack(() -> new Vector3(o.turm.x - o.turm.nx * 1.6f, 0, o.turm.z - o.turm.nz * 1.6f), false, 2, 4, "das Schloss der Tür"))
                .s(new Haus(o.turm, o.turmStock, "Hinauf zum Tresor").halt())
                .s(new Knack(o.turm, o.turmStock, true, 3, 3, "den Tresor").dazu(TRUDI, "Achtung, der Tresor hat ein gutes Gedächtnis. Du hoffentlich auch."))
                .s(new Nimm(o.turm, o.turmStock, .6f, "das goldene Caquelon", "EINPACKEN", 0xf0c030))
                .s(new Tu(() -> { ch.blockcity.audio.AudioSystem.play(o.w, "alarm", .9f); ch.blockcity.police.WantedSystem.addHeat(o.w, 70, 70); }))
                .s(new Raus("ALARM! Hinunter auf die Strasse!").falls(() -> !m.sys.wahl("coup_raus").equals("dach")).dazu(TRUDI, "Das ist der Alarm! Oder mein Hörgerät. Renn trotzdem!"))
                .s(new Dach(o.turm, "ALARM! Hinauf aufs Dach!").falls(() -> m.sys.wahl("coup_raus").equals("dach")).dazu(TRUDI, "Aufs Dach! Der Fallschirm ist im Rucksack. Glaube ich."))
                .s(new Bis("Spring vom Dach! Der Fallschirm geht von selbst auf", () -> { var p = o.w.player; if (!p.onGround && p.vehicle == null && p.pos.y > 12 && p.vel.y < -8) ch.blockcity.aircraft.AircraftSystem.get(o.w).schirm(); return p.pos.y < 3 && p.onGround; }, () -> { Vector3 v = parkplatz(o); Schritte.hin(o.w, v.x + 4, o.w.groundHeight(v.x + 4, v.z, 0), v.z); }).falls(() -> m.sys.wahl("coup_raus").equals("dach")))
                .s(new Einsteigen().halt())
                .s(new Flucht(() -> new Vector3(o.versteck.x - o.versteck.nx * 9, 0, o.versteck.z - o.versteck.nz * 9)).dazu(LUCA, "Gas! Links! Rechts! Egal, einfach weg!"))
                .s(new Tu(() -> Achievements.gib(o.w, "Der grosse Coup")))
                .s(new Rede(TRUDI, "Ein goldener Kochtopf. Mein Mann selig hätte gesagt: Der ist zu schwer.", DU, "Und was machen wir jetzt damit?", TRUDI, "Znacht."))).baum(2, 5, "e_coup2"));
    }
}
