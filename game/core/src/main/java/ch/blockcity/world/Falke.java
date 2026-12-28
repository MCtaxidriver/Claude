package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.home.HomeSystem;
import ch.blockcity.input.Controls;
import ch.blockcity.input.TouchControls;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Der Fluganzug FALKE X1 aus der Halle im Falkenhorst: petrolfarbene Platten, weisse Schwingen, ein Visier.
 * Absichtlich viel zu stark: Er fliegt, zündet Nitro ohne Pause, schickt Druckwellen und Suchraketen und steckt fast alles weg.
 */
public final class Falke implements GameSystem {
    public static final int PREIS = 1000000;
    public static boolean besitzt, an;
    private static boolean fliegt, nitro;
    private static final float TEMPO = 40, NITRO = 185;
    private static final Color PETROL = new Color(.05f, .34f, .4f, 1), DUNKEL = new Color(.1f, .13f, .17f, 1), TUERKIS = new Color(.35f, 1f, .95f, 1);
    private static Model teile;
    private static ModelInstance strahl, welle, rakete, klammer, puppe, sockel;
    private final GameWorld w;
    private ModelInstance angezogen;
    private float stoss, raketen, wellenT = -1, start, neigung, schleif;
    private final Vector3 v = new Vector3(), von = new Vector3(), wellenOrt = new Vector3(), soll = new Vector3();
    /** Eine Suchrakete: fliegt ihrem Ziel nach, auch wenn es wegrennt. Ohne Ziel fliegt sie zum Punkt, auf den ich schaue. */
    private static final class Rakete { boolean da; Actor ziel; float warte, zeit, rauch; final Vector3 ort = new Vector3(), tempo = new Vector3(), punkt = new Vector3(); }
    private final Rakete[] flug = new Rakete[16];
    private final Actor[] erfasst = new Actor[8]; private int nz; private float suche, bodenT = -1, ringT = -1;
    private final Vector3 punkt = new Vector3(), boden = new Vector3(), a1 = new Vector3(), a2 = new Vector3();
    private TouchControls.TouchButton bNitro, bStoss, bRakete, bRunter;

    public static Falke get(GameWorld w) { return w.system(Falke.class); }
    public Falke(GameWorld w) { this.w = w; fliegt = nitro = false; for (int i = 0; i < flug.length; i++) flug[i] = new Rakete(); }
    public static boolean fliegt() { return an && fliegt; }
    public static boolean nitro() { return fliegt() && nitro; }
    public static void neu() { besitzt = an = fliegt = nitro = false; }

    // ---------- Anziehen ----------
    /** Teile, die an den Körperteilen der Figur hängen. */
    private static Model teile() {
        if (teile != null) return teile;
        ModelBuilder mb = new ModelBuilder(); mb.begin();
        Bau b = new Bau(), l = new Bau();
        int p = 0x0f5a68, d = 0x1c242c, h = 0xe8f0f2, t = 0x60fff0;
        // Rumpf: Brustplatte mit Kiel, Schulterplatten, Rückenteil und zusammengelegte Schwingen
        b.q(p, 0, .42f, .17f, .5f, .46f, .1f).q(h, 0, .5f, .225f, .12f, .4f, .04f).q(d, 0, .12f, .16f, .44f, .12f, .08f).q(p, -.33f, .64f, 0, .2f, .14f, .36f).q(p, .33f, .64f, 0, .2f, .14f, .36f).q(d, 0, .4f, -.2f, .42f, .5f, .12f);
        for (int s = -1; s <= 1; s += 2) {
            b.farbe(h); for (int k = 0; k < 4; k++) { float o = .62f - k * .11f, w1 = s * (.95f - k * .14f); fl(b, s * .1f, o, -.26f, w1, o + .22f - k * .14f, -.44f, w1 * .92f, o - .02f - k * .14f, -.46f, s * .1f, o - .12f, -.26f); }
            b.farbe(p); fl(b, s * .08f, .7f, -.25f, s * 1.02f, .94f, -.43f, s * .96f, .82f, -.45f, s * .08f, .58f, -.27f);
            l.q(t, s * .12f, .14f, -.28f, .1f, .1f, .06f);
        }
        l.farbe(t); l.dreieck(-.1f, .52f, .252f, 0, .36f, .252f, .1f, .52f, .252f); l.q(t, 0, .54f, .24f, .22f, .03f, .03f);
        mb.node().id = "torso"; b.teil(mb, "a", Bau.glatt()); l.teil(mb, "b", Bau.leuchten(.3f, .9f, .85f));
        // Helm mit Schnabelkante und Visierband
        b = new Bau(); l = new Bau();
        b.q(p, 0, .24f, -.02f, .44f, .4f, .42f).q(h, 0, .46f, -.04f, .1f, .08f, .44f).q(d, 0, .06f, .17f, .3f, .12f, .1f); b.farbe(h); fl(b, -.2f, .3f, .2f, 0, .2f, .32f, 0, .27f, .33f, -.2f, .38f, .2f); fl(b, .2f, .3f, .2f, 0, .2f, .32f, 0, .27f, .33f, .2f, .38f, .2f);
        l.q(t, 0, .2f, .2f, .34f, .06f, .03f);
        mb.node().id = "head"; b.teil(mb, "c", Bau.glatt()); l.teil(mb, "d", Bau.leuchten(.3f, .9f, .85f));
        // Handschuhe und Stiefel
        for (String n : new String[]{"armL", "armR"}) { b = new Bau(); l = new Bau(); b.q(h, 0, -.16f, 0, .2f, .1f, .2f).q(p, 0, -.05f, 0, .2f, .14f, .2f); l.q(t, 0, -.22f, 0, .205f, .02f, .205f); mb.node().id = n; b.teil(mb, n + "1", Bau.glatt()); l.teil(mb, n + "2", Bau.leuchten(.3f, .9f, .85f)); }
        for (String n : new String[]{"legL", "legR"}) { b = new Bau(); l = new Bau(); b.q(h, 0, -.3f, .02f, .22f, .1f, .24f).q(p, 0, -.14f, .02f, .22f, .2f, .24f); l.q(t, 0, -.24f, .15f, .1f, .03f, .02f); mb.node().id = n; b.teil(mb, n + "1", Bau.glatt()); l.teil(mb, n + "2", Bau.leuchten(.3f, .9f, .85f)); }
        for (String n : new String[]{"ellL", "ellR"}) { b = new Bau(); l = new Bau(); b.q(p, 0, -.1f, 0, .185f, .16f, .205f).q(h, 0, -.19f, 0, .19f, .05f, .21f).q(d, 0, -.28f, .005f, .14f, .17f, .17f); l.q(t, 0, -.36f, .005f, .08f, .02f, .1f); mb.node().id = n; b.teil(mb, n + "1", Bau.glatt()); l.teil(mb, n + "2", Bau.leuchten(.3f, .9f, .85f)); }
        for (String n : new String[]{"kneeL", "kneeR"}) { b = new Bau(); l = new Bau(); b.q(h, 0, -.01f, .03f, .225f, .13f, .23f).q(p, 0, -.2f, 0, .22f, .2f, .24f).q(d, 0, -.32f, 0, .23f, .06f, .25f); l.q(t, 0, -.2f, .125f, .04f, .14f, .012f); mb.node().id = n; b.teil(mb, n + "1", Bau.glatt()); l.teil(mb, n + "2", Bau.leuchten(.3f, .9f, .85f)); }
        return teile = mb.end();
    }
    private static void fl(Bau b, float... p) { b.viereck(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11]); b.viereck(p[9], p[10], p[11], p[6], p[7], p[8], p[3], p[4], p[5], p[0], p[1], p[2]); }
    /** Hängt den Anzug an eine Figur oder nimmt ihn ab. Geht auch bei Mitspielern. */
    public static void kleiden(ModelInstance i, boolean ja) {
        if (i == null) return;
        for (String n : new String[]{"torso", "head", "armL", "armR", "legL", "legR", "ellL", "ellR", "kneeL", "kneeR"}) {
            Node k = i.getNode(n);
            if (k == null) continue;
            for (int c = k.getChildCount() - 1; c >= 0; c--) for (Node q = k.getChild(c); q != null; q = null) if (("x1" + n).equals(q.id)) k.removeChild(q);
            if (ja) { Node q = teile().getNode(n).copy(); q.id = "x1" + n; k.addChild(q); }
        }
    }
    public static void umziehen(GameWorld w) {
        if (!besitzt) return;
        Falke f = get(w);
        an = !an; fliegt = nitro = false;
        w.toast(an ? "FALKE X1 bereit. SPRUNG halten zum Abheben, Flamme für Nitro." : "Fluganzug abgelegt", 4, TUERKIS);
        AudioSystem.play(w, an ? "gong" : "schloss_auf", .9f);
        f.anpassen();
    }
    private void anpassen() {
        Player p = w.player;
        if (angezogen != null && (!an || angezogen != p.instance)) { kleiden(angezogen, false); angezogen = null; EconomySystem es = EconomySystem.get(w); if (es != null) es.kleiderNeu(); }
        if (an && angezogen == null && p.instance != null) { kleiden(p.instance, true); p.setColors(PETROL, DUNKEL, null); angezogen = p.instance; }
    }

    // ---------- Fliegen ----------
    /** Übernimmt die Bewegung, solange ich fliege. Aus Player.update. */
    public static boolean steuern(GameWorld w, Player p, Controls c, float dt, boolean drin) {
        Falke f = an ? get(w) : null;
        if (f == null || w.city.fremd != null || drin || w.city.keller != null || w.city.etage != null) { fliegt = nitro = false; return false; }
        if (!fliegt) {
            f.start = c.jump && !p.onGround ? f.start + dt : p.onGround && c.jump ? f.start : 0;
            if (f.start < .2f && !(f.bNitro != null && f.bNitro.held) && !c.sprint) return false;
            if (c.sprint && !c.jump && f.start < .2f) return false;
            fliegt = true; f.start = 0; p.vel.y = 9; p.onGround = false;
            AudioSystem.play(w, "nitro", .7f);
        }
        nitro = c.sprint || f.bNitro != null && f.bNitro.held;
        float yaw = w.camera.yaw, neig = -w.camera.pitch + (w.camera.firstPerson(w) ? 0 : .3f), plus = 1;
        float mx = c.moveX, my = nitro ? Math.max(1, c.moveY) : c.moveY, fx = MathUtils.sin(yaw), fz = MathUtils.cos(yaw), t = (nitro ? NITRO : TEMPO) * plus, vor = MathUtils.cos(neig) * my;
        f.soll.set(fx * vor - fz * mx, MathUtils.sin(neig) * my, fz * vor + fx * mx);
        if (f.soll.len2() > 1) f.soll.nor();
        f.soll.scl(t);
        boolean ab = c.down || f.bRunter != null && f.bRunter.held;
        if (c.jump) f.soll.y += 24 * plus; if (ab) f.soll.y -= 26 * plus;
        p.vel.lerp(f.soll, Math.min(1, (nitro ? 5 : 4) * dt));
        // Bei Nitro sind es mehrere Meter pro Bild: in kleinen Schritten, damit ich nicht durch Häuser fliege
        float weg = p.vel.len() * dt; int n = Math.max(1, MathUtils.ceil(weg / .5f));
        for (int i = 0; i < n; i++) {
            float vorX = p.pos.x, vorY = p.pos.y, vorZ = p.pos.z;
            p.pos.mulAdd(p.vel, dt / n);
            float decke = p.vel.y > 0 ? w.city.decke(p.pos.x, p.pos.z, vorY + 1.7f, p.pos.y + 1.7f, p.radius) : Float.MAX_VALUE;
            if (decke < Float.MAX_VALUE) { p.pos.y = Math.min(p.pos.y, decke - 1.72f); p.vel.y = 0; }
            float boden = w.groundHeight(p.pos.x, p.pos.z, Math.max(p.pos.y, vorY));
            if (boden < 0) boden = .3f; // knapp über dem Wasser
            if (p.pos.y <= boden) { p.pos.y = boden; if (p.vel.y < 0) p.vel.y = 0; }
            if (w.city.resolveCircle(p.pos, p.radius, f.v)) {
                float gegen = p.vel.x * f.v.x + p.vel.z * f.v.z;
                if (gegen < 0) { p.vel.x -= f.v.x * gegen; p.vel.z -= f.v.z * gegen; }
            }
            float rand = CityMap.WORLD_SIZE - 12; p.pos.x = MathUtils.clamp(p.pos.x, 12, rand); p.pos.z = MathUtils.clamp(p.pos.z, 12, rand); p.pos.y = Math.min(p.pos.y, 620);
        }
        float boden = w.groundHeight(p.pos.x, p.pos.z, p.pos.y);
        p.onGround = false; p.swimming = false; p.swimPose = false;
        if (p.pos.y <= boden + .06f && boden >= 0 && !c.jump && !nitro && p.vel.y < .5f) { fliegt = false; p.onGround = true; p.vel.y = 0; }
        float eben = (float) Math.hypot(p.vel.x, p.vel.z);
        if (eben > 1) p.yaw = Character.lerpAngle(p.yaw, MathUtils.atan2(p.vel.x, p.vel.z), Math.min(1, 9 * dt)); else p.yaw = Character.lerpAngle(p.yaw, yaw, Math.min(1, 6 * dt));
        f.neigung += (MathUtils.clamp(eben / 32, 0, 1) * 74 - f.neigung) * Math.min(1, 6 * dt);
        w.camera.fovOffset += nitro ? 22 : eben * .12f;
        if (nitro) w.camera.shake(.02f);
        AudioSystem.triebwerk(nitro ? .8f : .35f);
        return true;
    }
    /** Startschacht im Labor: schiesst mich fliegend über den Landeplatz. */
    public static void starten(GameWorld w, float x, float y, float z) {
        Player p = w.player; p.pos.set(x, y + 3, z); p.vel.set(0, 95, 0); p.onGround = false; fliegt = true; nitro = false;
        w.camera.snapTo(w); w.camera.shake(.4f); AudioSystem.play(w, "nitro", 1);
    }
    /** Körperneigung im Flug in Grad. */
    public static float neigung(GameWorld w) { Falke f = fliegt() ? get(w) : null; return f == null ? 0 : f.neigung; }
    /** Was vom Schaden durchkommt. Eigene Druckwellen und Stürze tun nie weh. */
    public static float schutz(ch.blockcity.entity.Actor quelle, Player p) { return !an ? 1 : quelle == p || quelle == null ? 0 : .08f; }

    // ---------- Angriffe ----------
    private boolean feind(Character c) {
        if (c.dead || c.removed || c.kind || c.vehicle != null) return false;
        return c instanceof ch.blockcity.police.Officer && w.wantedLevel > 0 || c instanceof ch.blockcity.activities.Gangster || c instanceof ch.blockcity.minigames.Zombie || c instanceof ch.blockcity.innen.Insasse i && i.istBande();
    }
    /** Trifft alles um mich herum. Im Flug schlägt sie zusätzlich bis auf den Boden unter mir durch. */
    private void druckwelle() {
        if (stoss > 0) return;
        Vector3 p = w.player.pos;
        stoss = .7f; wellenT = 0; wellenOrt.set(p);
        WeaponSystem.spawnExplosion(w, v.set(p).add(0, .8f, 0), 24, 320, w.player);
        float tief = Math.max(0, w.groundHeight(p.x, p.z, p.y)), hoch = p.y - tief;
        if (hoch > 6) { boden.set(p.x, tief, p.z); bodenT = hoch / 260; }
        w.camera.shake(.35f);
    }
    private static Vector3 mitte(Actor a, Vector3 aus) { return aus.set(a.pos).add(0, a instanceof Character c ? c.knockdownTimer > 0 ? .3f : 1 : a instanceof Vehicle ? .9f : 0, 0); }
    private static boolean weg(Actor a) { return a == null || a.dead || a.removed || a instanceof Character c && c.vehicle != null || a instanceof ch.blockcity.police.PoliceHeli h && h.gone; }
    /** Die F-35 benutzt dieselben Suchraketen wie der Anzug. */
    private ch.blockcity.aircraft.Airplane jet() { return w.player.vehicle instanceof ch.blockcity.aircraft.Airplane a && a.spec == ch.blockcity.aircraft.Airplane.F35 && !a.exploded ? a : null; }
    private Vector3 hier() { return w.player.vehicle != null ? w.player.vehicle.pos : w.player.pos; }
    private Vector3 tempo() { return w.player.vehicle != null ? w.player.vehicle.vel : w.player.vel; }
    private boolean frei(Actor a) {
        von.set(hier()).add(0, 1.5f, 0); mitte(a, a1).sub(von); float d = a1.len();
        return d < 1.5f || w.city.raycast(von, a1.scl(1 / d), d) >= d - 1.2f;
    }
    /** Nimmt die nächsten sichtbaren Feinde ins Visier, ohne Feinde das, worauf ich schaue. */
    private void erfassen() {
        Player p = w.player; nz = 0;
        var k = w.camera.cam; a2.set(k.direction).nor();
        for (int runde = 0; runde < 24 && nz < erfasst.length; runde++) {
            Actor best = null; float bd = jet() != null ? 420 * 420 : 170 * 170;
            for (Character c : w.npcs) if (c.erfasst != rundeNr && feind(c)) { float d = c.pos.dst2(p.pos); if (d < bd) { bd = d; best = c; } }
            if (w.wantedLevel > 0) for (Vehicle f : w.vehicles) if (f.erfasst != rundeNr && f.police && !f.dead && !f.exploded && f.driver != null) { float d = f.pos.dst2(p.pos); if (d < bd) { bd = d; best = f; } }
            if (best == null) break;
            best.erfasst = rundeNr;
            if (frei(best)) erfasst[nz++] = best;
        }
        rundeNr++;
        var ps = ps(w);
        if (ps != null && ps.heli != null && !ps.heli.gone && ps.heli.pos.dst2(p.pos) < 260 * 260 && frei(ps.heli)) { if (nz == erfasst.length) nz--; erfasst[nz++] = ps.heli; }
        // Der Strahl beginnt auf Höhe der Figur, sonst trifft er, was zwischen ihr und der Kamera liegt
        float vor = Math.max(0, von.set(hier()).add(0, 1.4f, 0).sub(k.position).dot(a2)) + (jet() != null ? 9 : 1);
        von.set(k.position).mulAdd(a2, vor);
        CombatUtil.Hit h = CombatUtil.raycast(w, von, a2, jet() != null ? 900 : 420, p, p.vehicle);
        punkt.set(h.point); Actor genau = h.actor;
        if (nz > 0) return;
        if (genau == null || genau instanceof ch.blockcity.netz.Mitspieler) {
            genau = null; float bw = .985f; // rund zehn Grad um die Mitte
            for (int i = 0, n = w.npcs.size, m = w.vehicles.size; i < n + m; i++) {
                Actor a = i < n ? w.npcs.get(i) : w.vehicles.get(i - n);
                if (a == p.vehicle || weg(a) || a instanceof Character c && c.kind || a instanceof ch.blockcity.netz.Mitspieler || a instanceof Vehicle f && (f.display || f.exploded || f.driver instanceof ch.blockcity.netz.Mitspieler || f instanceof ch.blockcity.netz.Geist)) continue;
                mitte(a, a1).sub(von); float d = a1.len();
                if (d < 4 || d > (jet() != null ? 500 : 240)) continue;
                float wi = a1.dot(a2) / d;
                if (wi > bw && frei2(a, d)) { bw = wi; genau = a; }
            }
        }
        if (genau != null && !weg(genau) && !(genau instanceof Vehicle f && f.display)) erfasst[nz++] = genau;
    }
    private boolean frei2(Actor a, float d) { return w.city.raycast(von, mitte(a, a1).sub(von).scl(1 / d), d) >= d - 1.2f; }
    private int rundeNr = 1;
    private static ch.blockcity.police.PoliceSystem ps(GameWorld w) { return w.system(ch.blockcity.police.PoliceSystem.class); }

    /** Mindestens vier Raketen, bei vielen Feinden für jeden eine. */
    private void suchraketen() {
        if (raketen > 0) return;
        raketen = .9f; erfassen();
        Player p = w.player; int n = Math.max(4, nz);
        for (int i = 0, k = 0; i < flug.length && k < n; i++) {
            Rakete r = flug[i];
            if (r.da) continue;
            r.da = true; r.warte = k * .06f; r.zeit = 0; r.rauch = 0;
            r.ziel = nz == 0 ? null : erfasst[k % nz];
            r.punkt.set(punkt); if (nz == 0 && k > 0) r.punkt.add(MathUtils.random(-5f, 5f), 0, MathUtils.random(-5f, 5f));
            r.tempo.set(k % 2 == 0 ? 1 : -1, .5f + k / 2 * .35f, 0); // Seite und Höhe, die Richtung kommt beim Start
            k++;
        }
        for (int i = 0; i < nz; i++) ch.blockcity.netz.Netz.schuss(v.set(hier()).add(0, 1.5f, 0), mitte(erfasst[i], a1));
    }
    private void raketenFlug(float dt) {
        Player p = w.player; WeaponSystem ws = WeaponSystem.get(w);
        for (Rakete r : flug) {
            if (!r.da) continue;
            if (r.warte > 0 || r.zeit == 0) {
                if ((r.warte -= dt) > 0) continue;
                // Aus dem Rücken schräg nach oben und zur Seite, das eigene Tempo kommt dazu
                float s = r.tempo.x, ho = r.tempo.y, y = w.camera.yaw, breit = jet() != null ? 2.4f : .45f;
                r.ort.set(hier()).add(MathUtils.cos(y) * s * breit, jet() != null ? -.6f : 1.6f, -MathUtils.sin(y) * s * breit);
                r.tempo.set(MathUtils.cos(y) * s * 14 + MathUtils.sin(y) * 26, ho * 22, -MathUtils.sin(y) * s * 14 + MathUtils.cos(y) * 26).add(tempo());
                AudioSystem.play(w, "rakete", .6f);
            }
            r.zeit += dt;
            if (r.ziel != null) { if (weg(r.ziel)) r.ziel = null; else mitte(r.ziel, r.punkt); }
            a1.set(r.punkt).sub(r.ort); float d = a1.len(), t = (tempo().len() + 95) * Math.min(1, .45f + r.zeit * 1.6f);
            r.tempo.lerp(a1.scl(t / Math.max(.01f, d)), Math.min(1, (r.zeit < .15f ? 1.5f : 5 + r.zeit * 9) * dt));
            float schritt = r.tempo.len() * dt;
            a2.set(r.tempo).nor();
            CombatUtil.Hit h = CombatUtil.raycast(w, r.ort, a2, schritt, p, p.vehicle);
            boolean da = d < Math.max(1.6f, schritt), an = h.actor != null || h.solid;
            if (da || an || r.zeit > 8) {
                r.da = false;
                v.set(da ? r.punkt : an ? h.point : r.ort); if (!da) v.mulAdd(a2, -.3f);
                Actor voll = h.actor != null ? h.actor : da ? r.ziel : null;
                if (r.ziel instanceof ch.blockcity.police.PoliceHeli he && da) { he.gone = true; ps(w).heliPause = 25; w.toast("Helikopter abgeschossen", 2.5f, TUERKIS); WeaponSystem.spawnExplosion(w, v, 12, 200, p); continue; }
                if (voll != null && voll != p) CombatUtil.applyDamage(w, voll, 220, p);
                WeaponSystem.spawnExplosion(w, v, 7.5f, 260, p);
                continue;
            }
            r.ort.mulAdd(r.tempo, dt);
            if ((r.rauch -= dt) <= 0) { r.rauch = .035f; if (ws != null) ws.rauch(r.ort); }
        }
    }

    // ---------- Halle ----------
    /** Wo der Anzug im Falkenhorst steht. */
    private boolean standort(Vector3 o) { return HomeSystem.get(w).anzugplatz(o); }

    @Override public void update(GameWorld world, float dt) {
        if (stoss > 0) stoss -= dt; if (raketen > 0) raketen -= dt;
        if (wellenT >= 0 && (wellenT += dt * 2.4f) > 1) wellenT = -1;
        anpassen();
        if (bodenT >= 0 && (bodenT -= dt) < 0) { WeaponSystem.spawnExplosion(w, v.set(boden).add(0, .8f, 0), 24, 320, w.player); ringT = 0; }
        if (ringT >= 0 && (ringT += dt * 2.4f) > 1) ringT = -1;
        raketenFlug(dt);
        Player p = w.player;
        if (an && !p.dead && p.health < p.maxHealth) p.health = Math.min(p.maxHealth, p.health + 14 * dt);
        if (p.dead) fliegt = nitro = false;
        knoepfe();
        Controls c = w.controls;
        if (an && p.vehicle == null && !p.dead) {
            boolean taste = com.badlogic.gdx.Gdx.input != null;
            if (bStoss != null && (bStoss.getippt || bStoss.held) || taste && com.badlogic.gdx.Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.G)) druckwelle();
            if (bRakete != null && (bRakete.getippt || bRakete.held) || taste && com.badlogic.gdx.Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.H)) suchraketen();
            if (bRakete != null && bRakete.visible && (suche -= dt) <= 0) { suche = .25f; erfassen(); }
        } else if (jet() != null && !p.dead) jetWaffen(dt);
        else nz = 0;
        if (p.vehicle == null && standort(von) && von.dst2(p.pos) < 2.6f * 2.6f) {
            p.claimAction("ANZUG");
            HomeSystem.get(w).hint = besitzt ? an ? "Tippe: Fluganzug ablegen" : "Tippe: Fluganzug anziehen" : "Tippe: Fluganzug FALKE X1";
            if (c.actionPressed) { c.actionPressed = false; if (besitzt) umziehen(w); else kaufmenu(); }
        }
    }
    private float kanone; private TouchControls.TouchButton jRakete, jBrenner, jKanone;
    private final Vector3 lauf = new Vector3(), nase = new Vector3();
    /** Knöpfe der F-35: Suchraketen, Kanone und Nachbrenner. */
    private void jetWaffen(float dt) {
        var a = jet(); var in = com.badlogic.gdx.Gdx.input;
        if ((suche -= dt) <= 0) { suche = .25f; erfassen(); }
        if (jRakete != null && (jRakete.getippt || jRakete.held) || in != null && in.isKeyJustPressed(com.badlogic.gdx.Input.Keys.H)) suchraketen();
        a.brenner = jBrenner != null && jBrenner.held || w.controls.sprint;
        if (a.brenner) { w.camera.fovOffset += 16; w.camera.shake(.015f); }
        kanone -= dt;
        if (!(jKanone != null && (jKanone.getippt || jKanone.held) || in != null && in.isKeyPressed(com.badlogic.gdx.Input.Keys.F)) || kanone > 0) return;
        kanone = .07f;
        float cp = MathUtils.cos(a.pitch);
        lauf.set(a.forwardX() * cp, MathUtils.sin(a.pitch), a.forwardZ() * cp);
        // Zielhilfe: Liegt ein erfasstes Ziel fast vor der Nase, zieht die Kanone dorthin
        for (int i = 0; i < nz; i++) { mitte(erfasst[i], nase).sub(a.pos).nor(); if (nase.dot(lauf) > .985f) { lauf.set(nase); break; } }
        CombatUtil.scatter(lauf, .006f);
        nase.set(a.pos).mulAdd(lauf, 8);
        CombatUtil.fireBullet(w, w.player, nase, nase, lauf, 600, 55, a);
        AudioSystem.play(w, "minigun", .5f);
    }
    private void kaufmenu() {
        MenuPanel m = new MenuPanel("Fluganzug FALKE X1");
        boolean haus = HomeSystem.get(w).hatFalkenhorst();
        m.text = "Fliegt mit 140 km/h, mit Nitro über 650 km/h und ohne Pause. Dazu Druckwelle, Suchraketen und Panzerung, die fast alles abhält." + (haus ? "" : "\nDen Anzug gibt es nur für die Besitzer dieser Villa.");
        MenuPanel.Item it = m.add("Kaufen", MenuUi.chf(PREIS), pp -> {
            if (!haus || !w.spendMoney(PREIS, "FALKE X1 gekauft")) return;
            besitzt = true; MenuUi.close(); if (!an) umziehen(w);
            ch.blockcity.economy.SaveSystem s = ch.blockcity.economy.SaveSystem.get(w); if (s != null) s.save();
        });
        if (haus) MenuUi.priceTag(it, w.money, PREIS); else it.enabled = false;
        m.add("Nicht jetzt", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }
    /** Anzeige im Visier: Höhe über Boden, Tempo und was die beiden Kreise bedeuten. */
    private void visier(ch.blockcity.ui.Hud hud) {
        if (!an || ch.blockcity.GameScreen.current.touch.fahrt || w.player.dead || w.paused || hud.hideHud || w.player.vehicle != null || ch.blockcity.activities.PhoneHud.istOffen() || bNitro == null || !bNitro.visible) return; float W = hud.W(), H = hud.H(), s = hud.scale; Vector3 p = w.player.pos, g = w.player.vel; float boden = Math.max(0, p.y - w.city.boden(p.x, p.z)); int kmh = Math.round((float) Math.sqrt(g.x * g.x + g.y * g.y + g.z * g.z) * 3.6f);
        hud.box(W * .5f - 92 * s, H * .045f, 184 * s, 26 * s, .05f, .07f, .1f, .8f); hud.drawText("HÖHE " + Math.round(boden) + " M", W * .5f - 84 * s, H * .045f + 17 * s, .85f, TUERKIS, 0); hud.drawText(kmh + " KM/H", W * .5f + 84 * s, H * .045f + 17 * s, .85f, TUERKIS, 2);
        String z = !fliegt() ? "SPRUNG HALTEN ZUM ABHEBEN" : stoss > 0 || raketen > 0 ? "LÄDT AUF" : "WELLE UND RAKETE BEREIT"; hud.drawText(z, W * .5f, H * .045f + 38 * s, .6f, com.badlogic.gdx.graphics.Color.WHITE, 1);
    }
    public void debugAn() { besitzt = true; if (!an) umziehen(w); }
    private void knoepfe() {
        TouchControls t = ch.blockcity.GameScreen.current == null ? null : ch.blockcity.GameScreen.current.touch;
        if (t == null) return;
        if (bNitro == null || t.get("fNitro") != bNitro) {
            ch.blockcity.GameScreen.current.hud.overlays.add((welt, hud) -> visier(hud));
            bNitro = t.addButton("fNitro", "NITRO", -.355f, .175f, .085f, TouchControls.FOOT); bNitro.icon = TouchControls.ICON_FLAME;
            bStoss = t.addButton("fStoss", "WELLE", -.51f, .12f, .062f, TouchControls.FOOT); bRakete = t.addButton("fRakete", "RAKETE", -.51f, .29f, .062f, TouchControls.FOOT);
            jRakete = t.addButton("jRakete", "RAKETE", -.2f, .36f, .085f, TouchControls.VEHICLE); jKanone = t.addButton("jKanone", "", -.42f, .3f, .075f, TouchControls.VEHICLE); jKanone.icon = TouchControls.ICON_BULLET; jBrenner = t.addButton("jBrenner", "BRENNER", -.27f, .14f, .085f, TouchControls.VEHICLE); jBrenner.icon = TouchControls.ICON_FLAME;
            bRunter = t.addButton("fRunter", "RUNTER", -.66f, .12f, .055f, TouchControls.FOOT);
        }
        boolean da = an && w.city.fremd == null && !(w.city.innen != null && w.city.innen.drin(w.player.pos)) && w.city.keller == null && w.city.etage == null;
        bNitro.visible = bStoss.visible = bRakete.visible = da; bRunter.visible = da && fliegt;
        jRakete.visible = jKanone.visible = jBrenner.visible = jet() != null; jRakete.progress = Math.max(0, 1 - raketen / .9f);
        bStoss.progress = Math.max(0, 1 - stoss / .7f); bRakete.progress = Math.max(0, 1 - raketen / .9f);
    }

    // ---------- Bild ----------
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (strahl == null) {
            Bau b = new Bau();
            strahl = new ModelInstance(b.rohr(0x60fff0, 0, -1, 0, 0, 0, .09f, 8).rohr(0xf0ffff, 0, -.6f, 0, 0, .01f, .05f, 8).modell(Bau.leuchten(.5f, .95f, .9f)));
            Bau r = new Bau(); for (int i = 0; i < 40; i++) { float a = i * MathUtils.PI2 / 40; r.q(0x80fff4, MathUtils.sin(a), .5f, MathUtils.cos(a), .16f, .04f, .16f); }
            Bau g = new Bau(), z = new Bau();
            g.q(0xe8f0f2, 0, 0, 0, .16f, .16f, .7f).q(0x0f5a68, 0, 0, .4f, .12f, .12f, .16f).q(0x0f5a68, 0, 0, -.3f, .44f, .04f, .16f).q(0x0f5a68, 0, 0, -.3f, .04f, .44f, .16f).q(0xffd070, 0, 0, -.5f, .12f, .12f, .34f);
            rakete = new ModelInstance(g.modell(Bau.leuchten(.6f, .55f, .4f)));
            for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) z.q(0xff7038, x * .8f, y, 0, .42f, .09f, .02f).q(0xff7038, x, y * .8f, 0, .09f, .42f, .02f);
            klammer = new ModelInstance(z.modell(Bau.leuchten(1, .45f, .2f)));
            welle = new ModelInstance(r.modell(Bau.leuchten(.5f, .95f, .9f)));
        }
        Player p = w.player;
        if (fliegt() && !p.dead && !w.camera.firstPerson(w)) for (int s = -1; s <= 1; s += 2) {
            float g = (nitro ? 3.4f : .9f) + MathUtils.random(.5f);
            strahl.transform.setToTranslation(p.pos).rotateRad(Vector3.Y, p.yaw).translate(0, .9f, 0).rotate(Vector3.X, neigung).translate(s * .13f, .1f, -.3f).scale(nitro ? 1.6f : 1, g, nitro ? 1.6f : 1);
            ctx.batch.render(strahl, ctx.env);
            strahl.transform.setToTranslation(p.pos).rotateRad(Vector3.Y, p.yaw).translate(0, .9f, 0).rotate(Vector3.X, neigung).translate(s * .13f, -.86f, 0).scale(.8f, g * .6f, .8f);
            ctx.batch.render(strahl, ctx.env);
        }
        if (wellenT >= 0) { float g = 1 + wellenT * 23; welle.transform.setToTranslation(wellenOrt).scale(g, 1 + wellenT * 2, g); ctx.batch.render(welle, ctx.env); }
        if (ringT >= 0) { float g = 1 + ringT * 23; welle.transform.setToTranslation(boden).scale(g, 1 + ringT * 2, g); ctx.batch.render(welle, ctx.env); }
        for (Rakete r : flug) if (r.da && r.zeit > 0) {
            rakete.transform.setToTranslation(r.ort).rotate(Vector3.Z, a1.set(r.tempo).nor()).scl(1.3f); ctx.batch.render(rakete, ctx.env);
        }
        // Klammern um jedes erfasste Ziel, von weitem gleich gross
        if (!p.dead && (jet() != null || an && bRakete != null && bRakete.visible && p.vehicle == null)) for (int i = 0; i < nz; i++) {
            Actor a = erfasst[i];
            if (weg(a)) continue;
            mitte(a, v); float g = Math.max(a instanceof Character ? 1 : a instanceof Vehicle f ? f.length * .5f : 4, v.dst(ctx.cam.position) * .028f);
            klammer.transform.setToTranslation(v).rotate(Vector3.Z, a1.set(ctx.cam.direction).scl(-1)).scl(g); ctx.batch.render(klammer, ctx.env);
        }
        if (standort(von) && von.dst2(ctx.cam.position) < 60 * 60) {
            if (sockel == null) {
                Bau b = new Bau(), l = new Bau();
                b.rohr(0x2a3038, 0, 0, 0, 1.05f, .22f, .95f, 6).rohr(0xc87a44, 0, .22f, 0, .96f, .27f, .96f, 6).rohr(0x2a3038, 0, 2.75f, 0, .9f, 2.95f, 1, 6); for (int i = 0; i < 3; i++) { float a = i * 2.0944f + 3.1416f; b.q(0x3a424c, MathUtils.sin(a) * .85f, 1.5f, MathUtils.cos(a) * .85f, .12f, 2.6f, .12f); }
                l.rohr(0x60fff0, 0, .27f, 0, .8f, .3f, .8f, 6).rohr(0x60fff0, 0, 2.7f, 0, .7f, 2.75f, .7f, 6);
                ModelBuilder mb = new ModelBuilder(); mb.begin(); b.teil(mb, "s", Bau.glatt()); l.teil(mb, "l", Bau.leuchten(.3f, .9f, .85f)); sockel = new ModelInstance(mb.end());
                puppe = new ModelInstance(w.models.get("human")); kleiden(puppe, true);
                for (String[] q : new String[][]{{"shirt", "p"}, {"pants", "d"}, {"skin", "d"}, {"hair", "d"}}) if (puppe.getMaterial(q[0]) != null) puppe.getMaterial(q[0]).set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(q[1].equals("p") ? PETROL : DUNKEL));
            }
            sockel.transform.setToTranslation(von); ctx.batch.render(sockel, ctx.env);
            if (!an) { schleif += com.badlogic.gdx.Gdx.graphics.getDeltaTime() * 25; puppe.transform.setToTranslation(von).translate(0, .32f, 0).rotate(Vector3.Y, 180 + schleif); ctx.batch.render(puppe, ctx.env); }
        }
    }
}
