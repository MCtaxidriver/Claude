package ch.blockcity.tier;

import ch.blockcity.entity.Character;
import com.badlogic.gdx.math.MathUtils;

/** Bewegungen zum Winken, Tanzen und Angeben. Auch Mitspieler sehen sie. */
public final class Gesten {
    private Gesten() { }
    public static final String[] NAME = {"WINKEN", "TANZEN", "JUBELN", "APPLAUS", "VERBEUGEN", "SALTO", "JODELN", "SCHWINGEN", "HOCKEN"}; public static final float[] DAUER = {3, 12, 4, 4, 2.2f, 1.1f, 4, 6, 30};
    /** Figur macht Geste i. */
    public static void los(Character c, int i) { if (i == 9) { c.geste = 9; c.gesteT = .8f; return; } /* auf der Leiter */ if (i < 0 || i >= NAME.length) return; c.geste = i; c.gesteT = DAUER[i]; if (i == 6) ch.blockcity.audio.AudioSystem.playAt("jodeln", c.pos, 1, 1); }
    /** Stellt die Winkel. p sind die Werte aus {@link Character}: Reihenfolge wie dort. */
    public static void stellen(int g, float rest, float t, float[] p, int beinL, int beinR, int knieL, int knieR, int armL, int armR, int seitL, int seitR, int ellL, int ellR, int beuge, int dreh, int ganz, int hoch, int kipp) {
        if (g == 9) { // Leiter hinauf: abwechselnd Hand über Hand
            float k = MathUtils.sin(t * 9.5f); p[armL] = -138 + 32 * k; p[armR] = -138 - 32 * k; p[ellL] = p[ellR] = -30; p[beinL] = -44 - 30 * k; p[beinR] = -44 + 30 * k; p[knieL] = 70 + 26 * k; p[knieR] = 70 - 26 * k; p[beuge] = 5; return;
        }
        float s = MathUtils.sin(t * 6.4f), a = Math.abs(s), d = DAUER[g], q = MathUtils.clamp((d - rest) * 5, 0, 1) * MathUtils.clamp(rest * 5, 0, 1); switch (g) {
            case 0 -> { p[armR] = -165 * q; p[seitR] = (22 + 22 * MathUtils.sin(t * 11)) * q; p[ellR] = -18; }
            case 1 -> { float b = t * 7.4f, k = MathUtils.sin(b), h = Math.abs(k); p[hoch] = .06f * h; p[knieL] = 22 * h; p[knieR] = 22 * h; p[beinL] = -12 * h + 10 * k; p[beinR] = -12 * h - 10 * k; p[dreh] = 20 * MathUtils.sin(b * .5f); p[ganz] = 40 * MathUtils.sin(b * .25f); if ((int) (t / 3) % 2 == 0) { p[armL] = -150 + 25 * k; p[armR] = -150 - 25 * k; p[ellL] = p[ellR] = -30; p[seitL] = p[seitR] = 16; } else { p[armL] = -60 + 50 * k; p[armR] = -60 - 50 * k; p[ellL] = p[ellR] = -90; } }
            case 2 -> { p[armL] = p[armR] = (-160 - 12 * a) * q; p[seitL] = p[seitR] = 20; p[ellL] = p[ellR] = -10; p[hoch] = .32f * a * q; p[knieL] = p[knieR] = 24 * (1 - a) * q; p[beinL] = p[beinR] = -12 * (1 - a) * q; }
            case 3 -> { float k = MathUtils.sin(t * 17); p[armL] = p[armR] = -72 * q; p[ellL] = p[ellR] = -52 * q; p[seitL] = p[seitR] = (-16 + 14 * k) * q; }
            case 4 -> { p[beuge] = 62 * q; p[armR] = -40 * q; p[ellR] = -80 * q; p[armL] = 30 * q; p[seitL] = 30 * q; p[beinR] = 12 * q; }
            case 5 -> { float f = MathUtils.clamp((d - rest) / d, 0, 1); p[kipp] = 360 * f; p[hoch] = 1.5f * MathUtils.sin(f * MathUtils.PI); p[knieL] = p[knieR] = 80; p[beinL] = p[beinR] = -70; p[armL] = p[armR] = -60; p[ellL] = p[ellR] = -60; }
            case 6 -> { p[armL] = p[armR] = -118 * q; p[ellL] = p[ellR] = -92 * q; p[seitL] = p[seitR] = -12 * q; p[beuge] = (-10 + 3 * s) * q; }
            case 7 -> { p[beuge] = 34 * q; p[armL] = (-70 + 14 * s) * q; p[armR] = (-70 - 14 * s) * q; p[ellL] = p[ellR] = -50 * q; p[seitL] = p[seitR] = 26 * q; p[knieL] = p[knieR] = 34 * q; p[beinL] = (-34 + 10 * s) * q; p[beinR] = (-34 - 10 * s) * q; p[hoch] = -.12f * q; p[dreh] = 16 * s * q; }
            default -> { p[beinL] = -96 * q; p[beinR] = -96 * q; p[knieL] = p[knieR] = 128 * q; p[hoch] = -.5f * q; p[beuge] = 14 * q; p[armL] = p[armR] = -42 * q; p[ellL] = p[ellR] = -30 * q; }
        }
    }
}
