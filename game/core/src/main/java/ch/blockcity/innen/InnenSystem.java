package ch.blockcity.innen;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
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
    static final class Stand { float raub = -1e6f, geraeumt = -1e6f; boolean[] weg; boolean offen; int kasse = -1; }

    /** Kamera steht in einem Haus: kein Regen auf der Scheibe, Innenlicht. */
    public static boolean kameraDrin;

    private final GameWorld world;
    Raum raum;
    Stand stand;
    private RaumModell modell;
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
    private final Environment licht = new Environment();
    private final Vector3 v1 = new Vector3(), v2 = new Vector3();
    private final BoundingBox bb = new BoundingBox();

    public static InnenSystem get(GameWorld w) { return w.system(InnenSystem.class); }

    public InnenSystem(GameWorld w) {
        world = w;
        kameraDrin = false;
        ueberfall = new Ueberfall(w, this);
        licht.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.6f, 0.59f, 0.57f, 1f));
        licht.set(new ColorAttribute(ColorAttribute.Fog, 0.75f, 0.75f, 0.75f, 1f));
        licht.add(new DirectionalLight().set(0.36f, 0.35f, 0.32f, -0.42f, -0.8f, -0.55f));
    }

    public Raum raum() { return raum; }
    public Array<Insasse> leute() { return leute; }
    public boolean spielerDrin() { return raum != null && world.player.vehicle == null && raum.drin(world.player.pos); }

    // ---------- Laden und Entladen ----------
    private void suchen(GameWorld w) {
        Vector3 p = w.player.pos;
        if (raum != null && raum.drin(p)) return;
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
        entladen();
        raum = new Raum(t, world.city.seed);
        stand = staende.get(t.nr);
        if (stand == null) { stand = new Stand(); staende.put(t.nr, stand); }
        if (stand.weg == null || world.time - stand.geraeumt > 600f && world.time - stand.raub > 600f) { stand.weg = new boolean[raum.dinge.size]; stand.offen = false; stand.kasse = -1; }
        for (int i = 0; i < raum.dinge.size; i++) if (stand.weg[i]) raum.dinge.get(i).weg = true;
        modell = new RaumModell(raum);
        modell.stellen(0);
        world.city.innen = raum; world.city.innenZu = true;
        stuecke = new ModelInstance[raum.dinge.size];
        for (int i = 0; i < stuecke.length; i++) stueck(i);
        for (Raum.Platz p : raum.plaetze) {
            if (p.haeftling && stand.offen) continue;
            Insasse q = new Insasse(world, raum, p);
            leute.add(q); world.npcs.add(q);
        }
        ueberfall.neu();
        if (ch.blockcity.debug.TestScenario.env() != null) System.out.println("[INNEN] geladen in " + (System.nanoTime() - beginn) / 1000000 + " ms: " + t.vorlage + ", " + raum.kaesten.size + " Quader"); // [DEBUG]
    }

    void entladen() {
        if (raum == null) return;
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
            c.display = true; c.pos.set(d.x, 0.15f, d.z); c.yaw = d.yaw;
            autos.add(c);
            return;
        }
        String name = switch (d.art) {
            case WAFFE -> "combat_w_" + ch.blockcity.combat.Weapon.get(d.wert).key;
            case BOOT -> new String[]{"boat_speed", "boat_jet", "boat_fish", "boat_speed"}[d.wert];
            case FLUGZEUG -> new String[]{"ac_prop", "ac_stunt", "ac_jet", "ac_heli", "ac_heli_big"}[d.wert];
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
        float hoch = waffe ? d.y : 0.66f + v1.y * f / 2;
        m.transform.setToTranslation(d.x, hoch, d.z).rotate(Vector3.Y, d.yaw * MathUtils.radiansToDegrees + (waffe ? 90f : 0f)).scale(f, f, f).translate(-v2.x, -v2.y, -v2.z);
        stuecke[i] = m;
    }

    // ---------- Ablauf ----------
    @Override
    public void update(GameWorld w, float dt) {
        suchTimer -= dt;
        if (suchTimer <= 0) { suchTimer = 0.2f; suchen(w); }
        for (int i = leute.size - 1; i >= 0; i--) {
            Insasse q = leute.get(i);
            if (q.removed) { leute.removeIndex(i); continue; }
            if (raum != null || q.zustand == Insasse.Zustand.FOLGT) q.update(w, dt);
            if (raum == null && q.pos.dst2(w.player.pos) > 60f * 60f) q.removed = true;
        }
        if (raum == null) { ueberfall.update(w, dt); return; }
        tuer(w, dt);
        Player p = w.player;
        ziel = null; titel = detail = null;
        boolean bereit = !p.dead && p.vehicle == null && !MenuUi.isOpen();
        if (bereit && spielerDrin()) {
            ziel = anvisieren(w);
            if (ziel != null) ueberfall.bedienen(w, ziel, dt);
        }
        if (bereit && ziel == null) tuerKnopf(w);
        ueberfall.update(w, dt);
    }

    private void tuer(GameWorld w, float dt) {
        Tuer t = raum.t;
        if (raum.tuerRuf) { raum.tuerRuf = false; oeffnen(1.5f); }
        // Offen lassen, solange jemand in der Nähe steht
        float u = t.u(w.player.pos.x, w.player.pos.z), v = t.v(w.player.pos.x, w.player.pos.z);
        if (auf && Math.abs(u) < 2.6f && v > -3.4f && v < 3.2f && w.player.vehicle == null) zuTimer = Math.max(zuTimer, 0.8f);
        for (int i = 0; i < w.npcs.size && auf; i++) {
            Vector3 q = w.npcs.get(i).pos;
            if (Math.abs(t.u(q.x, q.z)) < t.breite && Math.abs(t.v(q.x, q.z)) < 1.3f && q.y < 2f) zuTimer = Math.max(zuTimer, 0.4f);
        }
        if (auf && (zuTimer -= dt) <= 0) { auf = false; AudioSystem.playAt("door", v1.set(t.x, 1, t.z), 0.5f); }
        float vor = offen;
        offen = MathUtils.clamp(offen + (auf ? dt / 0.45f : -dt / 0.5f), 0, 1);
        if (vor != offen) modell.stellen(offen);
        w.city.innenZu = offen < 0.55f;
    }

    void oeffnen(float dauer) {
        if (!auf) { auf = true; AudioSystem.playAt("door", v1.set(raum.t.x, 1, raum.t.z), 0.7f); }
        zuTimer = Math.max(zuTimer, dauer);
    }

    private void tuerKnopf(GameWorld w) {
        if (auf) return;
        Tuer t = raum.t;
        Vector3 p = w.player.pos;
        float u = t.u(p.x, p.z), v = t.v(p.x, p.z);
        if (p.y > 1.5f || Math.abs(u) > 1.9f || v < -2.7f || v > 2.4f) return;
        w.player.claimAction("ÖFFNEN");
        titel = v > 0 ? "Hinaus" : name();
        detail = v > 0 ? null : art();
        if (w.controls.actionPressed) { w.controls.actionPressed = false; oeffnen(3f); }
    }

    /** Anschrift an der Tür. */
    String name() {
        Tuer t = raum.t;
        if (t.ort != null) return t.ort.name;
        String n = t.haus.name;
        return n != null ? n : art();
    }
    private String art() {
        return switch (raum.t.vorlage) {
            case WOHNUNG -> "Wohnung"; case LOFT -> "Loft"; case BUERO -> "Büro"; case CAFE -> "Kaffeebar"; case RESTAURANT -> "Restaurant"; case SUPERMARKT -> "Quartierladen";
            case BIBLIOTHEK -> "Bibliothek"; case FITNESS -> "Fitnessraum"; case LOBBY -> "Empfang"; case SCHULZIMMER -> "Kurslokal"; case WASCHKUECHE -> "Waschsalon"; case BAR -> "Bar";
            case SPIELSALON -> "Spielsalon"; case PRAXIS -> "Arztpraxis"; case LAGER -> "Lagerhalle"; case WERKSTATT -> "Werkstatt"; case STALL -> "Stall"; case HANGAR -> "Hangar";
            case WARTEHALLE -> "Wartehalle"; case KONTROLLRAUM -> "Kontrollraum"; case WEINKELLER -> "Weinkeller"; case WAFFEN -> "Waffenladen"; case AUTOS -> "Verkaufsraum";
            case BOOTE -> "Bootshandel"; case FLUGZEUGE -> "Flugzeughandel"; case KLEIDER -> "Kleiderladen"; case TANKSTELLE -> "Tankstellenshop"; case BANK -> "Schalterhalle"; case SPITAL -> "Notaufnahme";
            case POLIZEI -> "Polizeiposten"; case TUNING -> "Tuning-Werkstatt"; case KIOSK -> "Kiosk"; case WASCHSTRASSE -> "Waschstrasse"; case CLUB -> "Nachtclub"; case HOTEL -> "Hotel";
        };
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
        if (raum != null && raum.drin(victim.pos)) panik(null);
    }
    @Override public void onPlayerRespawn(GameWorld w) { if (raum != null) entladen(); ueberfall.neu(); }

    // ---------- Darstellung ----------
    /** Vor dem Zeichnen: steht die Kamera im Haus? */
    public void kamera(RenderContext ctx) {
        ctx.envInnen = licht;
        Vector3 c = ctx.cam.position;
        kameraDrin = raum != null && c.y < raum.h && raum.imHaus(c.x, c.z);
        if (!kameraDrin && raum != null) { // knapp vor der Türöffnung zählt schon als drin
            float v = raum.t.v(c.x, c.z);
            kameraDrin = offen > 0.3f && c.y < raum.t.hoehe && Math.abs(raum.t.u(c.x, c.z)) < raum.t.breite / 2 && v > -Tuer.WAND - 0.5f && v < 1;
        }
    }

    /** Wird diese Figur nur durch die Tür gesehen? Dann zeichnet sie der zweite Durchgang. */
    public boolean nurDurchTuer(Character c) { return !kameraDrin && raum != null && raum.drin(c.pos) && raum.t.v(c.pos.x, c.pos.z) > 0.4f; }
    public Environment lichtFuer(Character c, Environment draussen) { return raum != null && raum.drin(c.pos) ? licht : draussen; }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) { if (kameraDrin) inhalt(ctx); }

    /** Steht ein offener Flügel zwischen Kamera und Figur, blende ich ihn aus. */
    private boolean imWeg(RenderContext ctx, int seite) {
        if (!kameraDrin || offen < 0.25f) return false;
        Tuer t = raum.t;
        Vector3 c = ctx.cam.position, p = world.player.pos;
        float kante = seite * t.breite / 2, ku = t.u(c.x, c.z) - kante, kv = t.v(c.x, c.z);
        if (kv > 2.6f) return false;
        return Math.abs(ku) < 0.5f || ku * (t.u(p.x, p.z) - kante) < 0;
    }

    private void inhalt(RenderContext ctx) {
        ctx.batch.render(modell.raum, licht);
        if (modell.teile != null && !stand.offen) ctx.batch.render(modell.teile, licht);
        if (!imWeg(ctx, -1)) ctx.batch.render(modell.links, licht);
        if (modell.rechts != null && !imWeg(ctx, 1)) ctx.batch.render(modell.rechts, licht);
        for (int i = 0; i < stuecke.length; i++) if (stuecke[i] != null && !raum.dinge.get(i).weg) ctx.batch.render(stuecke[i], licht);
        for (Car c : autos) { c.syncInstance(); ctx.batch.render(c.instance, licht); }
        ueberfall.render(ctx, licht);
    }

    private ShaderProgram maske;
    private Mesh oeffnung;
    private int stencil = -1;

    /** Zweiter Durchgang nach der Stadt: Raum in der offenen Tür zeichnen. */
    public void tuerblick(GameWorld w, RenderContext ctx) {
        if (raum == null || kameraDrin || offen <= 0.01f) return;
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
        if (w.player.vehicle == null && raum.t.v(w.player.pos.x, w.player.pos.z) > -2f && !w.camera.firstPerson(w) && !w.camera.figurWeg) ctx.batch.render(w.player.instance, licht);
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws != null) { Environment merk = ctx.env; ctx.env = licht; ws.render3d(w, ctx); ctx.env = merk; }
        ctx.batch.end();
        gl.glDisable(GL20.GL_STENCIL_TEST);
    }
}
