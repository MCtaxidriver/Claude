package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;

/** Boot, Flugzeug oder Heli, das ein Mitspieler irgendwo abgestellt hat. Fliegen darf damit nur er, mitfliegen dürfen alle. */
public final class FremdGeraet extends ch.blockcity.entity.Vehicle implements Fremd {
    final Spur spur;
    private final GameWorld welt;

    FremdGeraet(GameWorld w, Spur s, String modell, int farbe, float laenge, float breite, String name) {
        welt = w; spur = s; length = laenge; width = breite; radius = Math.min(3, breite * .5f + .15f);
        display = true; displayName = name; maxHealth = health = 1000;
        instance = new ModelInstance(w.models.get(modell));
        Material m = instance.getMaterial("paint");
        if (m != null) m.set(ColorAttribute.createDiffuse(new Color(farbe)));
        for (String n : new String[]{"smoke0", "smoke1", "smoke2", "flame0", "flame1", "cone", "wheelsFar"}) { Node k = instance.getNode(n); if (k != null) k.scale.set(.001f, .001f, .001f); }
        instance.calculateTransforms();
    }
    @Override public Spur spur() { return spur; }
    @Override public void setze(String[] p) { spur.stand(Umfeld.zahl(p, 1) / 20f, Umfeld.zahl(p, 2) / 20f, Umfeld.zahl(p, 3) / 20f, Umfeld.zahl(p, 4) / 500f, 0, 0); health = Umfeld.zahl(p, 7); }
    @Override public void schritt(GameWorld w, float dt) { removed = false; spur.ziehen(this, dt, 8); }
    @Override public void damage(float menge, Actor quelle) { Umfeld.trifft(welt, spur, menge, quelle); }
    @Override public void updateDriven(GameWorld w, Controls c, float dt) { }
    @Override public void updateIdle(GameWorld w, float dt) { }
}
