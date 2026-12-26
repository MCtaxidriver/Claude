package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.Boerse;
import ch.blockcity.economy.Markt;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.missions.Places;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Der Finanztyp vor der Bank: Weste, Kaffee, multiple Hundert. Eine erfundene Figur, die an ein bekanntes Strasseninterview erinnert. */
public final class Finanztyp implements GameSystem {
    private static final String[] SAGT = {"Was ich verdiene? Multiple Hundert.", "Hundert was? Multiple. Einfach multiple.", "Ich stehe um vier auf. Dann lege ich mich wieder hin, aber produktiv.", "Mein Kaffee kostet zwölf Franken. Der Becher ist eine Anlageklasse.", "Work hard, Znüni hard.", "Ich habe drei Handys. Zwei davon rufen das dritte an.", "Ferien? Ich nenne das Standortanalyse.", "Meine Weste hat keine Ärmel, weil ich Kosten senke.", "Der Markt schläft nie. Ich schon, multiple Stunden."};
    private final GameWorld w; private final Vector3 ort = new Vector3(); private boolean da; private Statist er; private int nr; private float tippIn;
    public static Finanztyp get(GameWorld w) { return w.system(Finanztyp.class); }
    public Finanztyp(GameWorld w) { this.w = w; CityMap.PointOfInterest p = w.city.nearestPoi("bank", w.city.playerSpawn); if (p == null) return; da = true; Places.nearestWalkable(w.city, p.pos.x + 5, p.pos.z + 3, ort); }
    public Vector3 ort() { return ort; }
    @Override public void update(GameWorld world, float dt) {
        if (!da) return; if (tippIn > 0) tippIn -= dt; float d = Places.dist2d(w.player.pos, ort.x, ort.z); if (d > 90) { if (er != null) { er.removed = true; er = null; } return; }
        if (er == null) { er = new Statist(w, "Finanztyp", 0x24406a, 0xb8a888, 0xf0c8a0, 0x4a3020, HumanLook.SHORT, false, true, false, ort.x, w.groundHeight(ort.x, ort.z, 0), ort.z, 0, Statist.REDET); er.sagt(SAGT[0], SAGT[4], "Nein, ich habe jetzt keine Zeit. Doch, für ein Interview schon."); w.npcs.add(er); }
        er.lauf(w, dt); if (d > 2.6f || w.player.vehicle != null || w.player.dead || ch.blockcity.economy.MenuUi.isOpen()) return;
        w.player.claimAction("INTERVIEW"); if (!w.controls.actionPressed) return; w.controls.actionPressed = false; Sprechblasen.sag(w, er, SAGT[nr % SAGT.length], true); nr++; if (nr % SAGT.length != 0) return;
        ch.blockcity.missions.Achievements.gib(w, "Multiple Hundert"); if (tippIn > 0) return; tippIn = 300; int geld = MathUtils.random(2, 9) * 100; w.addMoney(geld, "Multiple Hundert"); Markt.Meldung m = Markt.get(w).tipp(); w.toast("Er flüstert: " + Boerse.FIRMA[m.firma] + " geht bald " + (m.staerke > 0 ? "hoch" : "runter") + ". Von mir hast du das nicht.", 6, new Color(1, .85f, .3f, 1));
    }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
