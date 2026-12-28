package ch.blockcity.story;

import static ch.blockcity.story.Person.*;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.Markt;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.entity.Wunderwagen;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.politik.Politik;
import ch.blockcity.politik.Weltapero;
import ch.blockcity.render.RenderContext;
import ch.blockcity.story.Schritte.*;
import ch.blockcity.world.Skybar;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import java.util.function.Supplier;

/** Der Fall Nullkommasieben: Das Amt für sonderbare Angelegenheiten gegen den Baron, der alle Löcher im Käse kaufen will. Drei Äste, ein Finale. */
final class Agentenfall {
    private Agentenfall() { }
    private static final Color NEBELGRAU = new Color(.72f, .75f, .82f, 1), TUERKIS = new Color(.4f, .95f, .85f, 1);

    /** In der Nähe bleiben, ohne aufzufallen, bis alles gehört ist. */
    static final class Lausche extends Schritt {
        private final Person wen; private final float dauer; private final String[] saetze; private float dran, verdacht; private int n;
        Lausche(Person wen, float dauer, String... saetze) { this.wen = wen; this.dauer = dauer; this.saetze = saetze; }
        @Override void start() { dran = verdacht = 0; n = 0; m.targetPillar = false; }
        @Override boolean lauf(float dt) {
            Figur f = m.figur(wen); if (f == null) return true; m.ziel(f.pos.x, f.pos.y, f.pos.z, 1); float d = w.player.pos.dst(f.pos);
            verdacht = MathUtils.clamp(verdacht + (d < 3 ? .45f : -.15f) * dt, 0, 1); if (verdacht >= 1) { m.scheitern(wen.name + " hat dich bemerkt."); return false; }
            boolean gut = d >= 3 && d < 8.5f; if (gut) { dran += dt; if (n < saetze.length && dran > n * dauer / saetze.length + .4f) ch.blockcity.npc.Sprechblasen.sag(w, f, saetze[n++], true); }
            m.objective = d < 3 ? "Zu nah! Schau unschuldig" : gut ? "Belausche " + wen.name : "Geh näher zu " + wen.name; m.progress = dran / dauer; m.info = "Verdacht: " + Math.round(verdacht * 100) + " %"; return dran >= dauer;
        }
        @Override void ende() { m.info = null; m.progress = -1; }
        @Override void probe(Controls c, float dt) { Figur f = m.figur(wen); if (f == null || t % 1 >= dt) return; if (w.player.vehicle != null) w.player.exitVehicle(w); for (int i = 0; i < 16; i++) { float x = f.pos.x + MathUtils.sinDeg(i * 22.5f) * 4.6f, z = f.pos.z + MathUtils.cosDeg(i * 22.5f) * 4.6f; if (Math.abs(w.groundHeight(x, z, f.pos.y + 1) - f.pos.y) < .8f) { Schritte.hin(w, x, f.pos.y, z); break; } } }
    }
    /** Ringe in der Luft oder Nebelmaschinen am Himmel, nur mit dem Dienstwagen. */
    static final class Ringe extends Schritt {
        private final Supplier<Array<Vector3>> wo; private final String text; private final float frist; private final boolean nebel; private Array<Vector3> p; private int alle;
        Ringe(Supplier<Array<Vector3>> wo, String text, float frist, boolean nebel) { this.wo = wo; this.text = text; this.frist = frist; this.nebel = nebel; }
        @Override void start() { p = wo.get(); alle = p.size; m.timer = frist; m.targetPillar = false; m.targetColor.set(nebel ? NEBELGRAU : TUERKIS); }
        @Override boolean lauf(float dt) {
            if (m.wagen == null || m.wagen.dead || m.wagen.removed) { m.scheitern(m.wagen instanceof Wunderwagen ? "Der Dienstwagen ist hin. Kubus weint." : "Der Jet ist hin. Die Marine seufzt."); return false; }
            if (w.player.vehicle != m.wagen) { m.objective = m.wagen instanceof Wunderwagen ? "Zurück in den Wagen" : "Zurück in den Jet"; m.ziel(m.wagen.pos.x, m.wagen.pos.y, m.wagen.pos.z, 3); return false; }
            if (p.size == 0) return true; Vector3 q = p.first(); for (Vector3 k : p) if (nebel && k.dst2(m.wagen.pos) < q.dst2(m.wagen.pos)) q = k; m.ziel(q.x, q.y, q.z, 1);
            m.objective = text + " (" + (alle - p.size) + " / " + alle + ")"; m.info = "Zielhöhe " + Math.round(q.y) + " m, du " + Math.round(m.wagen.pos.y) + " m"; m.progress = (alle - p.size) / (float) alle; m.extra.clear(); for (Vector3 k : p) m.extra.add(k);
            if (m.wagen.pos.dst2(q.x, q.y, q.z) > (m.wagen instanceof Wunderwagen ? nebel ? 10 * 10 : 12 * 12 : 24 * 24)) return false; p.removeValue(q, true); AudioSystem.play(w, nebel ? "explosion_fern" : "pickup", .8f); if (nebel) w.camera.shake(.12f); return p.size == 0;
        }
        @Override void ende() { m.extra.clear(); m.progress = m.timer = -1; m.info = null; }
        @Override void zeichne(RenderContext ctx, MarkerRenderer mr) {
            for (int i = 0; i < p.size; i++) { Vector3 q = p.get(i); if (!nebel) { if (i < 3) { Vector3 v = i == 0 ? w.player.pos : p.get(i - 1); mr.ring(ctx, q.x, q.y, q.z, MathUtils.atan2(q.x - v.x, q.z - v.z), (i == 0 ? 9 : 7) * (m.wagen instanceof Wunderwagen ? 1 : 2), m.targetColor); } continue; }
                float a = t * .6f + i; if (!(m.wagen instanceof Wunderwagen)) { mr.box(ctx, q.x, q.y + 7, q.z, a, 9, 10, 9, BALLON); mr.box(ctx, q.x, q.y + 7, q.z, a + .785f, 9, 8, 9, WEISS); mr.box(ctx, q.x, q.y - 2, q.z, a, 3, 2.4f, 3, KORB); continue; } mr.box(ctx, q.x, q.y, q.z, a, 3, 3, 3, NEBELGRAU); for (int k = 0; k < 5; k++) { float g = a + k * 1.2566f, s = 2.2f + .7f * MathUtils.sin(t * 2 + k); mr.box(ctx, q.x + MathUtils.sin(g) * 3.6f, q.y + MathUtils.sin(t + k * 2) * 1.6f, q.z + MathUtils.cos(g) * 3.6f, -a, s, s, s, WEISS); } }
        }
        private static final Color BALLON = new Color(.55f, .4f, .75f, 1), KORB = new Color(.5f, .34f, .2f, 1); private static final Color WEISS = new Color(.93f, .94f, .97f, 1);
        @Override void probe(Controls c, float dt) { if (w.player.vehicle != m.wagen) { w.player.enterVehicle(w, m.wagen); return; } if (t % 1 < dt && t > 2 && p.size > 0) { if (m.wagen instanceof Wunderwagen g) g.inDieLuft(p.first().y); Schritte.hin(w, p.first().x, p.first().y, p.first().z); if (m.wagen instanceof ch.blockcity.aircraft.Airplane g) { g.speed = 70; g.pitch = g.roll = 0; g.throttle = .8f; } } }
    }

    private static Supplier<Vehicle> wagen(StoryMission m, Supplier<Vector3> wo, boolean fliegt) { return () -> { Vector3 q = wo.get(); Vehicle v = VehicleSpawner.spawnCar(m.welt(), Wunderwagen.TYP, q.x, q.z, Places.roadYaw(m.welt().city, q.x, q.z), null); ((Wunderwagen) v).flugFrei = fliegt; return v; }; }
    private static Schritt hinauf(StoryMission m, Object... rede) { Weltapero a = Weltapero.get(m.welt()); Schritt s = new Bis("Fahr mit der Bergbahn zum Weltapero", () -> a.oben(m.welt().player.pos) && !a.faehrt(), () -> { if (!a.faehrt()) { if (m.welt().player.vehicle != null) m.welt().player.exitVehicle(m.welt()); a.losfahren(true); } }); return rede.length > 0 ? s.dazu(rede) : s; }
    private static Supplier<Vector3> berg(StoryMission m, int i) { return () -> Weltapero.get(m.welt()).platz(i); }
    private static Supplier<Vector3> gipfel(StoryMission m, float dx, float dz) { return () -> { Vector3 v = Weltapero.get(m.welt()).platz(4); return v.add(dx, 0, dz + 46); }; }
    private static Schritt stelle(StoryMission m, Person p, Supplier<Vector3> wo) { return new Tu(() -> { Vector3 v = wo.get(); m.stelle(p, v.x, Schritte.boden(m.welt(), v), v.z); }); }

    static void alle(Array<StoryMission> a) {
        a.add(new StoryMission("a_name", 10, false, "Der Name ist Bohne", ZWICKY, 6000, "Eine Frau mit strengem Dutt wartet in der Skybar auf dich. Sie sagt, es gehe um die Welt. Und um Käse.", "Du bist jetzt Agent 0,7. Für eine ganze Sieben fehlt das Budget.", (m, o) -> {
            Skybar sk = Skybar.get(o.w); m
                .s(new Gehe(() -> sk.platz(3), 4, "Fahr zum Hochwil Tower").dazu(ZWICKY, "Hier Zwicky, Amt für sonderbare Angelegenheiten. Das ist keine Werbung.", ZWICKY, "Kommen Sie in die Skybar. Tragen Sie etwas Dunkles und bestellen Sie nichts mit Schirmchen."))
                .s(new Bis("Nimm den Lift zur Skybar", () -> sk.oben() && !sk.faehrt(), () -> { if (!sk.faehrt()) sk.losfahren(true); }).halt())
                .s(new Treffe(ZWICKY, () -> sk.platz(0)))
                .s(new Rede(ZWICKY, "Sie sind?", DU, "Der Name ist Bohne. Jakob Bohne.", ZWICKY, "Hier steht etwas anderes.", DU, "Es ist ein Deckname.", ZWICKY, "Er ist furchtbar. Genehmigt. Ihre Nummer ist die 0,7. Für eine ganze Sieben reicht das Budget nicht.", ZWICKY, "Dort drüben steht ein Kurier des Barons von Nebel. Machen Sie ein Foto. Und bitte ohne Blitz und ohne Grinsen."))
                .s(stelle(m, KURIER, () -> sk.platz(4)))
                .s(new Foto(() -> sk.platz(4), 10, "den Kurier"))
                .s(new Lausche(KURIER, 12, "Ja, Herr Baron. Alle Löcher.", "Am Gipfeltreffen unterschreiben sie.", "Dann gehört Ihnen jeder Emmentaler der Welt.", "Nein, ich stehe unauffällig. Niemand hört zu."))
                .s(new Rede(ZWICKY, "Die Löcher! Er will das Patent auf die Löcher im Käse. Ohne Löcher bricht unsere Wirtschaft zusammen.", DU, "Oder sie wird dichter.", ZWICKY, "Der Lift ist zu langsam, und unten warten seine Leute. Nehmen Sie den anderen Weg."))
                .s(new Tu(() -> { m.ohne(KURIER); o.w.player.fallschirme++; }))
                .s(new Bis("Spring vom Sprungbrett und lande mit dem Fallschirm", () -> o.w.player.pos.y < sk.hoehe() - 60 && o.w.player.onGround && !sk.faehrt() && o.w.player.vehicle == null, () -> { Vector3 v = sk.platz(3); Schritte.hin(o.w, v.x, v.y, v.z + 8); }))
                .s(new Rede(ZWICKY, "Sie hätten am Schluss auch einfach den Lift nehmen können.", DU, "Der Lift hat keinen Stil.", ZWICKY, "Drei Spuren, 0,7. Der Tüftler, der Gipfel und der Hafen. Die Akten liegen auf Ihrem Handy."));
        }).baum(0, 0));

        // ---------- Ast Technik
        a.add(new StoryMission("a_kubus", 10, false, "Kubus räumt auf", KUBUS, 8000, "Der Tüftler vom Amt baut alles, was man nicht braucht, bis man es braucht.", "Ein Kugelschreiber, der auch schreibt. Kubus ist sehr stolz.", (m, o) -> m
                .s(new Haus(o.werkstatt, 0, "Besuch Kubus in der Werkstatt").dazu(KUBUS, "Kommen Sie herein, aber fassen Sie nichts an. Vor allem nicht die Türklinke."))
                .s(new Treffe(KUBUS, o.werkstatt, 0))
                .s(new Rede(KUBUS, "Willkommen, 0,7. Das hier ist ein Schirm, der auch ein Schirm ist. Und das ist ein Gipfeli mit Mikrofon.", DU, "Es fehlt ein Stück.", KUBUS, "Ja. Wir hören seit dem Mittag nur noch meinen Magen.", KUBUS, "Ihr Kugelschreiber liegt in der Kiste. Leider habe ich den Code vergessen. Er steht auf einem Zettel. In der Kiste."))
                .s(new Knack(o.werkstatt, 0, true, 1, 4, "die Kiste mit dem Code").halt())
                .s(new Nimm(o.werkstatt, 0, .45f, "den Kugelschreiber", "EINSTECKEN", 0x40c8d8))
                .s(new Tu(() -> { WeaponSystem.get(o.w).giveWeapon(Weapon.PISTOL, 90); o.w.player.armor = 100; }))
                .s(new Raus("Geh hinaus auf die Strasse").dazu(KUBUS, "Oben drücken schreibt. Unten drücken schreibt auch. Seitlich bitte nie drücken."))
                .s(new Kampf(() -> Orte.vor(o.werkstatt), 1, 3, 2, "Nebels Leute wollen den Kugelschreiber").halt())
                .s(new Rede(KUBUS, "Haben Sie seitlich gedrückt?", DU, "Ich habe sie höflich gebeten.", KUBUS, "Auch gut. Kommen Sie bald wieder. Ich habe da etwas mit vier Rädern, das nicht gern trocken bleibt."))).baum(1, 1, "a_name"));
        a.add(new StoryMission("a_nass", 10, false, "Nicht ganz dicht", KUBUS, 10000, "Der neue Dienstwagen ist fertig. Die Bedienungsanleitung ist aus Versehen im See gelandet, zusammen mit dem Fahrer.", "Der Edelweiss Gletscher GT gehört dir. Ruf ihn im Handy unter MISSIONEN, AGENT.", (m, o) -> { Array<Vector3> bo = o.bojen(6, 707); m
                .s(new Hol(wagen(m, () -> Places.nearestRoad(o.w.city, bo.first().x, bo.first().z, new Vector3()), false), "Hol den Dienstwagen beim Hafen ab").dazu(KUBUS, "Der Gletscher steht beim Hafen. Sechs Zylinder, Ledersitze, Schwimmweste.", KUBUS, "Fahren Sie einfach ins Wasser. Vertrauen Sie mir. Oder dem Auto. Einem von beiden."))
                .s(new Sammle(() -> new Array<>(bo), "Fahr durch die Bojen im Wasser", 11, 300, true, true).halt().dazu(DU, "Er schwimmt!", KUBUS, "Natürlich schwimmt er. Der letzte ist auch geschwommen. Zuerst."))
                .s(new Gehe(() -> o.strasse(o.werkstatt), 11, "Bring den Wagen in die Werkstatt").wagen())
                .s(new Rede(KUBUS, "Kein Wasser im Handschuhfach. Unglaublich!", KUBUS, "Behalten Sie ihn. Ich brauche den Platz für etwas mit Flügeln.", DU, "Für das gleiche Auto?", KUBUS, "Ich sage nichts. Aber parkieren Sie künftig mit viel Abstand nach oben.")); }).baum(2, 1, "a_kubus"));
        a.add(new StoryMission("a_luft", 10, false, "Abheben", KUBUS, 15000, "Kubus hat dem Wagen Flügel gegeben. Die Luftfahrtbehörde weiss davon nichts, und so soll es bleiben.", "Der Gletscher fliegt. Tippe im Wagen auf FLIEGEN.", (m, o) -> m
                .s(new Hol(wagen(m, () -> o.strasse(o.werkstatt), true), "Steig in den Gletscher").dazu(KUBUS, "Neu ist der Knopf FLIEGEN. Der alte Aschenbecher ist dafür weg. Rauchen ist sowieso ungesund."))
                .s(new Bis("Tippe auf FLIEGEN und steig auf 40 Meter", () -> m.wagen != null && m.wagen.pos.y > 40, () -> { if (o.w.player.vehicle != m.wagen) o.w.player.enterVehicle(o.w, m.wagen); else ((Wunderwagen) m.wagen).inDieLuft(45); }))
                .s(new Ringe(() -> luftweg(o), "Flieg durch die Ringe", 260, false).halt().dazu(DU, "Ich fliege! In einem Auto!", KUBUS, "Bitte blinken Sie beim Abbiegen. Ordnung muss sein."))
                .s(new Gehe(berg(m, 4), 11, "Lande auf dem Helipad vom Weltapero").wagen().dazu(KUBUS, "Jetzt landen Sie auf dem Bürgliberg. Der Berg ist im Südwesten, das ist die Richtung mit dem Berg."))
                .s(new Rede(KUBUS, "Gelandet, und beide Türen sind noch dran. Ich trage das als vollen Erfolg ein.", ZWICKY, "Und ich trage die Benzinrechnung ein, 0,7."))).baum(3, 1, "a_nass"));

        // ---------- Ast Gipfel
        a.add(new StoryMission("a_kellner", 10, false, "Häppchen mit Aussicht", ZWICKY, 9000, "Am Weltapero sitzt die halbe Welt. Niemand beachtet den Service. Perfekt für dich.", "Der Vertrag ist echt. Der Baron meint es ernst mit den Löchern.", (m, o) -> { Weltapero wa = Weltapero.get(o.w); m
                .s(new Gehe(berg(m, 0), 6, "Fahr zur Talstation der Bergbahn").dazu(ZWICKY, "Sie gehen als Kellner hinein. Lächeln, tragen, zuhören. Nicht selber essen."))
                .s(hinauf(m).halt())
                .s(new Tu(() -> wa.gib(6, "Service")))
                .s(new Sammle(() -> { Array<Vector3> l = new Array<>(); float[][] q = {{0, 24}, {-8, 29.5f}, {4, 34}, {41, -12}, {48, -24}}; for (float[] f : q) l.add(gipfel(m, f[0], f[1]).get()); return l; }, "Serviere fünf Häppchen", 2.6f, 200, false, false).dazu(DU, "Schinkengipfeli? Mit Alpen im Abgang.", ZWICKY, "Übertreiben Sie es nicht."))
                .s(stelle(m, NEBEL, gipfel(m, 36, 6))).s(new Lausche(NEBEL, 13, "Die Löcher sind das Beste am Käse.", "Niemand hat sie je angemeldet. Niemand!", "Der Vertrag liegt hinter der Bühne.", "Und wenn sie nicht unterschreiben, kommt der Nebel."))
                .s(new Nimm(berg(m, 6), "den Vertrag hinter der Bühne", "FOTOGRAFIEREN", 0xf4f0e0).halt())
                .s(new Gehe(berg(m, 4), 8, "Verschwinde zum Helipad").dazu(NEBEL, "Kellner! Hierher! Dieser Käse hat keine Löcher!", DU, "Ein Vorgeschmack auf Ihre Zukunft, Herr Baron."))
                .s(new Rede(ZWICKY, "Seite 41, Kleingedrucktes: Er bekommt auch die Löcher in der Strasse. Der Mann ist wahnsinnig.", ZWICKY, "Bleiben Sie dran.")); }).baum(1, 0, "a_name"));
        a.add(new StoryMission("a_kaffee", 10, false, "Kaffee mit Nachgeschmack", ZWICKY, 14000, "Jemand hat etwas in den Kaffee am Gipfel getan. Wer ihn trinkt, unterschreibt alles.", "Die Mächtigen sind wach. Das war nicht immer so.", (m, o) -> { Weltapero wa = Weltapero.get(o.w); m
                .s(new Gehe(berg(m, 0), 6, "Fahr zur Talstation der Bergbahn").dazu(ZWICKY, "Alarm, 0,7! Im Kaffee ist ein Mittel, das zustimmend macht. Die Kellner nicken schon."))
                .s(hinauf(m).halt()).s(new Tu(() -> wa.gib(6, "Service")))
                .s(new Foto(gipfel(m, 49, -29.5f), 12, "das Buffet"))
                .s(new Foto(gipfel(m, 0, 36), 16, "den Redner auf der Bühne"))
                .s(new Foto(gipfel(m, 38, -7), 12, "die Chefin der Nationalbank"))
                .s(new Rede(ZWICKY, "Auf allen Bildern steht die gleiche silberne Kanne. Holen Sie sie!"))
                .s(new Nimm(gipfel(m, 46, -26.6f), "die silberne Kanne", "NEHMEN", 0xd8dce4))
                .s(new Wahl("kanne", "Die Kanne", "Du hältst den gefährlichsten Kaffee der Welt in der Hand. Was tust du damit?", "In den Blumentopf leeren", "Die Blume nickt", "leer", "Dem Kurier anbieten", "Er sieht müde aus", "kurier"))
                .s(new Rede(KURIER, "Kaffee? Gern. Ja. Ja, natürlich. Ich fahre ganz langsam davon, einverstanden?", DU, "Sehr einverstanden.").falls(() -> m.sys.wahl("kanne").equals("kurier")))
                .s(new Rede(DU, "Die Blume hat mir soeben ihr Haus überschrieben.", ZWICKY, "Der Kurier flieht! Hinterher!").falls(() -> !m.sys.wahl("kanne").equals("kurier")))
                .s(new Jagd(() -> o.fahrbahn(wa.x, wa.z, 200, 420, 72), "supercar", "den Kurier", 30, 500).halt())
                .s(new Tu(() -> Markt.get(o.w).ereignis("GIPFEL: KAFFEE WAR ZU STARK, ALLE WACH", Markt.ESSEN, .5f)))
                .s(new Rede(KURIER, "Ich sage nichts! Ausser, dass am Hafen Container 07 steht. Mist.", ZWICKY, "Das war fast zu einfach. Gute Arbeit, 0,7.")); }).baum(2, 0, "a_kellner"));

        // ---------- Ast Hafen
        a.add(new StoryMission("a_schatten", 10, false, "Schatten im Nebel", ZWICKY, 8000, "Der Kurier fährt jeden Abend zum Hafen. Allein, langsam und mit offenem Fenster.", "Container 07. Natürlich 07. Alle wollen die 07.", (m, o) -> { Vector3 c = o.rand(o.hafen.x, o.hafen.z, 20, 90, 73); m
                .s(new Beschatten(() -> o.fahrbahn(o.hafen.x, o.hafen.z, 160, 300, 71), "den Kurier", 32).dazu(ZWICKY, "Folgen Sie ihm. Abstand halten, Radio leise, nicht winken."))
                .s(new Foto(() -> c, 16, "den Container im Hafen").halt().dazu(ZWICKY, "Er hat beim Hafen gehalten. Machen Sie ein Bild vom Container."))
                .s(new Knack(() -> c, false, 1, 4, "das Schloss am Container"))
                .s(new Rede(DU, "Lauter Kisten. Darauf steht: Nebelmaschine, bitte trocken lagern.", ZWICKY, "Nebel? Am Gipfel? Dann sieht niemand, was er unterschreibt!", DU, "Das ist heute auch schon so.")); }).baum(1, -1, "a_name"));
        a.add(new StoryMission("a_container", 10, false, "Container 07", KUBUS, 14000, "Heute Nacht werden die Nebelmaschinen verladen. Kubus braucht den Zünder, bevor der Baron ihn braucht.", "Ohne Zünder nur noch halb so viel Nebel. Leider ist auch das viel.", (m, o) -> { Vector3 c = o.rand(o.hafen.x, o.hafen.z, 20, 90, 73); m
                .s(new Tu(() -> { o.w.dayTime = 23; WeaponSystem.get(o.w).giveWeapon(Weapon.PISTOL, 60); }))
                .s(new Kampf(() -> c, 1, 4, 2, "Stör die Verladung im Hafen").dazu(KUBUS, "Der Zünder sieht aus wie ein Wecker. Bitte nicht die Schlummertaste drücken."))
                .s(new Nimm(() -> c, "den Zünder", "AUSBAUEN", 0xe05030).halt())
                .s(new Weg(2.4f).dazu(DU, "Er klingelt! Warum klingelt er?", KUBUS, "Weil Sie die Schlummertaste gedrückt haben!"))
                .s(new Gehe(() -> o.strasse(o.werkstatt), 11, "Bring den Zünder zu Kubus"))
                .s(new Haus(o.werkstatt, 0, "Geh zu Kubus hinein")).s(new Treffe(KUBUS, o.werkstatt, 0))
                .s(new Rede(KUBUS, "Das ist kein Zünder. Das ist wirklich ein Wecker.", DU, "Und der Zünder?", KUBUS, "Der war in der Uhr eingebaut, die der Wecker weckt. Egal. Jetzt verschläft der Baron wenigstens.")); }).baum(2, -1, "a_schatten"));

        // ---------- Finale
        a.add(new StoryMission("a_nebel", 10, true, "Der Nebel lichtet sich", ZWICKY, 150000, "Über dem Bürgliberg hängen Nebelmaschinen. In einer Stunde wird unterschrieben. Nimm den Wagen, die Uhr und etwas Haltung mit.", "Die Löcher gehören wieder allen. Das Amt ist stolz und zahlt sogar das Benzin.", (m, o) -> { Weltapero wa = Weltapero.get(o.w); m
                .s(new Hol(wagen(m, () -> o.strasse(o.werkstatt), true), "Steig in den Gletscher").dazu(ZWICKY, "Es ist so weit. Der Nebel steigt. Retten Sie die Löcher, 0,7!"))
                .s(new Ringe(() -> { Array<Vector3> l = new Array<>(); for (int i = 0; i < 6; i++) l.add(new Vector3(wa.x + MathUtils.sinDeg(i * 60 + 20) * 105, 78 + i % 3 * 22, wa.z + MathUtils.cosDeg(i * 60 + 20) * 105)); return l; }, "Ramm die Nebelmaschinen am Himmel", 420, true).halt().dazu(KUBUS, "Einfach mitten hindurch! Das Auto hält das aus. Der Lack nicht, aber der Lack ist auch nur ein Mensch."))
                .s(new Gehe(berg(m, 4), 11, "Lande auf dem Helipad").wagen())
                .s(new Tu(() -> { wa.gib(12, "Agent"); o.w.player.armor = 100; }))
                .s(new Kampf(berg(m, 1), 1, 4, 2, "Räum den Eingang zum Saal").halt())
                .s(new Knack(berg(m, 6), true, 2, 3, "die letzte Maschine hinter der Bühne"))
                .s(stelle(m, NEBEL, berg(m, 2)))
                .s(new Rede(NEBEL, "Sie kommen zu spät, Bohne! Gleich gehört mir jedes Loch der Welt!", DU, "Auch das in Ihrem Plan?", NEBEL, "Welches Loch in meinem Plan?", DU, "Seite 41. Wer die Löcher besitzt, haftet für alles, was hindurchfällt.", NEBEL, "Auch für, für die Steuerlöcher? Nein! Mein Wagen! Sofort!").halt())
                .s(new Tu(() -> m.ohne(NEBEL)))
                .s(new Jagd(() -> o.fahrbahn(wa.x, wa.z, 200, 420, 75), "luxury", "den Baron", 34, 900).halt().dazu(ZWICKY, "Er flieht ins Tal! Nehmen Sie den Gletscher!"))
                .s(new Tu(() -> { Markt.get(o.w).ereignis("KÄSELÖCHER GERETTET", Markt.ESSEN, 1); Politik.get(o.w).beliebter(15); ch.blockcity.missions.Achievements.gib(o.w, "Nullkommasieben"); }))
                .s(new Rede(NEBEL, "Ich hätte es geschafft! Wenn Sie nicht gewesen wären! Und die Grammatik!", ZWICKY, "Der Baron kommt in ein Heim für pensionierte Bösewichte. Mit Seesicht.", ZWICKY, "Die Welt schuldet Ihnen etwas, 0,7. Wir haben gesammelt. Es reicht für eine Fonduegabel.", DU, "Gerührt?", ZWICKY, "Nein. Geschüttelt.")); }).baum(4, 0, "a_luft", "a_kaffee", "a_container"));
    }
    /** Acht Ringe zwischen den Hochhäusern hinaus Richtung Berg. */
    private static Array<Vector3> luftweg(Orte o) {
        Array<Vector3> l = new Array<>(); Vector3 v = o.strasse(o.werkstatt); GameWorld w = o.w; float h = 0; for (var b : w.city.buildings) if (!b.weg && Math.hypot((b.x0 + b.x1) * 4 - v.x, (b.z0 + b.z1) * 4 - v.z) < 420) h = Math.max(h, b.height);
        for (int i = 0; i < 8; i++) { float a = i * .72f, r = 90 + i * 26; float x = v.x + MathUtils.sin(a) * r, z = v.z + MathUtils.cos(a) * r, frei = 0; for (var b : w.city.buildings) if (!b.weg && x > b.x0 * 8 - 16 && x < b.x1 * 8 + 16 && z > b.z0 * 8 - 16 && z < b.z1 * 8 + 16) frei = Math.max(frei, b.height); l.add(new Vector3(x, Math.max(48 + i % 3 * 12, Math.min(h + 20, frei + 18)), z)); }
        return l;
    }
}
