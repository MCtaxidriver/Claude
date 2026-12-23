package ch.blockcity.weltraum;

import static org.junit.jupiter.api.Assertions.*;

import com.badlogic.gdx.math.Vector3;
import org.junit.jupiter.api.Test;

class TiefseeTest {
    private final Tiefsee meer = new Tiefsee(8668, 9500);

    /** Jede Perle, jede Truhe und jeder Leuchtstein muss schwimmend erreichbar sein. */
    @Test void allesIstErreichbar() {
        for (Vector3 m : meer.muschel) frei(m, 2.09f, "Muschel");
        for (Vector3 m : meer.truhe) frei(m, 2.2f, "Truhe");
        for (Vector3 m : meer.siegel) frei(m, 2.2f, "Leuchtstein");
    }
    /** Ich suche rundherum einen Platz, an dem die Figur steht und nahe genug für das Einsammeln ist. */
    private void frei(Vector3 ziel, float nahe, String was) {
        Vector3 p = new Vector3(), v = new Vector3();
        for (int hoch = 0; hoch < 5; hoch++) for (int i = 0; i < 16; i++) for (int r = 0; r < 4; r++) {
            p.set(ziel).add((float) Math.sin(i * .3927f) * r * .5f, hoch * .5f, (float) Math.cos(i * .3927f) * r * .5f);
            float x = p.x, y = p.y, z = p.z;
            meer.schweben(p, v, .55f);
            if (p.dst2(x, y, z) < .04f && ziel.dst2(p.x, p.y + .4f, p.z) < nahe * nahe) return;
        }
        fail(was + " bei " + ziel + " ist nicht erreichbar");
    }

    @Test void startplatzIstFreiUndImGebiet() {
        Vector3 p = new Vector3();
        meer.aufwachen(p);
        Vector3 q = new Vector3(p);
        meer.schweben(q, new Vector3(), .55f);
        assertEquals(0, p.dst(q), .05f);
        assertTrue(p.y < Tiefsee.OBEN);
    }
}
