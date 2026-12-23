package ch.blockcity.innen;

import ch.blockcity.city.CityMap;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import java.util.Random;

/**
 * Begehbares Treppenhaus hinter den Räumen eines Hauses. Es läuft vom Erdgeschoss bis in den obersten Stock und gehört
 * dem ganzen Haus. Geladen ist trotzdem immer nur ein Stockwerk: Auf dem Zwischenpodest sehe ich keine offene Tür,
 * dort tausche ich den Raum aus.
 *
 * Ich rechne mit e (vom Podest vor der Tür zum Zwischenpodest) und v (von der Wohnungswand nach hinten). Die Tür liegt
 * bei e = 0, v = 0. Hinauf geht es zuerst auf der hinteren Bahn, nach der Wende auf der vorderen.
 */
public final class Treppenhaus {
    /** Podest vor der Tür, Treppenlauf und Zwischenpodest entlang e. */
    static final float E0 = -1.05f, F0 = 1.05f, F1 = 3.95f, E1 = 5.4f, TIEF = 3f, MITTE = 1.5f, HALB = Stockwerke.HOCH / 2;
    /** Höchstens so viele Obergeschosse, höhere Häuser haben nur den Lift. */
    static final int HOECHSTENS = 6;
    static final int STUFEN = 9;
    /** Halbe Breite und Höhe der Türen zum Treppenhaus. */
    static final float TB = 0.65f, TH = 2.3f;

    public final Tuer erd;
    /** Koordinaten: u läuft der Wand entlang, v ins Treppenhaus hinein. */
    public final Tuer a;
    /** Oberster Stock. */
    public final int n;
    /** Laufrichtung: e = sinn * u. */
    final int sinn;
    /** Tiefe der Räume davor. */
    final float raumTiefe;
    final float decke, haus;
    final boolean lift, privat;
    final Array<Raum.Kasten> kaesten = new Array<>();
    /** Treppenläufe: Sie halten Schüsse und Kamera auf, Figuren stehen darauf. Je 6 Werte in Weltkoordinaten. */
    final FloatArray laeufe = new FloatArray();
    /** Geländer: Sie halten nur Figuren auf. */
    public final FloatArray gelaender = new FloatArray();
    /** Türöffnung im geladenen Stock, 0..1. */
    public float offen;
    /** Hier steht die Tür offen, alle anderen Türen sind zu. */
    public int stock;
    int blatt = 0x7a5030, rahmen = 0x4a3524;

    /** Treppenhaus eines Hauses oder null, wenn es keines braucht oder keines hineinpasst. */
    public static Treppenhaus fuer(Tuer erd) {
        if (erd.treppeGesucht) return erd.treppe;
        erd.treppeGesucht = true;
        int n = Stockwerke.anzahl(erd);
        float tief = erd.nx != 0 ? erd.x1 - erd.x0 : erd.z1 - erd.z0, breit = erd.nx != 0 ? erd.z1 - erd.z0 : erd.x1 - erd.x0;
        if (n < 1 || n > HOECHSTENS || Stockwerke.stufen(erd.haus).length > 1 || tief < 14f || breit < 12f) return null;
        return erd.treppe = new Treppenhaus(erd, n, tief);
    }

    private Treppenhaus(Tuer erd, int n, float tief) {
        this.erd = erd; this.n = n;
        Random z = new Random(erd.nr * 5381L + 7);
        z.nextInt();
        lift = Stockwerke.lift(erd);
        privat = n == 1 && erd.vorlage.privat();
        float wunsch = erd.vorlage.privat() ? 8.6f + z.nextFloat() * 2.6f : Math.max(9.4f, erd.vorlage.tiefe);
        raumTiefe = Math.min(wunsch, tief - TIEF - 3 * Tuer.WAND);
        haus = erd.haus.height;
        decke = Math.min(n * Stockwerke.HOCH + 2.85f, haus - 0.12f);
        float mitte = (erd.u(erd.x0, erd.z0) + erd.u(erd.x1, erd.z1)) / 2, halb = (E0 + E1) / 2;
        int s = z.nextBoolean() ? 1 : -1;
        if (Math.abs(mitte) > 1f) s = mitte > 0 ? 1 : -1; // die Tür liegt auf der Seite des Hauseingangs
        sinn = s;
        float u = mitte - s * halb;
        if (erd.vorlage.privat() && n > 1) { // Hausgang: Haustür und Treppe liegen in einer Flucht
            float lo = Math.min(erd.u(erd.x0, erd.z0), erd.u(erd.x1, erd.z1)) + Tuer.WAND, hi = Math.max(erd.u(erd.x0, erd.z0), erd.u(erd.x1, erd.z1)) - Tuer.WAND;
            if (s * E0 > lo && s * E0 < hi && s * E1 > lo && s * E1 < hi) u = 0;
        }
        a = new Tuer();
        a.nr = erd.nr; a.haus = erd.haus;
        a.nx = erd.nx; a.nz = erd.nz; a.tx = erd.tx; a.tz = erd.tz;
        a.x = erd.weltX(u, raumTiefe); a.z = erd.weltZ(u, raumTiefe);
        a.x0 = erd.x0; a.z0 = erd.z0; a.x1 = erd.x1; a.z1 = erd.z1;
        a.breite = 2 * TB; a.hoehe = TH;
        bauen(z);
        koerper();
    }

    // ---------- Lage ----------
    float e(float x, float z) { return sinn * a.u(x, z); }
    /** Steht dieser Punkt im Treppenhaus? Die Mitte der Türschwelle ist die Grenze zum Raum. */
    public boolean drin(float x, float y, float z) {
        float v = a.v(x, z);
        if (v < -Tuer.WAND / 2 || v > TIEF + 0.1f || y > decke + 0.2f || y < -0.8f) return false;
        float e = e(x, z);
        return e > E0 - 0.1f && e < E1 + 0.1f;
    }
    public boolean drin(Vector3 p) { return drin(p.x, p.y, p.z); }

    /** Bodenhöhe unter einem Körper auf Höhe y. Von allen Läufen übereinander zählt der oberste, den er noch betreten kann. */
    public float boden(float x, float z, float y) {
        float e = e(x, z), v = a.v(x, z), f = MathUtils.clamp((e - F0) / (F1 - F0), 0, 1), best = 0, hoch = Stockwerke.HOCH;
        for (int k = 0; k <= n; k++) {
            float b;
            if (e <= F0) b = k * hoch;
            else if (k == n) break;
            else if (e >= F1) b = k * hoch + HALB;
            else b = v >= MITTE ? k * hoch + f * HALB : k * hoch + hoch - f * HALB;
            if (b <= y + 0.75f) best = b;
        }
        return best;
    }

    /** In welchem Stock sollte der Raum geladen sein? Gewechselt wird erst nach dem Zwischenpodest. */
    public int stockBei(float y, int jetzt) {
        while (jetzt < n && y > jetzt * Stockwerke.HOCH + HALB + 0.2f) jetzt++;
        while (jetzt > 0 && y < jetzt * Stockwerke.HOCH - HALB - 0.2f) jetzt--;
        return jetzt;
    }

    private void punkt(float e, float v, Vector3 out) { out.set(a.weltX(sinn * e, v), 0, a.weltZ(sinn * e, v)); }
    /** Platz auf dem Podest eines Stockwerks. */
    public void podest(float e, float v, int stock, Vector3 out) { punkt(e, v, out); out.y = stock * Stockwerke.HOCH; }

    /**
     * Nächster Wegpunkt einer Figur im Treppenhaus. zielHoehe ist die Bodenhöhe des Ziels. tuer = das Ziel liegt hinter
     * der Tür dieses Stockwerks, sonst steht es bei (zx, zz) auf der Treppe.
     */
    void schritt(Vector3 von, float zielHoehe, boolean tuer, float zx, float zz, Vector3 out) {
        float e = e(von.x, von.z), v = a.v(von.x, von.z), hinten = 2.25f, vorne = 0.75f, unten = 0.2f, wende = 4.65f;
        float diff = zielHoehe - von.y;
        if (e <= F0 + 0.1f) { // Podest vor einer Tür
            if (Math.abs(diff) < 0.5f) {
                if (!tuer) { out.set(zx, 0, zz); return; }
                if (Math.abs(e) > 0.3f && v > -0.1f) punkt(0, Math.max(0.6f, Math.min(v, 1.2f)), out); else punkt(0, -1.1f, out);
            } else if (diff > 0) { if (v < hinten - 0.5f) punkt(unten, hinten, out); else punkt(wende, hinten, out); }
            else if (v > vorne + 0.5f) punkt(unten, vorne, out);
            else punkt(wende, vorne, out);
            return;
        }
        if (!tuer && Math.abs(diff) < 0.5f && (e >= F1 - 0.1f || (v >= MITTE) == (a.v(zx, zz) >= MITTE))) { out.set(zx, 0, zz); return; }
        if (e >= F1 - 0.1f) { // Zwischenpodest
            if (diff > 0) { if (v > vorne + 0.5f) punkt(wende, vorne, out); else punkt(unten, vorne, out); }
            else if (v < hinten - 0.5f) punkt(wende, hinten, out);
            else punkt(unten, hinten, out);
            return;
        }
        boolean aufwaerts = diff > 0;
        if (v >= MITTE) punkt(aufwaerts ? wende : unten, hinten, out); else punkt(aufwaerts ? unten : wende, vorne, out);
    }

    // ---------- Feste Körper ----------
    private void welt(FloatArray k, float e0, float y0, float v0, float e1, float y1, float v1) {
        if (e1 - e0 < 0.01f || v1 - v0 < 0.01f || y1 - y0 < 0.01f) return;
        float xa = a.weltX(sinn * e0, v0), xb = a.weltX(sinn * e1, v1), za = a.weltZ(sinn * e0, v0), zb = a.weltZ(sinn * e1, v1);
        k.add(Math.min(xa, xb)); k.add(y0); k.add(Math.min(za, zb)); k.add(Math.max(xa, xb)); k.add(y1); k.add(Math.max(za, zb));
    }

    private void koerper() {
        float lauf = (F1 - F0) / 4, hoch = Stockwerke.HOCH;
        for (int k = 0; k <= n; k++) {
            if (k > 0) welt(laeufe, E0, k * hoch - 0.25f, 0, F0, k * hoch, TIEF);
            if (k == n) break;
            welt(laeufe, F1, k * hoch + HALB - 0.25f, 0, E1, k * hoch + HALB, TIEF);
            for (int i = 0; i < 4; i++) {
                float h = (i + 0.5f) * HALB / 4;
                welt(laeufe, F0 + i * lauf, k * hoch + h - 0.35f, MITTE, F0 + (i + 1) * lauf, k * hoch + h, TIEF);
                welt(laeufe, F1 - (i + 1) * lauf, k * hoch + HALB + h - 0.35f, 0, F1 - i * lauf, k * hoch + HALB + h, MITTE);
            }
        }
        welt(gelaender, F0, 0, MITTE - 0.05f, F1, haus, MITTE + 0.05f);
        welt(gelaender, F0, 0, 0, F1, 1.4f, MITTE);                                // Verschlag unter dem ersten Lauf
        welt(gelaender, F0 - 0.08f, n * hoch, MITTE, F0 + 0.02f, n * hoch + 2.4f, TIEF); // oben führt nichts weiter
    }

    /** Alles, was im Haus neben, hinter und über dem Treppenhaus liegt, ist massiv. Offen ist nur die Tür im Stock s. */
    void huelle(FloatArray k, int s) {
        float ua = a.u(a.x0, a.z0), ub = a.u(a.x1, a.z1), hinten = Math.max(a.v(a.x0, a.z0), a.v(a.x1, a.z1));
        float e0 = Math.min(sinn * ua, sinn * ub), e1 = Math.max(sinn * ua, sinn * ub), w = Tuer.WAND, y = s * Stockwerke.HOCH;
        welt(k, e0, 0, 0, E0, haus, hinten); welt(k, E1, 0, 0, e1, haus, hinten);
        welt(k, E0, 0, TIEF, E1, haus, hinten); welt(k, E0, decke, 0, E1, haus, TIEF);
        welt(k, e0, 0, -w, -TB, haus, 0); welt(k, TB, 0, -w, e1, haus, 0);
        welt(k, -TB, 0, -w, TB, y, 0); welt(k, -TB, y + TH, -w, TB, haus, 0);
    }

    /** Strahl gegen die Läufe und gegen die Tür, solange sie zu ist. */
    float strahl(float ox, float oy, float oz, float dx, float dy, float dz, float best) {
        float[] k = laeufe.items;
        for (int i = 0; i < laeufe.size; i += 6) best = Raum.quader(ox, oy, oz, dx, dy, dz, k[i], k[i + 1], k[i + 2], k[i + 3], k[i + 4], k[i + 5], best);
        if (offen < 0.5f) {
            float y = stock * Stockwerke.HOCH, xa = a.weltX(-TB, -0.25f), xb = a.weltX(TB, -0.1f), za = a.weltZ(-TB, -0.25f), zb = a.weltZ(TB, -0.1f);
            best = Raum.quader(ox, oy, oz, dx, dy, dz, Math.min(xa, xb), y, Math.min(za, zb), Math.max(xa, xb), y + TH, Math.max(za, zb), best);
        }
        return best;
    }

    // ---------- Aussehen ----------
    private void q(float e0, float y0, float v0, float e1, float y1, float v1, int f) { q(e0, y0, v0, e1, y1, v1, f, false); }
    private void q(float e0, float y0, float v0, float e1, float y1, float v1, int f, boolean licht) {
        kaesten.add(new Raum.Kasten(sinn * e0, y0, v0, sinn * e1, y1, v1, f, licht));
    }

    private void bauen(Random z) {
        // Wand, Sockel, Stufe, Kante, Handlauf, Stab, Boden
        int[][] farben = privat ? new int[][]{
                {0xf0ece2, 0xf0ece2, 0xb88850, 0xd0a068, 0x8a5a30, 0xf4f4f0, 0xb88850}, {0xd8dccc, 0xf0ece2, 0x7a4c2c, 0x8a5a36, 0x5a3420, 0x5a3420, 0x7a4c2c},
                {0xe8d8c0, 0xb08050, 0xa06a38, 0xb87c48, 0x6a4020, 0x6a4020, 0xa06a38}, {0xdce4ea, 0xffffff, 0xd8c8b0, 0x5a6a78, 0x2a2c30, 0x2a2c30, 0xc8b498}}
                : new int[][]{
                {0xe8e2d0, 0x7a9a80, 0x9a9890, 0x6a6862, 0x5a3420, 0x38403c, 0xa8a69c}, {0xf0ece4, 0xb8a070, 0xb8b0a4, 0x8a8278, 0x7a4a28, 0x2c2c30, 0xc0b8a8},
                {0xe0e4e8, 0x6a88a8, 0x8a9098, 0x5a6068, 0xc8ccd0, 0x9aa2aa, 0x98a0a8}, {0xe8d4c0, 0xa04a38, 0x9a6a4a, 0x6a4028, 0x4a2c18, 0x1c1c1e, 0xa87858},
                {0xf0e8c8, 0xd08838, 0x8a7a68, 0x5a4c40, 0x8a4a20, 0x503828, 0x9a8a74}, {0xd8d4d0, 0x5a5a60, 0x6a6c70, 0xe0b030, 0xe0b030, 0x3a3c40, 0x74767a}};
        int[] f = farben[z.nextInt(farben.length)];
        int wand = f[0], sockel = f[1], stufe = f[2], kante = f[3], lauf = f[4], stab = f[5], boden = f[6];
        float hoch = Stockwerke.HOCH, d = 0.05f, oben = haus - 0.1f;
        blatt = new int[]{0x7a5030, 0x5a3a28, 0xe8e4da, 0x4a6a5a, 0x6a3028}[z.nextInt(5)]; rahmen = privat ? 0xf0ece2 : new int[]{0x4a3524, 0xe8e4da, 0x59636c}[z.nextInt(3)];
        // Schale. Die Vorderwand hat in jedem Stock eine Türöffnung
        q(E0 - d, 0, 0, E0, oben, TIEF, wand); q(E1, 0, 0, E1 + d, oben, TIEF, Einrichter.heller(wand, 0.95f)); q(E0 - d, 0, TIEF, E1 + d, oben, TIEF + d, wand);
        q(E0 - d, 0, -d, -TB, oben, 0, wand); q(TB, 0, -d, E1 + d, oben, 0, wand);
        q(E0, decke, 0, E1, decke + 0.05f, TIEF, 0xf0eee8);
        for (int k = 0; k <= n; k++) {
            float y = k * hoch;
            q(-TB, k == n ? y + TH : y + TH, -d, TB, k == n ? oben : y + hoch, 0, wand);
            q(-TB - 0.1f, y, -0.02f, -TB, y + TH + 0.1f, 0.05f, rahmen); q(TB, y, -0.02f, TB + 0.1f, y + TH + 0.1f, 0.05f, rahmen); q(-TB - 0.1f, y + TH, -0.02f, TB + 0.1f, y + TH + 0.1f, 0.05f, rahmen);
            q(-TB, y - 0.1f, -Tuer.WAND, TB, y + 0.07f, 0, rahmen); // Schwelle
            for (int s = -1; s <= 1; s += 2) q(s * TB, y, -Tuer.WAND, s * (TB + 0.04f), y + TH, 0, rahmen);
            q(-TB, y + TH, -Tuer.WAND, TB, y + TH + 0.04f, 0, rahmen);
            q(E0, y - (k == 0 ? 0.1f : 0.25f), 0, F0, y + 0.07f, TIEF, boden);
            if (!privat) { q(E0, y + 0.07f, TIEF / 2 - 0.9f, F0 - 0.15f, y + 0.074f, TIEF / 2 + 0.9f, Einrichter.heller(boden, 1.1f)); }
            // Ölsockel am Podest
            float s0 = y + 0.07f, s1 = y + (privat ? 0.2f : 1.25f);
            q(E0, s0, 0, E0 + 0.015f, s1, TIEF, sockel); q(E0, s0, TIEF - 0.015f, F0, s1, TIEF, sockel); q(E0, s0, 0, -TB - 0.1f, s1, 0.015f, sockel); q(TB + 0.1f, s0, 0, F0, s1, 0.015f, sockel);
            podestDeko(k, y, z);
            q(-0.3f, Math.min(decke, y + hoch - 0.25f) - 0.09f, 1.2f, 0.3f, Math.min(decke, y + hoch - 0.25f) - 0.02f, 1.8f, 0xfff4dc, true);
            if (k == n) break;
            float m = y + HALB;
            q(F1, m - 0.25f, 0, E1, m + 0.07f, TIEF, boden);
            q(E1 - 0.015f, m + 0.07f, 0, E1, m + (privat ? 0.2f : 1.25f), TIEF, sockel); q(F1, m + 0.07f, TIEF - 0.015f, E1, m + (privat ? 0.2f : 1.25f), TIEF, sockel); q(F1, m + 0.07f, 0, E1, m + (privat ? 0.2f : 1.25f), 0.015f, sockel);
            wendeDeko(k, m, z);
            float l = (F1 - F0) / STUFEN, r = HALB / STUFEN;
            for (int i = 0; i < STUFEN; i++) {
                float h = (i + 0.6f) * r + 0.07f, ea = F0 + i * l, eb = F1 - i * l;
                int ton = i % 2 == 0 ? stufe : Einrichter.heller(stufe, 0.94f);
                q(ea, y + h - r - 0.14f, MITTE, ea + l, y + h, TIEF, ton); q(eb - l, m + h - r - 0.14f, 0, eb, m + h, MITTE, ton);
                q(ea - 0.02f, y + h - 0.035f, MITTE, ea + 0.05f, y + h + 0.004f, TIEF, kante); q(eb - 0.05f, m + h - 0.035f, 0, eb + 0.02f, m + h + 0.004f, MITTE, kante);
                q(ea, y + h, TIEF - 0.015f, ea + l, y + h + (privat ? 0.13f : 1.18f), TIEF, sockel); q(eb - l, m + h, 0, eb, m + h + (privat ? 0.13f : 1.18f), 0.015f, sockel);
                // Geländer: Stäbe und Handlauf in Stücken
                q(ea + 0.14f, y + h, MITTE + 0.02f, ea + 0.18f, y + h + 0.95f, MITTE + 0.06f, stab); q(eb - 0.18f, m + h, MITTE - 0.06f, eb - 0.14f, m + h + 0.95f, MITTE - 0.02f, stab);
                q(ea, y + h + 0.88f, MITTE, ea + l, y + h + 0.99f + r * 0.5f, MITTE + 0.08f, lauf); q(eb - l, m + h + 0.88f, MITTE - 0.08f, eb, m + h + 0.99f + r * 0.5f, MITTE, lauf);
                if (k == 0) q(eb - l, 0, MITTE - 0.1f, eb, m + h - r - 0.1f, MITTE, Einrichter.heller(wand, 0.9f)); // Verschlag unter dem Lauf
            }
            q(F0 - 0.06f, y, MITTE - 0.05f, F0 + 0.04f, y + 1.15f, MITTE + 0.05f, lauf); q(F1 - 0.04f, m - 0.2f, MITTE - 0.05f, F1 + 0.06f, m + 1.15f, MITTE + 0.05f, lauf);
        }
        // Verschlag unter dem ersten Lauf mit kleiner Tür
        q(F0, 0, 0, F0 + 0.06f, hoch - 0.2f, MITTE, Einrichter.heller(wand, 0.94f)); q(F0 - 0.03f, 0.07f, 0.35f, F0, 1.75f, 1.15f, Einrichter.heller(blatt, 0.9f)); q(F0 - 0.06f, 0.9f, 1f, F0 - 0.03f, 1f, 1.08f, 0xd8b050);
        // Oben endet die Treppe an einem Geländer
        float y = n * hoch;
        q(F0 - 0.06f, y + 0.95f, MITTE, F0 + 0.02f, y + 1.06f, TIEF, lauf); q(F0 - 0.04f, y + 0.12f, MITTE, F0, y + 0.18f, TIEF, stab);
        for (float v = MITTE + 0.1f; v < TIEF; v += 0.16f) q(F0 - 0.04f, y + 0.07f, v, F0, y + 0.95f, v + 0.035f, stab);
    }

    private static final int[][] ZIFFER = {{7, 5, 5, 5, 7}, {2, 6, 2, 2, 7}, {7, 1, 7, 4, 7}, {7, 1, 7, 1, 7}, {5, 5, 7, 1, 1}, {7, 4, 7, 1, 7}, {7, 4, 7, 5, 7}};
    private void podestDeko(int k, float y, Random z) {
        int[] bunt = Einrichter.WAREN;
        if (lift) { // Lifttür an der Stirnwand
            q(E0, y, 0.7f, E0 + 0.06f, y + 2.45f, 2.3f, 0x59636c); q(E0 + 0.06f, y + 0.05f, 0.82f, E0 + 0.09f, y + 2.15f, 1.48f, 0xa4adb5); q(E0 + 0.06f, y + 0.05f, 1.52f, E0 + 0.09f, y + 2.15f, 2.18f, 0xa4adb5);
            q(E0 + 0.06f, y + 2.2f, 1.2f, E0 + 0.1f, y + 2.4f, 1.8f, 0x15181c); q(E0 + 0.1f, y + 2.25f, 1.42f, E0 + 0.11f, y + 2.35f, 1.58f, 0xff8030, true); q(E0, y + 1.02f, 2.42f, E0 + 0.05f, y + 1.3f, 2.56f, 0x59636c); q(E0 + 0.05f, y + 1.12f, 2.46f, E0 + 0.06f, y + 1.2f, 2.52f, 0xffb040, true);
        }
        if (privat) {
            if (!lift) { q(E0, y + 1.3f, 1f, E0 + 0.03f, y + 2f, 2f, 0x5a4030); q(E0 + 0.03f, y + 1.37f, 1.07f, E0 + 0.04f, y + 1.93f, 1.93f, bunt[z.nextInt(8)]); q(E0 + 0.04f, y + 1.37f, 1.3f, E0 + 0.045f, y + 1.6f, 1.7f, bunt[z.nextInt(8)]); }
            q(-0.6f, y + 0.074f, 0.35f, 0.75f, y + 0.085f, 1.3f, Einrichter.heller(bunt[z.nextInt(8)], 0.7f));
            return;
        }
        // Stockwerkszahl gross an der Rückwand
        int[] m = ZIFFER[Math.min(k, 6)]; int ton = new int[]{0x2c3a48, 0xb03828, 0x2f6a58}[(int) (raumTiefe * 10) % 3];
        for (int i = 0; i < 5; i++) for (int j = 0; j < 3; j++) if ((m[i] & 4 >> j) != 0) q(sinn * (0.16f - j * 0.16f) - 0.08f, y + 2.05f - i * 0.16f, TIEF - 0.02f, sinn * (0.16f - j * 0.16f) + 0.08f, y + 2.21f - i * 0.16f, TIEF - 0.005f, ton);
        // Fussmatte, Klingel und Krimskrams vor der Wohnungstür
        q(-0.45f, y + 0.07f, 0.12f, 0.45f, y + 0.095f, 0.62f, new int[]{0x7a5a38, 0x5a3030, 0x38503a, 0x3a3c44}[z.nextInt(4)]);
        q(-TB - 0.28f, y + 1.15f, 0, -TB - 0.18f, y + 1.35f, 0.03f, 0xd8d8d4); q(-TB - 0.25f, y + 1.23f, 0.03f, -TB - 0.21f, y + 1.27f, 0.045f, 0xd8b050);
        if (k == 0) { // Briefkästen, Anschlagbrett
            float v0 = lift ? 0.05f : 0.6f;
            if (!lift) for (int i = 0; i < 6; i++) { float v = v0 + (i % 3) * 0.42f, yy = 1f + i / 3 * 0.34f; q(E0, yy, v, E0 + 0.28f, yy + 0.31f, v + 0.39f, 0xb8bec4); q(E0 + 0.28f, yy + 0.2f, v + 0.05f, E0 + 0.285f, yy + 0.23f, v + 0.34f, 0x202428); q(E0 + 0.28f, yy + 0.06f, v + 0.1f, E0 + 0.285f, yy + 0.12f, v + 0.29f, 0xf4f4f0); }
            return;
        }
        int was = z.nextInt(5);
        if (was == 0) { for (int i = 0; i < 2; i++) { q(0.72f + i * 0.13f, y + 0.07f, 0.06f, 0.82f + i * 0.13f, y + 0.16f, 0.34f, bunt[z.nextInt(8)]); } }
        else if (was == 1) { q(0.74f, y + 0.07f, 0.05f, 1f, y + 0.36f, 0.31f, 0xb06040); q(0.7f, y + 0.36f, 0.02f, 1.02f, y + 0.8f, 0.36f, 0x3f8a48); }
        else if (was == 2) { q(0.72f, y + 0.07f, 0.04f, 0.98f, y + 0.62f, 0.3f, 0x3a3c44); q(0.84f, y + 0.5f, 0.12f, 0.88f, y + 1.05f, 0.16f, 0xa02838); }
        else if (was == 3) { q(0.72f, y + 0.07f, 0.04f, 1f, y + 0.36f, 0.4f, 0xc09058); q(0.72f, y + 0.36f, 0.2f, 1f, y + 0.365f, 0.26f, 0xe8d8a8); }
    }

    /** Am Zwischenpodest: Fenster aus Glasbausteinen, dazu ein Bild oder eine Pflanze. */
    private void wendeDeko(int k, float y, Random z) {
        float v0 = 0.75f, v1 = 2.25f;
        q(E1 - 0.05f, y + 1f, v0 - 0.08f, E1, y + 2.35f, v1 + 0.08f, 0xd8d4cc);
        for (int i = 0; i < 5; i++) for (int j = 0; j < 4; j++) q(E1 - 0.06f, y + 1.08f + j * 0.31f, v0 + i * 0.3f + 0.01f, E1 - 0.05f, y + 1.36f + j * 0.31f, v0 + i * 0.3f + 0.28f, (i + j) % 2 == 0 ? 0xcfe6ee : 0xbcd8e4, true);
        int was = z.nextInt(3);
        if (was == 0) { q(E1 - 0.45f, y + 0.07f, TIEF - 0.45f, E1 - 0.1f, y + 0.42f, TIEF - 0.1f, 0xb06040); q(E1 - 0.52f, y + 0.42f, TIEF - 0.52f, E1 - 0.04f, y + 1f, TIEF - 0.04f, 0x3f8a48); }
        else if (was == 1) { q(F1 + 0.35f, y + 1.35f, TIEF - 0.03f, F1 + 1.05f, y + 1.95f, TIEF, 0x4a3828); q(F1 + 0.4f, y + 1.4f, TIEF - 0.04f, F1 + 1f, y + 1.9f, TIEF - 0.03f, Einrichter.WAREN[z.nextInt(8)]); }
        if (!privat && k == 0) { // Velo auf dem ersten Zwischenpodest
            q(E1 - 0.42f, y + 0.07f, 0.12f, E1 - 0.36f, y + 0.72f, 0.77f, 0x181a1c); q(E1 - 0.41f, y + 0.15f, 0.2f, E1 - 0.35f, y + 0.64f, 0.69f, 0xc8ccd0);
        }
    }
}
