package ch.blockcity.netz;

import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Letzter bekannter Stand einer Figur oder eines Autos, das ein anderes Gerät rechnet. Dazwischen rechne ich die Bewegung weiter. */
public final class Spur {
    /** Gerät, dem die Figur gehört, und ihre Nummer dort. */
    public final int wer, nr;
    final Vector3 ziel = new Vector3(), tempo = new Vector3();
    float blick, seit, frei;
    boolean neu = true;
    /** Schaden, den ich seit dem letzten Paket angerichtet habe. Den verrechnet das Gerät, dem die Figur gehört. */
    float vonMir, vonLeuten;
    boolean umgehauen;
    private final Vector3 punkt = new Vector3();

    Spur(int wer, int nr) { this.wer = wer; this.nr = nr; }

    void stand(float x, float y, float z, float yaw, float vx, float vz) {
        ziel.set(x, y, z); tempo.set(vx, 0, vz).limit(120); blick = yaw; seit = 0;
    }

    /** Zieht die Figur weich zu ihrem Platz. */
    void ziehen(Actor a, float dt, float zug) {
        seit += dt;
        if (frei > 0) { frei -= dt; return; } // gerade angestossen, bis der neue Stand da ist
        float vor = Math.min(.45f, seit);
        punkt.set(ziel).mulAdd(tempo, vor);
        if (neu || a.pos.dst2(punkt) > 25 * 25) { a.pos.set(punkt); a.yaw = blick; neu = false; return; }
        float k = 1 - (float) Math.exp(-zug * dt);
        a.pos.lerp(punkt, k);
        a.yaw = Character.lerpAngle(a.yaw, blick, k);
        while (a.yaw > MathUtils.PI2) a.yaw -= MathUtils.PI2;
        while (a.yaw < -MathUtils.PI2) a.yaw += MathUtils.PI2;
    }
}
