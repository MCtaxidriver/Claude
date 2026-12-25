package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.npc.Aussehen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Alle übrigen Figuren eines Mitspielers: Banden, Zombies, Leute in Häusern und Figuren der Geschichte. */
public final class FremdMensch extends Character implements Fremd {
    final Spur spur;
    private final GameWorld welt;
    /** G Bande, Z Zombie, H Hausbewohner, F Figur der Geschichte, M sonst jemand. */
    public final char art;
    /** Waffe in der Hand, 0 = keine. */
    public int waffe;
    private boolean zielt, haende;
    private float umfahren;

    FremdMensch(GameWorld w, Spur s, char art, Aussehen a, Color[] f, float leben) {
        welt = w; spur = s; this.art = art;
        if (a != null) anziehen(a); else initModel(w, f[0], f[1], f[2]);
        maxHealth = health = leben;
    }
    @Override public Spur spur() { return spur; }
    @Override public void setze(String[] p) {
        Umfeld.leib(this, spur, p);
        int m = Umfeld.zahl(p, 7);
        zielt = (m & Umfeld.ZIELT) != 0; haende = (m & Umfeld.HAENDE) != 0; waffe = Umfeld.zahl(p, 9);
    }
    @Override public void schritt(GameWorld w, float dt) {
        Umfeld.gehen(this, spur, dt);
        umfahren -= dt;
        Vehicle v = w.player.vehicle;
        if (art != 'Z' || dead || v == null || v instanceof Geist || Math.abs(v.speed) < 4 || umfahren > 0) return;
        float dx = pos.x - v.pos.x, dz = pos.z - v.pos.z, f = dx * v.forwardX() + dz * v.forwardZ(), q = -dx * v.forwardZ() + dz * v.forwardX();
        if (Math.abs(f) < v.length * .5f + .4f && Math.abs(q) < v.width * .5f + .4f) { umfahren = .4f; spur.umgehauen = true; damage(Math.abs(v.speed) * 9, w.player); }
    }
    /** Greift mich diese Figur an? */
    public boolean feindlich() { return zielt && !dead; }
    @Override protected boolean aimingPose() { return zielt; }
    @Override protected int haltung() { return haende && !dead ? EIGENE : super.haltung(); }
    @Override protected void stellen(float t, float tempo) {
        if (!haende) return;
        float z = 5 * MathUtils.sin(t * 6);
        pose[ARM_L] = -168 + z; pose[ARM_R] = -168 - z; pose[ELL_L] = pose[ELL_R] = -14; pose[SEIT_L] = pose[SEIT_R] = 12;
    }
    @Override public void damage(float menge, Actor quelle) { if (!dead && art != 'F') Umfeld.trifft(welt, spur, menge, quelle); }
}
