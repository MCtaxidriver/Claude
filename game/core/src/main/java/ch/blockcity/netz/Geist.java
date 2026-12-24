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
    private final Node[] rad = new Node[4];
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
        for (int i = 0; i < 4; i++) rad[i] = instance.getNode("wheel" + i);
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
    @Override public void damage(float menge, Actor quelle) { wer.damage(menge * .3f, quelle); }
    @Override public float cameraDistance() { return Math.max(9, length * 1.9f); }
    @Override public float cameraHeight() { return Math.max(3.5f, length * .6f); }
}
