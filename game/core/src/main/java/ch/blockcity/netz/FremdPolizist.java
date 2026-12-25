package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.police.Officer;

/** Polizist oder Soldat, den ein Mitspieler rechnet. */
public final class FremdPolizist extends Officer implements Fremd {
    final Spur spur;
    private final GameWorld welt;
    private boolean zielt;

    FremdPolizist(GameWorld w, Spur s, Aussehen a, int variante, boolean armee) {
        welt = w; spur = s; variant = variante; soldat = armee;
        anziehen(a);
        maxHealth = health = armee ? 100 : 70;
    }
    @Override public Spur spur() { return spur; }
    @Override public void setze(String[] p) { Umfeld.leib(this, spur, p); zielt = (Umfeld.zahl(p, 7) & Umfeld.ZIELT) != 0; }
    @Override public void schritt(GameWorld w, float dt) { Umfeld.gehen(this, spur, dt); }
    @Override protected boolean aimingPose() { return zielt; }
    @Override public void damage(float menge, Actor quelle) { if (!dead) Umfeld.trifft(welt, spur, menge, quelle); }
}
