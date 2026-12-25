package ch.blockcity.innen;

import ch.blockcity.netz.Netz;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import static ch.blockcity.city.Koerper.*;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.innen.Ding.Art;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.math.collision.Ray;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntMap;

/**
 * Innenräume. Es ist immer höchstens ein Haus geladen, und zwar das mit der nächsten Tür.
 * Von aussen zeichne ich den Raum durch die offene Tür (Stencil), von innen ganz normal mit eigenem Licht.
 */
public final class InnenSystem implements GameSystem, GameListener {
    /** Was in einem Haus passiert ist. Bleibt für die Sitzung erhalten. */
    static final class Stand { float raub = -1e6f, geraeumt = -1e6f; boolean[] weg; boolean offen; int kasse = -1; boolean[] tot; float leer = -1e6f; }

    /** Kamera steht in einem Haus: kein Regen auf der Scheibe, Innenlicht. */
    public static boolean kameraDrin;

    private final GameWorld world;
    Raum raum;
    Stand stand;
    private RaumModell modell;
    private Treppenhaus treppe;
    private com.badlogic.gdx.graphics.g3d.Model treppenModell, treppenBlatt;
    private ModelInstance treppenBild, blattJetzt, blattOben, blattUnten;
    private float treppenZu;
    private int treppenSinn = 1;
    /** Verfolger, die im alten Stock waren. Sie kommen nach einer Weile durch dessen Tür ins Treppenhaus. */
    private final Array<Character> nachzuegler = new Array<>();
    private final com.badlogic.gdx.utils.FloatArray nachZeit = new com.badlogic.gdx.utils.FloatArray();
    private final com.badlogic.gdx.utils.IntArray nachStock = new com.badlogic.gdx.utils.IntArray();
    private final ModelInstance[] nichts = new ModelInstance[0];
    private ModelInstance[] stuecke = nichts;
    private final Array<Car> autos = new Array<>();
    final Array<Insasse> leute = new Array<>();
    private final IntMap<Stand> staende = new IntMap<>();
    /** Türöffnung 0..1. */
    public float offen;
    private boolean auf;
    private float zuTimer, suchTimer;
    public Ding ziel;
    /** Text zum angeschauten Gegenstand (HUD). */
    public String titel, detail;
    final Ueberfall ueberfall;
    private final Hausgespraech gespraech = new Hausgespraech();
    private final Environment licht = new Environment();
    private final Vector3 v1 = new Vector3(), v2 = new Vector3();
    private final BoundingBox bb = new BoundingBox();

    public static InnenSystem get(GameWorld w) { return w.system(InnenSystem.class); }

    public InnenSystem(GameWorld w) {
        world = w;
        kameraDrin = false;
        ueberfall = new Ueberfall(w, this);
        licht.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.6f, 0.59f, 0.57f, 1f));
        licht.set(new ColorAttribute(ColorAttribute.Fog, 0.75f, 0.75f, 0.75f, 0f));
        licht.add(new DirectionalLight().set(0.36f, 0.35f, 0.32f, -0.42f, -0.8f, -0.55f));
    }

    public Raum raum() { return raum; }
    /** Habe ich dieses Bandenversteck vor Kurzem geräumt? Nach zehn Minuten ist es wieder besetzt. */
    public boolean versteckLeer(Tuer t) { Stand s = staende.get(t.nr + (t.stock << 20)); return s != null && world.time - s.leer < 600f; }
    public Array<Insasse> leute() { return leute; }
    public boolean spielerDrin() { return raum != null && world.player.vehicle == null && raum.drin(world.player.pos); }

    // ---------- Laden und Entladen ----------
    private void suchen(GameWorld w) {
        Vector3 p = w.player.pos;
        if (raum != null && raum.drin(p)) return;
        if (raum != null && raum.t.stock > 0) entladen();
        if (p.y > 7f) { if (raum != null) entladen(); return; } // auf Dächern und in der Luft brauche ich kein Erdgeschoss
        Tuer best = null; float bd = 16f * 16f;
        Array<Tuer> alle = w.city.tueren.alle;
        for (int i = 0; i < alle.size; i++) {
            Tuer t = alle.get(i);
            float dx = t.x - p.x, dz = t.z - p.z, d = dx * dx + dz * dz;
            if (d < bd) { bd = d; best = t; }
        }
        if (raum != null) {
            float d = (float) Math.hypot(raum.t.x - p.x, raum.t.z - p.z);
            if (best == raum.t || best == null && d < 27f) return;
            if (best != null && d < Math.sqrt(bd) + 3f) return;
            // Solange hier noch geflüchtet oder geschossen wird, wechsle ich erst mit mehr Abstand
            if (best != null && (auf || ueberfall.laeuft) && d < 12f) return;
            entladen();
        }
        if (best != null && w.player.vehicle == null) laden(best);
    }

    void laden(Tuer t) {
        long beginn = System.nanoTime();
        raeumen();
        raum = new Raum(t, world.city.seed);
        raum.verfolgt = world.player.pos;
        treppenhaus(raum.treppe, t.stock);
        licht();
        int schluessel = t.nr + (t.stock << 20);
        stand = staende.get(schluessel);
        if (stand == null) { stand = new Stand(); staende.put(schluessel, stand); }
        if (stand.weg == null || world.time - stand.geraeumt > 600f && world.time - stand.raub > 600f) { stand.weg = new boolean[raum.dinge.size]; stand.offen = false; stand.kasse = -1; stand.tot = null; }
        if (stand.tot == null) stand.tot = new boolean[raum.plaetze.size];
        for (int i = 0; i < raum.dinge.size; i++) if (stand.weg[i]) raum.dinge.get(i).weg = true;
        modell = new RaumModell(raum);
        modell.stellen(0);
        world.city.innen = raum; world.city.innenZu = true;
        stuecke = new ModelInstance[raum.dinge.size];
        for (int i = 0; i < stuecke.length; i++) stueck(i);
        Netz.raum(schluessel);
        leer = Netz.raumBelegt(schluessel);
        if (!leer) bevoelkern();
        ueberfall.neu();
        if (ch.blockcity.debug.TestScenario.env() != null) System.out.println("[INNEN] geladen in " + (System.nanoTime() - beginn) / 1000000 + " ms: " + t.vorlage + ", " + raum.kaesten.size + " Quader"); // [DEBUG]
    }

    /** Ein Mitspieler hat dieses Haus schon geladen, seine Leute sehe ich auch. Geht er, stelle ich eigene hinein. */
    private boolean leer;
    private float leerT;
    private void bevoelkern() {
        leer = false;
        for (int i = 0; i < raum.plaetze.size; i++) {
            Raum.Platz p = raum.plaetze.get(i);
            if (p.haeftling && stand.offen || stand.tot[i]) continue; // wer tot ist, steht beim nächsten Besuch nicht wieder da
            Insasse q = new Insasse(world, raum, p);
            leute.add(q); world.npcs.add(q);
        }
    }

    /** Das ganze Haus verlassen, samt Treppenhaus. */
    void entladen() {
        if (raum == null) return;
        Treppenhaus h = treppe;
        raeumen();
        if (h == null) return;
        // Wer noch im Haus steckt, steht danach vor der Haustür
        for (int i = 0; i < world.npcs.size; i++) {
            Character q = world.npcs.get(i);
            if (!(q instanceof ch.blockcity.netz.Mitspieler) && !(q instanceof ch.blockcity.netz.Fremd) && !q.dead && q.vehicle == null && q.pos.y < h.haus - 0.5f && q.pos.x > h.erd.x0 && q.pos.x < h.erd.x1 && q.pos.z > h.erd.z0 && q.pos.z < h.erd.z1) vorDieTuer(q, h.erd);
        }
        for (Character q : nachzuegler) { vorDieTuer(q, h.erd); world.npcs.add(q); }
        nachzuegler.clear(); nachZeit.clear(); nachStock.clear();
        treppenhaus(null, 0);
    }
    private void vorDieTuer(Character q, Tuer e) {
        q.pos.set(e.weltX(MathUtils.random(-1.5f, 1.5f), -2f), 0, e.weltZ(MathUtils.random(-1.5f, 1.5f), -2f)); q.vel.setZero();
        if (q instanceof ch.blockcity.police.Officer o) o.nav.reset();
    }

    /** Lädt das Treppenhaus, falls es ein anderes ist, und schliesst alle Türen ausser der im Stock s. */
    private void treppenhaus(Treppenhaus h, int s) {
        if (h != treppe) {
            if (treppenModell != null) { treppenModell.dispose(); treppenBlatt.dispose(); }
            treppenModell = treppenBlatt = null; treppenBild = blattJetzt = blattOben = blattUnten = null;
            treppe = h;
            if (h != null) {
                treppenModell = RaumModell.bauen(h.a, h.kaesten);
                treppenBild = new ModelInstance(treppenModell); treppenBild.transform.setToTranslation(h.a.x, 0, h.a.z);
                h.a.blatt = h.blatt; h.a.rahmen = h.rahmen;
                treppenBlatt = RaumModell.blatt(h.a, 2 * Treppenhaus.TB);
                blattJetzt = new ModelInstance(treppenBlatt); blattOben = new ModelInstance(treppenBlatt); blattUnten = new ModelInstance(treppenBlatt);
            }
        }
        if (h == null) return;
        h.stock = s; h.offen = 0; treppenZu = 0;
        blattStellen(blattJetzt, s, 0); blattStellen(blattOben, s + 1, 0); blattStellen(blattUnten, s - 1, 0);
    }
    private void blattStellen(ModelInstance m, int stock, float offen) {
        Tuer t = treppe.a;
        float grund = (float) Math.toDegrees(Math.atan2(-t.tz, t.tx)), s = offen * offen * (3 - 2 * offen) * 98f, sinn = (t.tx * t.nz - t.tz * t.nx > 0 ? -1 : 1) * treppenSinn;
        m.transform.setToTranslation(t.weltX(-Treppenhaus.TB, -0.17f), stock * Stockwerke.HOCH + 0.02f, t.weltZ(-Treppenhaus.TB, -0.17f)).rotate(0, 1, 0, grund + sinn * s);
    }

    /** Die Tür zwischen Wohnung und Treppenhaus geht von selber auf, sobald jemand davorsteht. */
    private void treppentuer(GameWorld w, float dt) {
        boolean jemand = vorTreppentuer(w.player);
        for (int i = 0; i < w.npcs.size && !jemand; i++) { Character c = w.npcs.get(i); if (!(c instanceof Insasse q && q.zustand == Insasse.Zustand.RUHT)) jemand = vorTreppentuer(c); }
        if (jemand) treppenZu = 0.35f; else treppenZu -= dt;
        float vor = treppe.offen;
        if (jemand && vor <= 0) {
            AudioSystem.playAt("tuer_auf", v1.set(treppe.a.x, raum.t.basis + 1, treppe.a.z), 0.9f);
            treppenSinn = treppe.a.v(w.player.pos.x, w.player.pos.z) > -0.17f ? -1 : 1; // immer von mir weg
        }
        treppe.offen = MathUtils.clamp(vor + (treppenZu > 0 ? dt / 0.3f : -dt / 0.35f), 0, 1);
        if (vor != treppe.offen) blattStellen(blattJetzt, raum.t.stock, treppe.offen);
    }
    private boolean vorTreppentuer(Character c) {
        if (c.dead || c.vehicle != null || Math.abs(c.pos.y - raum.t.basis) > 1f) return false;
        return Math.abs(treppe.a.u(c.pos.x, c.pos.z)) < 1.1f && Math.abs(treppe.a.v(c.pos.x, c.pos.z) + 0.17f) < 1.9f;
    }

    /** Auf dem Weg zwischen zwei Stockwerken tausche ich den Raum, sobald keine Tür mehr offen zu sehen ist. */
    private void treppensteigen(GameWorld w, float dt) {
        for (int i = nachzuegler.size - 1; i >= 0; i--) {
            nachZeit.items[i] -= dt;
            if (nachZeit.items[i] > 0) continue;
            Character q = nachzuegler.get(i);
            treppe.podest(0, 0.5f, nachStock.get(i), q.pos); q.vel.setZero();
            if (q instanceof ch.blockcity.police.Officer o) o.nav.reset();
            w.npcs.add(q);
            AudioSystem.playAt("tuer_auf", q.pos, 0.9f);
            nachzuegler.removeIndex(i); nachZeit.removeIndex(i); nachStock.removeIndex(i);
        }
        Player p = w.player;
        if (p.dead || p.vehicle != null || !treppe.drin(p.pos)) return;
        int jetzt = raum.t.stock, neu = treppe.stockBei(p.pos.y, jetzt);
        if (neu == jetzt) return;
        for (int i = w.npcs.size - 1; i >= 0; i--) {
            Character q = w.npcs.get(i);
            if (q instanceof Insasse || q instanceof ch.blockcity.netz.Mitspieler || q instanceof ch.blockcity.netz.Fremd || q.dead || q.removed || !raum.drin(q.pos) || treppe.drin(q.pos)) continue;
            float weg = (float) Math.hypot(q.pos.x - treppe.a.x, q.pos.z - treppe.a.z);
            w.npcs.removeIndex(i);
            nachzuegler.add(q); nachZeit.add(0.8f + weg / 3.2f); nachStock.add(jetzt);
        }
        laden(neu == 0 ? treppe.erd : Stockwerke.tuer(treppe.erd, neu, w.city.seed));
        nachTimer = Math.max(nachTimer, 3f);
        w.toast(neu == 0 ? "Erdgeschoss" : Stockwerke.name(neu) + ": " + raum.t.vorlage.titel, 1.6f);
    }

    /** Lift auf dem Podest eines Treppenhauses. */
    private void liftKnopf(GameWorld w) {
        if (treppe == null || !treppe.lift || !treppe.drin(w.player.pos)) return;
        float y = w.player.pos.y - raum.t.basis;
        if (treppe.e(w.player.pos.x, w.player.pos.z) > 0.55f || Math.abs(y) > 0.4f) return;
        w.player.claimAction("LIFT");
        titel = "Lift"; detail = "Stockwerk wählen";
        if (w.controls.actionPressed) { w.controls.actionPressed = false; liftMenu(treppe.erd, raum.t.stock); }
    }

    /** Grundlicht des Raums. Jeder Einrichtungsstil bringt seine Lichtfarbe mit. */
    private void licht() {
        float[] l = raum.licht;
        licht.set(new ColorAttribute(ColorAttribute.AmbientLight, l[0], l[1], l[2], 1f));
    }

    /** Nimmt den Raum weg, das Treppenhaus bleibt stehen. */
    private void raeumen() {
        if (raum == null) return;
        Netz.raum(0);
        // Wer schon draussen ist, bleibt bis er weit genug weg ist
        for (Insasse q : leute) if (!q.removed && (raum.drin(q.pos) || q.dead || q.zustand != Insasse.Zustand.FOLGT)) q.removed = true;
        for (int i = leute.size - 1; i >= 0; i--) if (leute.get(i).removed) leute.removeIndex(i);
        modell.dispose(); modell = null;
        stuecke = nichts; autos.clear();
        raum = null; ziel = null; titel = detail = null;
        offen = 0; auf = false;
        world.city.innen = null; world.city.innenZu = true;
    }

    /** Ausstellungsstück als Modell, auf den Platz verkleinert. */
    private void stueck(int i) {
        Ding d = raum.dinge.get(i);
        if (d.art == Art.AUTO) {
            Car c = VehicleFactory.create(world, d.typ, d.x, d.z, d.yaw);
            world.vehicles.removeValue(c, true);
            c.display = true; c.pos.set(d.x, raum.t.basis + 0.15f, d.z); c.yaw = d.yaw;
            autos.add(c);
            return;
        }
        String name = switch (d.art) {
            case WAFFE -> "combat_w_" + ch.blockcity.combat.Weapon.get(d.wert).key;
            case BOOT -> new String[]{"boat_speed", "boat_jet", "boat_fish", "boat_speed"}[d.wert];
            case FLUGZEUG -> new String[]{"ac_prop", "ac_stunt", "ac_jet", "ac_heli", "ac_heli_big", "ac_f35"}[d.wert];
            default -> null;
        };
        if (name == null) return;
        ModelInstance m = new ModelInstance(world.models.get(name));
        for (com.badlogic.gdx.graphics.g3d.model.Node n : m.nodes) if (n.id.startsWith("prop_disc") || n.id.startsWith("blur")) for (var np : n.parts) np.enabled = false;
        m.calculateBoundingBox(bb);
        bb.getDimensions(v1); bb.getCenter(v2);
        boolean waffe = d.art == Art.WAFFE;
        float laenge = Math.max(v1.x, Math.max(v1.y, v1.z)), f = Math.min(d.mass / laenge, waffe ? 2.2f : 1f);
        if (d.art == Art.BOOT && d.wert == 0) f *= 0.8f;
        float hoch = waffe ? d.y : raum.t.basis + 0.66f + v1.y * f / 2;
        m.transform.setToTranslation(d.x, hoch, d.z).rotate(Vector3.Y, d.yaw * MathUtils.radiansToDegrees + (waffe ? 90f : 0f)).scale(f, f, f).translate(-v2.x, -v2.y, -v2.z);
        stuecke[i] = m;
    }

    // ---------- Ablauf ----------
    @Override
    public void update(GameWorld w, float dt) {
        fahrt(w, dt);
        suchTimer -= dt;
        if (suchTimer <= 0) { suchTimer = 0.2f; suchen(w); }
        for (int i = leute.size - 1; i >= 0; i--) {
            Insasse q = leute.get(i);
            if (q.removed) { leute.removeIndex(i); continue; }
            if (raum != null || q.zustand == Insasse.Zustand.FOLGT) q.update(w, dt);
            if (raum == null && q.pos.dst2(w.player.pos) > 60f * 60f) q.removed = true;
        }
        if (raum == null) { dach(w); ueberfall.update(w, dt); return; }
        if (leer && (leerT -= dt) <= 0) { leerT = 1; if (!Netz.raumBelegt(raum.t.nr + (raum.t.stock << 20))) bevoelkern(); }
        if (treppe != null) { treppentuer(w, dt); treppensteigen(w, dt); }
        tuer(w, dt);
        nachschub(w, dt);
        abstand(w);
        Player p = w.player;
        ziel = null; titel = detail = null;
        boolean bereit = !p.dead && p.vehicle == null && !MenuUi.isOpen();
        if (bereit && spielerDrin()) {
            ziel = anvisieren(w);
            if (ziel != null) ueberfall.bedienen(w, ziel, dt);
        }
        if (bereit && ziel == null) { tuerKnopf(w); liftKnopf(w); }
        ueberfall.update(w, dt);
        gespraech.update(w, this, ueberfall.laeuft, ueberfall.meins(), dt);
    }

    // ---------- Für die Story ----------
    /** Tresor aufgebrochen oder Zelle offen. */
    public boolean offenerTresor() { return stand != null && stand.offen; }
    public boolean raubLaeuft() { return ueberfall.laeuft; }
    /** Vergisst den letzten Überfall in diesem Haus, damit ein Coup nie an der Sperrzeit scheitert. */
    public void frisch() { if (raum == null) return; Tuer t = raum.t; staende.remove(t.nr + (t.stock << 20)); laden(t); }
    /** Tresor geht ohne Alarm auf. */
    public void tresorAuf() {
        if (stand == null) return;
        stand.offen = true; stand.geraeumt = world.time;
        for (int i = 0; i < raum.dinge.size; i++) if (raum.dinge.get(i).art == Art.BUENDEL) { raum.dinge.get(i).weg = false; stand.weg[i] = false; }
    }
    /** Freier Platz im Raum, tiefe 0 liegt an der Tür und 1 an der Rückwand. Liefert die Raumhöhe in y. */
    public Vector3 punkt(float tiefe, Vector3 aus) {
        Tuer t = raum.t;
        float bu = 0, bv = 1.2f, best = 1e9f;
        for (float v = 1.2f; v < raum.d - 0.7f; v += 0.4f) for (float u = raum.u0 + 0.8f; u < raum.u1 - 0.8f; u += 0.4f) {
            float x = t.weltX(u, v), z = t.weltZ(u, v), k = Math.abs(v - tiefe * raum.d) * 2 + Math.abs(u) * 0.3f;
            if (k >= best) continue;
            boolean frei = true;
            for (Ding d : raum.dinge) if (Math.abs(d.x - x) < d.hx + 0.9f && Math.abs(d.z - z) < d.hz + 0.9f) frei = false;
            for (Insasse q : leute) if (!q.dead && q.pos.dst2(x, q.pos.y, z) < 1.4f) frei = false;
            if (!frei) continue;
            v1.set(x, t.basis, z); world.city.resolveCircle(v1, 0.6f, null);
            if (Math.abs(v1.x - x) + Math.abs(v1.z - z) > 0.05f || !raum.erreichbar(u, v)) continue;
            best = k; bu = u; bv = v;
        }
        return aus.set(t.weltX(bu, bv), t.basis, t.weltZ(bu, bv));
    }
    /** Den echten Häftling ersetzt die Figur aus der Story. */
    public void haeftlingWeg() { ueberfall.haeftlingWeg(); for (Insasse q : leute) if (q.platz.haeftling) q.removed = true; }

    private void tuer(GameWorld w, float dt) {
        Tuer t = raum.t;
        if (treppe != null && t.stock > 0) { raum.tuerRuf = false; w.city.innenZu = false; return; } // diese Tür gehört zum Treppenhaus
        if (raum.tuerRuf) { raum.tuerRuf = false; oeffnen(1.5f); }
        // Offen lassen, solange jemand in der Nähe steht
        float u = t.u(w.player.pos.x, w.player.pos.z), v = t.v(w.player.pos.x, w.player.pos.z);
        if (auf && Math.abs(u) < 2.6f && v > -3.4f && v < 3.2f && w.player.vehicle == null && t.stock == 0) zuTimer = Math.max(zuTimer, 0.8f);
        for (int i = 0; i < w.npcs.size && auf; i++) {
            Vector3 q = w.npcs.get(i).pos;
            if (Math.abs(t.u(q.x, q.z)) < t.breite && Math.abs(t.v(q.x, q.z)) < 1.3f && Math.abs(q.y - t.basis) < 2f) zuTimer = Math.max(zuTimer, 0.4f);
        }
        if (auf && (zuTimer -= dt) <= 0) { auf = false; AudioSystem.playAt(t.stock > 0 && t.lift ? "lift_tuer" : "tuer_zu", v1.set(t.x, t.basis + 1, t.z), 0.9f); }
        float vor = offen;
        offen = MathUtils.clamp(offen + (auf ? dt / 0.45f : -dt / 0.5f), 0, 1);
        if (vor != offen) modell.stellen(offen);
        w.city.innenZu = raum.treppe != null && t.stock > 0 ? false : offen < 0.55f || t.stock > 0; // in die Kabine läuft niemand, das erledigt die Fahrt
    }

    // ---------- Lift, Treppe und Dach ----------
    /** Schwarzblende während der Fahrt, 0..1. */
    public float blende;
    private Tuer fahrtHaus;
    private int fahrtZiel;
    private boolean fahrtAn;
    private float nachTimer;
    /** Haus, auf dessen Dach ich gerade stehe. */
    private Tuer dachTuer;

    /** Zeigt die Halte dieses Hauses. */
    void liftMenu(Tuer erd, int jetzt) {
        boolean lift = Stockwerke.lift(erd);
        ch.blockcity.economy.MenuPanel m = new ch.blockcity.economy.MenuPanel(lift ? "Lift" : "Treppenhaus");
        if (Stockwerke.dach(erd)) halt(m, erd, Stockwerke.DACH, "Aussicht", jetzt);
        int[] h = Stockwerke.halte(erd);
        for (int i = h.length - 1; i >= 0; i--) halt(m, erd, h[i], Stockwerke.vorlage(erd, h[i], world.city.seed).titel, jetzt);
        halt(m, erd, 0, erd.ort != null ? erd.ort.name : erd.vorlage.titel, jetzt);
        MenuUi.open(m);
    }
    private void halt(ch.blockcity.economy.MenuPanel m, Tuer erd, int stock, String was, int jetzt) {
        var i = m.add(Stockwerke.name(stock), was, q -> { MenuUi.close(); if (stock != jetzt) fahre(erd, stock); });
        if (stock == jetzt && i != null) i.highlight = true;
    }

    public void fahre(Tuer erd, int stock) {
        if (fahrtHaus != null) return;
        fahrtHaus = erd; fahrtZiel = stock; fahrtAn = false;
        AudioSystem.play(world, Stockwerke.lift(erd) ? "lift_tuer" : "treppe", 0.9f);
        if (Stockwerke.lift(erd)) AudioSystem.play(world, "lift_fahrt", 0.9f);
    }

    private void fahrt(GameWorld w, float dt) {
        if (fahrtHaus == null) { blende = Math.max(0, blende - dt / 0.45f); return; }
        if (w.player.dead) { fahrtHaus = null; return; }
        w.controls.moveX = w.controls.moveY = 0; w.player.vel.x = w.player.vel.z = 0;
        blende = Math.min(1, blende + dt / 0.3f);
        if (blende < 1) return;
        Tuer erd = fahrtHaus;
        fahrtHaus = null;
        // Polizei im Raum verliert mich kurz und nimmt danach den nächsten Lift
        for (int i = 0; i < w.npcs.size; i++) {
            Character q = w.npcs.get(i);
            if (raum != null && !(q instanceof Insasse) && !(q instanceof ch.blockcity.netz.Mitspieler) && !(q instanceof ch.blockcity.story.Figur) && !q.dead && raum.drin(q.pos)) q.pos.set(erd.weltX(MathUtils.random(-1.5f, 1.5f), -2f), 0, erd.weltZ(MathUtils.random(-1.5f, 1.5f), -2f));
        }
        Player p = w.player;
        nachTimer = 7f;
        if (fahrtZiel == Stockwerke.DACH) {
            entladen();
            float hx = (erd.haus.x1 - erd.haus.x0) * CityMap.CELL / 2f, hz = (erd.haus.z1 - erd.haus.z0) * CityMap.CELL / 2f;
            p.pos.set(Stockwerke.dachX(erd) + Math.min(3f, hx - 1), erd.haus.height, Stockwerke.dachZ(erd) + Math.min(2.5f, hz - 1)); p.yaw = 0;
            w.city.lifthaus = erd.nr;
            for (int i = 0; i < 3; i++) { p.pos.y = w.groundHeight(p.pos.x, p.pos.z, erd.haus.height); w.city.resolveCircle(p.pos, p.radius, null); } // neben Klimakasten und Werbetafel
            ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.DACH);
        } else if (Treppenhaus.fuer(erd) != null) { // der Lift hält auf dem Podest im Treppenhaus
            laden(fahrtZiel == 0 ? erd : Stockwerke.tuer(erd, fahrtZiel, w.city.seed));
            treppe.podest(-0.1f, 0.95f, fahrtZiel, p.pos); p.yaw = (float) Math.atan2(-erd.nx, -erd.nz);
        } else if (fahrtZiel == 0) {
            laden(erd);
            Ding lift = null;
            for (Ding d : raum.dinge) if (d.art == Art.LIFT) lift = d;
            if (lift != null) {
                float u = lift.vorU, v = lift.vorV; // möglichst weit vor den Lift, damit die Kamera hinter mir Platz hat
                float lu = erd.u(lift.x, lift.z), lv = erd.v(lift.x, lift.z), n = (float) Math.sqrt((u - lu) * (u - lu) + (v - lv) * (v - lv));
                for (int i = 0; i < 4 && n > 0.1f; i++) { float a = u + (u - lu) / n * 0.4f, b = v + (v - lv) / n * 0.4f; if (!raum.erreichbar(a, b)) break; u = a; v = b; }
                p.pos.set(erd.weltX(u, v), 0, erd.weltZ(u, v)); p.yaw = lift.yaw;
            }
            else { p.pos.set(erd.weltX(0, 1f), 0, erd.weltZ(0, 1f)); p.yaw = erd.yaw(); }
        } else {
            laden(Stockwerke.tuer(erd, fahrtZiel, w.city.seed));
            p.pos.set(raum.t.weltX(0, raum.ankunft()), raum.t.basis, raum.t.weltZ(0, raum.ankunft())); p.yaw = raum.t.yaw();
            offen = 1; auf = true; zuTimer = 0.8f; modell.stellen(1);
        }
        p.vel.setZero();
        w.camera.snapTo(w);
        AudioSystem.play(w, Stockwerke.lift(erd) ? "lift_gong" : "tuer_zu", 0.9f);
        w.toast(Stockwerke.name(fahrtZiel) + (fahrtZiel == Stockwerke.DACH || fahrtZiel == 0 ? "" : ": " + raum.t.vorlage.titel), 2f);
    }

    /** Verfolger vor dem Haus kommen zu zweit mit dem Lift nach. */
    private void nachschub(GameWorld w, float dt) {
        if (raum.t.stock == 0 || w.wantedLevel == 0 || !spielerDrin()) return;
        nachTimer -= dt;
        if (nachTimer > 0) return;
        nachTimer = 1f;
        Tuer e = raum.t.unten;
        int oben = 0, n = 0;
        for (int i = 0; i < w.npcs.size; i++) { Character q = w.npcs.get(i); if (q instanceof ch.blockcity.police.Officer && !q.dead && raum.drin(q.pos)) oben++; }
        int platz = Math.min(2, 1 + w.wantedLevel - oben);
        for (int i = 0; i < w.npcs.size && n < platz; i++) {
            if (!(w.npcs.get(i) instanceof ch.blockcity.police.Officer o) || o.dead || o.removed || o.vehicle != null || o.block || o.pos.y > 3f) continue;
            float dx = o.pos.x - e.x, dz = o.pos.z - e.z;
            if (dx * dx + dz * dz > 25f * 25f) continue;
            if (treppe != null) { treppe.podest(n * 0.8f - 0.4f, 0.6f, 0, o.pos); o.vel.setZero(); o.nav.reset(); n++; continue; } // sie laufen die Treppe selber hoch
            o.pos.set(raum.t.weltX(n * 0.9f - 0.45f, 0.6f), raum.t.basis, raum.t.weltZ(n * 0.9f - 0.45f, 0.6f)); o.vel.setZero(); o.yaw = raum.t.yaw(); o.nav.reset();
            n++;
        }
        if (n == 0) return;
        if (treppe == null) oeffnen(1.6f);
        nachTimer = 8f;
        w.toast(raum.t.lift ? "Die Polizei kommt mit dem Lift!" : "Die Polizei kommt die Treppe hoch!", 2.5f, new com.badlogic.gdx.graphics.Color(1f, 0.5f, 0.4f, 1));
    }

    /** Im Gedränge stehen Figuren nicht ineinander, sonst kann ich sie aus nächster Nähe nicht anvisieren. */
    private void abstand(GameWorld w) {
        if (!spielerDrin()) return;
        for (int i = 0; i < w.npcs.size; i++) {
            Character a = w.npcs.get(i);
            if (a.dead || a.vehicle != null || !raum.drin(a.pos) || a instanceof Insasse q && q.platz.sitzt) continue;
            schieben(w, a, w.player);
            for (int k = i + 1; k < w.npcs.size; k++) { Character b = w.npcs.get(k); if (!b.dead && b.vehicle == null && raum.drin(b.pos)) schieben(w, a, b); }
        }
    }
    private void schieben(GameWorld w, Character a, Character b) {
        float dx = a.pos.x - b.pos.x, dz = a.pos.z - b.pos.z, d2 = dx * dx + dz * dz;
        if (d2 >= 0.75f * 0.75f || Math.abs(a.pos.y - b.pos.y) > 1.5f || b.dead) return;
        float d = (float) Math.sqrt(d2);
        if (d < 0.01f) { dx = 1; dz = 0; d = 1; }
        float weg = Math.min(0.06f, 0.75f - d);
        a.pos.x += dx / d * weg; a.pos.z += dz / d * weg;
        w.city.resolveCircle(a.pos, a.radius, null);
    }

    private void dach(GameWorld w) {
        dachTuer = null; w.city.lifthaus = -1;
        Player p = w.player;
        if (p.pos.y < 8f) return;
        int cx = CityMap.cellOf(p.pos.x), cz = CityMap.cellOf(p.pos.z);
        int nr = CityMap.inside(cx, cz) ? w.city.buildingId[CityMap.idx(cx, cz)] : -1;
        Tuer e = nr < 0 ? null : w.city.tueren.nachHaus[nr];
        if (e == null || !Stockwerke.dach(e) || p.pos.y > e.haus.height + 12f || p.pos.y < e.haus.height - 1f) return;
        dachTuer = e; w.city.lifthaus = nr;
        titel = detail = null; ziel = null;
        float dx = p.pos.x - Stockwerke.dachX(e), dz = p.pos.z - Stockwerke.dachZ(e);
        if (p.vehicle != null || p.reachVehicle != null || p.dead || MenuUi.isOpen() || dx * dx + dz * dz > 5.5f * 5.5f || p.pos.y > e.haus.height + 1.5f) return;
        p.claimAction("LIFT");
        titel = "Dach"; detail = "Mit dem Lift hinunter";
        if (w.controls.actionPressed) { w.controls.actionPressed = false; liftMenu(e, Stockwerke.DACH); }
    }

    private com.badlogic.gdx.graphics.g3d.Model dachModell;
    private ModelInstance dachInstanz;
    /** Kleines Lifthäuschen auf dem Dach. */
    private void dachhaus(RenderContext ctx) {
        if (dachInstanz == null) {
            var mb = new com.badlogic.gdx.graphics.g3d.utils.ModelBuilder();
            mb.begin();
            var q = mb.part("dach", GL20.GL_TRIANGLES, com.badlogic.gdx.graphics.VertexAttributes.Usage.Position | com.badlogic.gdx.graphics.VertexAttributes.Usage.Normal | com.badlogic.gdx.graphics.VertexAttributes.Usage.ColorPacked, new com.badlogic.gdx.graphics.g3d.Material(ColorAttribute.createDiffuse(com.badlogic.gdx.graphics.Color.WHITE)));
            float[][] k = {{0, LIFT_H / 2, 0, LIFT_B, LIFT_H, LIFT_T, .72f, .7f, .66f}, {0, 3.1f, 0, 2.8f, .2f, 2.4f, .35f, .37f, .4f}, {0, 1.2f, 1.02f, 1.7f, 2.4f, .06f, .3f, .33f, .37f}, {-.4f, 1.15f, 1.06f, .76f, 2.2f, .06f, .64f, .68f, .71f}, {.4f, 1.15f, 1.06f, .76f, 2.2f, .06f, .64f, .68f, .71f}, {0, 2.6f, 1.06f, .8f, .25f, .08f, 1f, .5f, .18f}};
            for (float[] b : k) { q.setColor(b[6], b[7], b[8], 1); com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(q, b[0], b[1], b[2], b[3], b[4], b[5]); }
            dachModell = mb.end(); dachInstanz = new ModelInstance(dachModell);
        }
        dachInstanz.transform.setToTranslation(Stockwerke.dachX(dachTuer), dachTuer.haus.height + LIFT_Y, Stockwerke.dachZ(dachTuer));
        ctx.batch.render(dachInstanz, ctx.env);
    }

    void oeffnen(float dauer) {
        if (!auf) { auf = true; AudioSystem.playAt(raum.t.stock > 0 && raum.t.lift ? "lift_tuer" : "tuer_auf", v1.set(raum.t.x, raum.t.basis + 1, raum.t.z), 1f); }
        zuTimer = Math.max(zuTimer, dauer);
    }

    private void tuerKnopf(GameWorld w) {
        if (auf) return;
        Tuer t = raum.t;
        Vector3 p = w.player.pos;
        float u = t.u(p.x, p.z), v = t.v(p.x, p.z);
        if (p.y > t.basis + 1.5f || Math.abs(u) > 1.9f || v < -2.7f || v > (t.stock > 0 ? raum.ankunft() + 0.4f : 2.4f)) return;
        if (t.stock > 0 && treppe != null) return;
        if (t.stock > 0) {
            w.player.claimAction(t.lift ? "LIFT" : "TREPPE");
            titel = name(); detail = t.lift ? "Stockwerk wählen" : "Hinunter oder weiter hinauf";
            if (w.controls.actionPressed) { w.controls.actionPressed = false; liftMenu(t.unten, t.stock); }
            return;
        }
        w.player.claimAction("ÖFFNEN");
        titel = v > 0 ? "Hinaus" : name();
        detail = v > 0 ? null : art();
        if (w.controls.actionPressed) { w.controls.actionPressed = false; oeffnen(3f); }
    }

    /** Anschrift an der Tür. */
    String name() {
        Tuer t = raum.t;
        if (t.stock > 0) return art() + ", " + Stockwerke.name(t.stock);
        if (t.ort != null) return t.ort.name;
        String n = Schilder.name(t);
        return n != null ? n : t.haus.name != null ? t.haus.name : art();
    }
    private String art() {
        return raum.t.vorlage.titel;
    }

    /** Sehstrahl durch das Fadenkreuz. Trifft er nichts, nehme ich das Nächste direkt vor der Figur. */
    private Ding anvisieren(GameWorld w) {
        var cam = w.camera.cam;
        v1.set(WeaponSystem.CROSS_X * Gdx.graphics.getWidth(), (1f - WeaponSystem.CROSS_Y) * Gdx.graphics.getHeight(), 0);
        Ray strahl = cam.getPickRay(v1.x, v1.y);
        Vector3 o = strahl.origin, d = strahl.direction, p = w.player.pos;
        Ding best = null; float bw = 1e9f;
        float fx = MathUtils.sin(w.camera.yaw), fz = MathUtils.cos(w.camera.yaw);
        for (Ding g : raum.dinge) {
            if (g.weg || stand.offen && (g.art == Art.TRESOR || g.art == Art.ZELLE)) continue;
            // Abstand der Figur zum Rand des Gegenstands
            float ax = Math.max(0, Math.abs(p.x - g.x) - g.hx), az = Math.max(0, Math.abs(p.z - g.z) - g.hz), nah = (float) Math.sqrt(ax * ax + az * az);
            if (nah > 2.3f) continue;
            float rand = 0.06f, t = Raum.quader(o.x, o.y, o.z, d.x, d.y, d.z, g.x - g.hx - rand, g.y - g.hy - rand, g.z - g.hz - rand, g.x + g.hx + rand, g.y + g.hy + rand, g.z + g.hz + rand, 12f);
            float wert;
            if (t < 12f) wert = t; // direkt im Fadenkreuz
            else {
                float dx = g.x - p.x, dz = g.z - p.z, l = (float) Math.sqrt(dx * dx + dz * dz), vorn = l < 0.01f ? 1 : (dx * fx + dz * fz) / l;
                // Liegt es knapp neben der Bildmitte, zählt es auch, zum Beispiel wenn ich darüber hinwegschaue
                float kx = g.x - o.x, kz = g.z - o.z, kl = (float) Math.sqrt(kx * kx + kz * kz), mitte = kl < 0.01f ? 0 : (kx * fx + kz * fz) / kl;
                if (mitte > 0.985f) wert = 50 + nah + (1 - mitte) * 60;
                else if (nah <= 1.5f && vorn >= 0.72f) wert = 100 + nah + (1 - vorn) * 6;
                else continue;
            }
            if (wert < bw) { bw = wert; best = g; }
        }
        return best;
    }

    /** Schuss oder Schlag im Haus: Gäste rennen hinaus, Wachen wehren sich. */
    void panik(Insasse opfer) {
        for (Insasse q : leute) {
            if (q.dead || q.platz.haeftling || q.zustand == Insasse.Zustand.KAEMPFT) continue;
            if (q.platz.wache) q.wechsle(Insasse.Zustand.KAEMPFT);
            else if (q == opfer || q.zustand == Insasse.Zustand.RUHT) q.wechsle(q.platz.personal && q != opfer ? Insasse.Zustand.HAENDE_HOCH : Insasse.Zustand.FLIEHT);
        }
    }

    @Override public void onCrime(GameWorld w, String type, Vector3 where, int severity) {
        if (raum != null && raum.drin(where) && severity > 0 && !type.equals("diebstahl")) panik(null);
    }
    @Override public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        if (victim instanceof Insasse q && q.raum == raum && stand != null) {
            int i = raum.plaetze.indexOf(q.platz, true);
            if (i >= 0) stand.tot[i] = true;
            stand.geraeumt = w.time;
            if (q.istBande() && killer == w.player) {
                ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.KILLS);
                boolean leer = true;
                for (int k = 0; k < raum.plaetze.size; k++) if (raum.plaetze.get(k).wache && !stand.tot[k]) leer = false;
                if (leer) {
                    stand.leer = w.time;
                    w.addMoney(800, null);
                    ch.blockcity.activities.Activities a = ch.blockcity.activities.Activities.get(w);
                    if (a != null) a.addRespect(20);
                    ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.VERSTECK);
                    w.toast("Versteck geräumt! +800 CHF, Respekt +20", 4f, new com.badlogic.gdx.graphics.Color(1f, 0.85f, 0.3f, 1));
                }
            }
        }
        if (raum != null && raum.drin(victim.pos)) panik(null);
    }
    @Override public void onPlayerRespawn(GameWorld w) { if (raum != null) entladen(); ueberfall.neu(); }

    // ---------- Darstellung ----------
    /** Vor dem Zeichnen: steht die Kamera im Haus? */
    public void kamera(RenderContext ctx) {
        ctx.envInnen = licht;
        Vector3 c = ctx.cam.position;
        kameraDrin = raum != null && (raum.hier(c.y) && raum.imHaus(c.x, c.z) || treppe != null && treppe.drin(c.x, c.y, c.z));
        if (!kameraDrin && raum != null && world.camera.schnitt && world.player.vehicle == null && !world.camera.orbit && !world.camera.override && raum.drin(world.player.pos)) kameraDrin = true; // die Kamera schaut durch die Wand herein
        if (!kameraDrin && raum != null && raum.t.stock == 0) { // knapp vor der Türöffnung zählt schon als drin
            float v = raum.t.v(c.x, c.z);
            kameraDrin = offen > 0.3f && c.y < raum.t.hoehe && Math.abs(raum.t.u(c.x, c.z)) < raum.t.breite / 2 && v > -Tuer.WAND - 0.5f && v < 1;
        }
    }

    /** Wird diese Figur nur durch die Tür gesehen? Dann zeichnet sie der zweite Durchgang. */
    public boolean nurDurchTuer(Character c) { return !kameraDrin && raum != null && raum.drin(c.pos) && raum.t.v(c.pos.x, c.pos.z) > 0.4f; }
    public Environment lichtFuer(Character c, Environment draussen) { return raum != null && raum.drin(c.pos) ? licht : draussen; }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        if (kameraDrin) inhalt(ctx);
        if (dachTuer != null) dachhaus(ctx);
    }

    /** Steht ein offener Flügel zwischen Kamera und Figur, blende ich ihn aus. */
    private boolean imWeg(RenderContext ctx, int seite) {
        if (!kameraDrin || offen < 0.25f || raum.t.stock > 0 && raum.t.lift) return false;
        Tuer t = raum.t;
        Vector3 c = ctx.cam.position, p = world.player.pos;
        float kante = seite * t.breite / 2, ku = t.u(c.x, c.z) - kante, kv = t.v(c.x, c.z);
        if (kv > 2.6f) return false;
        return Math.abs(ku) < 0.5f || ku * (t.u(p.x, p.z) - kante) < 0;
    }

    private boolean blattImWeg(RenderContext ctx) {
        if (!kameraDrin || treppe.offen < 0.25f) return false;
        Vector3 c = ctx.cam.position, p = world.player.pos;
        Tuer t = treppe.a;
        float ku = t.u(c.x, c.z) + Treppenhaus.TB, kv = t.v(c.x, c.z) + 0.17f;
        if (Math.abs(kv) > 2.4f || kv * treppenSinn < 0) return false; // der Flügel schwenkt auf die andere Seite
        return Math.abs(ku) < 0.6f || ku * (t.u(p.x, p.z) + Treppenhaus.TB) < 0;
    }

    private void inhalt(RenderContext ctx) {
        ctx.batch.render(modell.raum, licht);
        if (modell.teile != null && !stand.offen) ctx.batch.render(modell.teile, licht);
        if (treppe != null) {
            ctx.batch.render(treppenBild, licht);
            if (!blattImWeg(ctx)) ctx.batch.render(blattJetzt, licht);
            if (treppe.drin(world.player.pos)) { if (raum.t.stock < treppe.n) ctx.batch.render(blattOben, licht); if (raum.t.stock > 0) ctx.batch.render(blattUnten, licht); }
        }
        boolean eigeneTuer = treppe == null || raum.t.stock == 0;
        if (eigeneTuer && !imWeg(ctx, -1)) ctx.batch.render(modell.links, licht);
        if (eigeneTuer && modell.rechts != null && !imWeg(ctx, 1)) ctx.batch.render(modell.rechts, licht);
        for (int i = 0; i < stuecke.length; i++) if (stuecke[i] != null && !raum.dinge.get(i).weg) ctx.batch.render(stuecke[i], licht);
        for (Car c : autos) { c.syncInstance(); ctx.batch.render(c.instance, licht); }
        ueberfall.render(ctx, licht);
    }

    private ShaderProgram maske;
    private Mesh oeffnung;
    private int stencil = -1;

    /** Zweiter Durchgang nach der Stadt: Raum in der offenen Tür zeichnen. */
    public void tuerblick(GameWorld w, RenderContext ctx) {
        if (raum == null || raum.t.stock > 0 || kameraDrin || offen <= 0.01f) return;
        Tuer t = raum.t;
        if (t.v(ctx.cam.position.x, ctx.cam.position.z) > -Tuer.WAND) return; // Kamera hinter dem Haus
        if (stencil < 0) stencil = Gdx.graphics.getBufferFormat().stencil;
        if (stencil == 0) return;
        if (maske == null) {
            maske = new ShaderProgram("attribute vec3 a_position; uniform mat4 u_m; void main(){ gl_Position = u_m * vec4(a_position,1.0); }",
                    "#ifdef GL_ES\nprecision mediump float;\n#endif\nvoid main(){ gl_FragColor = vec4(0.1,0.1,0.12,1.0); }");
            oeffnung = new Mesh(false, 4, 6, VertexAttribute.Position());
            oeffnung.setIndices(new short[]{0, 1, 2, 2, 3, 0});
        }
        float a = t.breite / 2, v = -Tuer.WAND - 0.16f;
        oeffnung.setVertices(new float[]{t.weltX(-a, v), 0.02f, t.weltZ(-a, v), t.weltX(a, v), 0.02f, t.weltZ(a, v), t.weltX(a, v), t.hoehe, t.weltZ(a, v), t.weltX(-a, v), t.hoehe, t.weltZ(-a, v)});
        GL20 gl = Gdx.gl;
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glEnable(GL20.GL_DEPTH_TEST); gl.glDepthFunc(GL20.GL_LEQUAL); gl.glDepthMask(false);
        gl.glColorMask(false, false, false, false);
        gl.glEnable(GL20.GL_STENCIL_TEST); gl.glStencilMask(0xff);
        gl.glStencilFunc(GL20.GL_ALWAYS, 1, 0xff); gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_REPLACE);
        maske.bind(); maske.setUniformMatrix("u_m", ctx.cam.combined);
        oeffnung.render(maske, GL20.GL_TRIANGLES);
        // In der Öffnung die Tiefe auf unendlich setzen, damit die Hauswand den Raum nicht verdeckt
        gl.glStencilFunc(GL20.GL_EQUAL, 1, 0xff); gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
        gl.glDepthMask(true); gl.glDepthFunc(GL20.GL_ALWAYS); gl.glDepthRangef(1, 1);
        gl.glColorMask(true, true, true, true);
        oeffnung.render(maske, GL20.GL_TRIANGLES);
        gl.glDepthRangef(0, 1); gl.glDepthFunc(GL20.GL_LEQUAL);
        ctx.batch.begin(ctx.cam);
        inhalt(ctx);
        for (int i = 0; i < w.npcs.size; i++) {
            Character c = w.npcs.get(i);
            if (c.instance == null || c.vehicle != null || !raum.imHaus(c.pos.x, c.pos.z)) continue;
            c.syncInstance();
            ctx.batch.render(c.instance, licht);
        }
        if (w.player.vehicle == null && raum.t.v(w.player.pos.x, w.player.pos.z) > -2f && !w.camera.firstPerson(w)) ctx.batch.render(w.player.instance, licht);
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws != null) { Environment merk = ctx.env; ctx.env = licht; ws.render3d(w, ctx); ctx.env = merk; }
        ctx.batch.end();
        gl.glDisable(GL20.GL_STENCIL_TEST);
    }
}
