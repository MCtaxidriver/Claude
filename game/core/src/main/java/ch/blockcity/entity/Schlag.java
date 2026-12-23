package ch.blockcity.entity;

import com.badlogic.gdx.math.MathUtils;

/**
 * Ein Schlag oder Tritt: wie lange er dauert, wie stark er ist und wie sich der Körper dabei bewegt.
 * Welcher als Nächstes kommt, bestimmen die Kombos im Waffensystem. Ich tippe immer nur auf FEUER.
 */
public enum Schlag {
    LINKS(0.28f, 1f, 3f, 0f), RECHTS(0.28f, 1f, 3.5f, 0f), HAKEN(0.36f, 1.3f, 4f, 0f), KNIE(0.4f, 1.5f, 3f, 0f), TRITT(0.42f, 1.5f, 7f, 0f),
    AUFWAERTS(0.48f, 2.1f, 5f, 1.4f), DREHKICK(0.58f, 2.3f, 8f, 1.5f), SPRUNGTRITT(0.55f, 2f, 8f, 1.4f), STAMPFER(0.46f, 1.4f, 0f, 0f),
    HIEB(0.4f, 1f, 5f, 0f), RUECKHAND(0.4f, 1.1f, 5f, 0f), UEBERKOPF(0.55f, 1.6f, 6f, 1.6f);

    /** Dauer in Sekunden, Faktor auf den Waffenschaden, Rückstoss in m/s, Zeit am Boden (0 = bleibt stehen). */
    public final float dauer, kraft, stoss, boden;
    Schlag(float dauer, float kraft, float stoss, float boden) { this.dauer = dauer; this.kraft = kraft; this.stoss = stoss; this.boden = boden; }

    /** Bei diesem Anteil der Dauer trifft der Schlag. */
    public static final float TREFFPUNKT = 0.42f;

    private static final int BL = Character.BEIN_L, BR = Character.BEIN_R, KL = Character.KNIE_L, KR = Character.KNIE_R, AL = Character.ARM_L, AR = Character.ARM_R,
            SL = Character.SEIT_L, SR = Character.SEIT_R, EL = Character.ELL_L, ER = Character.ELL_R, HOCH = Character.HOCH, KIPP = Character.KIPP, GANZ = Character.GANZ, BEUGE = Character.BEUGE;

    /** Stellt den Körper für den Zeitpunkt t (0 bis 1). Erst hole ich aus, dann schnellt der Schlag vor, danach gehe ich zurück. */
    void stellen(float[] p, float t) {
        float aus = t < 0.22f ? glatt(t / 0.22f) : t < TREFFPUNKT ? 1f - glatt((t - 0.22f) / (TREFFPUNKT - 0.22f)) : 0f;
        float vor = t < 0.22f ? 0f : t < TREFFPUNKT ? glatt((t - 0.22f) / (TREFFPUNKT - 0.22f)) : t < 0.6f ? 1f : 1f - glatt((t - 0.6f) / 0.4f);
        float w = Math.max(aus, vor); // so stark überschreibe ich die Grundhaltung
        switch (this) {
            case LINKS -> { m(p, AL, -40f * aus - 88f * vor, w); m(p, EL, -110f * aus, w); m(p, SL, -6f, w); p[GANZ] += 14f * aus - 24f * vor; p[KIPP] += 5f * vor; schritt(p, vor); }
            case RECHTS -> { m(p, AR, -30f * aus - 88f * vor, w); m(p, ER, -118f * aus, w); m(p, SR, -6f, w); p[GANZ] += -16f * aus + 34f * vor; p[KIPP] += 7f * vor; schritt(p, vor); }
            case HAKEN -> { m(p, AL, -70f * aus - 84f * vor, w); m(p, EL, -95f * aus - 70f * vor, w); m(p, SL, 62f * aus - 22f * vor, w); p[GANZ] += 34f * aus - 52f * vor; p[KIPP] += 6f * vor; schritt(p, vor); }
            case AUFWAERTS -> {
                m(p, AR, 28f * aus - 142f * vor, w); m(p, ER, -80f * aus - 52f * vor, w); m(p, SR, -4f, w); p[GANZ] += -26f * aus + 32f * vor;
                p[KIPP] += 9f * aus - 9f * vor; p[HOCH] += -0.09f * aus + 0.05f * vor; p[KL] += 52f * aus; p[KR] += 52f * aus; p[BL] -= 34f * aus; p[BR] -= 34f * aus;
            }
            case KNIE -> { m(p, BR, 24f * aus - 104f * vor, w); m(p, KR, 30f * aus + 118f * vor, w); m(p, AL, -112f * aus - 38f * vor, w); m(p, AR, -112f * aus - 38f * vor, w); m(p, EL, -30f, w); m(p, ER, -30f, w); p[KIPP] += 12f * aus + 4f * vor; }
            case TRITT -> {
                float knie = t < TREFFPUNKT ? 100f * (1f - vor) : 100f * (1f - vor) * 0.6f; // Knie zuerst anziehen, dann strecken
                m(p, BR, -72f * aus - 96f * vor, w); m(p, KR, 100f * aus + knie * vor * 0.2f, w); m(p, KL, 14f, w); arme(p, w); p[KIPP] += -20f * vor;
            }
            case DREHKICK -> {
                p[GANZ] += -360f * glatt(MathUtils.clamp((t - 0.06f) / 0.72f, 0f, 1f));
                float k = MathUtils.sin(MathUtils.PI * MathUtils.clamp((t - 0.1f) / 0.75f, 0f, 1f));
                m(p, BR, -100f * k, k); m(p, KR, 8f, k); m(p, KL, 20f * k, k); arme(p, k); p[SL] += 40f * k; p[SR] += 40f * k; p[KIPP] += -14f * k; p[HOCH] += 0.14f * k;
            }
            case SPRUNGTRITT -> {
                float k = MathUtils.sin(MathUtils.PI * t);
                m(p, BR, -98f * k, k); m(p, KR, 4f, k); m(p, BL, -46f * k, k); m(p, KL, 104f * k, k); arme(p, k); p[KIPP] += -24f * k; p[HOCH] += 0.42f * k;
            }
            case STAMPFER -> { m(p, BR, -88f * aus - 26f * vor, w); m(p, KR, 96f * aus + 4f * vor, w); arme(p, w); p[KIPP] += -6f * aus + 12f * vor; p[HOCH] -= 0.04f * vor; }
            case HIEB -> { m(p, AR, -118f * aus - 78f * vor, w); m(p, ER, -72f * aus - 6f * vor, w); m(p, SR, 58f * aus - 34f * vor, w); p[GANZ] += -42f * aus + 48f * vor; p[KIPP] += 8f * vor; schritt(p, vor); }
            case RUECKHAND -> { m(p, AR, -84f * aus - 80f * vor, w); m(p, ER, -88f * aus - 4f * vor, w); m(p, SR, -52f * aus + 56f * vor, w); p[GANZ] += 46f * aus - 46f * vor; p[KIPP] += 5f * vor; schritt(p, vor); }
            case UEBERKOPF -> {
                m(p, AR, -192f * aus - 52f * vor, w); m(p, AL, -186f * aus - 50f * vor, w); m(p, ER, -46f * aus, w); m(p, EL, -46f * aus, w); m(p, SR, -10f, w); m(p, SL, -10f, w);
                p[KIPP] += -14f * aus + 26f * vor; p[HOCH] += 0.06f * aus - 0.1f * vor; p[KL] += 26f * vor; p[KR] += 26f * vor;
            }
        }
        if (this.ordinal() < HIEB.ordinal()) p[BEUGE] *= 1f - w * 0.5f;
    }

    /** Ausfallschritt. */
    private static void schritt(float[] p, float k) { p[BL] += (-30f - p[BL]) * k; p[BR] += (22f - p[BR]) * k; p[KL] += (26f - p[KL]) * k; p[KR] += (12f - p[KR]) * k; p[HOCH] -= 0.05f * k; }
    /** Arme angewinkelt zum Ausgleichen. */
    private static void arme(float[] p, float k) { m(p, AL, -46f, k); m(p, AR, -30f, k); m(p, EL, -76f, k); m(p, ER, -80f, k); m(p, SL, 16f, k); m(p, SR, 18f, k); }
    private static void m(float[] p, int i, float ziel, float k) { p[i] += (ziel - p[i]) * k; }
    private static float glatt(float x) { x = MathUtils.clamp(x, 0f, 1f); return x * x * (3f - 2f * x); }
}
