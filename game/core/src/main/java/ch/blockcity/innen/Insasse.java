package ch.blockcity.innen;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.npc.NpcNav;
import ch.blockcity.npc.Rolle;
import com.badlogic.gdx.graphics.Color;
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
    private float zeit, schuss;

    Insasse(GameWorld w, Raum r, Raum.Platz p) {
        world = w; raum = r; platz = p;
        anziehen(kleidung(w, r.t.vorlage, r, p));
        maxHealth = health = p.wache ? 90 : 60;
        setzen();
    }

    private static Color farbe(int rgb) { return new Color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1); }
    /** Wer hier arbeitet, sieht auch danach aus. Gäste tragen, was sie draussen tragen. */
    private static Aussehen kleidung(GameWorld w, Vorlage v, Raum r, Raum.Platz p) {
        int nr = w.rnd.nextInt(1000);
        if (p.haeftling) return Aussehen.fuer(w, Rolle.HAEFTLING, nr);
        if (p.wache && v == Vorlage.VERSTECK) { // Farben der Bande, der das Quartier gehört
            int g = ch.blockcity.activities.Gangs.gangOfDistrict(w.city.districtAt(r.t.x, r.t.z));
            Color f = farbe(g < 0 ? 0x802020 : ch.blockcity.activities.Gangs.MAP_COLORS[g]);
            return Aussehen.bande(w, "versteck" + g, f, new Color(0.1f, 0.1f, 0.12f, 1), f, nr);
        }
        if (p.wache) return Aussehen.fuer(w, v == Vorlage.POLIZEI ? Rolle.POLIZIST : Rolle.WACHE, nr);
        if (p.personal) return switch (v) {
            case SPITAL, PRAXIS, STATION, OP, LABOR, APOTHEKE -> Aussehen.fuer(w, Rolle.PFLEGE, nr);
            case RESTAURANT, PIZZERIA, KANTINE, BAECKEREI -> Aussehen.fuer(w, Rolle.KOCH, nr);
            case BANK, BUERO, GROSSRAUM, SITZUNG, CHEFBUERO, LOBBY, HOTEL, AUTOS, FLUGZEUGE, KONTROLLRAUM -> Aussehen.fuer(w, Rolle.BUERO, nr);
            case LAGER, WERKSTATT, TUNING, EINSTELLHALLE, SCHREINEREI, HANGAR -> Aussehen.fuer(w, Rolle.BAU, nr);
            case BLUMEN -> Aussehen.fuer(w, Rolle.GAERTNER, nr);
            case STALL -> Aussehen.fuer(w, Rolle.BAUER, nr);
            case POST -> Aussehen.fuer(w, Rolle.POST, nr);
            default -> Aussehen.personal(w, farbe(Tueren.farbe(v)), nr);
        };
        return switch (v) {
            case BUERO, GROSSRAUM, SITZUNG, CHEFBUERO, SERVER -> Aussehen.fuer(w, Rolle.BUERO, nr);
            case FITNESS, BOXCLUB -> Aussehen.fuer(w, Rolle.JOGGER, nr);
            case WELLNESS -> Aussehen.fuer(w, Rolle.STRAND, nr);
            case SCHULZIMMER, SPIELSALON, STUDIO -> Aussehen.fuer(w, Rolle.JUGEND, nr);
            case LAGER, WERKSTATT, SCHREINEREI, BRAUEREI -> Aussehen.fuer(w, Rolle.BAU, nr);
            case STATION, KAPELLE -> Aussehen.fuer(w, nr % 2 == 0 ? Rolle.SENIOR : Rolle.PASSANT, nr);
            default -> Aussehen.fuer(w, nr % 9 == 0 ? Rolle.SENIOR : nr % 7 == 0 ? Rolle.JUGEND : Rolle.PASSANT, nr);
        };
    }

    private void setzen() {
        pos.set(raum.t.weltX(platz.u, platz.v), raum.t.basis + raum.podest(platz.u, platz.v), raum.t.weltZ(platz.u, platz.v));
        yaw = platz.yaw;
        sitPose = platz.sitzt;
    }

    /** Wird auch vom Waffensystem gelesen, damit die Pistole in der Hand liegt. */
    public boolean kaempft() { return zustand == Zustand.KAEMPFT && !dead; }
    @Override protected boolean aimingPose() { return kaempft(); }

    public boolean haendeOben() { return zustand == Zustand.HAENDE_HOCH && !dead; }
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
                // Wer sitzt, dreht nur den Kopf zu mir
                float kopf = (lerpAngle(yaw, MathUtils.atan2(dx, dz), 1f) - yaw) * MathUtils.radiansToDegrees;
                blickZiel = platz.sitzt && d < 4.5f && Math.abs(kopf) < 100 && raum.drin(p) ? MathUtils.clamp(kopf, -65, 65) : 0;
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

    @Override protected int haltung() { return zustand == Zustand.HAENDE_HOCH && !dead ? EIGENE : super.haltung(); }
    @Override protected void stellen(float t, float tempo) {
        if (zustand == Zustand.HAENDE_HOCH) {
            float z = 5f * MathUtils.sin(t * 6f);
            pose[ARM_L] = -168f + z; pose[ARM_R] = -168f - z; pose[ELL_L] = pose[ELL_R] = -14f; pose[SEIT_L] = pose[SEIT_R] = 12f;
        } else if (zustand == Zustand.RUHT && !platz.sitzt && platz.personal) { pose[ELL_L] = -48f; pose[ELL_R] = -52f; pose[ARM_L] -= 14f; pose[ARM_R] -= 12f; } // Hände auf der Theke
    }
}
