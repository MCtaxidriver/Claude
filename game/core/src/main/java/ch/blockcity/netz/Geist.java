package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.input.Controls;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;

/** Das Fahrzeug eines Mitspielers. Gesteuert wird es auf dem anderen Gerät, ich zeichne es nur und kann mitfahren. */
public final class Geist extends ch.blockcity.entity.Vehicle {
    public final Mitspieler wer;
    public final String art;
    final Vector3 ziel = new Vector3(), zielVel = new Vector3();
    final Quaternion lage = new Quaternion(), ist = new Quaternion();
    private final Node[] rad = new Node[6];
    private final Node rotor, prop, heck;
    private float dreh;
    private boolean neu = true;
    /** Sieht man den Fahrer, wie auf dem Töff oder dem Jetski? */
    boolean sitz;
    @Override public boolean showsRider() { return sitz; }

    Geist(GameWorld w, Mitspieler wer, String art, int farbe, float laenge, float breite) {
        this.wer = wer; this.art = art;
        length = MathUtils.clamp(laenge, 1, 40); width = MathUtils.clamp(breite, .5f, 40);
        radius = MathUtils.clamp(width * .5f + .15f, .8f, 3);
        display = true; // einsteigen geht nur als Beifahrer
        displayName = "Mitfahrt";
        maxHealth = health = 1000;
        String modell = art.startsWith("m:") ? art.substring(2) : null;
        boolean ufo = art.equals("x:ufo"), all = ufo || art.equals("x:rover");
        if (!all && (modell == null || !w.models.has(modell))) {
            VehicleType t = VehicleType.get(art.startsWith("t:") ? art.substring(2) : "sedan");
            if (t == null) t = VehicleType.get("sedan");
            VehicleFactory.ensureModel(w, t);
            modell = t.modelName();
        }
        instance = new ModelInstance(ufo ? ch.blockcity.weltraum.Ufo.modell() : all ? ch.blockcity.weltraum.Rover.modell() : w.models.get(modell));
        Material m = instance.getMaterial("paint");
        if (m != null) m.set(ColorAttribute.createDiffuse(new Color(farbe)));
        for (int i = 0; i < 6; i++) rad[i] = instance.getNode("wheel" + i); for (String k : new String[]{"tuer", "tuerloch"}) if (instance.getNode(k) != null) for (var t : instance.getNode(k).parts) t.enabled = false;
        for (int i = 0; i < 3; i++) rauch[i] = instance.getNode("smoke" + i); flamme[0] = instance.getNode("flame0"); flamme[1] = instance.getNode("flame1"); barR = instance.getNode("barR"); barB = instance.getNode("barB"); lack = m; grund.set(farbe); hinten = instance.getMaterial("tail");
        for (String n : new String[]{"smoke0", "smoke1", "smoke2", "flame0", "flame1", "cone", "wheelsFar"}) {
            Node k = instance.getNode(n);
            if (k != null) k.scale.set(.001f, .001f, .001f);
        }
        rotor = instance.getNode("rotor"); prop = instance.getNode("prop"); heck = instance.getNode("tailrotor");
        instance.calculateTransforms();
    }

    void schritt(float dt, float alter) {
        float vor = Math.min(.4f, alter);
        float zx = ziel.x + zielVel.x * vor, zy = ziel.y + zielVel.y * vor, zz = ziel.z + zielVel.z * vor;
        if (neu || pos.dst2(zx, zy, zz) > 60 * 60) { pos.set(zx, zy, zz); ist.set(lage); neu = false; }
        float k = 1 - (float) Math.exp(-11 * dt);
        pos.lerp(zielPunkt.set(zx, zy, zz), k);
        ist.slerp(lage, k);
        speed = (float) Math.sqrt(zielVel.x * zielVel.x + zielVel.z * zielVel.z);
        vel.set(0, 0, 0);
        ist.transform(richtung.set(0, 0, 1));
        yaw = MathUtils.atan2(richtung.x, richtung.z);
        dreh = (dreh + speed * dt * 150) % 360;
        schaden(dt);
        for (Node n : rad) if (n != null) n.rotation.set(Vector3.X, dreh);
        float r = (float) (com.badlogic.gdx.utils.TimeUtils.millis() % 3600L) * 1.7f;
        if (rotor != null) rotor.rotation.set(Vector3.Y, r);
        if (prop != null) prop.rotation.set(Vector3.Z, r);
        if (heck != null) heck.rotation.set(Vector3.X, r);
        instance.calculateTransforms();
    }
    private final Vector3 zielPunkt = new Vector3(), richtung = new Vector3();

    @Override public void syncInstance() { instance.transform.set(pos, ist); }
    @Override public void updateDriven(GameWorld w, Controls c, float dt) { }
    @Override public void updateIdle(GameWorld w, float dt) { }
    /** Das Auto rechnet sein Fahrer. Ich melde ihm, was ich getroffen habe. */
    @Override public void damage(float menge, Actor quelle) { if (menge <= 0 || quelle == null || quelle instanceof Fremd || quelle instanceof Mitspieler || Netz.inst == null) return; boolean ich = quelle == Netz.inst.welt.player || quelle instanceof ch.blockcity.entity.Vehicle v && v.driver == Netz.inst.welt.player; if (ich || !(quelle instanceof ch.blockcity.entity.Vehicle)) Netz.inst.mehr.autoTreffer(wer, menge); }
    private final Node[] rauch = new Node[3], flamme = new Node[2]; private Node barR, barB; private Material lack, hinten; private final Color grund = new Color(); private float letztLeben = 1, zeit, hupe; private boolean knall;
    /** Rauch, Feuer, matter Lack, Blaulicht und Bremslicht wie beim Fahrer selbst. */
    private void schaden(float dt) {
        zeit += dt; float hp = wer.autoLeben; boolean wrack = (wer.autoMerker & 1) != 0, qualm = !wrack && hp < .4f && hp > 0; health = maxHealth * hp; exploded = wrack; if (wrack && !knall) knall = true; if (!wrack) knall = false;
        for (int i = 0; i < 3; i++) { Node n = rauch[i]; if (n == null) continue; if (qualm || wrack) { float ph = (zeit * (wrack ? 1.1f : .8f) + i / 3f) % 1, s = (wrack ? .6f : .25f) + ph * (wrack ? 1.3f : .7f); n.translation.set((i - 1) * .35f, .9f + ph * (wrack ? 3.5f : 2.2f), length * .28f - i * (wrack ? .9f : .2f)); n.scale.set(s, s, s); } else n.scale.set(.001f, .001f, .001f); }
        for (int i = 0; i < 2; i++) { Node n = flamme[i]; if (n == null) continue; if (wrack) { float f = .5f + .5f * MathUtils.sin(zeit * (14 + i * 5) + i * 2), s = .5f + f * .6f; n.translation.set(i == 0 ? -.3f : .3f, 1 + f * .3f, length * (i == 0 ? .14f : -.14f)); n.scale.set(s, s * (1 + f), s); } else n.scale.set(.001f, .001f, .001f); }
        if (barR != null && barB != null) { boolean an = (wer.autoMerker & 2) != 0 && !wrack, ph = ((int) (zeit * 6) & 1) == 0; float a = !an || ph ? 1 : .001f, b = !an || !ph ? 1 : .001f; barR.scale.set(a, a, a); barB.scale.set(b, b, b); }
        float g = wrack ? 0 : Math.round(hp * 8) / 8f; if (lack != null && g != letztLeben) { letztLeben = g; float k = wrack ? .12f : .5f + .5f * g, rost = Math.max(0, .75f - g) * (wrack ? 0 : .9f); ((ColorAttribute) lack.get(ColorAttribute.Diffuse)).color.set(grund.r * k, grund.g * k, grund.b * k, 1).lerp(.22f, .17f, .13f, 1, rost); }
        if (hinten != null && hinten.get(ColorAttribute.Emissive) instanceof ColorAttribute e) e.color.set((wer.autoMerker & 8) != 0 && !wrack ? 1 : 0, 0, 0, 1); if (hupe > 0) hupe -= dt; if ((wer.autoMerker & 4) != 0 && hupe <= 0) { hupe = .6f; ch.blockcity.audio.AudioSystem.playAt("hupe_limo", pos, .9f, 1); }
    }
    @Override public float cameraDistance() { return Math.max(9, length * 1.9f); }
    @Override public float cameraHeight() { return Math.max(3.5f, length * .6f); }
}
