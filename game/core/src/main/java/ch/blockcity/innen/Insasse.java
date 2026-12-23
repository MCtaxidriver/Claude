package ch.blockcity.innen;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.npc.NpcNav;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Jemand in einem Haus: Personal, Gast, Wache oder Häftling. Lebt nur, solange der Raum geladen ist. */
public final class Insasse extends Character {
    enum Zustand { RUHT, HAENDE_HOCH, FLIEHT, KAEMPFT, FOLGT }

    final Raum.Platz platz;
    final Raum raum;
    private final GameWorld world;
    private final NpcNav nav = new NpcNav();
    Zustand zustand = Zustand.RUHT;
    private float zeit, schuss, zappeln;

    Insasse(GameWorld w, Raum r, Raum.Platz p) {
        world = w; raum = r; platz = p;
        Vorlage v = r.t.vorlage;
        Color hemd = HEMDEN[MathUtils.random(HEMDEN.length - 1)], hose = new Color(0.2f, 0.22f, 0.3f, 1);
        if (p.haeftling) { hemd = new Color(0.95f, 0.45f, 0.08f, 1); hose = hemd; }
        else if (p.wache && v == Vorlage.VERSTECK) { // Farben der Bande, der das Quartier gehört
            int g = ch.blockcity.activities.Gangs.gangOfDistrict(w.city.districtAt(r.t.x, r.t.z));
            hemd = farbe(g < 0 ? 0x802020 : ch.blockcity.activities.Gangs.MAP_COLORS[g]); hose = new Color(0.1f, 0.1f, 0.12f, 1);
        } else if (p.wache) { hemd = v == Vorlage.POLIZEI ? new Color(0.15f, 0.25f, 0.6f, 1) : new Color(0.16f, 0.17f, 0.2f, 1); hose = new Color(0.08f, 0.09f, 0.14f, 1); }
        else if (p.personal) hemd = v == Vorlage.SPITAL || v == Vorlage.PRAXIS ? new Color(0.92f, 0.96f, 0.98f, 1) : farbe(Tueren.farbe(v));
        initModel(w, hemd, hose, HAUT[MathUtils.random(HAUT.length - 1)]);
        HumanLook.randomize(instance, w.rnd);
        maxHealth = health = p.wache ? 90 : 60;
        setzen();
    }

    private static Color farbe(int rgb) { return new Color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1); }
    private static final Color[] HEMDEN = {new Color(0.8f, 0.25f, 0.2f, 1), new Color(0.25f, 0.45f, 0.75f, 1), new Color(0.3f, 0.6f, 0.4f, 1),
            new Color(0.9f, 0.8f, 0.4f, 1), new Color(0.6f, 0.35f, 0.65f, 1), new Color(0.85f, 0.85f, 0.88f, 1)};
    private static final Color[] HAUT = {new Color(0.97f, 0.82f, 0.68f, 1), new Color(0.85f, 0.65f, 0.48f, 1), new Color(0.6f, 0.42f, 0.28f, 1), new Color(0.4f, 0.27f, 0.18f, 1)};

    private void setzen() {
        pos.set(raum.t.weltX(platz.u, platz.v), raum.t.basis + raum.podest(platz.u, platz.v), raum.t.weltZ(platz.u, platz.v));
        yaw = platz.yaw;
        sitPose = platz.sitzt;
    }

    /** Wird auch vom Waffensystem gelesen, damit die Pistole in der Hand liegt. */
    public boolean kaempft() { return zustand == Zustand.KAEMPFT && !dead; }
    @Override protected boolean aimingPose() { return kaempft(); }

    public boolean istWache() { return platz.wache; }
    public boolean istBande() { return platz.wache && raum.t.vorlage == Vorlage.VERSTECK; }
    /** Für die Prüfläufe. */
    public String lage() { return dead ? "TOT" : zustand.name(); }

    void wechsle(Zustand z) {
        if (dead || zustand == z) return;
        zustand = z; zeit = 0; schuss = 1.2f + MathUtils.random(0.8f);
        if (z != Zustand.RUHT) sitPose = false;
        nav.reset();
    }

    void update(GameWorld w, float dt) {
        if (dead) { sitPose = false; return; }
        zeit += dt;
        if (knockdownTimer > 0) { knockdownTimer -= dt; sitPose = false; moveWithVelocity(w, 0, 0, dt); return; }
        Vector3 p = w.player.pos;
        float dx = p.x - pos.x, dz = p.z - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        switch (zustand) {
            case RUHT -> {
                vel.setZero(); onGround = true;
                // Personal schaut mich an, wenn ich nahe bin
                float ziel = !platz.sitzt && d < 5.5f && raum.drin(p) ? MathUtils.atan2(dx, dz) : platz.yaw;
                yaw = lerpAngle(yaw, ziel, Math.min(1f, 5f * dt));
            }
            case HAENDE_HOCH -> { moveWithVelocity(w, 0, 0, dt); yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1f, 8f * dt)); }
            case FLIEHT -> {
                if (raum.t.stock > 0) { // oben geht es nur mit dem Lift hinaus
                    float lx = raum.t.weltX(0, 0.7f), lz = raum.t.weltZ(0, 0.7f);
                    if (Math.abs(lx - pos.x) + Math.abs(lz - pos.z) < 1.1f) { raum.tuerRuf = true; if (zeit > 2f) removed = true; }
                    nav.moveTo(w, this, lx, lz, 3.4f, 0.5f, dt);
                } else if (raum.drin(pos)) nav.moveTo(w, this, raum.t.weltX(0, -9f), raum.t.weltZ(0, -9f), 3.4f, dt);
                else { nav.fleeFrom(w, this, p.x, p.z, 4.8f, dt); if (d > 28f && zeit > 6f) removed = true; }
            }
            case KAEMPFT -> {
                boolean sicht = d < 40f && NpcNav.canSee(w.city, pos.x, pos.y + 1.5f, pos.z, p.x, p.y + 1.2f, p.z);
                if (!sicht && d > 3f) nav.moveTo(w, this, p.x, p.z, 3.4f, 3f, dt); else moveWithVelocity(w, 0, 0, dt);
                yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1f, 9f * dt));
                schuss -= dt;
                if (sicht && schuss <= 0 && !w.player.dead) { schuss = 1.3f + MathUtils.random(0.9f); recoilTimer = 0.14f; CombatUtil.shootAt(w, this, w.player, platz.wache ? 7f : 5f, 0.07f); }
            }
            case FOLGT -> nav.moveTo(w, this, p.x, p.z, 7f, 2.4f, dt);
        }
    }

    @Override
    public void damage(float menge, Actor quelle) {
        super.damage(menge, quelle);
        if (dead) { sitPose = false; return; }
        InnenSystem s = InnenSystem.get(world);
        if (quelle == world.player && s != null) s.panik(this);
    }

    @Override
    public void syncInstance() {
        super.syncInstance();
        if (dead || knockdownTimer > 0 || instance == null) return;
        if (zustand == Zustand.HAENDE_HOCH) {
            zappeln += 0.1f;
            arm("armL", -168f + 5f * MathUtils.sin(zappeln)); arm("armR", -168f - 5f * MathUtils.sin(zappeln));
            instance.calculateTransforms();
        }
    }
    private void arm(String n, float grad) { Node k = instance.getNode(n); if (k != null) k.rotation.set(Vector3.X, grad); }
}
