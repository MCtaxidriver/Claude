package ch.blockcity.innen;

import java.util.ArrayList;
import java.util.Random;

/**
 * Teilt eine Wohnung in Zimmer auf. Jeder Plan rechnet in einem eigenen Koordinatensystem: a läuft der Eingangswand
 * entlang, der Eingang liegt bei a = 0, v führt in die Wohnung hinein. Gespiegelte Wohnungen drehe ich erst am Schluss um.
 */
final class Grundriss {
    enum Art { FLUR, WOHNEN, KUECHE, WOHNKUECHE, SCHLAFEN, KIND, WGZIMMER, BAD, ARBEIT, ESSEN, ATELIER, STUDIO, LOFT, ABSTELL, ANKLEIDE, HOTEL, SUITE, KORRIDOR, NISCHE }
    enum Plan { MITTELFLUR, STUBE_HINTEN, QUERFLUR, WOHNKUECHE_VORN, L_FORM, EINZIMMER, DURCHGANG, DIELE, LOFT, HALBGESCHOSS, KORRIDOR, HAUSGANG }

    /** Innenmasse eines Zimmers ohne Wände. */
    static final class Zimmer {
        Art art; float a0, v0, a1, v1, hoch;
        /** Nummer der Wohnung auf einem Korridor. 0 = Korridor oder einzige Wohnung. */
        int wohnung;
        Stil stil;
        float flaeche() { return (a1 - a0) * (v1 - v0); }
        boolean drin(float a, float v) { return a > a0 && a < a1 && v > v0 && v < v1; }
    }
    /** Öffnung in einer Zwischenwand. quer = die Wand läuft der Eingangswand entlang und liegt bei v = c. */
    static final class Durchgang {
        boolean quer, rahmen; float c, m, halb, hoehe;
        /** Verschlossene Wohnungstür an einem Korridor. */
        boolean zu;
    }

    static final float WAND = 0.16f, TUER = 0.74f;
    final ArrayList<Zimmer> zimmer = new ArrayList<>();
    final ArrayList<Durchgang> tueren = new ArrayList<>();
    Plan plan;
    private final Random z;
    private final float l, r, d, h;
    private final Vorlage v;
    private int wohnung;

    Grundriss(Random z, Vorlage v, float links, float rechts, float tiefe, float hoehe) { this.z = z; this.v = v; l = links; r = rechts; d = tiefe; h = hoehe; }

    private float zw(float a, float b) { return a + z.nextFloat() * (b - a); }

    private Zimmer zi(Art art, float a0, float v0, float a1, float v1) {
        Zimmer q = new Zimmer();
        q.art = art; q.wohnung = wohnung;
        float w = WAND / 2;
        q.a0 = a0 <= l + 0.01f ? l : a0 + w; q.a1 = a1 >= r - 0.01f ? r : a1 - w; q.v0 = v0 <= 0.01f ? 0 : v0 + w; q.v1 = v1 >= d - 0.01f ? d : v1 - w;
        zimmer.add(q);
        return q;
    }
    private Durchgang tuer(boolean quer, float c, float m) { return oeffnung(quer, c, m, TUER, 2.2f, true); }
    private Durchgang oeffnung(boolean quer, float c, float m, float halb, float hoehe, boolean rahmen) {
        Durchgang t = new Durchgang();
        t.quer = quer; t.c = c; t.m = m; t.halb = halb; t.hoehe = Math.min(hoehe, h - 0.05f); t.rahmen = rahmen;
        tueren.add(t);
        return t;
    }
    /** Zwei Flächen gehören zusammen: Die Wand dazwischen fällt weg. */
    private void offen(boolean quer, float c, float von, float bis) { oeffnung(quer, c, (von + bis) / 2, (bis - von) / 2 - WAND / 2, 9, false); }
    /** Türmitte zwischen zwei Rändern. */
    private float mitte(float a, float b) { float x = a + TUER + 0.3f, y = b - TUER - 0.3f; return y <= x ? (a + b) / 2 : zw(x, y); }

    /** Zimmerart je nachdem, wer hier wohnt. */
    private Art art(Art normal, int nr) {
        return switch (v) {
            case WG -> normal == Art.SCHLAFEN || normal == Art.ARBEIT || normal == Art.KIND ? Art.WGZIMMER : normal;
            case FAMILIE -> normal == Art.ARBEIT ? Art.KIND : normal;
            case ATELIER -> normal == Art.WOHNEN || normal == Art.ARBEIT ? Art.ATELIER : normal;
            case SCHLAFZIMMER -> switch (normal) { case WOHNEN -> nr % 2 == 0 ? Art.KIND : Art.SCHLAFEN; case WOHNKUECHE -> Art.KIND; case KUECHE -> nr % 2 == 0 ? Art.ANKLEIDE : Art.ARBEIT; case ESSEN -> Art.ARBEIT; default -> normal; };
            default -> normal;
        };
    }

    /** Baut den Plan. false = passt nicht in diese Masse. */
    boolean zeichnen(Plan p) {
        zimmer.clear(); tueren.clear(); plan = p; wohnung = 0;
        float w = r - l, c = 1.4f;
        int zufall = z.nextInt(4);
        switch (p) {
            case MITTELFLUR -> { // Flur bis ans Fenster, Zimmer links und rechts
                if (-l - c < 2.9f || r - c < 2.9f || d < 8) return false;
                zi(Art.FLUR, -c, 0, c, d);
                float q = zw(d * 0.42f, d * 0.56f), b = zw(2.6f, 3f);
                zi(art(Art.KUECHE, 0), l, 0, -c, q); zi(art(Art.WOHNEN, 0), l, q, -c, d);
                tuer(false, -c, mitte(0.6f, q)); tuer(false, -c, mitte(q, d - 0.4f));
                zi(Art.BAD, c, 0, r, b); tuer(false, c, mitte(0.4f, b));
                if (d - b > 6.2f) {
                    float k = b + (d - b) * zw(0.45f, 0.55f);
                    zi(art(Art.ARBEIT, zufall), c, b, r, k); zi(Art.SCHLAFEN == art(Art.SCHLAFEN, 1) ? Art.SCHLAFEN : art(Art.SCHLAFEN, 1), c, k, r, d);
                    tuer(false, c, mitte(b, k)); tuer(false, c, mitte(k, d));
                } else { zi(art(Art.SCHLAFEN, 1), c, b, r, d); tuer(false, c, mitte(b, d)); }
            }
            case STUBE_HINTEN -> { // Kurzer Flur, dahinter die Stube über die Breite und ein Schlafzimmer
                float q = d - zw(4.1f, 4.8f), x = r - zw(3.7f, 4.4f);
                if (-l - c < 2.5f || r - c < 2.5f || q < 3.2f || x < 1.6f) return false;
                zi(Art.FLUR, -c, 0, c, q);
                zi(art(Art.KUECHE, 0), l, 0, -c, q); tuer(false, -c, mitte(0.5f, q));
                zi(Art.BAD, c, 0, r, q); tuer(false, c, mitte(0.5f, q));
                zi(art(Art.WOHNEN, 0), l, q, x, d); zi(art(Art.SCHLAFEN, 0), x, q, r, d);
                oeffnung(true, q, 0, 1f, 2.35f, true);
                tuer(false, x, mitte(q, d));
                if (zufall < 2 && l < -4) tuer(true, q, mitte(l, -c));
            }
            case QUERFLUR -> { // Gang der ganzen Breite nach, dahinter die Zimmer zum Fenster
                float g = 2.5f, bt = g + zw(2.4f, 2.7f), x1 = l + w * zw(0.4f, 0.48f), x2 = x1 + zw(2.4f, 2.7f);
                if (d < 7.8f || w < 9.4f || r - x2 < 2.5f) return false;
                zi(Art.FLUR, l, 0, r, g);
                zi(art(Art.WOHNKUECHE, 0), l, g, x1, d); oeffnung(true, g, mitte(l + 0.3f, x1), 0.95f, 2.3f, true);
                zi(Art.BAD, x1, g, x2, bt); tuer(true, g, (x1 + x2) / 2);
                Art s = art(Art.SCHLAFEN, zufall);
                zi(s, x2, g, r, d); tuer(true, g, mitte(x2, r));
                if (r - x2 > 3.2f && d - bt > 3.4f && zufall != 0) { zi(art(Art.ARBEIT, 1), x1, bt, x2, d); tuer(false, x1, mitte(bt, d)); }
                else { zi(Art.NISCHE, x1, bt, x2, d); offen(false, x2, bt, d); }
            }
            case WOHNKUECHE_VORN -> { // Man steht direkt in der Wohnküche, die Zimmer liegen hinten
                float q = d * zw(0.46f, 0.54f), x = l + w * (w < 9.6f ? 0.6f : zw(0.36f, 0.42f)), x2 = x + zw(2.4f, 2.7f);
                if (q < 3.9f || d - q < 3.2f || r - x < 2.5f || x - l < 3) return false;
                zi(art(Art.WOHNKUECHE, 0), l, 0, r, q);
                zi(art(Art.SCHLAFEN, 0), l, q, x, d); tuer(true, q, mitte(l, x));
                if (w < 9.6f || r - x2 < 2.8f) { zi(Art.BAD, x, q, r, d); tuer(true, q, mitte(x, r)); }
                else {
                    float bt = Math.min(d, q + 2.7f);
                    if (d - bt < 1.6f) bt = d;
                    zi(Art.BAD, x, q, x2, bt); tuer(true, q, (x + x2) / 2);
                    zi(art(Art.ARBEIT, 0), x2, q, r, d); tuer(true, q, mitte(x2, r));
                    if (bt < d) { zi(Art.NISCHE, x, bt, x2, d); offen(false, x2, bt, d); }
                }
            }
            case L_FORM -> { // Stube um die Ecke, das Schlafzimmer sitzt im Winkel
                float x = Math.max(c, r - zw(3.8f, 4.6f)), q = zw(3.4f, 4f), b = zw(2.5f, 2.8f);
                if (-l - c < 2.3f || r - x < 3.2f || d - q < 3.4f) return false;
                zi(Art.BAD, l, 0, -c, b); tuer(false, -c, mitte(0.2f, b));
                zi(Art.FLUR, -c, 0, x, b); offen(true, b, -c, x);
                zi(art(Art.WOHNEN, 0), l, b, x, d);
                zi(art(Art.KUECHE, 1), x, 0, r, q); offen(false, x, 0, b); if (q - b > 1.2f) offen(false, x, b, q);
                zi(art(Art.SCHLAFEN, 0), x, q, r, d); tuer(false, x, mitte(q, d));
            }
            case EINZIMMER -> { // Alles in einem Raum, nur das Bad ist abgetrennt
                float b = zw(2.5f, 2.8f);
                if (-l - c < 2.2f || r - c < 1.4f) return false;
                zi(Art.BAD, l, 0, -c, b); tuer(false, -c, mitte(0.2f, b));
                zi(Art.FLUR, -c, 0, c, b); offen(true, b, -c, c);
                zi(Art.KUECHE, c, 0, r, b); offen(true, b, c, r);
                zi(v == Vorlage.ATELIER ? Art.ATELIER : Art.STUDIO, l, b, r, d);
            }
            case DURCHGANG -> { // Altbau: Zimmer hinter Zimmer, die Flügeltüren liegen in einer Flucht
                float x1 = l + w * zw(0.28f, 0.34f), x2 = r - w * zw(0.3f, 0.36f), b = zw(2.6f, 3f), q = d * zw(0.4f, 0.48f), f = zw(q + 1.4f, d - 1.4f);
                if (x1 > -1.4f || x2 < 1.4f || x1 - l < 2.6f || r - x2 < 2.8f || d < 7.8f) return false;
                zi(art(Art.WOHNEN, 0), x1, 0, x2, d);
                zi(Art.BAD, l, 0, x1, b); tuer(false, x1, mitte(0.4f, b));
                zi(art(Art.SCHLAFEN, 0), l, b, x1, d); oeffnung(false, x1, Math.max(f, b + 1.4f), 1f, 2.5f, true);
                zi(art(Art.KUECHE, 0), x2, 0, r, q); zi(art(Art.ESSEN, 0), x2, q, r, d);
                oeffnung(false, x2, f, 1f, 2.5f, true); tuer(true, q, mitte(x2, r));
                if (zufall < 2) tuer(false, x2, mitte(0.6f, q));
            }
            case DIELE -> { // Breite Diele, von der alles abgeht
                float e = Math.min(r - 2.4f, zw(2.1f, 2.6f)), q = zw(3f, 3.6f), x = zw(0.3f, 0.6f);
                if (-l - c < 2.5f || e < 1.9f || d - q < 3.6f || x - l < 3.4f || r - x < 3.2f) return false;
                zi(Art.FLUR, -c, 0, e, q);
                zi(art(Art.KUECHE, 1), l, 0, -c, q); tuer(false, -c, mitte(0.4f, q));
                zi(Art.BAD, e, 0, r, q); tuer(false, e, mitte(0.4f, q));
                zi(art(Art.WOHNEN, 1), l, q, x, d); tuer(true, q, x - 0.35f - TUER);
                zi(art(Art.SCHLAFEN, 0), x, q, r, d); tuer(true, q, Math.max(x + 0.3f + TUER, e - 0.3f - TUER));
                if (zufall == 0) tuer(false, x, mitte(q + 0.8f, d));
            }
            case LOFT -> { // Offene Fläche mit Badkubus und erhöhtem Bett
                float b = zw(2.5f, 2.9f), x = r - zw(2.5f, 2.9f);
                if (x < 1.45f || w < 7.6f) return false;
                zi(Art.BAD, x, 0, r, b); tuer(true, b, (x + r) / 2);
                zi(Art.FLUR, l, 0, x, b); offen(true, b, l, x);
                zi(v == Vorlage.ATELIER ? Art.ATELIER : Art.LOFT, l, b, r, d);
            }
            case HALBGESCHOSS -> { // Vorne Küche und Entree, zwei Stufen höher Stube und Bett
                float q = zw(3.4f, 4.2f), b = 2.6f, x = l + w * zw(0.5f, 0.6f);
                if (-l - c < 2.3f || d - q < 3.6f || r - c < 2 || r - x < 2.8f || x < 0.6f) return false;
                zi(Art.BAD, l, 0, -c, b); tuer(false, -c, mitte(0.2f, b));
                if (q - b > 0.9f) { zi(Art.NISCHE, l, b, -c, q); offen(false, -c, b, q); }
                else q = b;
                zi(v == Vorlage.ATELIER ? Art.ATELIER : art(Art.WOHNKUECHE, 0), -c, 0, r, q);
                zi(art(Art.WOHNEN, 0) == Art.ATELIER ? Art.WOHNEN : art(Art.WOHNEN, 0), l, q, x, d).hoch = 0.4f;
                zi(art(Art.SCHLAFEN, 0), x, q, r, d).hoch = 0.4f;
                offen(true, q, -c, Math.min(x, r)); tuer(false, x, mitte(q + 0.6f, d)).hoehe = Math.min(2.6f, h - 0.05f);
            }
            case KORRIDOR -> { // Hausgang mit mehreren Wohnungstüren
                float g = 2.5f, b = g + 2.5f;
                boolean hotel = v == Vorlage.HOTELZIMMER || v == Vorlage.SUITE;
                float soll = v == Vorlage.SUITE ? 7 : hotel ? 4.8f : 6.2f;
                int n = Math.max(2, Math.min(4, Math.round(w / soll)));
                float breit = w / n;
                if (breit < 4.4f || d - b < 3) return false;
                zi(Art.KORRIDOR, l, 0, r, g);
                int zu = n > 2 ? z.nextInt(n) : -1;
                for (int i = 0; i < n; i++) {
                    float x0 = l + i * breit, x1 = x0 + breit; boolean links = i % 2 == 0;
                    float t = links ? x1 - 1.25f : x0 + 1.25f, bx = links ? x1 - 2.4f : x0 + 2.4f;
                    Durchgang p2 = tuer(true, g, t);
                    wohnung = i + 1;
                    if (i == zu) { p2.zu = true; Zimmer leer = zi(Art.ABSTELL, x0, g, x1, d); leer.wohnung = -1; }
                    else {
                        zi(Art.BAD, links ? x0 : bx, g, links ? bx : x1, b); tuer(false, bx, mitte(g, b));
                        zi(Art.FLUR, links ? bx : x0, g, links ? x1 : bx, b); offen(true, b, links ? bx : x0, links ? x1 : bx);
                        float x = links ? x1 - 3.2f : x0 + 3.2f; // Wohnseite beim Eingang, dahinter ein eigenes Schlafzimmer
                        if (!hotel && breit > 6.1f && d - b > 3.4f && z.nextInt(3) > 0) {
                            if (!links) { zi(Art.WOHNKUECHE, x0, b, x, d); zi(Art.SCHLAFEN, x, b, x1, d); }
                            else { zi(Art.WOHNKUECHE, x, b, x1, d); zi(Art.SCHLAFEN, x0, b, x, d); }
                            tuer(false, x, mitte(b, d));
                        } else zi(hotel ? v == Vorlage.SUITE ? Art.SUITE : Art.HOTEL : Art.STUDIO, x0, b, x1, d);
                    }
                }
                wohnung = 0;
            }
            case HAUSGANG -> { // Erdgeschoss eines Mehrfamilienhauses: Gang zur Treppe, links und rechts je eine Wohnung
                if (-l - c < 4.5f || r - c < 4.5f || d < 8) return false;
                zi(Art.KORRIDOR, -c, 0, c, d);
                for (int s = -1; s <= 1; s += 2) {
                    wohnung = s < 0 ? 1 : 2;
                    float innen = s * c, aussen = s < 0 ? l : r, q = d * zw(0.44f, 0.52f), b = q + zw(2.4f, 2.6f), m = innen + s * zw(2.35f, 2.55f);
                    float a0 = Math.min(innen, aussen), a1 = Math.max(innen, aussen);
                    if (d - b < 0.9f) return false;
                    zi(Art.WOHNKUECHE, a0, 0, a1, q); tuer(false, innen, mitte(0.8f, q));
                    zi(Art.BAD, Math.min(innen, m), q, Math.max(innen, m), b); tuer(true, q, (innen + m) / 2);
                    zi(Art.SCHLAFEN, Math.min(aussen, m), q, Math.max(aussen, m), d); tuer(true, q, mitte(Math.min(aussen, m), Math.max(aussen, m)));
                    zi(Art.NISCHE, Math.min(innen, m), b, Math.max(innen, m), d); offen(false, m, b, d);
                }
                wohnung = 0;
            }
        }
        return true;
    }

    /** Sind alle Zimmer gross genug, stört nichts vor den Türen des Hauses? hinten = Tür zum Treppenhaus oder NaN. */
    boolean brauchbar(float hinten) {
        boolean ein = false, aus = Float.isNaN(hinten);
        for (Zimmer q : zimmer) {
            float a = q.a1 - q.a0, t = q.v1 - q.v0;
            if (a < (q.art == Art.NISCHE ? 1.2f : 1.9f) || t < (q.art == Art.NISCHE ? 0.8f : 1.9f)) return false;
            if (q.v0 == 0 && q.a0 < -1.15f && q.a1 > 1.15f && q.v1 > 2.2f && q.art != Art.BAD) ein = true;
            if (!Float.isNaN(hinten) && q.v1 == d && q.a0 < hinten - 0.85f && q.a1 > hinten + 0.85f && q.art != Art.BAD && q.wohnung == 0) aus = true;
        }
        for (Durchgang t : tueren) { // jede Öffnung muss auf beiden Seiten ganz in einem Zimmer liegen
            int n = 0;
            for (Zimmer q : zimmer) {
                float lo = t.quer ? q.a0 : q.v0, hi = t.quer ? q.a1 : q.v1, s0 = t.quer ? q.v0 : q.a0, s1 = t.quer ? q.v1 : q.a1;
                if (t.m - t.halb > lo - 0.02f && t.m + t.halb < hi + 0.02f && (Math.abs(s0 - t.c) < WAND || Math.abs(s1 - t.c) < WAND)) n++;
            }
            if (n < 2) return false;
        }
        return ein && aus;
    }

    /** Spiegelt den ganzen Plan an der Eingangsachse. */
    void spiegeln() {
        for (Zimmer q : zimmer) { float a = q.a0; q.a0 = -q.a1; q.a1 = -a; }
        for (Durchgang t : tueren) if (t.quer) t.m = -t.m; else t.c = -t.c;
    }
}
