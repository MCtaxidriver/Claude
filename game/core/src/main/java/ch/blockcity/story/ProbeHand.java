package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.innen.Ding;
import ch.blockcity.innen.InnenSystem;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.math.MathUtils;

/** Nur für Tests: stellt sich vor einen Gegenstand, schaut ihn an und hält den Knopf. */
final class ProbeHand {
    private ProbeHand() { }

    static void benutze(GameWorld w, Controls c, InnenSystem in, Ding.Art art, float t, float dt) {
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws.current == Weapon.FISTS) { ws.giveWeapon(Weapon.PISTOL, 200); ws.select(Weapon.PISTOL); }
        Ding d = null;
        for (Ding q : in.raum().dinge) if (q.art == art && !q.weg) { d = q; break; }
        if (d == null) return;
        boolean da = in.ziel != null && in.ziel.art == art;
        if (!da && t % 0.5f < dt) {
            var r = in.raum().t;
            w.player.pos.set(r.weltX(d.vorU, d.vorV), r.basis, r.weltZ(d.vorU, d.vorV)); w.player.vel.setZero();
            w.player.yaw = w.camera.yaw = MathUtils.atan2(d.x - w.player.pos.x, d.z - w.player.pos.z);
        }
        if (da) { c.actionHeld = true; if (t % 0.4f < dt) c.actionPressed = true; }
    }
}
