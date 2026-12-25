package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Basis für alles, was sich in der Welt bewegt. Vorwärts = (sin(yaw), 0, cos(yaw)). */
public abstract class Actor {
    public final Vector3 pos = new Vector3();
    public final Vector3 vel = new Vector3();
    public float yaw;            // Radiant, 0 = +Z
    public float radius = 0.4f;
    public float health = 100f, maxHealth = 100f;
    public boolean dead;
    /** So lange zeige ich noch den Lebensbalken über der Figur (Sekunden). */
    public float balkenZeit;
    /** true = wird am Ende des Frames aus der Welt entfernt. */
    public boolean removed;
    public ModelInstance instance;
    /** Nummer im Mehrspieler, 0 = noch nie jemandem gezeigt. Dazu wann ich den Stand zuletzt verschickt habe. */
    public int netzNr, netzRunde;
    public float netzZeit;
    /** In welcher Runde der Fluganzug dieses Ziel zuletzt geprüft hat. */
    public int erfasst;
    /** Notizen des Tonsystems zu diesem Objekt. */
    public Object ton;

    public float forwardX() { return MathUtils.sin(yaw); }
    public float forwardZ() { return MathUtils.cos(yaw); }

    /** Schaden nehmen. source darf null sein. */
    public void damage(float amount, Actor source) {
        if (dead) return;
        if (source instanceof Player && source != this && this instanceof Character) { GameWorld w = ch.blockcity.activities.Cheats.world; if (w != null) { ch.blockcity.activities.Faehigkeiten.getroffen(w, amount, this); amount *= ch.blockcity.activities.Faehigkeiten.schaden(w); } }
        health -= amount;
        if (health <= 0) { health = 0; dead = true; onDeath(source); }
    }

    protected void onDeath(Actor source) {}

    /** Überträgt pos/yaw auf die ModelInstance. */
    public void syncInstance() {
        if (instance == null) return;
        instance.transform.setToTranslation(pos).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees);
    }
}
