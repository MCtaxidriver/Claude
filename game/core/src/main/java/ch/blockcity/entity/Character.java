package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Menschliche Figur (Spieler, Fussgänger, Polizist). Kümmert sich um Laufen, Schwerkraft, Kollision, Animation. */
public class Character extends Actor {
    public float walkPhase;
    public boolean onGround = true;
    /** Liegt am Boden (umgefahren/tot). */
    public float knockdownTimer;
    /** Vereinfachtes Fern-Modell (3 statt 7 Teile), wird vom WorldRenderer lazy erzeugt. */
    public ModelInstance lod, lod2;
    public Vehicle vehicle; // in welchem Fahrzeug die Figur sitzt (null = zu Fuss)
    // --- Animation (von Systemen gesetzt) ---
    /** Läuft ab (s), solange der Schlag-Arm vorschnellt. */
    public float punchTimer;
    /** Läuft ab (s), Rückstoss des Zielarms nach einem Schuss. */
    public float recoilTimer;
    /** Langwaffe: beide Hände. */
    public boolean twoHanded;
    /** Schwimmpose (Kraulen). */
    public boolean swimPose;
    /** Sitzt (Bank): Körper tiefer, Beine nach vorn. */
    public boolean sitPose;
    private float animT, fallT, airT;
    private final Vector3 tmp = new Vector3();

    public Character() { radius = 0.35f; }

    public void initModel(GameWorld world, Color shirt, Color pants, Color skin) {
        instance = new ModelInstance(world.models.get("human"));
        setColors(shirt, pants, skin);
    }

    public void setColors(Color shirt, Color pants, Color skin) {
        if (instance == null) return;
        lod = null; lod2 = null;
        if (shirt != null) instance.getMaterial("shirt").set(ColorAttribute.createDiffuse(shirt));
        if (pants != null) instance.getMaterial("pants").set(ColorAttribute.createDiffuse(pants));
        if (skin != null) instance.getMaterial("skin").set(ColorAttribute.createDiffuse(skin));
    }

    /**
     * Bewegt die Figur mit Wunschgeschwindigkeit (wx, wz) in m/s, inkl. Schwerkraft und Gebäudekollision.
     */
    public void moveWithVelocity(GameWorld world, float wx, float wz, float dt) {
        float accel = onGround ? 12f : 3f;
        vel.x = MathUtils.lerp(vel.x, wx, Math.min(1f, accel * dt));
        vel.z = MathUtils.lerp(vel.z, wz, Math.min(1f, accel * dt));
        vel.y -= 25f * dt;
        pos.mulAdd(vel, dt);
        float ground = world.groundHeight(pos.x, pos.z, pos.y);
        // Treppab bleibe ich auf den Stufen, statt von Kante zu Kante zu fallen
        if (vel.y <= 0 && pos.y < ground + 0.35f && onGround && world.city.innen != null && world.city.innen.aufTreppe(pos)) pos.y = ground;
        // Bergab gehe ich dem Hang nach
        if (vel.y <= 0 && onGround && pos.y > ground && pos.y < ground + 0.6f && world.city.boden(pos.x, pos.z) == ground && ground > 0) pos.y = ground;
        if (pos.y <= ground) { pos.y = ground; vel.y = 0; onGround = true; } else onGround = pos.y - ground < 0.05f;
        world.city.resolveCircle(pos, radius, null);
        if (this != world.player) world.city.resolveNpcZones(pos, radius); // NPCs bleiben aus den Wohnhäusern
        float sp = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        if (sp > 0.3f) {
            float targetYaw = MathUtils.atan2(vel.x, vel.z);
            yaw = lerpAngle(yaw, targetYaw, Math.min(1f, 12f * dt));
            walkPhase += sp * dt * 2.2f;
        } else {
            walkPhase = MathUtils.lerp(walkPhase, MathUtils.round(walkPhase / MathUtils.PI) * MathUtils.PI, Math.min(1, 10 * dt));
        }
    }

    public static float lerpAngle(float a, float b, float t) {
        float d = b - a;
        while (d > MathUtils.PI) d -= MathUtils.PI2;
        while (d < -MathUtils.PI) d += MathUtils.PI2;
        return a + d * t;
    }

    @Override
    public void syncInstance() {
        if (instance == null) return;
        float dt = Math.min(0.05f, com.badlogic.gdx.Gdx.graphics.getDeltaTime());
        animT += dt;
        boolean down = dead || knockdownTimer > 0;
        // Fall-/Aufstehfortschritt 0..1 (Hinfallen ~0.35 s, Aufstehen ~0.6 s)
        if (down) fallT = Math.min(1f, fallT + dt / (dead ? 0.5f : 0.3f)); else fallT = Math.max(0f, fallT - dt / 0.6f);
        if (punchTimer > 0) punchTimer -= dt;
        if (recoilTimer > 0) recoilTimer -= dt;
        float sp = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        boolean air = !onGround && vehicle == null && !swimPose;
        airT = air ? Math.min(1f, airT + dt * 8f) : Math.max(0f, airT - dt * 8f);
        float run = MathUtils.clamp((sp - 2.5f) / 4f, 0f, 1f); // 0 = gehen, 1 = rennen

        instance.transform.setToTranslation(pos).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees);
        float ease = fallT * fallT * (3f - 2f * fallT);
        if (ease > 0f) {
            // kippt nach hinten/zur Seite um die Fussachse, Körper sinkt dabei auf den Boden
            instance.transform.translate(0, 0.2f * ease, 0).rotate(Vector3.X, -90f * ease);
            if (dead) instance.transform.rotate(Vector3.Z, 12f * ease);
        } else if (sitPose) {
            instance.transform.translate(0, -0.42f, 0);
        } else if (swimPose) {
            instance.transform.translate(0, 0.9f, 0).rotate(Vector3.X, 78f).translate(0, -0.9f, 0);
        } else if (run > 0.05f && !air) {
            instance.transform.translate(0, 0.9f, 0).rotate(Vector3.X, 12f * run).translate(0, -0.9f, 0);
        }

        float s = MathUtils.sin(walkPhase);
        float leg = 28f + 22f * run, arm = 22f + 38f * run;
        float lL = s * leg, lR = -s * leg, aL = -s * arm, aR = s * arm;
        if (sitPose && ease <= 0f && !swimPose) { lL = lR = -88f; aL = aR = -12f; }
        // Idle: leichtes Atmen und Wiegen, solange man steht
        float idle = 1f - MathUtils.clamp(sp * 1.5f, 0f, 1f);
        float breath = MathUtils.sin(animT * 1.9f);
        aL += 3f * breath * idle; aR += 3f * breath * idle;
        Node torso = instance.getNode("torso");
        if (torso != null) torso.scale.y = 1f + 0.012f * breath * idle;
        // Sprung / Fall: Arme hoch, Beine versetzt
        if (airT > 0f) {
            float up = vel.y > 0 ? -150f : -105f;
            aL = MathUtils.lerp(aL, up, airT); aR = MathUtils.lerp(aR, up, airT);
            lL = MathUtils.lerp(lL, 22f, airT); lR = MathUtils.lerp(lR, -28f, airT);
        }
        // Schwimmen: Kraulen
        if (swimPose) {
            float ph = animT * 5f;
            aL = (ph * MathUtils.radiansToDegrees) % 360f - 180f - 90f;
            aR = ((ph + MathUtils.PI) * MathUtils.radiansToDegrees) % 360f - 180f - 90f;
            lL = 16f * MathUtils.sin(animT * 12f); lR = -lL;
        }
        // Zielen / Langwaffe / Schlag / Rückstoss
        if (aimingPose() && !swimPose) {
            aR = -85f + (recoilTimer > 0 ? 14f * (recoilTimer / 0.14f) : 0f);
            if (twoHanded) aL = -78f + (recoilTimer > 0 ? 10f * (recoilTimer / 0.14f) : 0f);
        }
        if (punchTimer > 0f) {
            float k = 1f - punchTimer / 0.28f; // 0..1
            aR = -20f - 85f * MathUtils.sin(MathUtils.PI * k);
        }
        if (ease > 0f) { // am Boden: Arme schlagen kurz herum, dann liegen sie seitlich
            float fl = (1f - ease) * 60f;
            aL = MathUtils.lerp(aL, -20f + fl, ease); aR = MathUtils.lerp(aR, dead ? 150f : 20f - fl, ease);
            lL = MathUtils.lerp(lL, 8f, ease); lR = MathUtils.lerp(lR, -10f, ease);
        }
        rot(instance.getNode("legL"), lL);
        rot(instance.getNode("legR"), lR);
        rot(instance.getNode("armL"), aL);
        rot(instance.getNode("armR"), aR);
        if (twoHanded && aimingPose() && !swimPose && ease <= 0f) { // linke Hand greift zum Gewehr: Arm leicht nach innen
            Node n = instance.getNode("armL");
            if (n != null) n.rotation.setEulerAngles(22f, aL, 0f);
        }
        instance.calculateTransforms();
    }

    /** Überschreiben, damit der rechte Arm beim Zielen nach vorne zeigt. */
    protected boolean aimingPose() { return false; }

    private static void rot(Node n, float deg) {
        if (n != null) n.rotation.set(Vector3.X, deg);
    }
}
