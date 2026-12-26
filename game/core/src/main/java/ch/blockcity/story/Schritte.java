package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.Activities;
import ch.blockcity.activities.Gangster;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.innen.Ding;
import ch.blockcity.innen.InnenSystem;
import ch.blockcity.innen.Stockwerke;
import ch.blockcity.innen.Tuer;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.RoadDriver;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Alle Arten von Schritten, aus denen ich die Missionen zusammensetze. */
final class Schritte {
    private Schritte() { }

    private static final Color GOLD = new Color(1f, 0.85f, 0.2f, 1);

    static void hin(GameWorld w, float x, float y, float z) {
        Player p = w.player;
        p.pos.set(x, y, z); p.vel.setZero();
        if (p.vehicle != null) { p.vehicle.pos.set(x, y, z); p.vehicle.speed = 0; p.vehicle.vel.setZero(); }
        w.camera.snapTo(w);
    }
    /** Höhe eines Ziels: Auf Dächern und Terrassen gibt der Ort sie selber vor. */
    static float boden(GameWorld w, Vector3 z) { return z.y > .5f ? z.y : w.groundHeight(z.x, z.z, 0); }
    private static boolean zuFuss(GameWorld w) { return w.player.vehicle == null && !w.player.dead; }
    private static void raus(GameWorld w) { if (w.player.vehicle != null) w.player.exitVehicle(w); }

    /** Eingang des geladenen Raums. Oben zeigt er in die Gegenrichtung der Haustür. */
    private static Tuer innen(GameWorld w) { return InnenSystem.get(w).raum().t; }

    /** Etwas sofort erledigen: Truppe ändern, Tageszeit setzen, Fahndung auslösen. */
    static final class Tu extends Schritt {
        private final Runnable was;
        Tu(Runnable was) { this.was = was; }
        @Override boolean lauf(float dt) { was.run(); return true; }
    }

    /** Gespräch, bei dem ich warte, bis alles gesagt ist. */
    static final class Rede extends Schritt {
        private final Object[] saetze;
        Rede(Object... saetze) { this.saetze = saetze; }
        @Override void start() { m.sys.sage(saetze); m.objective = "Hör zu (antippen für weiter)"; }
        @Override boolean lauf(float dt) { return m.sys.saetze.size == 0; }
        @Override void probe(Controls c, float dt) { if (t % 1.5f < dt && t > 1.5f) m.sys.weiter(); }
    }

    /** Entscheidung, die sich die Geschichte merkt. Je Antwort: Beschriftung, Zusatz, Wert. */
    static final class Wahl extends Schritt {
        private final String was, titel, frage; private final String[] antworten;
        private boolean gewaehlt;
        Wahl(String was, String titel, String frage, String... antworten) { this.was = was; this.titel = titel; this.frage = frage; this.antworten = antworten; }
        @Override void start() { m.objective = "Entscheide dich"; gewaehlt = false; }
        @Override boolean lauf(float dt) {
            if (gewaehlt) return true;
            if (m.sys.saetze.size > 0 || MenuUi.isOpen()) return false;
            MenuPanel p = new MenuPanel(titel);
            p.text = frage;
            for (int i = 0; i < antworten.length; i += 3) {
                String wert = antworten[i + 2];
                p.add(antworten[i], antworten[i + 1], q -> { m.sys.wahl(was, wert); gewaehlt = true; MenuUi.close(); });
            }
            MenuUi.open(p);
            return false;
        }
        @Override void probe(Controls c, float dt) {
            if (!MenuUi.isOpen()) return;
            String e = System.getenv("BLOCKCITY_WAHL");
            MenuUi.current().select(e == null ? 0 : Integer.parseInt(e));
        }
    }

    /** Zu einem Punkt gehen oder fahren. Mit wagen muss ich im Auto der Mission ankommen. */
    static class Gehe extends Schritt {
        final Supplier<Vector3> wo; final float r; final String text;
        boolean wagen; float frist = -1; boolean stehen;
        Vector3 z;
        Gehe(Supplier<Vector3> wo, float r, String text) { this.wo = wo; this.r = r; this.text = text; }
        Gehe wagen() { wagen = true; stehen = true; return this; }
        Gehe frist(float s) { frist = s; return this; }
        @Override void start() { z = wo.get(); m.timer = frist; }
        @Override boolean lauf(float dt) {
            Player p = w.player;
            if (wagen && m.wagen != null) {
                if (m.wagen.dead || m.wagen.removed) { m.scheitern("Der Wagen ist hin."); return false; }
                if (p.vehicle != m.wagen) { m.objective = "Zurück zum Wagen!"; m.ziel(m.wagen.pos.x, m.wagen.pos.z, 3f); return false; }
            } else if (wagen && p.vehicle == null) { m.objective = "Besorg dir ein Fahrzeug"; m.keinZiel(); return false; }
            m.objective = text;
            m.ziel(z.x, z.z, r);
            if (m.weit(z.x, z.z) > r || Math.abs(p.pos.y - w.groundHeight(z.x, z.z, p.pos.y)) > 4f) return false;
            if (stehen && m.tempo() > 4f) { m.objective = "Halt an"; return false; }
            return true;
        }
        @Override void probe(Controls c, float dt) {
            if (wagen && m.wagen != null && w.player.vehicle != m.wagen) { w.player.enterVehicle(w, m.wagen); return; }
            if (wagen && w.player.vehicle == null) { w.player.enterVehicle(w, VehicleSpawner.spawnCar(w, "car", w.player.pos.x, w.player.pos.z, 0, null)); return; }
            if (t > 1.5f) hin(w, z.x, boden(w, z), z.z);
        }
    }

    /** Ein bestimmtes Haus betreten, auch in einem oberen Stock. */
    static final class Haus extends Schritt {
        private final Tuer t0; private final int stock; private final String was;
        Haus(Tuer t, int stock, String was) { t0 = t; this.stock = stock; this.was = was; }
        static boolean drin(GameWorld w, Tuer t, int stock) {
            InnenSystem in = InnenSystem.get(w);
            return in.raum() != null && in.raum().t.nr == t.nr && in.raum().t.stock == stock && in.spielerDrin();
        }
        @Override boolean lauf(float dt) {
            if (drin(w, t0, stock)) return true;
            InnenSystem in = InnenSystem.get(w);
            boolean imHaus = in.raum() != null && in.raum().t.nr == t0.nr && in.spielerDrin();
            boolean aufDach = w.player.pos.y > t0.haus.height - 1 && m.weit(Stockwerke.dachX(t0), Stockwerke.dachZ(t0)) < 40;
            if (imHaus || aufDach) {
                m.keinZiel();
                m.objective = was + ": " + (stock == 0 ? "ins Erdgeschoss" : "in den " + Stockwerke.name(stock)) + (Stockwerke.lift(t0) ? " (Lift)" : " (Treppe)");
            } else { m.objective = was; m.ziel(t0.x - t0.nx * 1.6f, t0.z - t0.nz * 1.6f, 2f); }
            return false;
        }
        @Override void probe(Controls c, float dt) {
            raus(w);
            InnenSystem in = InnenSystem.get(w);
            if (stock == 0 && t0.haus.height > 3 && w.player.pos.y > 2.5f && in.raum() != null && in.raum().t.nr == t0.nr) { if (t % 2 < dt) in.fahre(t0, 0); return; }
            if (!drin(w, t0, 0)) {
                if (w.player.pos.y > t0.haus.height - 1) { if (t % 2 < dt) in.fahre(t0, stock); return; }
                if (t % 2 < dt) hin(w, t0.weltX(0, 1.3f), 0, t0.weltZ(0, 1.3f));
                return;
            }
            if (t % 2 < dt) in.fahre(t0, stock);
        }
    }

    /** Aus dem Haus hinaus auf die Strasse. */
    static final class Raus extends Schritt {
        private final String text;
        Raus(String text) { this.text = text; }
        @Override boolean lauf(float dt) { m.objective = text; return !InnenSystem.get(w).spielerDrin() && w.player.pos.y < 4f; }
        @Override void probe(Controls c, float dt) {
            if (t < 1.5f) return;
            InnenSystem in = InnenSystem.get(w);
            Tuer q = in.raum() == null ? null : in.raum().t;
            if (q == null) return;
            if (q.stock > 0) { if (t % 2 < dt) in.fahre(q.unten, 0); return; }
            hin(w, q.x - q.nx * 3, 0, q.z - q.nz * 3);
        }
    }

    /** Jemanden treffen. Im Haus steht die Person hinten im Raum, draussen am angegebenen Ort. */
    static final class Treffe extends Schritt {
        private final Person wer; private final Tuer tuer; private final int stock; private final Supplier<Vector3> wo;
        private final Vector3 z = new Vector3();
        private boolean da;
        Treffe(Person wer, Tuer t, int stock) { this.wer = wer; tuer = t; this.stock = stock; wo = null; }
        Treffe(Person wer, Supplier<Vector3> wo) { this.wer = wer; tuer = null; stock = 0; this.wo = wo; }
        @Override boolean lauf(float dt) {
            if (tuer != null && !Haus.drin(w, tuer, stock)) { m.objective = "Geh wieder hinein"; m.ziel(tuer.x - tuer.nx * 1.6f, tuer.z - tuer.nz * 1.6f, 2f); return false; }
            if (!da) {
                da = true;
                if (tuer != null) InnenSystem.get(w).punkt(0.55f, z); else { z.set(wo.get()); z.y = boden(w, z); }
                m.stelle(wer, z.x, z.y, z.z).yaw = tuer != null ? innen(w).yaw() + MathUtils.PI : 0;
            }
            Figur f = m.figur(wer);
            if (f != null) z.set(f.pos);
            m.objective = "Sprich mit " + wer.name;
            m.targetPillar = tuer == null;
            m.ziel(z.x, z.y, z.z, 2.6f);
            return w.player.pos.dst(z) < 3f && zuFuss(w);
        }
        @Override void probe(Controls c, float dt) {
            raus(w);
            if (tuer != null && !Haus.drin(w, tuer, stock)) { // hinausgedrängt: wieder hinein
                if (t % 2 < dt) { if (Haus.drin(w, tuer.unten == null ? tuer : tuer.unten, 0) && stock > 0) InnenSystem.get(w).fahre(tuer, stock); else hin(w, tuer.weltX(0, 1.3f), 0, tuer.weltZ(0, 1.3f)); }
                return;
            }
            if (da && t > 1) hin(w, z.x + (tuer != null ? -innen(w).nx * 1.8f : 1.8f), z.y, z.z + (tuer != null ? -innen(w).nz * 1.8f : 0));
        }
    }

    /** Ein Fahrzeug steht bereit, ich steige ein. */
    static final class Hol extends Schritt {
        private final Supplier<Vehicle> neu; private final String text;
        private Vehicle v;
        Hol(Supplier<Vehicle> neu, String text) { this.neu = neu; this.text = text; }
        @Override void start() { v = neu.get(); m.merke(v); }
        @Override boolean lauf(float dt) {
            if (v.dead) { m.scheitern("Das Fahrzeug ist hin."); return false; }
            m.objective = text; m.ziel(v.pos.x, v.pos.y, v.pos.z, 3f);
            return w.player.vehicle == v;
        }
        @Override void probe(Controls c, float dt) { if (t < 1.5f) return; if (w.player.vehicle != null) raus(w); else { hin(w, v.pos.x + 2.5f, w.groundHeight(v.pos.x, v.pos.z, 0), v.pos.z); w.player.enterVehicle(w, v); } }
    }

    /** Einem Auto unauffällig folgen: nicht zu nah und nicht zu weit weg. */
    static final class Beschatten extends Schritt {
        private final Supplier<Vector3> wo; private final String wen; private final float dauer;
        private Car auto; private RoadDriver fahrer; private float dran, verdacht, weg;
        Beschatten(Supplier<Vector3> wo, String wen, float dauer) { this.wo = wo; this.wen = wen; this.dauer = dauer; }
        @Override void start() {
            Vector3 q = wo.get();
            auto = VehicleSpawner.spawnCar(w, "luxury", q.x, q.z, Places.roadYaw(w.city, q.x, q.z), new Color(0.12f, 0.14f, 0.2f, 1));
            m.nebenbei(auto); RoadDriver.makeDriver(w, auto);
            fahrer = new RoadDriver(auto); fahrer.cruise = 10.5f;
            dran = verdacht = weg = 0; m.targetPillar = false; m.targetColor.set(0.5f, 0.8f, 1f, 1);
        }
        @Override boolean lauf(float dt) {
            float d = m.weit(auto.pos.x, auto.pos.z);
            m.ziel(auto.pos.x, auto.pos.z, 1f);
            if (auto.dead) { m.scheitern(wen + " solltest du nur beobachten."); return false; }
            if (dran == 0 && d > 95) { m.objective = "Fahr zum Auto von " + wen; auto.updateIdle(w, dt); return false; }
            fahrer.update(w, dt, null, 1f);
            verdacht = MathUtils.clamp(verdacht + (d < 13 ? dt * 0.3f : -dt * 0.12f), 0, 1);
            weg = d > 120 ? weg + dt : 0;
            if (verdacht >= 1) { m.scheitern(wen + " hat dich bemerkt."); return false; }
            if (weg > 6) { m.scheitern("Du hast " + wen + " verloren."); return false; }
            if (d < 100) dran += dt;
            m.progress = Math.min(1, dran / dauer);
            m.objective = d < 13 ? "Zu nah! Lass dich zurückfallen" : d > 95 ? "Zu weit weg! Schliess auf" : "Folge " + wen + " mit Abstand";
            m.info = "Verdacht: " + Math.round(verdacht * 100) + " %";
            return dran >= dauer;
        }
        Vector3 ort() { return auto.pos; }
        @Override void probe(Controls c, float dt) {
            if (w.player.vehicle == null) { w.player.enterVehicle(w, VehicleSpawner.spawnCar(w, "car", w.player.pos.x, w.player.pos.z, 0, null)); return; }
            float x = auto.pos.x - auto.forwardX() * 38, z = auto.pos.z - auto.forwardZ() * 38;
            float d = m.weit(auto.pos.x, auto.pos.z);
            if (d > 60 || d < 16) { Vector3 q = Places.nearestRoad(w.city, x, z, new Vector3()); hin(w, q.x, 0, q.z); }
        }
    }

    /** Ein flüchtendes Fahrzeug stoppen. */
    static final class Jagd extends Schritt {
        private final Supplier<Vector3> wo; private final String art, was; private final float tempo, leben;
        private Car auto; private RoadDriver fahrer; private Character mann; private float weg;
        Jagd(Supplier<Vector3> wo, String art, String was, float tempo, float leben) { this.wo = wo; this.art = art; this.was = was; this.tempo = tempo; this.leben = leben; }
        @Override void start() {
            Vector3 q = wo.get();
            auto = VehicleSpawner.spawnCar(w, art, q.x, q.z, Places.roadYaw(w.city, q.x, q.z), null);
            auto.maxHealth = auto.health = leben;
            m.nebenbei(auto); mann = RoadDriver.makeDriver(w, auto);
            fahrer = new RoadDriver(auto); fahrer.cruise = tempo; weg = 0;
            m.targetPillar = false; m.targetColor.set(1f, 0.35f, 0.25f, 1);
        }
        @Override boolean lauf(float dt) {
            float d = m.weit(auto.pos.x, auto.pos.z);
            m.ziel(auto.pos.x, auto.pos.z, 1f);
            if (auto.dead || auto.exploded) { auto.driver = null; mann.vehicle = null; m.progress = -1; m.ort.set(auto.pos); return true; }
            fahrer.update(w, dt, d < 160 ? w.player.pos : null, d < 160 ? 1f : 0.6f);
            weg = d > 420 ? weg + dt : 0;
            if (weg > 8) { m.scheitern(was + " ist entwischt."); return false; }
            m.objective = "Stopp " + was + ": rammen oder schiessen";
            m.progress = Math.max(0, auto.health / auto.maxHealth);
            return false;
        }
        @Override void probe(Controls c, float dt) {
            if (t < 2) return;
            if (m.weit(auto.pos.x, auto.pos.z) > 25) hin(w, auto.pos.x + 12, w.groundHeight(auto.pos.x, auto.pos.z, 0), auto.pos.z);
            if (t % 0.5f < dt) CombatUtil.applyDamage(w, auto, auto.maxHealth / 12, w.player);
        }
    }

    /** Bandenmitglieder ausschalten, in Wellen. Mit stock kämpfe ich im Haus. */
    static final class Kampf extends Schritt {
        private final Supplier<Vector3> wo; private final int bande, anzahl, wellen; private final String text;
        private Tuer haus; private int stock;
        private int welle; private final Array<Gangster> leute = new Array<>(); private Vector3 z;
        Kampf(Supplier<Vector3> wo, int bande, int anzahl, int wellen, String text) { this.wo = wo; this.bande = bande; this.anzahl = anzahl; this.wellen = wellen; this.text = text; }
        Kampf im(Tuer t, int stock) { haus = t; this.stock = stock; return this; }
        @Override void start() { welle = 0; leute.clear(); z = null; }
        private void neueWelle() {
            welle++; leute.clear();
            if (haus != null) z = InnenSystem.get(w).punkt(0.75f, new Vector3());
            leute.addAll(Activities.get(w).gangs.spawnWar(w, bande, z.x, z.z, anzahl)); if (haus == null && z.y > 5) for (Gangster g : leute) g.pos.set(z.x + MathUtils.random(-5f, 5f), z.y, z.z + MathUtils.random(-5f, 5f)); // auf dem Trägerdeck
            if (haus == null) return;
            InnenSystem in = InnenSystem.get(w);
            for (int i = 0; i < leute.size; i++) in.punkt(0.95f - 0.5f * i / Math.max(1, leute.size - 1), leute.get(i).pos);
        }
        @Override boolean lauf(float dt) {
            if (haus != null && !Haus.drin(w, haus, stock)) {
                m.objective = "Zurück ins Haus"; m.ziel(haus.x - haus.nx * 1.6f, haus.z - haus.nz * 1.6f, 2);
                if (welle > 0 && InnenSystem.get(w).raum() == null) { for (Gangster g : leute) g.removed = true; leute.clear(); welle = 0; }
                return false;
            }
            if (haus == null && z == null) z = wo.get();
            if (leute.size == 0) {
                if (haus == null && m.weit(z.x, z.z) > 75) { m.objective = text; m.ziel(z.x, z.z, 6); return false; }
                neueWelle();
            }
            // Wer zu weit wegläuft, muss die Welle nochmal spielen
            for (Gangster g : leute) if (g.removed && !g.dead) { for (Gangster q : leute) q.removed = true; leute.clear(); welle--; return false; }
            int leben = 0; Gangster nah = null; float best = 1e9f;
            m.extra.clear();
            for (Gangster g : leute) {
                if (g.dead || g.removed) continue;
                leben++; m.extra.add(g.pos);
                float d = g.pos.dst2(w.player.pos);
                if (d < best) { best = d; nah = g; }
            }
            if (leben == 0) {
                if (welle >= wellen) { m.extra.clear(); return true; }
                neueWelle(); w.toast("Noch mehr von denen!", 2f, new Color(1f, 0.5f, 0.4f, 1));
                return false;
            }
            m.objective = text; m.info = "Noch " + leben + (wellen > 1 ? ", Welle " + welle + " / " + wellen : "");
            m.targetPillar = false; m.targetColor.set(1f, 0.35f, 0.25f, 1);
            m.ziel(nah.pos.x, nah.pos.y, nah.pos.z, 1);
            return false;
        }
        @Override void ende() { m.info = null; }
        @Override void probe(Controls c, float dt) {
            w.player.health = w.player.maxHealth;
            if (leute.size == 0) { if (z != null && t > 1) hin(w, z.x + 14, 0, z.z); return; }
            if (t % 1.2f < dt) for (Gangster g : leute) if (!g.dead) { CombatUtil.applyDamage(w, g, 40, w.player); break; }
        }
    }

    /** Ein Foto machen: nah genug sein, Kamera drauf halten, FOTO tippen. */
    static final class Foto extends Schritt {
        private final Supplier<Vector3> wo; private final float weit; private final String was;
        private Vector3 z; private boolean statue;
        private static final Color STEIN = new Color(0.85f, 0.85f, 0.82f, 1);
        /** Zeigt am Zielort ein goldenes Ausstellungsstück. */
        Foto statue() { statue = true; return this; }
        @Override void zeichne(RenderContext ctx, MarkerRenderer mr) {
            if (!statue || !InnenSystem.get(w).spielerDrin()) return;
            mr.box(ctx, z.x, z.y + 0.4f, z.z, 0, 0.5f, 0.8f, 0.5f, STEIN);
            mr.box(ctx, z.x, z.y + 0.98f, z.z, 0.6f, 0.3f, 0.3f, 0.3f, GOLD);
        }
        Foto(Supplier<Vector3> wo, float weit, String was) { this.wo = wo; this.weit = weit; this.was = was; }
        @Override void start() { z = wo.get(); }
        private float blick() {
            Vector3 a = w.camera.cam.position, r = w.camera.cam.direction;
            float dx = z.x - a.x, dz = z.z - a.z, l = (float) Math.sqrt(dx * dx + dz * dz) * (float) Math.sqrt(r.x * r.x + r.z * r.z);
            return l < 0.01f ? 1 : (dx * r.x + dz * r.z) / l;
        }
        @Override boolean lauf(float dt) {
            m.ziel(z.x, z.y, z.z, weit); m.targetPillar = z.y < 1;
            float d = m.weit(z.x, z.z);
            if (d > weit || z.y > 3 && Math.abs(w.player.pos.y - z.y) > 9) { m.objective = "Geh näher an " + was; return false; }
            if (w.player.vehicle != null) { m.objective = "Steig aus, um zu fotografieren"; return false; }
            if (blick() < 0.86f) { m.objective = "Dreh die Kamera zu " + was; return false; }
            m.objective = "Fotografiere " + was;
            w.player.claimAction("FOTO");
            if (!w.controls.actionPressed) return false;
            w.controls.actionPressed = false; m.sys.blitz = 1; AudioSystem.play(w, "foto", 0.9f);
            return true;
        }
        @Override void probe(Controls c, float dt) {
            raus(w);
            if (t > 1 && t % 1 < dt) {
                InnenSystem in = InnenSystem.get(w);
                if (statue) { if (in.raum() != null) { Tuer q = in.raum().t; if (m.weit(z.x, z.z) > 4 || !in.spielerDrin()) hin(w, z.x - q.nx * 3, z.y, z.z - q.nz * 3); } }
                else if (z.y > 3) { for (int i = 0; i < 12; i++) { float x = z.x + MathUtils.sinDeg(i * 30) * weit * .5f, q = z.z + MathUtils.cosDeg(i * 30) * weit * .5f; if (Math.abs(w.groundHeight(x, q, z.y + 1) - z.y) < 1.2f) { hin(w, x, z.y, q); break; } } }
                else if (m.weit(z.x, z.z) > weit * 0.85f) { Vector3 q = Places.nearestWalkable(w.city, z.x + weit * 0.5f, z.z, new Vector3()); hin(w, q.x, 0, q.z); }
                w.camera.yaw = MathUtils.atan2(z.x - w.player.pos.x, z.z - w.player.pos.z);
            }
            if (blick() > 0.86f && t > 1.5f) c.actionPressed = true;
        }
    }

    /** Die Polizei abschütteln. hitze löst vorher die passende Fahndung aus. */
    static final class Weg extends Schritt {
        private final float hitze; private boolean gesehen; private float ruhig;
        Weg(float hitze) { this.hitze = hitze; }
        @Override void start() { if (hitze > 0) WantedSystem.addHeat(w, hitze, hitze); gesehen = false; ruhig = 0; }
        @Override boolean lauf(float dt) {
            if (w.wantedLevel > 0) { gesehen = true; ruhig = 0; m.objective = "Häng die Polizei ab"; return false; }
            m.objective = "Bleib unauffällig";
            ruhig += dt;
            return ruhig > (gesehen ? 1.5f : 2.5f);
        }
        @Override void probe(Controls c, float dt) { w.player.health = w.player.maxHealth; if (t > 2.5f) WantedSystem.clear(w); }
    }

    /** Einen Gegenstand mitnehmen, im Haus oder draussen. */
    static final class Nimm extends Schritt {
        private final Tuer haus; private final int stock; private final Supplier<Vector3> wo; private final String was, knopf; private final int farbe; private final float tiefe;
        private final Vector3 z = new Vector3(); private boolean da; private final Color c1 = new Color(), sockel = new Color(0.85f, 0.85f, 0.82f, 1);
        Nimm(Tuer haus, int stock, float tiefe, String was, String knopf, int farbe) { this.haus = haus; this.stock = stock; this.tiefe = tiefe; wo = null; this.was = was; this.knopf = knopf; this.farbe = farbe; }
        Nimm(Supplier<Vector3> wo, String was, String knopf, int farbe) { haus = null; stock = 0; tiefe = 0; this.wo = wo; this.was = was; this.knopf = knopf; this.farbe = farbe; }
        @Override boolean lauf(float dt) {
            if (haus != null && !Haus.drin(w, haus, stock)) { m.objective = "Geh wieder hinein"; m.ziel(haus.x - haus.nx * 1.6f, haus.z - haus.nz * 1.6f, 2); return false; }
            if (!da) {
                da = true;
                if (haus != null) InnenSystem.get(w).punkt(tiefe, z); else { z.set(wo.get()); z.y = boden(w, z); }
            }
            m.objective = "Hol " + was; m.targetPillar = haus == null; m.ziel(z.x, z.y, z.z, 1.8f);
            if (!zuFuss(w) || w.player.pos.dst(z) > 2.1f) return false;
            w.player.claimAction(knopf);
            if (!w.controls.actionPressed) return false;
            w.controls.actionPressed = false; AudioSystem.play(w, "pickup", 0.8f);
            return true;
        }
        @Override void zeichne(RenderContext ctx, MarkerRenderer mr) {
            if (!da || haus != null && !InnenSystem.get(w).spielerDrin()) return;
            c1.set((farbe >> 16 & 255) / 255f, (farbe >> 8 & 255) / 255f, (farbe & 255) / 255f, 1);
            mr.box(ctx, z.x, z.y + 0.4f, z.z, 0, 0.5f, 0.8f, 0.5f, sockel);
            mr.box(ctx, z.x, z.y + 0.98f + 0.04f * MathUtils.sin(t * 2), z.z, t * 0.8f, 0.3f, 0.3f, 0.3f, c1);
        }
        @Override void probe(Controls c, float dt) {
            raus(w); w.player.health = w.player.maxHealth;
            if (da && t > 1) { if (w.player.pos.dst(z) > 1.8f) { float dx = haus != null ? -innen(w).nx : 1, dz = haus != null ? -innen(w).nz : 0; hin(w, z.x + dx * 1.3f, z.y, z.z + dz * 1.3f); } else c.actionPressed = true; }
        }
    }

    /** Schloss oder Code knacken, im Haus oder vor einer Tür. */
    static final class Knack extends Schritt {
        private final Tuer haus; private final int stock; private final Supplier<Vector3> wo; private final boolean code; private final int stufe, erlaubt; private final String was;
        private final Vector3 z = new Vector3(); private boolean da; private Knacken k; private float warte;
        private final Color grau = new Color(0.3f, 0.34f, 0.4f, 1), rot = new Color(0.9f, 0.3f, 0.2f, 1);
        Knack(Tuer haus, int stock, boolean code, int stufe, int erlaubt, String was) { this.haus = haus; this.stock = stock; wo = null; this.code = code; this.stufe = stufe; this.erlaubt = erlaubt; this.was = was; }
        Knack(Supplier<Vector3> wo, boolean code, int stufe, int erlaubt, String was) { haus = null; stock = 0; this.wo = wo; this.code = code; this.stufe = stufe; this.erlaubt = erlaubt; this.was = was; }
        @Override boolean lauf(float dt) {
            if (haus != null && !Haus.drin(w, haus, stock)) { m.sys.knacken = null; k = null; m.objective = "Geh wieder hinein"; m.ziel(haus.x - haus.nx * 1.6f, haus.z - haus.nz * 1.6f, 2); return false; }
            if (!da) { da = true; if (haus != null) InnenSystem.get(w).punkt(0.9f, z); else { z.set(wo.get()); z.y = boden(w, z); } }
            m.objective = "Knack " + was; m.targetPillar = haus == null; m.ziel(z.x, z.y, z.z, 1.8f);
            if (k != null) {
                m.info = "Fehler: " + k.fehler + " / " + erlaubt;
                if (k.fertig) { m.sys.knacken = null; m.info = null; return true; }
                if (k.fehler >= erlaubt) {
                    m.sys.knacken = null; k = null; warte = 4; m.info = null;
                    WantedSystem.addHeat(w, 2f, 2f); w.toast("Alarm! Versuch es gleich nochmal", 3f, new Color(1f, 0.4f, 0.3f, 1));
                } else if (k.zu || m.weit(z.x, z.z) > 4) { m.sys.knacken = null; k = null; m.info = null; }
                return false;
            }
            warte -= dt;
            if (warte > 0 || !zuFuss(w) || w.player.pos.dst(z) > 2.3f) return false;
            w.player.claimAction("KNACKEN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; k = m.sys.knacken = new Knacken(code, stufe); }
            return false;
        }
        @Override void ende() { m.sys.knacken = null; }
        @Override void zeichne(RenderContext ctx, MarkerRenderer mr) {
            if (!da || haus == null || !InnenSystem.get(w).spielerDrin()) return;
            Tuer q = innen(w);
            mr.box(ctx, z.x, z.y + 0.6f, z.z, q.yaw(), 0.8f, 1.2f, 0.6f, grau);
            mr.box(ctx, z.x - q.nx * 0.31f, z.y + 0.85f, z.z - q.nz * 0.31f, q.yaw(), 0.3f, 0.22f, 0.04f, rot);
        }
        @Override void probe(Controls c, float dt) {
            raus(w); w.player.health = w.player.maxHealth;
            if (k == null) {
                if (da && t > 1) { if (w.player.pos.dst(z) > 2f) hin(w, z.x + (haus != null ? -innen(w).nx * 1.6f : 1), z.y, z.z + (haus != null ? -innen(w).nz * 1.6f : 0)); else c.actionPressed = true; }
                return;
            }
            if (t < 3) return; // kurz stehen lassen, damit das Spiel im Bild ist
            if (code) { if (!k.zeigtNoch() && t % 0.3f < dt) k.tippe(w, k.naechste()); }
            else if (k.trifft() && t % 0.4f < dt) c.actionPressed = true;
        }
    }

    /** Den Tresor der Bank leeren. Leise geht er ohne Alarm auf, laut breche ich ihn mit gezogener Waffe auf. */
    static final class Raub extends Schritt {
        private final Tuer t0; private final int buendel; private final boolean leise; private boolean frisch;
        Raub(Tuer t, int buendel, boolean leise) { t0 = t; this.buendel = buendel; this.leise = leise; }
        @Override void start() { frisch = false; }
        @Override boolean lauf(float dt) {
            InnenSystem in = InnenSystem.get(w);
            if (!Haus.drin(w, t0, 0)) { m.objective = "Geh in den Tresorraum der Bank"; m.ziel(t0.x - t0.nx * 1.6f, t0.z - t0.nz * 1.6f, 2); return false; }
            if (!frisch) { frisch = true; if (leise) in.tresorAuf(); else if (!in.raubLaeuft()) in.frisch(); }
            int alle = 0, weg = 0; Ding tresor = null, nah = null;
            for (Ding d : in.raum().dinge) {
                if (d.art == Ding.Art.TRESOR) tresor = d;
                if (d.art != Ding.Art.BUENDEL) continue;
                alle++; if (d.weg) weg++; else if (nah == null || w.player.pos.dst2(d.x, d.y, d.z) < w.player.pos.dst2(nah.x, nah.y, nah.z)) nah = d;
            }
            m.targetPillar = false;
            if (!in.offenerTresor()) {
                m.objective = "Zieh die Waffe und brich den Tresor auf (Knopf halten)";
                if (tresor != null) m.ziel(tresor.x, tresor.y, tresor.z, 1);
                return tresor == null;
            }
            int soll = Math.min(buendel, alle);
            m.objective = "Sack das Geld ein"; m.info = "Bündel: " + weg + " / " + soll;
            if (nah != null) m.ziel(nah.x, nah.y, nah.z, 1);
            return weg >= soll;
        }
        @Override void ende() { m.info = null; }
        @Override void probe(Controls c, float dt) {
            w.player.health = w.player.maxHealth;
            InnenSystem in = InnenSystem.get(w);
            if (!Haus.drin(w, t0, 0)) { raus(w); if (t % 2 < dt) hin(w, t0.weltX(0, 1.3f), 0, t0.weltZ(0, 1.3f)); return; }
            ProbeHand.benutze(w, c, in, in.offenerTresor() ? Ding.Art.BUENDEL : Ding.Art.TRESOR, t, dt);
        }
    }

    /** Jemanden aus der Zelle holen. */
    static final class Zelle extends Schritt {
        private final Tuer t0; private final Person wer; private boolean frisch;
        Zelle(Tuer t, Person wer) { t0 = t; this.wer = wer; }
        @Override boolean lauf(float dt) {
            InnenSystem in = InnenSystem.get(w);
            if (!Haus.drin(w, t0, 0)) { m.objective = "Geh in den Polizeiposten"; m.ziel(t0.x - t0.nx * 1.6f, t0.z - t0.nz * 1.6f, 2); return false; }
            if (!frisch) { frisch = true; if (!in.raubLaeuft()) in.frisch(); }
            Ding zelle = null;
            for (Ding d : in.raum().dinge) if (d.art == Ding.Art.ZELLE) zelle = d;
            m.targetPillar = false; m.objective = "Zieh die Waffe und öffne die Zelle (Knopf halten)";
            if (zelle != null) m.ziel(zelle.x, zelle.y, zelle.z, 1);
            if (zelle != null && !in.offenerTresor()) return false;
            in.haeftlingWeg(); m.mit(wer);
            return true;
        }
        @Override void probe(Controls c, float dt) {
            w.player.health = w.player.maxHealth;
            if (!Haus.drin(w, t0, 0)) { raus(w); if (t % 2 < dt) hin(w, t0.weltX(0, 1.3f), 0, t0.weltZ(0, 1.3f)); return; }
            ProbeHand.benutze(w, c, InnenSystem.get(w), Ding.Art.ZELLE, t, dt);
        }
    }

    /** Punkte einsammeln oder abfahren. Mit reihe gilt die Reihenfolge wie im Rennen. */
    static final class Sammle extends Schritt {
        private final Supplier<Array<Vector3>> wo; private final String text; private final float r, frist; private final boolean reihe, fahren;
        private final Color kiste = new Color(0.6f, 0.42f, 0.22f, 1);
        private boolean saecke;
        private Array<Vector3> p; private int alle;
        Sammle(Supplier<Array<Vector3>> wo, String text, float r, float frist, boolean reihe, boolean fahren) { this.wo = wo; this.text = text; this.r = r; this.frist = frist; this.reihe = reihe; this.fahren = fahren; }
        Sammle saecke() { saecke = true; return this; }
        @Override void start() { p = wo.get(); alle = p.size; m.timer = frist; m.targetColor.set(0.3f, 0.8f, 1f, 1); m.targetPillar = !reihe; }
        @Override boolean lauf(float dt) {
            if (fahren && m.wagen != null && (m.wagen.dead || m.wagen.removed)) { m.scheitern("Dein Fahrzeug ist hin."); return false; }
            if (fahren && w.player.vehicle == null) {
                if (m.wagen != null) m.ziel(m.wagen.pos.x, m.wagen.pos.z, 3); else m.keinZiel();
                m.objective = "Zurück ins Fahrzeug!"; return false;
            }
            Vector3 z = null; float best = 1e12f;
            m.extra.clear();
            for (int i = 0; i < p.size; i++) {
                Vector3 q = p.get(i);
                float d = Places.dist2d(w.player.pos, q.x, q.z);
                if (reihe ? i == 0 : d < best) { best = d; z = q; }
                m.extra.add(q);
            }
            if (z == null) return true;
            m.ziel(z.x, z.z, r);
            m.objective = text + " (" + (alle - p.size) + " / " + alle + ")"; m.progress = (alle - p.size) / (float) alle;
            if (best > r || Math.abs(w.player.pos.y - w.groundHeight(z.x, z.z, w.player.pos.y)) > 5) return false;
            p.removeValue(z, true); AudioSystem.play(w, reihe ? "pickup" : "cash", 0.6f);
            return p.size == 0;
        }
        @Override void ende() { m.extra.clear(); m.progress = -1; m.timer = -1; }
        @Override void zeichne(RenderContext ctx, MarkerRenderer mr) {
            for (int i = 0; i < p.size; i++) {
                Vector3 q = p.get(i);
                float y = w.groundHeight(q.x, q.z, 0);
                if (reihe) { if (i < 2) mr.ring(ctx, q.x, y + 3.5f, q.z, MathUtils.atan2(q.x - w.player.pos.x, q.z - w.player.pos.z), i == 0 ? 5.5f : 4f, m.targetColor); }
                else if (saecke) mr.moneyBag(ctx, q.x, y, q.z, t * 2);
                else mr.box(ctx, q.x, y + 0.6f + 0.15f * MathUtils.sin(t * 2 + i), q.z, t * 0.5f, 1.1f, 1.1f, 1.1f, kiste);
            }
        }
        @Override void probe(Controls c, float dt) {
            if (fahren && w.player.vehicle == null) { w.player.enterVehicle(w, m.wagen != null ? m.wagen : VehicleSpawner.spawnCar(w, "car", w.player.pos.x, w.player.pos.z, 0, null)); return; }
            if (!fahren) raus(w);
            if (t % 1f < dt && p.size > 0) { Vector3 q = p.first(); hin(w, q.x, w.player.vehicle instanceof ch.blockcity.boats.Boat ? w.player.vehicle.pos.y : w.groundHeight(q.x, q.z, 0), q.z); }
        }
    }

    /** Auf das Dach eines Hochhauses gelangen, zum Beispiel mit dem Heli. */
    static final class Dach extends Schritt {
        private final Tuer t0; private final String text;
        Dach(Tuer t, String text) { t0 = t; this.text = text; }
        @Override boolean lauf(float dt) {
            CityMap.Building b = t0.haus; Vector3 p = w.player.pos;
            m.objective = text; m.ziel(Stockwerke.dachX(t0), b.height + .6f, Stockwerke.dachZ(t0), 8);
            boolean drauf = p.x > b.x0 * CityMap.CELL && p.x < b.x1 * CityMap.CELL && p.z > b.z0 * CityMap.CELL && p.z < b.z1 * CityMap.CELL && p.y > b.height - 1 && p.y < b.height + 4;
            return drauf && zuFuss(w) && w.player.onGround;
        }
        @Override void zeichne(RenderContext ctx, MarkerRenderer mr) { mr.groundRing(ctx, Stockwerke.dachX(t0), t0.haus.height + .6f, Stockwerke.dachZ(t0), 7, GOLD); }
        @Override void probe(Controls c, float dt) { if (t < 2) return; if (w.player.vehicle != null) { hin(w, Stockwerke.dachX(t0), t0.haus.height + 2, Stockwerke.dachZ(t0)); if (t > 3) raus(w); } else hin(w, Stockwerke.dachX(t0) + 3, t0.haus.height, Stockwerke.dachZ(t0) + 3); }
    }

    /** Warten, bis eine eigene Bedingung stimmt. */
    static class Bis extends Schritt {
        private final String text; private final BooleanSupplier ok; private final Runnable hilfe;
        Bis(String text, BooleanSupplier ok, Runnable hilfe) { this.text = text; this.ok = ok; this.hilfe = hilfe; }
        @Override boolean lauf(float dt) { m.objective = text; return ok.getAsBoolean(); }
        @Override void probe(Controls c, float dt) { if (t > 2) hilfe.run(); }
    }
}
