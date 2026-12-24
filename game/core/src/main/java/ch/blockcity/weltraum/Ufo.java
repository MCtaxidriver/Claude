package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Fliegende Untertasse. Sie fliegt wie ein Heli, nur schneller, und hebt mit dem Strahl Autos und Leute hoch. */
public final class Ufo extends Helicopter {
    private static Model modell, kegel;
    private final ModelInstance strahl;
    /** Vom Knopf STRAHL gesetzt. */
    public boolean ziehen;
    /** Hält HOCH an der Decke, dann geht es ins All. */
    public float obenZeit;
    private Actor beute;
    private static final class Fall { Actor a; float v, von; }
    private static final Array<Fall> fallend = new Array<>();
    private float uhr;
    private final Vector3 v = new Vector3();

    public Ufo(GameWorld w, float x, float z, float yaw) {
        super(w, false);
        displayName = "UFO"; price = 0;
        maxHealth = health = 1600;
        length = 8; width = 8; radius = 3.6f; exitSide = 4.6f; gearH = 1.5f;
        tempo = 62; steigen = 17; decke = 250;
        instance = new ModelInstance(modell());
        rotorNode = instance.getNode("ring");
        propNode = tailNode = null;
        if (kegel == null) {
            Bau b = new Bau();
            b.rohr(0x90ffc0, 0, -1, 0, 1, 0, .28f, 18);
            com.badlogic.gdx.graphics.g3d.Material m = Bau.leuchten(.45f, 1, .7f);
            m.set(new com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute(true, .33f));
            kegel = b.modell(m);
        }
        strahl = new ModelInstance(kegel);
        pos.set(x, w.groundHeight(x, z, 500) + gearH, z);
        this.yaw = yaw;
        w.vehicles.add(this);
    }
    @Override public float cameraDistance() { return 17; }
    @Override public float cameraHeight() { return 6; }

    private static Model modell() {
        if (modell != null) return modell;
        Bau b = new Bau();
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        mb.node().id = "rumpf";
        b.rohr(0x7c8490, 0, -.75f, 0, 1.6f, -.1f, 3.9f, 20).rohr(0xaab2bc, 0, -.1f, 0, 3.9f, .12f, 4.1f, 20).rohr(0xc8d0d8, 0, .12f, 0, 4.1f, .75f, 1.9f, 20);
        b.rohr(0x40e890, 0, -.9f, 0, 1.1f, -.74f, 1.3f, 14);
        b.kugel((x, y, z) -> y > .5f ? 0xa8ffe0 : 0x58c8b0, 0, .7f, 0, 1.75f, .8f, 16, 8, 0);
        for (int i = 0; i < 3; i++) { float a = i * 120 + 30, s = MathUtils.sinDeg(a), c = MathUtils.cosDeg(a); b.rohr(0x5a626c, s * 2, -1.5f, c * 2, .28f, -.35f, .14f, 6); }
        b.teil(mb, "rumpf", Bau.matt());
        Node n = mb.node();
        n.id = "ring";
        for (int i = 0; i < 12; i++) { float a = i * 30, s = MathUtils.sinDeg(a) * 3.55f, c = MathUtils.cosDeg(a) * 3.55f; b.kugel((x, y, z) -> 0xffffff, s, .3f, c, .24f, 1, 6, 4, -1); b.q(new int[]{0x40ffa0, 0xff50c0, 0xffd040}[i % 3], s, .32f, c, .4f, .3f, .4f); }
        b.teil(mb, "lichter", Bau.leuchten(.35f, .35f, .35f));
        return modell = mb.end();
    }

    @Override public void updateDriven(GameWorld w, Controls c, float dt) {
        super.updateDriven(w, c, dt);
        uhr += dt;
        obenZeit = c.up && (w.city.fremd == null ? pos.y > decke - 3 : pos.y > 150) ? obenZeit + dt : 0;
        AudioSystem.ufo(Math.abs(speed) / tempo);
        if (!ziehen || grounded) { loslassen(); return; }
        AudioSystem.ufoStrahl();
        if (beute == null) { suchen(w); neuGefangen(); }
        if (beute == null) return;
        if (beute.removed || beute.dead) { beute = null; return; }
        float ziel = pos.y - 4.6f, k = Math.min(1, 5 * dt);
        beute.pos.x += (pos.x - beute.pos.x) * k; beute.pos.z += (pos.z - beute.pos.z) * k;
        beute.pos.y += MathUtils.clamp(ziel - beute.pos.y, -20 * dt, 13 * dt);
        if (beute instanceof Vehicle b) { b.speed = 0; b.yaw += dt; if (b instanceof Car a) { a.slip = 0; a.trafficOwned = false; a.lastUsedTime = w.time; if (a.driver != null) { Character f = a.driver; a.driver = null; f.vehicle = null; f.removed = true; } } }
        beute.vel.setZero();
        if (beute instanceof Character f) { f.knockdownTimer = .6f; f.onGround = false; }
    }

    private void suchen(GameWorld w) {
        float best = 11 * 11;
        for (Vehicle a : w.vehicles) if (a != this && !a.dead && !a.removed && !a.display && !a.isAircraft() && a.pos.y < pos.y - 2 && pos.y - a.pos.y < 60) {
            float d = d2(a); if (d < best) { best = d; beute = a; }
        }
        for (Character c : w.npcs) if (!c.dead && !c.removed && !c.kind && c.vehicle == null && c.pos.y < pos.y - 2 && pos.y - c.pos.y < 60) {
            float d = d2(c) + 6; if (d < best) { best = d; beute = c; }
        }
    }
    private void neuGefangen() { for (int i = fallend.size - 1; i >= 0; i--) if (fallend.get(i).a == beute) fallend.removeIndex(i); }
    private float d2(Actor a) { float dx = a.pos.x - pos.x, dz = a.pos.z - pos.z; return dx * dx + dz * dz; }

    public void loslassen() {
        if (beute == null) return;
        if (beute instanceof Vehicle && !beute.removed) { Fall f = new Fall(); f.a = beute; f.von = beute.pos.y; fallend.add(f); }
        beute = null;
    }

    /** Vor dem Sprung ins All setze ich alles ab, was noch fällt. */
    static void absetzen(GameWorld w) {
        for (Fall f : fallend) { f.a.pos.y = w.groundHeight(f.a.pos.x, f.a.pos.z, f.a.pos.y); if (f.a.pos.x < ch.blockcity.city.CityMap.WORLD_SIZE) f.a.damage(300, null); }
        fallend.clear();
    }
    static void leeren() { fallend.clear(); }
    /** Losgelassene Autos fallen und gehen unten kaputt. Leute fallen von selber. */
    static void fallen(GameWorld w, float dt) {
        for (int i = fallend.size - 1; i >= 0; i--) {
            Fall f = fallend.get(i);
            f.v += 22 * dt; f.a.pos.y -= f.v * dt;
            float g = w.groundHeight(f.a.pos.x, f.a.pos.z, f.a.pos.y);
            if (f.a.pos.y > g && !f.a.removed) continue;
            f.a.pos.y = g;
            fallend.removeIndex(i);
            float tief = f.von - g;
            if (tief > 3 && !f.a.dead) { f.a.damage(tief * 28, w.player); w.camera.shakeAt(f.a.pos, .5f, 60); AudioSystem.playAt("aufprall2", f.a.pos, 1); }
        }
    }

    void strahlZeichnen(GameWorld w, RenderContext ctx) {
        if (!ziehen || grounded || driver != w.player) return;
        float tief = MathUtils.clamp(pos.y - w.groundHeight(pos.x, pos.z, pos.y) - .8f, 1, 60);
        float puls = 1 + .06f * MathUtils.sin(uhr * 14);
        strahl.transform.setToTranslation(pos.x, pos.y - .8f, pos.z).scale(4.6f * puls, tief, 4.6f * puls);
        ctx.batch.render(strahl, ctx.env);
    }

    @Override public Vector3 exitPosition(Vector3 out) { loslassen(); ziehen = false; return super.exitPosition(out); }
}
