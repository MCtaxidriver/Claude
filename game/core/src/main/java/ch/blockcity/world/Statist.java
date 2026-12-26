package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.npc.Sprechblasen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Jemand mit festem Platz: steht herum, tanzt, sitzt oder redet, schaut mich an, wenn ich komme, und hat ein paar Sätze bereit. Unverletzlich. */
public class Statist extends Character {
    public static final int STEHT = 0, TANZT = 1, SITZT = 2, REDET = 3, BEDIENT = 4;
    public final String name;
    public int art;
    /** Was er von sich aus sagt, wenn ich in der Nähe bin. */
    public String[] sprueche = {};
    /** Blickrichtung ohne Besuch. */
    public float ruhe;
    private float redeT = MathUtils.random(2f, 9f);

    public Statist(GameWorld w, String name, int hemd, int hose, int haut, int haar, int haarart, boolean bart, boolean brille, boolean frau, float x, float y, float z, float yaw, int art) {
        this.name = name; this.art = art; ruhe = this.yaw = yaw;
        anziehen(Aussehen.figur(w, "st_" + name, f(hemd), f(hose), f(haut), f(haar), haarart, bart, brille, frau));
        pos.set(x, y, z); maxHealth = health = 1000; sitPose = art == SITZT;
    }
    public Statist sagt(String... s) { sprueche = s; return this; }
    private static Color f(int c) { return new Color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1); }

    @Override public void damage(float menge, Actor quelle) {
        if (quelle != null && redeT > .5f) { redeT = .5f; Sprechblasen.sag(ch.blockcity.activities.Cheats.world, this, new String[]{"Aua! Das war Kaschmir.", "Also bitte!", "Das gibt einen Brief vom Anwalt.", "Hallo? Geht es noch?"}[MathUtils.random(3)], true); stolperTimer = .7f; }
    }
    /** Ich lasse mich nicht wegschubsen. */
    public void lauf(GameWorld w, float dt) {
        vel.setZero(); onGround = true;
        float dx = w.player.pos.x - pos.x, dz = w.player.pos.z - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        boolean da = d < 5 && Math.abs(w.player.pos.y - pos.y) < 3 && w.player.vehicle == null;
        float ziel = da && art != SITZT && art != TANZT ? MathUtils.atan2(dx, dz) : ruhe;
        yaw = lerpAngle(yaw, ziel, Math.min(1, 4 * dt));
        redeT -= dt;
        if (sprueche.length > 0 && redeT <= 0 && d < 11 && Math.abs(w.player.pos.y - pos.y) < 3) { redeT = MathUtils.random(9f, 22f); Sprechblasen.sag(w, this, sprueche[MathUtils.random(sprueche.length - 1)], false); }
    }
    @Override protected void stellen(float t, float tempo) {
        switch (art) {
            case TANZT -> {
                float b = t * 6.2f, s = MathUtils.sin(b), h = Math.abs(MathUtils.sin(b)); int stil = (int) (eigenart * 3);
                pose[HOCH] = .05f * h; pose[KNIE_L] = 18 * h; pose[KNIE_R] = 18 * h; pose[BEIN_L] = -10 * h + 8 * s; pose[BEIN_R] = -10 * h - 8 * s; pose[DREH] = 16 * MathUtils.sin(b * .5f); pose[GANZ] = 25 * MathUtils.sin(b * .25f);
                if (stil == 0) { pose[ARM_L] = -150 + 20 * s; pose[ARM_R] = -150 - 20 * s; pose[SEIT_L] = pose[SEIT_R] = 14; pose[ELL_L] = pose[ELL_R] = -25; }
                else if (stil == 1) { pose[ARM_L] = -40 + 45 * s; pose[ARM_R] = -40 - 45 * s; pose[ELL_L] = pose[ELL_R] = -80; }
                else { pose[ARM_R] = s > 0 ? -160 : -20; pose[SEIT_R] = 25; pose[ELL_R] = -15; pose[ARM_L] = -15; pose[ELL_L] = -70; pose[SEIT_L] = 22; }
            }
            case REDET -> { float s = MathUtils.sin(t * 2.3f), q = MathUtils.sin(t * 1.1f); pose[ARM_R] = -45 + 22 * s * Math.max(0, q); pose[ELL_R] = -70 + 18 * s; pose[ARM_L] = -25 - 18 * q; pose[ELL_L] = -60; pose[DREH] = 8 * q; }
            case BEDIENT -> { float s = MathUtils.sin(t * 9); boolean m = MathUtils.sin(t * .5f) > 0; pose[ARM_L] = m ? -75 + 8 * s : -30; pose[ARM_R] = m ? -75 - 8 * s : -35; pose[ELL_L] = pose[ELL_R] = m ? -65 : -50; pose[SEIT_L] = pose[SEIT_R] = m ? -10 : 5; }
            case STEHT -> { pose[ARM_R] = -28; pose[ELL_R] = -75 + 5 * MathUtils.sin(t); }
            default -> { }
        }
    }
}
