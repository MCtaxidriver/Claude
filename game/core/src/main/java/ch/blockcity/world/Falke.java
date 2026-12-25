package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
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
    private static ModelInstance strahl, welle, puppe, sockel;
    private final GameWorld w;
    private ModelInstance angezogen;
    private float stoss, raketen, wellenT = -1, start, neigung, schleif;
    private final Vector3 v = new Vector3(), von = new Vector3(), wellenOrt = new Vector3(), soll = new Vector3();
    private final float[][] ziele = new float[8][5]; private int nz;
    private TouchControls.TouchButton bNitro, bStoss, bRakete, bRunter;

    public static Falke get(GameWorld w) { return w.system(Falke.class); }
    public Falke(GameWorld w) { this.w = w; fliegt = nitro = false; }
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
        mb.node().id = "torso"; b.teil(mb, "a", Bau.matt()); l.teil(mb, "b", Bau.leuchten(.3f, .9f, .85f));
        // Helm mit Schnabelkante und Visierband
        b = new Bau(); l = new Bau();
        b.q(p, 0, .24f, -.02f, .44f, .4f, .42f).q(h, 0, .46f, -.04f, .1f, .08f, .44f).q(d, 0, .06f, .17f, .3f, .12f, .1f); b.farbe(h); fl(b, -.2f, .3f, .2f, 0, .2f, .32f, 0, .27f, .33f, -.2f, .38f, .2f); fl(b, .2f, .3f, .2f, 0, .2f, .32f, 0, .27f, .33f, .2f, .38f, .2f);
        l.q(t, 0, .2f, .2f, .34f, .06f, .03f);
        mb.node().id = "head"; b.teil(mb, "c", Bau.matt()); l.teil(mb, "d", Bau.leuchten(.3f, .9f, .85f));
        // Handschuhe und Stiefel
        for (String n : new String[]{"armL", "armR"}) { b = new Bau(); l = new Bau(); b.q(h, 0, -.16f, 0, .2f, .1f, .2f).q(p, 0, -.05f, 0, .2f, .14f, .2f); l.q(t, 0, -.22f, 0, .205f, .02f, .205f); mb.node().id = n; b.teil(mb, n + "1", Bau.matt()); l.teil(mb, n + "2", Bau.leuchten(.3f, .9f, .85f)); }
        for (String n : new String[]{"legL", "legR"}) { b = new Bau(); l = new Bau(); b.q(h, 0, -.3f, .02f, .22f, .1f, .24f).q(p, 0, -.14f, .02f, .22f, .2f, .24f); l.q(t, 0, -.24f, .15f, .1f, .03f, .02f); mb.node().id = n; b.teil(mb, n + "1", Bau.matt()); l.teil(mb, n + "2", Bau.leuchten(.3f, .9f, .85f)); }
        return teile = mb.end();
    }
    private static void fl(Bau b, float... p) { b.viereck(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11]); b.viereck(p[9], p[10], p[11], p[6], p[7], p[8], p[3], p[4], p[5], p[0], p[1], p[2]); }
    /** Hängt den Anzug an eine Figur oder nimmt ihn ab. Geht auch bei Mitspielern. */
    public static void kleiden(ModelInstance i, boolean ja) {
        if (i == null) return;
        for (String n : new String[]{"torso", "head", "armL", "armR", "legL", "legR"}) {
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
        if (f == null || w.city.fremd != null || drin || w.city.keller != null) { fliegt = nitro = false; return false; }
        if (!fliegt) {
            f.start = c.jump && !p.onGround ? f.start + dt : p.onGround && c.jump ? f.start : 0;
            if (f.start < .2f && !(f.bNitro != null && f.bNitro.held) && !c.sprint) return false;
            if (c.sprint && !c.jump && f.start < .2f) return false;
            fliegt = true; f.start = 0; p.vel.y = 9; p.onGround = false;
            AudioSystem.play(w, "nitro", .7f);
        }
        nitro = c.sprint || f.bNitro != null && f.bNitro.held;
        float yaw = w.camera.yaw, neig = -w.camera.pitch + (w.camera.firstPerson(w) ? 0 : .3f), plus = ch.blockcity.activities.Faehigkeiten.flieger();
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
    /** Körperneigung im Flug in Grad. */
    public static float neigung(GameWorld w) { Falke f = fliegt() ? get(w) : null; return f == null ? 0 : f.neigung; }
    /** Was vom Schaden durchkommt. Eigene Druckwellen und Stürze tun nie weh. */
    public static float schutz(ch.blockcity.entity.Actor quelle, Player p) { return !an ? 1 : quelle == p || quelle == null ? 0 : .08f; }

    // ---------- Angriffe ----------
    private boolean feind(Character c) {
        if (c.dead || c.removed || c.kind || c.vehicle != null) return false;
        return c instanceof ch.blockcity.police.Officer && w.wantedLevel > 0 || c instanceof ch.blockcity.activities.Gangster || c instanceof ch.blockcity.minigames.Zombie || c instanceof ch.blockcity.innen.Insasse i && i.istBande();
    }
    private void druckwelle() {
        if (stoss > 0) return;
        stoss = .7f; wellenT = 0; wellenOrt.set(w.player.pos);
        WeaponSystem.spawnExplosion(w, v.set(w.player.pos).add(0, .8f, 0), 17, 170, w.player);
        w.camera.shake(.35f);
    }
    private void suchraketen() {
        if (raketen > 0) return;
        raketen = 1.1f; nz = 0;
        Vector3 p = w.player.pos;
        for (int runde = 0; runde < ziele.length; runde++) {
            Character best = null; float bd = 90 * 90;
            aussen: for (Character c : w.npcs) { if (!feind(c)) continue; float d = c.pos.dst2(p); if (d >= bd) continue; for (int k = 0; k < nz; k++) if (Vector3.dst2(ziele[k][0], ziele[k][1], ziele[k][2], c.pos.x, c.pos.y, c.pos.z) < 9) continue aussen; bd = d; best = c; }
            if (best == null) break;
            merke(best.pos, runde);
        }
        if (nz == 0 && w.wantedLevel > 0) for (ch.blockcity.entity.Vehicle f : w.vehicles) if (f.police && !f.dead && f.driver != null && f.pos.dst2(p) < 110 * 110 && nz < 4) merke(f.pos, nz);
        if (nz == 0) { // kein Feind da: dorthin, wo ich hinschaue
            var k = w.camera.cam; von.set(p).add(0, 1.4f, 0); float d = w.city.raycast(von, k.direction, 90);
            v.set(von).mulAdd(k.direction, d - .3f); merke(v, 0); if (nz > 0) ziele[0][1] = v.y;
        }
        AudioSystem.play(w, "laser", .8f);
    }
    private void merke(Vector3 o, int i) { float[] z = ziele[nz++]; z[0] = o.x; z[1] = o.y + .8f; z[2] = o.z; z[3] = .22f + i * .09f + o.dst(w.player.pos) / 160; z[4] = z[3]; }

    // ---------- Halle ----------
    /** Wo der Anzug im Falkenhorst steht. */
    private boolean standort(Vector3 o) { return HomeSystem.get(w).anzugplatz(o); }

    @Override public void update(GameWorld world, float dt) {
        if (stoss > 0) stoss -= dt; if (raketen > 0) raketen -= dt;
        if (wellenT >= 0 && (wellenT += dt * 2.4f) > 1) wellenT = -1;
        anpassen();
        for (int i = nz - 1; i >= 0; i--) if ((ziele[i][3] -= dt) <= 0) { WeaponSystem.spawnExplosion(w, v.set(ziele[i][0], ziele[i][1], ziele[i][2]), 6, 220, w.player); float[] t = ziele[i]; ziele[i] = ziele[nz - 1]; ziele[nz - 1] = t; nz--; }
        Player p = w.player;
        if (an && !p.dead && p.health < p.maxHealth) p.health = Math.min(p.maxHealth, p.health + 14 * dt);
        if (p.dead) fliegt = nitro = false;
        knoepfe();
        Controls c = w.controls;
        if (an && p.vehicle == null && !p.dead) {
            boolean taste = com.badlogic.gdx.Gdx.input != null;
            if (bStoss != null && bStoss.pressed || taste && com.badlogic.gdx.Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.G)) druckwelle();
            if (bRakete != null && bRakete.pressed || taste && com.badlogic.gdx.Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.H)) suchraketen();
        }
        if (p.vehicle == null && standort(von) && von.dst2(p.pos) < 2.6f * 2.6f) {
            p.claimAction("ANZUG");
            HomeSystem.get(w).hint = besitzt ? an ? "Tippe: Fluganzug ablegen" : "Tippe: Fluganzug anziehen" : "Tippe: Fluganzug FALKE X1";
            if (c.actionPressed) { c.actionPressed = false; if (besitzt) umziehen(w); else kaufmenu(); }
        }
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
    private void knoepfe() {
        TouchControls t = ch.blockcity.GameScreen.current == null ? null : ch.blockcity.GameScreen.current.touch;
        if (t == null) return;
        if (bNitro == null || t.get("fNitro") != bNitro) {
            bNitro = t.addButton("fNitro", "NITRO", -.33f, .2f, .085f, TouchControls.FOOT); bNitro.icon = TouchControls.ICON_FLAME;
            bStoss = t.addButton("fStoss", "WELLE", -.51f, .12f, .062f, TouchControls.FOOT); bRakete = t.addButton("fRakete", "RAKETE", -.51f, .29f, .062f, TouchControls.FOOT);
            bRunter = t.addButton("fRunter", "RUNTER", -.66f, .12f, .055f, TouchControls.FOOT);
        }
        boolean da = an && w.city.fremd == null && !(w.city.innen != null && w.city.innen.drin(w.player.pos)) && w.city.keller == null;
        bNitro.visible = bStoss.visible = bRakete.visible = da; bRunter.visible = da && fliegt;
        bStoss.progress = Math.max(0, 1 - stoss / .7f); bRakete.progress = Math.max(0, 1 - raketen / 1.1f);
    }

    // ---------- Bild ----------
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (strahl == null) {
            Bau b = new Bau();
            strahl = new ModelInstance(b.rohr(0x60fff0, 0, -1, 0, 0, 0, .09f, 8).rohr(0xf0ffff, 0, -.6f, 0, 0, .01f, .05f, 8).modell(Bau.leuchten(.5f, .95f, .9f)));
            Bau r = new Bau(); for (int i = 0; i < 40; i++) { float a = i * MathUtils.PI2 / 40; r.q(0x80fff4, MathUtils.sin(a), .5f, MathUtils.cos(a), .16f, .04f, .16f); }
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
        if (wellenT >= 0) { float g = 1 + wellenT * 17; welle.transform.setToTranslation(wellenOrt).scale(g, 1 + wellenT * 2, g); ctx.batch.render(welle, ctx.env); }
        for (int i = 0; i < nz; i++) { float k = 1 - ziele[i][3] / ziele[i][4]; v.set(p.pos).add(0, 1.5f, 0).lerp(von.set(ziele[i][0], ziele[i][1], ziele[i][2]), Math.max(0, k)); v.y += MathUtils.sin(MathUtils.PI * Math.max(0, k)) * 5; strahl.transform.setToTranslation(v).scale(2, .8f, 2); ctx.batch.render(strahl, ctx.env); }
        if (standort(von) && von.dst2(ctx.cam.position) < 60 * 60) {
            if (sockel == null) {
                Bau b = new Bau(), l = new Bau();
                b.rohr(0x2a3038, 0, 0, 0, 1.05f, .22f, .95f, 6).rohr(0xc87a44, 0, .22f, 0, .96f, .27f, .96f, 6).rohr(0x2a3038, 0, 2.75f, 0, .9f, 2.95f, 1, 6); for (int i = 0; i < 3; i++) { float a = i * 2.0944f + 3.1416f; b.q(0x3a424c, MathUtils.sin(a) * .85f, 1.5f, MathUtils.cos(a) * .85f, .12f, 2.6f, .12f); }
                l.rohr(0x60fff0, 0, .27f, 0, .8f, .3f, .8f, 6).rohr(0x60fff0, 0, 2.7f, 0, .7f, 2.75f, .7f, 6);
                ModelBuilder mb = new ModelBuilder(); mb.begin(); b.teil(mb, "s", Bau.matt()); l.teil(mb, "l", Bau.leuchten(.3f, .9f, .85f)); sockel = new ModelInstance(mb.end());
                puppe = new ModelInstance(w.models.get("human")); kleiden(puppe, true);
                for (String[] q : new String[][]{{"shirt", "p"}, {"pants", "d"}, {"skin", "d"}, {"hair", "d"}}) if (puppe.getMaterial(q[0]) != null) puppe.getMaterial(q[0]).set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(q[1].equals("p") ? PETROL : DUNKEL));
            }
            sockel.transform.setToTranslation(von); ctx.batch.render(sockel, ctx.env);
            if (!an) { schleif += com.badlogic.gdx.Gdx.graphics.getDeltaTime() * 25; puppe.transform.setToTranslation(von).translate(0, .32f, 0).rotate(Vector3.Y, 180 + schleif); ctx.batch.render(puppe, ctx.env); }
        }
    }
}
