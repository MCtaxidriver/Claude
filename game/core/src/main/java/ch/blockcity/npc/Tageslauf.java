package ch.blockcity.npc;

import ch.blockcity.city.CityMap;
import ch.blockcity.innen.Vorlage;
import java.util.Random;

/** Wer wann wo unterwegs ist: morgens Pendler, mittags Hungrige, abends Leute vor den Bars, nachts fast niemand. Nur Zahlen, keine Welt. */
public final class Tageslauf {
    private Tageslauf() {}

    /** Stützstellen: Uhrzeit, Anteil der vollen Strasse. Dazwischen gleite ich. */
    private static final float[] MENGE = {0, .24f, 2, .12f, 5, .12f, 6.5f, .6f, 7.5f, 1f, 9, .8f, 11.5f, .9f, 12.5f, 1f, 14, .8f, 16.5f, .95f, 18, 1f, 20, .8f, 22, .6f, 24, .24f};

    /** 0..1: so voll ist die Strasse. */
    public static float menge(float h, boolean regen) {
        float a = MENGE[1];
        for (int i = 2; i < MENGE.length; i += 2) if (h <= MENGE[i]) {
            float t = (h - MENGE[i - 2]) / (MENGE[i] - MENGE[i - 2]);
            a = MENGE[i - 1] + (MENGE[i + 1] - MENGE[i - 1]) * t;
            break;
        }
        return regen ? a * 0.65f : a;
    }

    public static boolean nacht(float h) { return h < 6 || h > 21.5f; }
    static boolean zwischen(float h, float a, float b) { return h >= a && h < b; }

    /** So viele Leute sind abseits der Trottoirs unterwegs: am Strand, im Wald, im Park und auf dem Feld. */
    public static int land(byte gebiet, byte boden, float h, boolean regen) {
        float tag = zwischen(h, 8, 20) ? 1f : zwischen(h, 6, 22) ? 0.5f : 0f;
        if (regen) tag *= 0.35f;
        int n = boden == CityMap.BEACH || boden == CityMap.BADESTRAND ? 16 : boden == CityMap.PARK && gebiet != CityMap.D_FOREST && gebiet != CityMap.D_DESERT ? 10
                : gebiet == CityMap.D_FOREST ? 8 : gebiet >= CityMap.D_ACKER ? 6 : gebiet == CityMap.D_RESORT ? 6 : gebiet == CityMap.D_DESERT ? 3 : 0;
        return Math.round(n * tag);
    }

    private static final float[] g = new float[Rolle.values().length];
    private static void setze(Rolle r, float wert) { g[r.ordinal()] = wert; }

    /** Zieht eine passende Rolle für Ort, Uhrzeit und Wetter. */
    public static Rolle rolle(byte gebiet, byte boden, float h, boolean regen, Random r) {
        java.util.Arrays.fill(g, 0f);
        boolean tag = zwischen(h, 7, 20), schoen = !regen && zwischen(h, 9, 19.5f);
        boolean strand = boden == CityMap.BEACH || boden == CityMap.BADESTRAND, park = boden == CityMap.PARK && gebiet != CityMap.D_FOREST;
        if (strand) {
            setze(Rolle.STRAND, schoen ? 14 : 0); setze(Rolle.PASSANT, 3); setze(Rolle.TOURIST, tag ? 2 : 0.3f); setze(Rolle.KIND, schoen ? 1.5f : 0); setze(Rolle.JOGGER, 1);
        } else if (gebiet == CityMap.D_FOREST) {
            setze(Rolle.WANDERER, 10); setze(Rolle.JOGGER, 2); setze(Rolle.SENIOR, tag ? 1 : 0); setze(Rolle.BAU, tag ? 0.8f : 0);
        } else if (gebiet >= CityMap.D_ACKER) {
            setze(Rolle.BAUER, 8); setze(Rolle.WANDERER, 3); setze(Rolle.PASSANT, 1); setze(Rolle.JOGGER, 1); setze(Rolle.SENIOR, tag ? 1 : 0);
        } else {
            boolean zentrum = gebiet == CityMap.D_DOWNTOWN, pendeln = zwischen(h, 6.3f, 9) || zwischen(h, 16.7f, 19), mittag = zwischen(h, 11.7f, 13.5f);
            setze(Rolle.PASSANT, 10);
            setze(Rolle.BUERO, (pendeln ? 9 : mittag ? 6 : tag ? 2 : 0.2f) * (zentrum ? 1.4f : 0.4f));
            setze(Rolle.JUGEND, zwischen(h, 17, 24) ? 5 : 2.5f);
            setze(Rolle.SENIOR, zwischen(h, 8.5f, 18) ? 3 : 0.1f);
            setze(Rolle.KIND, zwischen(h, 7.2f, 8.4f) || zwischen(h, 15.3f, 18) || mittag ? 3 : zwischen(h, 8.4f, 19.5f) ? 1.2f : 0);
            setze(Rolle.TOURIST, zwischen(h, 9, 21) ? zentrum ? 2 : gebiet == CityMap.D_RESORT || gebiet == CityMap.D_BEACH ? 6 : 0.4f : 0);
            setze(Rolle.JOGGER, (zwischen(h, 6, 8.5f) || zwischen(h, 17.5f, 20.5f) ? 1.6f : 0.5f) * (park ? 5 : 1));
            setze(Rolle.BAU, zwischen(h, 6.5f, 17.5f) ? gebiet == CityMap.D_INDUSTRIAL ? 9 : 1.2f : 0);
            setze(Rolle.POST, zwischen(h, 7.5f, 14) ? 0.7f : 0);
            setze(Rolle.PFLEGE, 0.6f);
            setze(Rolle.KOCH, zwischen(h, 9, 23) ? 0.4f : 0);
            setze(Rolle.GAERTNER, zwischen(h, 8, 17) ? park ? 2 : gebiet == CityMap.D_SUBURB ? 1.2f : 0.2f : 0);
            if (gebiet == CityMap.D_BEACH || gebiet == CityMap.D_RESORT) setze(Rolle.STRAND, schoen ? 4 : 0);
        }
        if (regen) for (Rolle q : new Rolle[]{Rolle.SENIOR, Rolle.KIND, Rolle.TOURIST, Rolle.JOGGER, Rolle.GAERTNER}) g[q.ordinal()] *= 0.35f;
        float summe = 0;
        for (float x : g) summe += x;
        float z = r.nextFloat() * summe;
        for (Rolle q : Rolle.values()) if ((z -= g[q.ordinal()]) < 0 && g[q.ordinal()] > 0) return q;
        return Rolle.PASSANT;
    }

    /** Nummer der Kleidervariante. Bei Regen und in der Nacht nimmt jeder eine Jacke. */
    public static int variante(Rolle rolle, float h, boolean regen, Random r) {
        int nr = r.nextInt(rolle.varianten);
        return regen || nacht(h) ? nr | 1 : nr;
    }

    /** Lust, durch diese Tür zu gehen, 0..1. */
    public static float tuerLust(Vorlage v, Rolle rolle, float h) {
        return switch (v) {
            case BAR, CLUB, SKYBAR, KINO -> zwischen(h, 18, 24) || h < 2 ? 0.9f : 0.03f;
            case RESTAURANT, PIZZERIA, CAFE, BAECKEREI, KANTINE, KIOSK -> zwischen(h, 11.5f, 13.7f) || zwischen(h, 18, 21) ? 0.7f : zwischen(h, 7, 18) ? 0.3f : 0.02f;
            case BUERO, GROSSRAUM, SITZUNG, LOBBY, CHEFBUERO, BANK -> rolle == Rolle.BUERO ? (zwischen(h, 6.5f, 9.2f) || zwischen(h, 13, 14) ? 0.95f : 0.2f) : zwischen(h, 8, 17) ? 0.12f : 0.02f;
            case SCHULZIMMER, KITA -> rolle == Rolle.KIND || rolle == Rolle.JUGEND ? (zwischen(h, 7.2f, 8.5f) ? 0.95f : 0.1f) : 0.03f;
            case LAGER, WERKSTATT, SCHREINEREI, BRAUEREI -> rolle == Rolle.BAU ? 0.7f : 0.02f;
            case SPITAL, PRAXIS, APOTHEKE -> rolle == Rolle.PFLEGE || rolle == Rolle.SENIOR ? 0.7f : 0.1f;
            case WOHNUNG, WG, LOFT, FAMILIE -> zwischen(h, 16.5f, 23) ? 0.6f : 0.2f;
            case VERSTECK, POLIZEI, TUNING, AUTOS, FLUGZEUGE, BOOTE, WAFFEN -> 0f;
            default -> zwischen(h, 8, 19) ? 0.35f : 0.03f;
        };
    }
}
