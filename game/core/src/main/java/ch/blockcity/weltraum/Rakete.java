package ch.blockcity.weltraum;

import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;

/** Die Rakete «Heidi 3»: rund 19 m hoch, steht auf vier Beinen, Spitze nach oben. */
final class Rakete {
    private static Model modell, flamme;

    static Model modell() {
        if (modell != null) return modell;
        Bau b = new Bau();
        int weiss = 0xeceef0, rot = 0xd22a22, dunkel = 0x2c3038;
        b.rohr(dunkel, 0, 1.6f, 0, 1.3f, 2.6f, .8f, 14);
        b.rohr(weiss, 0, 2.6f, 0, 1.5f, 5, 1.9f, 14).rohr(rot, 0, 5, 0, 1.92f, 5.7f, 1.95f, 14).rohr(weiss, 0, 5.7f, 0, 1.92f, 12.6f, 1.75f, 14);
        b.rohr(rot, 0, 12.6f, 0, 1.78f, 13.2f, 1.7f, 14).rohr(weiss, 0, 13.2f, 0, 1.68f, 15.6f, 1.15f, 14).rohr(rot, 0, 15.6f, 0, 1.15f, 18.6f, 0, 14);
        for (int i = 0; i < 4; i++) {
            b.ort(0, 0, 0, i * 90 + 45);
            // Finnen, die zugleich Beine sind
            b.farbe(rot);
            for (int s = -1; s <= 1; s += 2) {
                float d = s * .14f;
                if (s > 0) b.viereck(d, 7, 1.7f, d, 2.6f, 1.6f, d, 0, 3.1f, d, 3, 3.4f); else b.viereck(d, 7, 1.7f, d, 3, 3.4f, d, 0, 3.1f, d, 2.6f, 1.6f);
            }
            b.viereck(-.14f, 7, 1.7f, .14f, 7, 1.7f, .14f, 3, 3.4f, -.14f, 3, 3.4f).viereck(-.14f, 3, 3.4f, .14f, 3, 3.4f, .14f, 0, 3.1f, -.14f, 0, 3.1f);
            b.viereck(.14f, 2.6f, 1.6f, -.14f, 2.6f, 1.6f, -.14f, 0, 3.1f, .14f, 0, 3.1f).q(dunkel, 0, .1f, 3.1f, .9f, .2f, .9f);
            // Bullaugen
            b.ort(0, 0, 0, i * 90);
            for (int k = 0; k < 2; k++) b.q(0xc0a040, 0, 9 + k * 2.1f, 1.76f - k * .05f, .95f, .95f, .2f).q(0x60b8e0, 0, 9 + k * 2.1f, 1.86f - k * .05f, .65f, .65f, .1f);
        }
        // Schweizerkreuz und Einstieg mit Leiter nach +Z
        b.ort().q(rot, 0, 6.9f, 1.9f, 1.4f, 1.4f, .12f).q(0xffffff, 0, 6.9f, 1.97f, .9f, .28f, .08f).q(0xffffff, 0, 6.9f, 1.97f, .28f, .9f, .08f);
        for (int s = -1; s <= 1; s += 2) b.q(0x9aa0a8, s * .4f, 2.9f, 2.15f, .08f, 5.8f, .08f);
        for (int i = 0; i < 11; i++) b.q(0x9aa0a8, 0, .4f + i * .5f, 2.15f, .8f, .07f, .07f);
        return modell = b.modell(Bau.glatt());
    }

    static ModelInstance flamme() {
        if (flamme == null) {
            Bau b = new Bau();
            b.rohr(0xfff4c0, 0, -3.5f, 0, 0, 0, .75f, 10).rohr(0xffa030, 0, -7, 0, 0, -.2f, 1.1f, 10);
            flamme = b.modell(Bau.leuchten(1, .5f, .1f));
        }
        return new ModelInstance(flamme);
    }

    /** Flackern der Flamme, k = Stärke. */
    static void flackern(ModelInstance f, float k) {
        float r = k * (.85f + MathUtils.random(.3f));
        f.transform.scale(.8f + .2f * r, r, .8f + .2f * r);
    }
}
