package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.npc.Pedestrian;
import ch.blockcity.npc.Rolle;

/** Passant, den ein Mitspieler rechnet. Haltung, Schirm, Hund und Handy sehen bei mir gleich aus. */
public final class FremdPassant extends Pedestrian implements Fremd {
    final Spur spur;

    FremdPassant(GameWorld w, Spur s, Aussehen a, Rolle r, int hund, boolean handy) {
        super(w, r);
        spur = s; anziehen(a); kind = a.kind; dogType = hund; persistent = true; cash = 0; anliegen = 0; accessory = 0;
        netzGang(handy);
    }
    @Override public Spur spur() { return spur; }

    @Override public void setze(String[] p) {
        Umfeld.leib(this, spur, p);
        netzSetzen(Umfeld.zahl(p, 9), Umfeld.zahl(p, 10), Umfeld.zahl(p, 11), Umfeld.zahl(p, 7));
    }
    @Override public void schritt(GameWorld w, float dt) { Umfeld.gehen(this, spur, dt); }

    @Override public void damage(float menge, Actor quelle) {
        if (kind || dead) return;
        if (Umfeld.trifft(world, spur, menge, quelle) && quelle == world.player) world.reportCrime("assault", pos, 1);
    }
    /** Ein Auto von hier erwischt ihn. Umgefahren wird er dort, wo er lebt. */
    @Override public void hitByVehicle(Vehicle v, float speed) { }
    @Override public void tryDodge(Vehicle v, float side) { }
    @Override public void tick(float dt) { }
    @Override public void bedroht(Character von) { Netz.bedrohe(spur); }
}
