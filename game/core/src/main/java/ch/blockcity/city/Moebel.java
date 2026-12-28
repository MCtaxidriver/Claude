package ch.blockcity.city;

import ch.blockcity.weltraum.Bau;

/**
 * Alle Strassenmöbel an einer einzigen Stelle. Die Stadt, umgefahrene Stücke, Haltestellen, Pärke und das Versteckis holen sie von hier,
 * darum sieht eine Bank überall gleich aus. Lokal zeigt die Vorderseite nach +z, der Boden liegt auf y = 0.
 */
public final class Moebel {
    private Moebel() { }
    public interface Kasten { void q(int rgb, float x, float y, float z, float breit, float hoch, float tief); }
    public static final int HOLZ = 0x9a6436, HOLZ2 = 0x875429, METALL = 0x2e3238, STEIN = 0x8c8378, LAUB = 0x3a8a3e, LAUB2 = 0x2f7535;
    private static final int[] BLUETE = {0xf0503c, 0xf7c23c, 0xe884b8}, KIOSK = {0xd94033, 0x339966, 0x4080d9}, STOFF = {0xe63333, 0x3380e6, 0xf2cc33, 0x33bf80};

    /** @param f Spielart: Blumenfarbe beim Kübel, Farbe von Kiosk und Schirm. */
    public static void baue(Kasten k, int art, int f) {
        switch (art) {
            case Mobiliar.BANK -> { for (int s = -1; s <= 1; s += 2) { k.q(METALL, s * .78f, .3f, 0, .08f, .6f, .46f); k.q(METALL, s * .78f, .86f, -.235f, .08f, .6f, .06f); } for (int i = -1; i <= 1; i++) k.q(i == 0 ? HOLZ2 : HOLZ, 0, .66f, i * .175f, 1.9f, .09f, .15f); for (int i = 0; i < 2; i++) k.q(i == 0 ? HOLZ : HOLZ2, 0, .88f + i * .21f, -.2f, 1.9f, .16f, .06f); }
            case Mobiliar.KUEBEL -> { k.q(STEIN, 0, .36f, 0, 1.02f, .72f, 1.02f); k.q(Bau.heller(STEIN, 1.15f), 0, .75f, 0, 1.16f, .12f, 1.16f); k.q(LAUB2, 0, 1, 0, 1, .42f, 1); k.q(LAUB, 0, 1.24f, 0, .78f, .34f, .78f); int b = BLUETE[(f % 3 + 3) % 3]; for (int i = 0; i < 4; i++) k.q(i % 3 == 0 ? b : Bau.heller(b, 1.2f), (i % 2 - .5f) * .78f, 1.24f + (i == 1 ? .05f : 0), (i / 2 - .5f) * .78f, .26f, .2f, .26f); k.q(b, 0, 1.46f, 0, .28f, .18f, .28f); }
            case Mobiliar.HYDRANT -> { k.q(0xb02018, 0, .08f, 0, .46f, .16f, .46f); k.q(0xd1291f, 0, .46f, 0, .32f, .66f, .32f); k.q(0xb02018, 0, .83f, 0, .38f, .1f, .38f); k.q(0xd1291f, 0, .93f, 0, .22f, .12f, .22f); k.q(0xebe6d9, 0, .6f, 0, .62f, .18f, .18f); k.q(0xebe6d9, 0, .6f, .2f, .18f, .18f, .12f); }
            case Mobiliar.VELO -> { for (int i = -1; i <= 1; i++) { for (int s = -1; s <= 1; s += 2) k.q(0x99a1ab, i * .8f, .42f, s * .45f, .08f, .84f, .08f); k.q(0x99a1ab, i * .8f, .86f, 0, .08f, .08f, .98f); } }
            case Mobiliar.LATERNE -> { k.q(METALL, 0, .25f, 0, .36f, .5f, .36f); k.q(METALL, 0, 3.3f, 0, .2f, 5.8f, .2f); k.q(METALL, 0, 6.17f, 0, .5f, .08f, .5f); k.q(METALL, 0, 6.5f, 0, .9f, .1f, .9f); k.q(METALL, 0, 6.58f, 0, .4f, .08f, .4f); }
            case Mobiliar.KIOSK -> { int c = KIOSK[(f % 3 + 3) % 3]; k.q(c, 0, 1.2f, 0, 2.6f, 2.4f, 2); k.q(0xf2f2e6, 0, 2.55f, -.1f, 3, .26f, 2.4f); for (int i = 0; i < 6; i++) k.q(i % 2 == 0 ? c : 0xf4f0e4, -1.25f + i * .5f, 2.28f, 1.3f, .5f, .14f, .62f); k.q(0x26334d, 0, 1.5f, 1.02f, 1.8f, .9f, .08f); k.q(HOLZ, 0, .95f, 1.12f, 2.2f, .1f, .35f); }
            case Mobiliar.SCHIRM -> { int c = STOFF[(f % 4 + 4) % 4]; k.q(0xd9d9d9, 0, 1.4f, 0, .14f, 2.8f, .14f); k.q(c, 0, 2.85f, 0, 3.2f, .18f, 3.2f); k.q(Bau.heller(c, 1.12f), 0, 3.03f, 0, 1.8f, .18f, 1.8f); k.q(0xf4f0e4, 0, 2.76f, 0, 3.22f, .08f, 3.22f); }
            default -> { }
        }
    }
    /** Einzelnes Stück in ein Modell setzen, zum Beispiel eine Bank an einer Haltestelle. */
    public static void baue(Bau b, int art, int f, float x, float y, float z, float grad) { float s = com.badlogic.gdx.math.MathUtils.sinDeg(grad), c = com.badlogic.gdx.math.MathUtils.cosDeg(grad); boolean quer = Math.abs(s) > .7f; baue((rgb, px, py, pz, w, h, d) -> b.q(rgb, x + px * c + pz * s, y + py, z - px * s + pz * c, quer ? d : w, h, quer ? w : d), art, f); }
    public static void bank(Bau b, float x, float y, float z, float grad) { baue(b, Mobiliar.BANK, 0, x, y, z, grad); }
}
