package ch.blockcity.police;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.npc.NpcNav;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;

/** Polizist zu Fuss: verhaftet bei 1 Stern, schiesst ab 2 Sternen. */
public class Officer extends Character {
    private static final Color[] SKINS = {
            new Color(0.96f, 0.80f, 0.66f, 1), new Color(0.85f, 0.64f, 0.48f, 1), new Color(0.62f, 0.43f, 0.30f, 1),
            new Color(0.42f, 0.28f, 0.2f, 1)};
    private static final Color SHIRT = new Color(0.10f, 0.16f, 0.40f, 1);
    private static final Color PANTS = new Color(0.07f, 0.09f, 0.20f, 1);
    private static final Color CAP = new Color(0.06f, 0.08f, 0.2f, 1);

    public final NpcNav nav = new NpcNav();
    public float fireTimer, arrestTimer, losTimer, deadTimer, aimTimer, age;
    public boolean los;
    /** Bleibt stehen (Strassensperre). */
    public boolean standGuard;
    /** Gehört zu einer Strassensperre. */
    public boolean block;
    public int variant;

    public Officer() {
        maxHealth = health = 70f;
        radius = 0.35f;
    }

    public Officer init(GameWorld w) {
        variant = w.rnd.nextInt(1000);
        initModel(w, SHIRT, PANTS, SKINS[variant % SKINS.length]);
        if (instance != null && instance.getMaterial("hair") != null)
            instance.getMaterial("hair").set(ColorAttribute.createDiffuse(CAP));
        ch.blockcity.entity.HumanLook.apply(instance, ch.blockcity.entity.HumanLook.CAP, false, false, 0, 1f, false);
        return this;
    }

    @Override
    protected boolean aimingPose() { return aimTimer > 0; }

    @Override
    protected void onDeath(Actor source) { deadTimer = 0; }

    /** Liefert true, wenn die Verhaftung abgeschlossen ist. */
    public boolean update(GameWorld w, float dt, int stars) {
        age += dt;
        if (dead) {
            deadTimer += dt;
            moveWithVelocity(w, 0, 0, dt);
            return false;
        }
        if (knockdownTimer > 0) {
            knockdownTimer -= dt;
            moveWithVelocity(w, 0, 0, dt);
            return false;
        }
        aimTimer -= dt;
        Player p = w.player;
        if (p.dead) { moveWithVelocity(w, 0, 0, dt); return false; }
        WantedSystem ws = WantedSystem.get(w);
        boolean contact = ws == null || ws.contact;
        float tx = p.pos.x, tz = p.pos.z;
        // Im Treppenhaus gehe ich den Schritten nach und bleibe nicht direkt unter dem Spieler stehen
        boolean treppe = w.city.innen != null && w.city.innen.aufTreppe(pos) && w.city.innen.drin(p.pos);
        if (!contact && !treppe) { // Suche: um die letzte bekannte Position herum laufen
            float a = variant * 2.399f + age * 0.12f, rr = 4f + (variant % 7) * 4.5f;
            tx = ws.targetX + MathUtils.cos(a) * rr;
            tz = ws.targetZ + MathUtils.sin(a) * rr;
        }
        float dx = tx - pos.x, dz = tz - pos.z;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        float pdx = p.pos.x - pos.x, pdz = p.pos.z - pos.z;
        float dp = (float) Math.sqrt(pdx * pdx + pdz * pdz);
        float pSpeed;
        if (p.vehicle != null) pSpeed = Math.abs(p.vehicle.speed);
        else pSpeed = (float) Math.sqrt(p.vel.x * p.vel.x + p.vel.z * p.vel.z);
        losTimer -= dt;
        if (losTimer <= 0) {
            losTimer = 0.3f + w.rnd.nextFloat() * 0.2f;
            los = dp < 70f && NpcNav.canSee(w.city, pos.x, pos.y + 1.5f, pos.z, p.pos.x, p.pos.y + 1.2f, p.pos.z);
        }
        if (stars <= 1 && !standGuard) {
            if (d > 1.0f || treppe && Math.abs(p.pos.y - pos.y) > 0.8f) nav.moveTo(w, this, tx, tz, 6.4f, 1.0f, dt);
            else {
                moveWithVelocity(w, 0, 0, dt);
                yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1f, 10f * dt));
            }
            if (dp < 2.3f && pSpeed < 3.5f && Math.abs(p.pos.y - pos.y) < 2.5f) arrestTimer += dt;
            else arrestTimer = Math.max(0f, arrestTimer - dt * 1.5f);
            return arrestTimer >= 2f;
        }
        arrestTimer = 0;
        float hold = standGuard ? 0f : contact ? 14f + (variant % 4) * 3f : 2f;
        if (!standGuard && w.city.innen != null && w.city.innen.drin(p.pos)) hold = los ? 3.5f : 1.5f; // ins Haus folgen
        if (!standGuard && (d > hold || treppe && Math.abs(p.pos.y - pos.y) > 0.8f)) nav.moveTo(w, this, tx, tz, 6.8f, hold, dt);
        else {
            moveWithVelocity(w, 0, 0, dt);
            if (los && contact) yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1f, 10f * dt));
        }
        fireTimer -= dt;
        if (stars >= 2 && contact && los && dp < 55f && fireTimer <= 0f) {
            fireTimer = (1.9f - 0.22f * stars) + w.rnd.nextFloat() * 0.6f;
            aimTimer = 0.4f;
            // 2 Sterne: sehr ungenau, 5 Sterne: genau
            float acc = stars <= 2 ? 2.4f : stars == 3 ? 1.6f : stars == 4 ? 1.15f : 0.8f;
            float spread = (0.03f + dp * 0.0016f) * acc;
            CombatUtil.shootAt(w, this, p, 2f + stars * 0.9f, spread);
        }
        return false;
    }

    /** Ground y an der aktuellen Stelle (für Spawns). */
    public void placeAt(GameWorld w, float x, float z) {
        pos.set(x, w.groundHeight(x, z, 0.5f), z);
        nav.reset();
    }

    static boolean walkable(CityMap c, float x, float z) { return c.isWalkable(CityMap.cellOf(x), CityMap.cellOf(z)); }
}
