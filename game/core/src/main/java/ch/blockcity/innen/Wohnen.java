package ch.blockcity.innen;

import ch.blockcity.innen.Grundriss.Art;
import ch.blockcity.innen.Grundriss.Durchgang;
import ch.blockcity.innen.Grundriss.Plan;
import ch.blockcity.innen.Grundriss.Zimmer;
import com.badlogic.gdx.math.MathUtils;
import java.util.ArrayList;
import java.util.Random;

/**
 * Baut Wohnungen mit richtigen Zimmern. Der {@link Grundriss} bestimmt Wände und Türen, der {@link Stil} Farben und Möbel.
 * Läden, Büros und alle anderen Räume gebe ich an die alten Einrichtungen weiter.
 */
final class Wohnen extends Moebel {
    /** Öffnungen des aktuellen Zimmers: Seite, von, bis, y0, y1, Sorte (0 Tür, 1 Fenster, 2 offen). */
    private final ArrayList<float[]> loecher = new ArrayList<>();
    private Grundriss plan;
    private Zimmer zi;
    private int wandfarbe;

    Wohnen(Raum r) { super(r); }

    static boolean wohnung(Vorlage v) {
        return switch (v) { case WOHNUNG, LOFT, WG, FAMILIE, ATELIER, SCHLAFZIMMER, SUITE, PENTHOUSE, VILLA, HOTELZIMMER -> true; default -> false; };
    }
    private static Random wuerfel(Tuer t) { Random z = new Random(t.nr * 7919L + t.stock * 104651L + 17); z.nextInt(); return z; }
    private static float platz(Tuer t) { return (t.tx != 0 ? t.x1 - t.x0 : t.z1 - t.z0) - 2 * Tuer.WAND; }

    /** Hausgang mit mehreren Wohnungstüren? Das geht nur in breiten Häusern mit mehreren Stockwerken. */
    private static boolean gang(Tuer t) {
        if (platz(t) < 13 || Stockwerke.anzahl(t) < 2 || t.vorlage == Vorlage.PENTHOUSE || t.vorlage == Vorlage.SCHLAFZIMMER) return false;
        if (t.vorlage == Vorlage.HOTELZIMMER || t.vorlage == Vorlage.SUITE) return true;
        return wuerfel(t).nextFloat() < (t.stock == 0 ? 0.55f : 0.25f);
    }
    /** Gewünschte Raumbreite. */
    static float breite(Tuer t) {
        if (!wohnung(t.vorlage)) return t.vorlage.breite;
        Random z = wuerfel(t);
        z.nextFloat();
        float q = z.nextFloat();
        if (gang(t)) return Math.min(platz(t), 15 + q * 3);
        return switch (t.vorlage) { case PENTHOUSE, VILLA -> 13 + q * 2; case FAMILIE, WG -> 10 + q * 2.5f; case LOFT, ATELIER -> 8.4f + q * 3; case HOTELZIMMER -> 7.6f; default -> 8.6f + q * 3.2f; };
    }
    /** Gewünschte Raumtiefe, wenn kein Treppenhaus sie vorgibt. */
    static float tiefe(Tuer t) {
        if (!wohnung(t.vorlage)) return t.vorlage.tiefe;
        return Math.max(t.vorlage.tiefe, 8.6f) + (gang(t) ? 1.5f : 0);
    }

    // ---------- Auswahl ----------
    private static final Stil[] JUNG = {Stil.STUDENT, Stil.POP, Stil.SIEBZIGER, Stil.GAMER, Stil.DSCHUNGEL, Stil.UMZUG}, REICH = {Stil.LUXUS, Stil.MODERN, Stil.INDUSTRIE, Stil.POP, Stil.ALTBAU},
            WEIT = {Stil.INDUSTRIE, Stil.MODERN, Stil.STUDENT, Stil.GAMER, Stil.LUXUS, Stil.SIEBZIGER, Stil.ALTBAU, Stil.SUEDEN, Stil.INDUSTRIE, Stil.UMZUG, Stil.DSCHUNGEL}, KINDER = {Stil.SUEDEN, Stil.CHALET, Stil.MODERN, Stil.ALTBAU, Stil.POP, Stil.SIEBZIGER, Stil.DSCHUNGEL, Stil.OMA, Stil.STUDENT};
    static Stil stil(Vorlage v, int nr, int stock, int wohnung) {
        int k = nr * 7 + stock * 5 + wohnung * 3;
        return switch (v) {
            case HOTELZIMMER -> Stil.HOTEL;
            case SUITE -> Stil.LUXUS;
            case WG -> JUNG[Math.floorMod(k, JUNG.length)];
            case PENTHOUSE, VILLA -> REICH[Math.floorMod(k, REICH.length)];
            case LOFT, ATELIER -> WEIT[Math.floorMod(k, WEIT.length)];
            case FAMILIE -> KINDER[Math.floorMod(k, KINDER.length)];
            default -> Stil.values()[Math.floorMod(k, Stil.ANZAHL)];
        };
    }
    private static final Plan[] ALLES = {Plan.MITTELFLUR, Plan.WOHNKUECHE_VORN, Plan.L_FORM, Plan.QUERFLUR, Plan.DURCHGANG, Plan.STUBE_HINTEN, Plan.EINZIMMER, Plan.DIELE, Plan.HALBGESCHOSS, Plan.LOFT},
            OFFEN = {Plan.LOFT, Plan.HALBGESCHOSS, Plan.EINZIMMER, Plan.L_FORM, Plan.WOHNKUECHE_VORN}, VIELE = {Plan.MITTELFLUR, Plan.DIELE, Plan.QUERFLUR, Plan.STUBE_HINTEN, Plan.DURCHGANG, Plan.WOHNKUECHE_VORN},
            GROSS = {Plan.L_FORM, Plan.HALBGESCHOSS, Plan.DURCHGANG, Plan.WOHNKUECHE_VORN, Plan.STUBE_HINTEN}, NACHT = {Plan.MITTELFLUR, Plan.DIELE, Plan.QUERFLUR, Plan.STUBE_HINTEN};
    private Plan[] plaene() { return switch (r.t.vorlage) { case LOFT, ATELIER -> OFFEN; case WG, FAMILIE -> VIELE; case PENTHOUSE, VILLA -> GROSS; case SCHLAFZIMMER -> NACHT; default -> ALLES; }; }

    private void grundriss() {
        Random wz = wuerfel(r.t);
        Plan[] liste = plaene();
        boolean gang = gang(r.t);
        int start = Math.floorMod(r.t.nr * 3 + r.t.stock * 7, liste.length);
        for (int i = gang ? -1 : 0; i < liste.length; i++) {
            Plan p = i < 0 ? r.t.stock == 0 ? Plan.HAUSGANG : Plan.KORRIDOR : liste[(start + i) % liste.length];
            for (int k = 0; k < 16; k++) {
                boolean sp = wz.nextBoolean();
                Grundriss g = new Grundriss(wz, r.t.vorlage, sp ? -r.u1 : r.u0, sp ? -r.u0 : r.u1, r.d, r.h);
                float hinten = r.t.stock == 0 && r.treppe != null ? sp ? -r.treppeU : r.treppeU : Float.NaN;
                if (!g.zeichnen(p) || !g.brauchbar(hinten)) continue;
                if (sp) g.spiegeln();
                plan = g;
                r.merken();
                mauern();
                if (r.allesErreichbar()) return;
                r.verwerfen();
            }
        }
        plan = new Grundriss(wz, r.t.vorlage, r.u0, r.u1, r.d, r.h);
        plan.plan = Plan.EINZIMMER;
        Zimmer q = new Zimmer();
        q.art = r.t.vorlage == Vorlage.ATELIER ? Art.ATELIER : r.t.vorlage == Vorlage.HOTELZIMMER ? Art.HOTEL : r.t.vorlage == Vorlage.SCHLAFZIMMER ? Art.SCHLAFEN : Art.STUDIO;
        q.a0 = r.u0; q.a1 = r.u1; q.v1 = r.d;
        plan.zimmer.add(q);
    }

    /** Öffnungen dieses Zimmers an einer Seite sammeln. */
    private void oeffnungen(Zimmer q) {
        loecher.clear();
        for (Durchgang t : plan.tueren) {
            if (t.zu) continue;
            float lo = t.quer ? q.a0 : q.v0, hi = t.quer ? q.a1 : q.v1, s0 = t.quer ? q.v0 : q.a0, s1 = t.quer ? q.v1 : q.a1;
            float von = Math.max(lo, t.m - t.halb), bis = Math.min(hi, t.m + t.halb);
            if (bis - von < 0.1f) continue;
            int seite = Math.abs(s0 - t.c) < Grundriss.WAND ? t.quer ? 1 : 2 : Math.abs(s1 - t.c) < Grundriss.WAND ? t.quer ? 0 : 3 : -1;
            if (seite >= 0) loecher.add(new float[]{seite, von, bis, 0, t.hoehe, t.rahmen ? 0 : 2});
        }
    }
    private boolean aussen(Zimmer q, int seite) { return seite == 0 ? q.v1 >= r.d - 0.01f : seite == 1 ? q.v0 <= 0.01f : seite == 2 ? q.a0 <= r.u0 + 0.01f : q.a1 >= r.u1 - 0.01f; }

    /** Feste Zwischenwände. Jedes Zimmer stellt die halbe Wandstärke. */
    private void mauern() {
        float w = Grundriss.WAND / 2;
        for (Zimmer q : plan.zimmer) {
            if (q.wohnung < 0) continue;
            oeffnungen(q);
            for (int s = 0; s < 4; s++) {
                if (aussen(q, s)) continue;
                float von = (s < 2 ? q.a0 : q.v0) - w, ende = (s < 2 ? q.a1 : q.v1) + w;
                while (von < ende - 0.01f) {
                    float[] nah = null;
                    for (float[] l : loecher) if (l[0] == s && l[2] > von + 0.01f && (nah == null || l[1] < nah[1])) nah = l;
                    mauer(q, s, von, nah == null ? ende : nah[1], 0);
                    if (nah == null) break;
                    if (nah[4] < r.h - 0.1f) mauer(q, s, nah[1], nah[2], nah[4]);
                    von = nah[2];
                }
            }
        }
        for (Durchgang t : plan.tueren) if (!t.zu) {
            float b = Math.min(t.halb, 0.75f) - 0.08f, tief = t.rahmen ? 0.85f : 0.5f;
            if (t.quer) r.freihalten(t.m - b, t.c - tief, t.m + b, t.c + tief); else r.freihalten(t.c - tief, t.m - b, t.c + tief, t.m + b);
            for (int k = -1; k <= 1; k += 2) {
                float c0 = Math.min(t.c + k * 0.3f, t.c + k * 1.2f), c1 = Math.max(t.c + k * 0.3f, t.c + k * 1.2f);
                if (t.quer) r.schwelle(t.m - t.halb, c0, t.m + t.halb, c1); else r.schwelle(c0, t.m - t.halb, c1, t.m + t.halb);
            }
        }
    }
    private void mauer(Zimmer q, int s, float von, float bis, float y) {
        float w = Grundriss.WAND / 2, a0 = s < 2 ? von : s == 2 ? q.a0 - w : q.a1, a1 = s < 2 ? bis : s == 2 ? q.a0 : q.a1 + w, v0 = s >= 2 ? von : s == 0 ? q.v1 : q.v0 - w, v1 = s >= 2 ? bis : s == 0 ? q.v1 + w : q.v0;
        if (y > 0) r.sturz(a0, v0, a1, v1, y); else r.mauer(a0, v0, a1, v1);
    }

    // ---------- Hülle ----------
    private static int mischen(int a, int b, float t) {
        int x = 0;
        for (int k = 16; k >= 0; k -= 8) x |= MathUtils.clamp((int) ((a >> k & 255) * (1 - t) + (b >> k & 255) * t), 0, 255) << k;
        return x;
    }
    /** Rechteck auf der Wand, um Türen und Fenster herum ausgespart. dick zählt ins Zimmer, negativ in die Wand hinein. */
    private void flach(int s, float von, float bis, float y0, float y1, float dick, int f) { flach(s, von, bis, y0, y1, dick, f, false, 0); }
    private void flach(int s, float von, float bis, float y0, float y1, float dick, int f, boolean licht, int ab) {
        if (bis - von < 0.015f || y1 - y0 < 0.01f) return;
        for (int i = ab; i < loecher.size(); i++) {
            float[] l = loecher.get(i);
            float rand = dick > 0 && l[5] == 0 ? 0.1f : dick > 0 && l[5] == 1 ? 0.06f : 0, a = l[1] - rand, b = l[2] + rand, oben = l[4] + rand, unten = l[3] - (l[3] > 0 ? rand : 0);
            if (l[0] != s || a >= bis || b <= von || unten >= y1 || oben <= y0) continue;
            flach(s, von, Math.min(bis, a), y0, y1, dick, f, licht, i + 1); flach(s, Math.max(von, b), bis, y0, y1, dick, f, licht, i + 1);
            float m0 = Math.max(von, a), m1 = Math.min(bis, b);
            flach(s, m0, m1, y0, Math.min(y1, unten), dick, f, licht, i + 1); flach(s, m0, m1, Math.max(y0, oben), y1, dick, f, licht, i + 1);
            return;
        }
        float p = s == 0 ? zv1 : s == 1 ? zv0 : s == 2 ? zu0 : zu1, q = p + (s == 0 || s == 3 ? -dick : dick);
        Raum.Kasten k = s < 2 ? new Raum.Kasten(von, y0, p, bis, y1, q, f, licht) : new Raum.Kasten(p, y0, von, q, y1, bis, f, licht);
        if (dick > 0 && dick < 0.03f) k.seite = (byte) (s == 0 ? 4 : s == 1 ? 3 : s == 2 ? 5 : 6);
        if (dick < 0 && y0 < 0.1f && y1 > 2) k.unten = 0.84f;
        r.kaesten.add(k);
    }
    private void boden(float a0, float v0, float a1, float v1, float y, int f) {
        if (a1 - a0 < 0.01f || v1 - v0 < 0.01f) return;
        Raum.Kasten k = new Raum.Kasten(a0, y - 0.05f, v0, a1, y, v1, f, false); k.seite = 1; r.kaesten.add(k);
    }

    private void zimmerHuelle(Zimmer q) {
        Stil st = q.stil;
        boolean bad = q.art == Art.BAD, gang = q.art == Art.KORRIDOR;
        float h = r.h;
        // Fenster zuerst, damit alle Wandstücke sie kennen
        boolean oben = r.t.stock > 0, hell = r.t.haus.name == null || r.t.ort != null;
        if (!oben && hell && aussen(q, 1)) fenster(q, 1);
        if (oben && aussen(q, 0)) fenster(q, 0);
        if (aussen(q, 1) && q.a0 < -0.9f && q.a1 > 0.9f) loecher.add(new float[]{1, -r.t.breite / 2, r.t.breite / 2, 0, r.t.hoehe, 0});
        if (!oben && r.treppe != null && aussen(q, 0) && r.treppeU > q.a0 && r.treppeU < q.a1) loecher.add(new float[]{0, r.treppeU - Treppenhaus.TB, r.treppeU + Treppenhaus.TB, 0, Treppenhaus.TH, 0});
        wandfarbe = bad ? mischen(st.wand, 0xf4f6f4, 0.6f) : gang ? GANG[gangArt()][0] : q.art == Art.KIND ? wahl(0xb8d8e8, 0xf0d8e0, 0xf0e8b0, 0xc8e4c0) : q.art == Art.SCHLAFEN && st.kleid != Stil.Kleid.BACKSTEIN && st.kleid != Stil.Kleid.BALKEN ? mischen(st.wand, st.zweit, 0.22f) : q.art == Art.KUECHE ? mischen(st.wand, 0xffffff, 0.25f) : st.wand;
        for (int s = 0; s < 4; s++) {
            float von = s < 2 ? zu0 : zv0, bis = s < 2 ? zu1 : zv1, dick = !aussen(q, s) ? Grundriss.WAND / 2 : s == 1 ? Tuer.WAND - 0.02f : s == 0 ? Tuer.WAND - 0.02f : 0.1f;
            float ecke = aussen(q, s) ? 0 : Grundriss.WAND / 2;
            flach(s, von - ecke, bis + ecke, 0, h, -dick, wandfarbe);
            kleid(q, s, von, bis, h);
        }
        belag(q, bad ? Stil.Belag.PLAETTLI : gang ? GANGBODEN[gangArt()] : (q.art == Art.KUECHE || q.art == Art.WOHNKUECHE && q.wohnung > 0) && st.belag != Stil.Belag.BETON && st.belag != Stil.Belag.TERRAKOTTA ? Stil.Belag.SCHACHBRETT : q.art == Art.KIND ? Stil.Belag.LAMINAT : st.belag);
        Raum.Kasten d = new Raum.Kasten(zu0 - 0.08f, h, zv0 - 0.08f, zu1 + 0.08f, h + 0.05f, zv1 + 0.08f, bad || gang ? 0xf2f0ea : st.decke, false);
        d.seite = 2; r.kaesten.add(d);
        lampen(q);
        fensterSchmuck(q);
    }
    private void fenster(Zimmer q, int s) {
        float a = q.a0, b = q.a1;
        if (s == 1 && a < 0 && b > 0) { fensterReihe(q, s, a, -r.t.breite / 2 - 0.35f); fensterReihe(q, s, r.t.breite / 2 + 0.35f, b); } else fensterReihe(q, s, a, b);
    }
    private void fensterReihe(Zimmer q, int s, float a, float b) {
        float w = b - a;
        if (w < 1.3f) return;
        boolean klein = q.art == Art.BAD, weit = !klein && r.t.stock > 0 && (r.t.vorlage == Vorlage.PENTHOUSE || q.stil == Stil.INDUSTRIE || q.stil == Stil.LUXUS);
        int n = klein ? 1 : Math.max(1, (int) (w / (weit ? 2.9f : 2.5f)));
        float feld = w / n, halb = klein ? 0.35f : weit ? feld / 2 - 0.12f : Math.min(q.stil == Stil.CHALET || q.stil == Stil.OMA ? 0.55f : 0.8f, feld / 2 - 0.3f);
        for (int i = 0; i < n; i++) { float m = a + (i + 0.5f) * feld; loecher.add(new float[]{s, m - halb, m + halb, klein ? 1.5f : weit ? 0.35f + q.hoch : 0.95f + q.hoch * 0.6f, weit ? r.h - 0.35f : 2.3f, 1}); }
    }
    private void fensterSchmuck(Zimmer q) {
        Stil st = q.stil;
        for (int i = 0; i < loecher.size(); i++) {
            float[] l = loecher.get(i);
            int s = (int) l[0]; float m = (l[1] + l[2]) / 2, w = l[2] - l[1], y0 = l[3], y1 = l[4];
            dreh = s; pu = s < 2 ? m : s == 2 ? zu0 : zu1; pv = s == 0 ? zv1 : s == 1 ? zv0 : m;
            float alt = hoch; hoch = 0;
            if (l[5] == 0) { // Türrahmen
                int f = st == Stil.MODERN || st == Stil.POP || st == Stil.STUDENT ? WEISS : st.holz;
                q(-w / 2 - 0.05f, 0.1f, 0, 0.035f, 0, y1 + 0.1f, f); q(w / 2 + 0.05f, 0.1f, 0, 0.035f, 0, y1 + 0.1f, f); q(0, w, 0, 0.035f, y1, y1 + 0.1f, f);
            } else if (l[5] == 1) {
                boolean modern = st == Stil.INDUSTRIE || st == Stil.MODERN || st == Stil.GAMER; int f = modern ? 0x24262a : st == Stil.CHALET || st == Stil.OMA ? st.holz : st == Stil.SUEDEN ? 0x2f7aa0 : WEISS;
                q(-w / 2 - 0.03f, 0.06f, -0.2f, 0.03f, y0 - 0.06f, y1 + 0.06f, f); q(w / 2 + 0.03f, 0.06f, -0.2f, 0.03f, y0 - 0.06f, y1 + 0.06f, f); q(0, w, -0.2f, 0.03f, y1, y1 + 0.06f, f); q(0, w + 0.12f, -0.2f, 0.12f, y0 - 0.06f, y0, f);
                if (w > 0.9f) q(0, 0.05f, -0.22f, -0.16f, y0, y1, f);
                if (!modern || st == Stil.INDUSTRIE) q(0, w, -0.21f, -0.17f, y0 + (y1 - y0) * 0.62f, y0 + (y1 - y0) * 0.62f + 0.04f, f);
                if (q.art != Art.BAD && w > 0.8f) vorhang(st, w, y0, y1);
                if (y0 > 0.8f && mal(0.45f)) { int t = deko(); q(w * 0.25f, 0.16f, -0.08f, 0.08f, y0, y0 + 0.14f, t); q(w * 0.25f, 0.22f, -0.1f, 0.1f, y0 + 0.14f, y0 + 0.34f, wahl(0x4f9a50, 0x68b058, 0x3f7a40)); }
            }
            hoch = alt;
        }
    }
    private void vorhang(Stil st, float w, float y0, float y1) {
        int f = st.stoff[Math.floorMod(r.t.nr + r.t.stock, st.stoff.length)], metall = st == Stil.LUXUS || st == Stil.ALTBAU ? 0xd0a848 : st.holz;
        switch (st) {
            case MODERN, HOTEL, POP, LUXUS, ALTBAU, SIEBZIGER -> { q(0, w + 0.5f, 0.08f, 0.11f, y1 + 0.14f, y1 + 0.18f, metall); for (int i = -1; i <= 1; i += 2) for (int k = 0; k < 3; k++) q(i * (w / 2 + 0.12f - k * 0.1f), 0.1f, 0.06f, 0.12f + k % 2 * 0.03f, 0.12f + hoch, y1 + 0.16f, k % 2 == 0 ? f : heller(f, 0.86f)); }
            case OMA, CHALET, SUEDEN -> { q(0, w + 0.2f, 0.05f, 0.08f, y1 + 0.02f, y1 + 0.05f, metall); q(0, w + 0.1f, 0.04f, 0.09f, y1 - 0.22f, y1 + 0.04f, st == Stil.CHALET ? 0xb02828 : 0xf4efe4); for (int i = -1; i <= 1; i += 2) q(i * (w / 2 - 0.05f), 0.22f, 0.04f, 0.09f, y0 + 0.03f, y1, st == Stil.CHALET ? 0xf0e8d8 : 0xf4efe4); }
            case GAMER -> { for (float y = y0 + (y1 - y0) * 0.35f; y < y1; y += 0.09f) q(0, w, -0.1f, -0.04f, y, y + 0.05f, 0x2a2a34); }
            case DSCHUNGEL -> { q(0, w, -0.08f, -0.05f, y1 - 0.45f, y1, 0xd8c090); for (float y = y1 - 0.4f; y < y1; y += 0.1f) q(0, w, -0.05f, -0.04f, y, y + 0.03f, 0xb89a60); }
            case STUDENT -> { if (mal(0.5f)) { q(0, w + 0.3f, 0.03f, 0.05f, y1 - 0.02f, y1 + 0.1f, st.holz); q(w * 0.28f, w * 0.55f, 0.04f, 0.07f, y0 - 0.2f, y1, deko()); } }
            default -> { }
        }
    }

    private void kleid(Zimmer q, int s, float von, float bis, float h) {
        Stil st = q.stil; float b = bis - von; int sock = st.sockel;
        if (q.art == Art.BAD) { // Plättli bis Schulterhöhe
            int p = switch (st) { case SIEBZIGER -> wahlFest(0xd89048, 0xa8a850); case OMA -> 0xe8c0c4; case LUXUS -> 0xe8e4da; case ALTBAU -> 0xf0ece0; case INDUSTRIE -> 0x5a6064; case SUEDEN -> 0x4a9ab8; case CHALET -> 0xb89068; case POP -> 0xf0c030; case GAMER -> 0x3a3a4a; case DSCHUNGEL -> 0x5a9a80; case HOTEL -> 0xd8d0c0; default -> 0xe0eaec; };
            float top = st == Stil.LUXUS || st == Stil.MODERN || st == Stil.INDUSTRIE ? h : 1.5f, t = st == Stil.LUXUS ? 0.7f : 0.36f;
            flach(s, von, bis, 0.07f, top, 0.012f, heller(p, 0.86f));
            for (int e = 0; 0.09f + (e + 1) * t < top + 0.05f; e++) for (int i = 0; i * t < b - 0.05f; i++) flach(s, von + i * t + 0.01f, Math.min(bis, von + (i + 1) * t - 0.01f), 0.09f + e * t, Math.min(top, 0.07f + (e + 1) * t), 0.018f, (st == Stil.SUEDEN || st == Stil.POP || st == Stil.SIEBZIGER) && (i + e) % 2 == 0 ? 0xf4f2ea : heller(p, 0.98f + (i * 7 + e * 3) % 3 * 0.03f));
            if (top < 2) flach(s, von, bis, top, top + 0.06f, 0.03f, st.zweit);
            return;
        }
        if (q.art == Art.KORRIDOR) { flach(s, von, bis, 0.07f, 1.1f, 0.012f, GANG[gangArt()][1]); flach(s, von, bis, 1.1f, 1.16f, 0.03f, gangArt() % 2 == 0 ? st.holz : WEISS); flach(s, von, bis, 0.07f, 0.2f, 0.03f, st.dunkel); return; }
        boolean ruhig = q.art == Art.KIND;
        flach(s, von, bis, 0.07f + q.hoch, 0.19f + q.hoch, 0.03f, ruhig ? WEISS : sock);
        float y0 = 0.19f + q.hoch;
        int haupt = hauptwand(q);
        if (ruhig) { if (s == haupt) for (int i = 0; i < b / 0.8f; i++) for (int e = 0; e < 3; e++) flach(s, von + 0.3f + i * 0.8f + e % 2 * 0.4f, von + 0.42f + i * 0.8f + e % 2 * 0.4f, 1.1f + e * 0.6f, 1.22f + e * 0.6f, 0.012f, WAREN[(i + e * 3) % 8]); return; }
        switch (st.kleid) {
            case GLATT -> { if (s == haupt) flach(s, von, bis, y0, h, 0.012f, st.zweit); }
            case TAEFER -> { flach(s, von, bis, y0, 1.05f + q.hoch, 0.014f, st.sockel); for (float a = von + 0.1f; a < bis - 0.3f; a += 0.62f) flach(s, a, a + 0.46f, y0 + 0.1f, 0.93f + q.hoch, 0.02f, heller(st.sockel, 0.93f)); flach(s, von, bis, 1.05f + q.hoch, 1.12f + q.hoch, 0.05f, st.sockel); flach(s, von, bis, h - 0.16f, h, 0.09f, 0xf4f0e6); if (st == Stil.ALTBAU && s == haupt) flach(s, von, bis, 1.12f + q.hoch, h - 0.16f, 0.012f, st.zweit); }
            case KREISE -> { if (s == haupt || s == (haupt ^ 1) && b > 3) for (int i = 0; i * 0.8f < b - 0.7f; i++) for (int e = 0; e < 3; e++) { float m = von + 0.42f + i * 0.8f, y = 0.65f + e * 0.82f; int f = (i + e) % 2 == 0 ? st.zweit : 0x8a4a20; flach(s, m - 0.32f, m + 0.32f, y - 0.2f, y + 0.2f, 0.01f, f); flach(s, m - 0.2f, m + 0.2f, y - 0.32f, y + 0.32f, 0.011f, f); flach(s, m - 0.13f, m + 0.13f, y - 0.13f, y + 0.13f, 0.016f, 0xf4dca0); } }
            case BACKSTEIN -> { int n = (int) (b * 5.5f); Random mz = new Random(r.t.nr * 31L + s * 7 + (long) (q.a0 * 10)); if (s != haupt && s != (haupt ^ 1)) { flach(s, von, bis, y0, h, 0.012f, 0xc8c4bc); break; } for (int i = 0; i < n; i++) { float a = von + (int) (mz.nextFloat() * (b / 0.3f)) * 0.3f; int e = mz.nextInt(17); a += e % 2 * 0.15f; flach(s, Math.max(von, a), Math.min(bis, a + 0.28f), 0.22f + e * 0.17f, Math.min(h, 0.37f + e * 0.17f), 0.012f, heller(st.wand, 0.72f + mz.nextFloat() * 0.6f)); } for (int e = 1; e < 18; e++) if (0.2f + e * 0.17f < h - 0.03f) flach(s, von, bis, 0.2f + e * 0.17f, 0.212f + e * 0.17f, 0.014f, 0x8a5548); }
            case BALKEN -> { for (float y = y0 + 0.24f; y < h - 0.05f; y += 0.26f) flach(s, von, bis, y, y + 0.03f, 0.014f, heller(st.wand, 0.72f)); for (int i = 0; i < b * 1.2f; i++) flach(s, von + (i * 37 % 100) * 0.01f * b, von + (i * 37 % 100) * 0.01f * b + 0.05f, y0 + 0.05f + (i * 53 % 9) * 0.26f, y0 + 0.1f + (i * 53 % 9) * 0.26f, 0.012f, heller(st.wand, 0.75f)); }
            case STREIFEN -> { if (s == haupt) { flach(s, von, bis, 1.1f, 1.5f, 0.012f, st.zweit); flach(s, von, bis, 1.56f, 1.68f, 0.012f, 0xe8a838); flach(s, von, bis, 0.95f, 1.04f, 0.012f, 0xd84a3a); } }
            case BLUEMCHEN -> { for (int i = 0; i * 0.5f < b - 0.2f; i++) { flach(s, von + i * 0.5f + 0.23f, von + i * 0.5f + 0.27f, 0.95f, h, 0.01f, heller(st.wand, 0.92f)); for (int e = 0; e < 4; e++) { float m = von + 0.25f + i * 0.5f + (e % 2 == 0 ? 0 : 0.25f), y = 1.2f + e * 0.5f; if (m > bis - 0.1f) continue; flach(s, m - 0.05f, m + 0.05f, y - 0.05f, y + 0.05f, 0.014f, st.zweit); flach(s, m - 0.02f, m + 0.02f, y - 0.02f, y + 0.02f, 0.018f, 0xf4e0a0); } } flach(s, von, bis, y0, 0.9f, 0.012f, 0xe8d8c8); flach(s, von, bis, 0.9f, 0.96f, 0.03f, st.sockel); }
            case KASSETTEN -> { int n = Math.max(1, Math.round(b / 1.2f)); float w = b / n; for (int i = 0; i < n; i++) { float a = von + i * w + 0.14f, c = von + (i + 1) * w - 0.14f; for (int e = 0; e < 2; e++) { float u = e == 0 ? 0.32f + q.hoch : 1.2f + q.hoch, o = e == 0 ? 1f + q.hoch : h - 0.4f; flach(s, a, c, u, u + 0.03f, 0.02f, st.zweit); flach(s, a, c, o - 0.03f, o, 0.02f, st.zweit); flach(s, a, a + 0.03f, u, o, 0.02f, st.zweit); flach(s, c - 0.03f, c, u, o, 0.02f, st.zweit); } } flach(s, von, bis, h - 0.2f, h, 0.1f, 0xf4f0e6); flach(s, von, bis, h - 0.23f, h - 0.2f, 0.06f, st.zweit); }
            case FLECKEN -> { for (int i = 0; i < 5; i++) { float a = von + ((i * 41 + s * 23) % 100) * 0.01f * b, y = 0.8f + (i * 29 + s * 11) % 5 * 0.34f; if (s == haupt) flach(s, a, Math.min(bis, a + 0.9f), y, Math.min(h - 0.1f, y + 0.5f), 0.012f + i * 0.002f, st.zweit); else if (i < 2) flach(s, a, Math.min(bis, a + 0.6f), 1.35f, 2.05f, 0.01f, heller(wandfarbe, 1.07f)); } }
            case ZWEIFARBIG -> { flach(s, von, bis, y0, 1.35f + q.hoch, 0.012f, s == haupt ? st.zweit : heller(st.zweit, 1.35f)); flach(s, von, bis, 1.35f + q.hoch, 1.4f + q.hoch, 0.025f, st.holz); }
            case PUTZ -> { flach(s, von, bis, y0, 0.42f + q.hoch, 0.012f, st.zweit); if (s == haupt) { float m = (von + bis) / 2, w = Math.min(1.5f, b / 2 - 0.2f); flach(s, m - w, m + w, 0.42f + q.hoch, 1.9f, 0.012f, 0xe8a858); flach(s, m - w * 0.85f, m + w * 0.85f, 1.9f, 2.2f, 0.012f, 0xe8a858); flach(s, m - w * 0.55f, m + w * 0.55f, 2.2f, 2.42f, 0.012f, 0xe8a858); } for (float a = von; a < bis - 0.1f; a += 0.24f) if (Math.round((a - von) / 0.24f) % 2 == 0) flach(s, a, a + 0.22f, 0.3f + q.hoch, 0.42f + q.hoch, 0.016f, WEISS); }
            case LEUCHTBAND -> { flach(s, von, bis, h - 0.1f, h - 0.05f, 0.03f, st.deko[Math.floorMod(r.t.nr + (s == haupt ? 1 : 0), 4)], true, 0); if (s == haupt) for (int i = 0; i < 14; i++) { float m = von + 0.5f + (i % 7) * 0.42f, y = 1.35f + i / 7 * 0.42f + i % 2 * 0.2f; if (m < bis - 0.4f) { flach(s, m - 0.17f, m + 0.17f, y - 0.09f, y + 0.09f, 0.02f, i % 3 == 0 ? st.deko[i % 4] : 0x4a4460, i % 3 == 0, 0); flach(s, m - 0.09f, m + 0.09f, y - 0.16f, y + 0.16f, 0.022f, i % 3 == 0 ? st.deko[i % 4] : 0x4a4460, i % 3 == 0, 0); } } }
            case FARBBLOCK -> { if (s == haupt) { flach(s, von, von + b * 0.6f, y0, h, 0.012f, st.zweit); flach(s, von + b * 0.35f, von + b * 0.8f, 0.9f, 1.9f, 0.016f, 0xf0c030); } else if (s == (haupt ^ 1)) flach(s, von + b * 0.5f, bis, y0, 1.4f, 0.012f, 0x6a58c0); else flach(s, von, bis, y0, 0.6f, 0.012f, 0xe85a78); }
            default -> { }
        }
    }
    /** Hausgänge: Wand, Sockel und Boden je Haus. */
    private static final int[][] GANG = {{0xdcd4c4, 0x7a3038, 0xc8c0b0}, {0xe8e8e0, 0x3a6a7a, 0x8a9498}, {0xe8dca8, 0x8a7a3a, 0xb8603c}, {0xd0dcd0, 0x3a5a44, 0xa87848}, {0xe4d0c4, 0xb86a48, 0xd8d0c4}, {0xc8d0dc, 0x3a4260, 0x3a4260}};
    private static final Stil.Belag[] GANGBODEN = {Stil.Belag.SCHACHBRETT, Stil.Belag.PLAETTLI, Stil.Belag.TERRAKOTTA, Stil.Belag.DIELEN, Stil.Belag.MARMOR, Stil.Belag.TEPPICH};
    private int gangArt() { return r.t.vorlage == Vorlage.HOTELZIMMER ? 0 : r.t.vorlage == Vorlage.SUITE ? 5 : Math.floorMod(r.t.nr, GANG.length); }
    private int wahlFest(int a, int b) { return r.t.nr % 2 == 0 ? a : b; }
    private int hauptwand(Zimmer q) { return Math.floorMod(r.t.nr * 3 + r.t.stock + (q.art == Art.SCHLAFEN ? 1 : 0) + 2, 4); }

    private void belag(Zimmer q, Stil.Belag art) {
        Stil st = q.stil; float y = 0.07f + q.hoch, w = Grundriss.WAND / 2, a0 = zu0, a1 = zu1, v0 = zv0, v1 = zv1; int f = st.boden;
        if (q.art == Art.BAD) f = switch (st) { case LUXUS -> 0xd8d4c8; case POP -> 0x38b0b0; case SIEBZIGER -> 0x8a5a30; case INDUSTRIE, GAMER -> 0x4a4e54; case SUEDEN -> 0xe8e0d0; default -> 0xb8c4c8; };
        else if (art == Stil.Belag.SCHACHBRETT && st != Stil.POP) f = switch (st) { case SIEBZIGER -> 0xd8b070; case OMA -> 0xe0d0b0; case GAMER -> 0x4a4a58; case LUXUS -> 0xf0eee8; default -> 0xd8d8d0; };
        else if (q.art == Art.KIND) f = 0xd8b888;
        if (q.art == Art.KORRIDOR) f = GANG[gangArt()][2];
        boden(a0 - w, aussen(q, 1) ? -Tuer.WAND : v0 - w, a1 + w, aussen(q, 0) ? v1 + (r.treppe != null && r.t.stock == 0 ? Tuer.WAND : 0) : v1 + w, y, f);
        float o = y + 0.005f;
        switch (art) {
            case DIELEN, LAMINAT -> { boolean tief = (a1 - a0) < (v1 - v0) == (art == Stil.Belag.DIELEN); float b = art == Stil.Belag.DIELEN ? 0.3f : 0.2f; int k = 0; for (float t = tief ? a0 : v0; t < (tief ? a1 : v1) - 0.02f; t += b, k++) { if (art == Stil.Belag.LAMINAT && k % 2 == 1) continue; float e = Math.min(t + b - 0.02f, tief ? a1 : v1), lang = tief ? v1 - v0 : a1 - a0, m = lang * (0.25f + (k * 37 % 50) * 0.01f); for (int i = 0; i < 2; i++) { int g = heller(f, 0.9f + ((k * 5 + i * 3) % 5) * 0.05f); float x = i == 0 ? 0 : m + 0.02f, z1 = i == 0 ? m : lang; if (tief) boden(t, v0 + x, e, v0 + z1, o, g); else boden(a0 + x, t, a0 + z1, e, o, g); } } }
            case PARKETT -> { float t = 0.6f; for (int i = 0; a0 + i * t < a1 - 0.02f; i++) for (int k = 0; v0 + k * t < v1 - 0.02f; k++) for (int e = 0; e < 2; e++) { float x = a0 + i * t, z0 = v0 + k * t; int g = heller(f, (i + k) % 2 == 0 ? 0.92f + e * 0.12f : 1.1f - e * 0.1f); if ((i + k) % 2 == 0) boden(x + e * 0.3f, z0, Math.min(a1, x + e * 0.3f + 0.28f), Math.min(v1, z0 + t), o, g); else boden(x, z0 + e * 0.3f, Math.min(a1, x + t), Math.min(v1, z0 + e * 0.3f + 0.28f), o, g); } }
            case ORIENT -> { boden(a0 + 0.35f, v0 + 0.35f, a1 - 0.35f, v1 - 0.35f, o, f); boden(a0 - w, v0, a0 + 0.35f, v1, o, 0x7a4a2c); boden(a1 - 0.35f, v0, a1 + w, v1, o, 0x7a4a2c); boden(a0 + 0.35f, v0, a1 - 0.35f, v0 + 0.35f, o, 0x7a4a2c); boden(a0 + 0.35f, v1 - 0.35f, a1 - 0.35f, v1, o, 0x7a4a2c); if (a1 - a0 > 1.6f && v1 - v0 > 1.6f) { boden(a0 + 0.5f, v0 + 0.5f, a1 - 0.5f, v1 - 0.5f, o + 0.005f, 0xd8b070); boden(a0 + 0.6f, v0 + 0.6f, a1 - 0.6f, v1 - 0.6f, o + 0.01f, f); for (float a = a0 + 0.9f; a < a1 - 0.9f; a += 0.9f) for (float b = v0 + 0.9f; b < v1 - 0.9f; b += 0.9f) boden(a, b, a + 0.3f, b + 0.3f, o + 0.015f, Math.round((a - a0 + b - v0) / 0.9f) % 2 == 0 ? 0xd8b070 : 0x3a4a68); } }
            case TEPPICH -> { for (float b = v0 + 0.2f; b < v1 - 0.1f; b += 0.8f) boden(a0, b, a1, Math.min(v1, b + 0.4f), o, heller(f, 1.06f)); }
            case BETON -> { for (float a = a0; a < a1 - 0.05f; a += 2) for (float b = v0; b < v1 - 0.05f; b += 2) boden(a + 0.015f, b + 0.015f, Math.min(a1, a + 1.985f), Math.min(v1, b + 1.985f), o, heller(f, 1.03f + (Math.round(a * 3 + b * 5) & 3) * 0.025f)); }
            default -> {
                float t = art == Stil.Belag.PLAETTLI ? 0.3f : art == Stil.Belag.MARMOR ? 1.2f : art == Stil.Belag.TERRAKOTTA ? 0.5f : art == Stil.Belag.KORK ? 0.6f : 0.6f; int g = art == Stil.Belag.SCHACHBRETT ? q.art == Art.KORRIDOR ? heller(f, 0.55f) : st == Stil.SIEBZIGER ? 0x8a5a30 : st == Stil.OMA ? 0xa85a50 : st == Stil.POP ? 0xe85a78 : 0x4a4e54 : heller(f, art == Stil.Belag.PLAETTLI ? 0.88f : art == Stil.Belag.MARMOR ? 0.82f : 0.92f);
                for (int i = 0; a0 + i * t < a1 - 0.02f; i++) for (int k = i % 2; v0 + k * t < v1 - 0.02f; k += 2) boden(a0 + i * t, v0 + k * t, Math.min(a1, a0 + (i + 1) * t), Math.min(v1, v0 + (k + 1) * t), o, g);
            }
        }
        if (q.hoch > 0) { // Podest: Stirnseite und eine Stufe davor
            r.podeste.add(new float[]{a0 - w, v0 - w, a1 + w, v1 + w, q.hoch});
            for (float[] l : loecher) if (l[5] == 2 && l[0] == 1) { platte(l[1], 0, v0 - w, l[2], y - 0.01f, v0, st.holz); platte(l[1], 0, v0 - w - 0.35f, l[2], 0.07f + q.hoch / 2, v0 - w, heller(st.holz, 1.12f)); platte(l[1], 0.07f + q.hoch / 2 - 0.04f, v0 - w - 0.36f, l[2], 0.075f + q.hoch / 2, v0 - w - 0.33f, st.dunkel); }
        }
    }

    private void lampen(Zimmer q) {
        Stil st = q.stil; float a = zu1 - zu0, b = zv1 - zv0, h = r.h; int nu = Math.max(1, Math.round(a / 3.8f)), nv = Math.max(1, Math.round(b / 3.8f));
        dreh = 1; float alt = hoch; hoch = 0;
        for (int i = 0; i < nu; i++) for (int k = 0; k < nv; k++) {
            pu = zu0 + (i + 0.5f) * a / nu; pv = zv0 + (k + 0.5f) * b / nv;
            boolean flach = q.art == Art.BAD || q.art == Art.KORRIDOR || q.art == Art.NISCHE || q.art == Art.ABSTELL;
            if (flach) { q(0, 0.42f, -0.21f, 0.21f, h - 0.07f, h, 0xfff6e0, true); q(0, 0.48f, -0.24f, 0.24f, h - 0.03f, h, GRAU); continue; }
            switch (st.lampe) {
                case SPOTS -> { q(0, 0.08f, -0.9f, 0.9f, h - 0.06f, h - 0.02f, WEISS); for (int e = -1; e <= 1; e++) { q(0, 0.1f, e * 0.65f - 0.05f, e * 0.65f + 0.05f, h - 0.2f, h - 0.06f, 0x202226); q(0, 0.09f, e * 0.65f - 0.045f, e * 0.65f + 0.045f, h - 0.21f, h - 0.2f, 0xfff6e0, true); } }
                case LEUCHTER, GOLD -> { int g = st == Stil.LUXUS ? 0xd0a848 : 0xb89048; q(0, 0.5f, -0.25f, 0.25f, h - 0.03f, h, 0xf4f0e6); q(0, 0.03f, -0.015f, 0.015f, h - 0.5f, h, g); q(0, 0.8f, -0.03f, 0.03f, h - 0.52f, h - 0.48f, g); q(0, 0.06f, -0.4f, 0.4f, h - 0.52f, h - 0.48f, g); for (int e = -1; e <= 1; e += 2) { q(e * 0.38f, 0.06f, -0.03f, 0.03f, h - 0.48f, h - 0.34f, 0xffeec0, true); q(0, 0.06f, e * 0.38f - 0.03f, e * 0.38f + 0.03f, h - 0.48f, h - 0.34f, 0xffeec0, true); } q(0, 0.12f, -0.06f, 0.06f, h - 0.62f, h - 0.52f, 0xf0f8ff, true); }
                case KUGEL -> { int f = st == Stil.SIEBZIGER ? 0xff9a40 : st.deko[(i + k) % 4]; q(0, 0.02f, -0.01f, 0.01f, h - 0.45f, h, DUNKEL); q(0, 0.42f, -0.14f, 0.14f, h - 0.8f, h - 0.52f, f, true); q(0, 0.28f, -0.21f, 0.21f, h - 0.8f, h - 0.52f, f, true); q(0, 0.28f, -0.14f, 0.14f, h - 0.87f, h - 0.45f, f, true); }
                case ROEHREN -> { q(0, 0.12f, -0.8f, 0.8f, h - 0.24f, h - 0.18f, 0x202226); q(0, 0.06f, -0.75f, 0.75f, h - 0.27f, h - 0.24f, 0xf4f8ff, true); for (int e = -1; e <= 1; e += 2) q(0, 0.02f, e * 0.6f, e * 0.6f + 0.02f, h - 0.18f, h, 0x202226); if (k == 0) { q(a / nu * 0.3f, 0.16f, -pv + zv0, zv1 - pv, h - 0.2f, h - 0.04f, 0x9aa0a4); q(a / nu * 0.3f + 0.2f, 0.07f, -pv + zv0, zv1 - pv, h - 0.12f, h - 0.05f, 0xb87838); } }
                case LATERNE -> { q(0, 0.02f, -0.01f, 0.01f, h - 0.4f, h, DUNKEL); q(0, 0.26f, -0.13f, 0.13f, h - 0.43f, h - 0.38f, 0x2a2420); q(0, 0.18f, -0.09f, 0.09f, h - 0.66f, h - 0.43f, 0xffc870, true); q(0, 0.24f, -0.12f, 0.12f, h - 0.7f, h - 0.66f, 0x2a2420); }
                case PAPIER -> { q(0, 0.02f, -0.01f, 0.01f, h - 0.3f, h, WEISS); q(0, 0.5f, -0.18f, 0.18f, h - 0.68f, h - 0.36f, 0xfff4e0, true); q(0, 0.36f, -0.25f, 0.25f, h - 0.68f, h - 0.36f, 0xfff4e0, true); q(0, 0.32f, -0.16f, 0.16f, h - 0.76f, h - 0.28f, 0xfff0d8, true); }
                case SCHIRM -> { q(0, 0.03f, -0.015f, 0.015f, h - 0.35f, h, 0xb89048); q(0, 0.56f, -0.28f, 0.28f, h - 0.62f, h - 0.4f, 0xe8c890, true); q(0, 0.36f, -0.18f, 0.18f, h - 0.4f, h - 0.32f, 0xd8b078); q(0, 0.6f, -0.3f, 0.3f, h - 0.66f, h - 0.62f, 0xb85a68); }
                case BIRNE -> { q(0, 0.02f, -0.01f, 0.01f, h - 0.6f, h, 0x202020); q(0, 0.06f, -0.03f, 0.03f, h - 0.68f, h - 0.6f, 0x202020); q(0, 0.1f, -0.05f, 0.05f, h - 0.8f, h - 0.68f, 0xffe8a0, true); }
                case KORB -> { q(0, 0.02f, -0.01f, 0.01f, h - 0.35f, h, DUNKEL); q(0, 0.6f, -0.3f, 0.3f, h - 0.56f, h - 0.46f, 0xc09058); q(0, 0.44f, -0.22f, 0.22f, h - 0.46f, h - 0.35f, 0xb08048); q(0, 0.3f, -0.15f, 0.15f, h - 0.6f, h - 0.56f, 0xffe8b0, true); }
                case LEDBAND -> { int f = st.deko[(i + k) % 2]; for (int e = -1; e <= 1; e += 2) { q(e * 0.6f, 0.05f, -0.62f, 0.62f, h - 0.05f, h - 0.02f, f, true); q(0, 1.2f, e * 0.6f - 0.025f, e * 0.6f + 0.025f, h - 0.05f, h - 0.02f, f, true); } }
            }
        }
        if (st == Stil.CHALET && q.art != Art.BAD) for (float t = zv0 + 0.9f; t < zv1 - 0.3f; t += 1.6f) platte(zu0, h - 0.24f, t - 0.1f, zu1, h, t + 0.1f, 0x7a4c28);
        hoch = alt;
    }

    // ---------- Zimmer für Zimmer ----------
    private void betreten(Zimmer q) {
        zi = q; s = q.stil; HOLZ = s.holz; HELL = heller(s.holz, 1.25f); WEISS = s == Stil.OMA || s == Stil.ALTBAU || s == Stil.CHALET ? 0xf2ece0 : 0xf4f4f2;
        zu0 = q.a0; zu1 = q.a1; zv0 = q.v0; zv1 = q.v1; hoch = q.hoch;
        r.akzent = s.deko[Math.floorMod(r.t.nr, s.deko.length)]; r.wand = s.wand;
        polster = s.stoff[Math.floorMod(r.t.nr / 2 + r.t.stock * 3 + q.wohnung, s.stoff.length)];
        behang.clear(); fenster.clear(); luecken.clear();
        oeffnungen(q);
    }
    private void oeffnungenMelden(Zimmer q) {
        for (float[] l : loecher) {
            if (l[5] == 1) fenster.add(new float[]{l[0], l[1], l[2]});
            else behang.add(new float[]{l[0], l[1] - 0.12f, l[2] + 0.12f});
            if (l[5] == 2) { luecken.add(new float[]{l[0], l[1], l[2]}); fenster.add(new float[]{l[0], l[1], l[2]}); }
        }
        if (aussen(q, 1) && q.a0 < 0 && q.a1 > 0 && (r.t.stock > 0)) behang.add(new float[]{1, -1.3f, 1.3f});
    }
    /** Offenes Türblatt flach an der Wand. */
    private void tuerblaetter(Zimmer q) {
        if (q.art == Art.FLUR || q.art == Art.KORRIDOR) return;
        for (float[] l : loecher) if (l[5] == 0 && l[4] < 2.45f && l[2] - l[1] < 1.6f && !(aussen(q, (int) l[0]))) {
            int s0 = (int) l[0]; float lo = s0 < 2 ? zu0 : zv0, hi = s0 < 2 ? zu1 : zv1, w = 1.3f; boolean rechts = l[2] + w + 0.12f < hi, links = l[1] - w - 0.12f > lo;
            if (!rechts && !links || q.flaeche() < 11 || mal(0.4f)) continue;
            float m = rechts ? l[2] + 0.12f + w / 2 : l[1] - 0.12f - w / 2;
            dreh = s0; pu = s0 < 2 ? m : s0 == 2 ? zu0 : zu1; pv = s0 == 0 ? zv1 : s0 == 1 ? zv0 : m;
            int f = s == Stil.MODERN || s == Stil.POP || s == Stil.STUDENT || s == Stil.UMZUG ? 0xf0f0ec : heller(s.holz, 1.1f);
            q(0, w, 0.03f, 0.08f, 0.09f, 2.14f, f); q(0, w - 0.3f, 0.08f, 0.09f, 0.3f, 0.95f, heller(f, 0.9f)); q(0, w - 0.3f, 0.08f, 0.09f, 1.15f, 2f, heller(f, 0.9f));
            float g = (rechts ? 1 : -1) * (dreh == 0 || dreh == 2 ? 1 : -1) * (w / 2 - 0.08f); q(g, 0.12f, 0.08f, 0.13f, 1.02f, 1.06f, GRAU);
            float ua = u(-w / 2, 0), ub = u(w / 2, 0.12f), va = v(-w / 2, 0), vb = v(w / 2, 0.12f);
            r.sperrzone(Math.min(ua, ub), Math.min(va, vb), Math.max(ua, ub), Math.max(va, vb));
            behang.add(new float[]{s0, m - w / 2, m + w / 2});
        }
    }

    @Override void einrichten() {
        Vorlage v = r.t.vorlage;
        if (!wohnung(v)) { super.einrichten(); return; }
        grundriss();
        Tuer wo = v == Vorlage.SCHLAFZIMMER && r.t.unten != null ? r.t.unten : r.t;
        Vorlage wv = wo.vorlage != null && wohnung(wo.vorlage) ? wo.vorlage : v;
        boolean huette = r.t.haus.name != null && (r.t.haus.name.contains("ütte") || r.t.haus.name.contains("halet"));
        for (Zimmer q : plan.zimmer) q.stil = q.art == Art.KORRIDOR ? Stil.HOTEL : huette ? Stil.CHALET : stil(wv, wo.nr, wo.stock, Math.max(0, q.wohnung));
        Stil haupt = plan.zimmer.get(0).stil;
        r.grundriss = plan.plan.name();
        for (Zimmer q : plan.zimmer) if (q.wohnung >= 0) {
            Raum.Bereich b = new Raum.Bereich();
            b.art = q.art.name(); b.stil = q.stil.titel; b.wohnung = q.wohnung; b.u0 = q.a0; b.u1 = q.a1; b.v0 = q.v0; b.v1 = q.v1; b.hoch = q.hoch;
            r.bereiche.add(b);
        }
        r.licht[0] = haupt.rot * 1.14f; r.licht[1] = haupt.gruen * 1.14f; r.licht[2] = haupt.blau * 1.14f;
        r.boden = haupt.boden;
        liftSuchen();
        // Zuerst grosse Zimmer möblieren, danach Flur und Nischen
        for (Zimmer q : plan.zimmer) if (q.wohnung >= 0) { betreten(q); zimmerHuelle(q); oeffnungenMelden(q); tuerblaetter(q); if (q.art != Art.FLUR && q.art != Art.NISCHE) moebel(q); }
        for (Zimmer q : plan.zimmer) if (q.wohnung >= 0 && (q.art == Art.FLUR || q.art == Art.NISCHE)) { betreten(q); fensterWieder(q); oeffnungenMelden(q); moebel(q); }
        wohnungstueren();
        ganzerRaum();
        if (r.t.stock > 0 && r.treppe == null) kabine(r.t.breite / 2, r.t.hoehe, Tuer.WAND);
        platte(-0.65f, 0.077f, 0.15f, 0.65f, 0.095f, 0.95f, heller(haupt.zweit, 0.75f)); platte(-0.5f, 0.095f, 0.27f, 0.5f, 0.098f, 0.83f, heller(haupt.zweit, 0.95f));
    }
    /** Ohne Treppenhaus braucht das Erdgeschoss noch die Lifttür. Am liebsten steht sie im Eingangszimmer. */
    private void liftSuchen() {
        if (r.t.stock > 0 || r.treppe != null || Stockwerke.anzahl(r.t) == 0) return;
        for (int k = 0; k < 2; k++) for (Zimmer q : plan.zimmer) {
            if (q.wohnung != 0 || q.art == Art.BAD || (k == 0) != q.drin(0, 0.6f)) continue;
            betreten(q); oeffnungenMelden(q); aufgang();
            for (Ding x : r.dinge) if (x.art == Ding.Art.LIFT) return;
        }
    }
    private void fensterWieder(Zimmer q) { if (r.t.stock == 0 && aussen(q, 1) && (r.t.haus.name == null || r.t.ort != null)) fenster(q, 1); if (r.t.stock > 0 && aussen(q, 0)) fenster(q, 0); if (r.treppe != null && r.t.stock == 0 && aussen(q, 0)) loecher.add(new float[]{0, r.treppeU - 0.75f, r.treppeU + 0.75f, 0, 2.3f, 0}); if (aussen(q, 1) && q.a0 < 0 && q.a1 > 0) loecher.add(new float[]{1, -0.9f, 0.9f, 0, 2.4f, 0}); }

    /** Verschlossene Türen und Klingelschilder am Hausgang. */
    private void wohnungstueren() {
        int n = 0;
        for (Durchgang t : plan.tueren) {
            if (!t.zu && plan.plan != Plan.KORRIDOR && plan.plan != Plan.HAUSGANG) continue;
            Zimmer k = plan.zimmer.get(0);
            boolean amGang = t.quer ? Math.abs(k.v1 - t.c) < 0.2f : Math.abs(k.a0 - t.c) < 0.2f || Math.abs(k.a1 - t.c) < 0.2f;
            if (!amGang) continue;
            n++; hoch = 0;
            dreh = t.quer ? 0 : Math.abs(k.a0 - t.c) < 0.2f ? 2 : 3; pu = t.quer ? t.m : dreh == 2 ? k.a0 : k.a1; pv = t.quer ? k.v1 : t.m;
            int f = r.t.vorlage == Vorlage.HOTELZIMMER || r.t.vorlage == Vorlage.SUITE ? 0x5a3420 : wahl(0x7a4a2c, 0x3a5a4a, 0x7a2f2c, 0x3a4a68);
            if (t.zu) { q(0, 1.4f, 0.01f, 0.06f, 0.07f, 2.18f, f); q(0, 1f, 0.06f, 0.07f, 0.3f, 1f, heller(f, 1.2f)); q(0, 1f, 0.06f, 0.07f, 1.2f, 2f, heller(f, 1.2f)); q(0.58f, 0.12f, 0.06f, 0.12f, 1.02f, 1.07f, 0xd0a848); q(0, 0.05f, 0.07f, 0.08f, 1.6f, 1.65f, 0x101010); for (int i = -1; i <= 1; i += 2) q(i * 0.75f, 0.1f, 0, 0.04f, 0.07f, 2.28f, 0x4a3020); q(0, 1.6f, 0, 0.04f, 2.18f, 2.28f, 0x4a3020); }
            q(1f, 0.12f, 0, 0.03f, 1.25f, 1.45f, 0xd0a848); q(1f, 0.05f, 0.03f, 0.04f, 1.28f, 1.33f, 0xf4f0e0);
            q(0, 0.9f, 0.25f, 0.75f, 0.075f, 0.09f, wahl(0x6a5a40, 0x4a5a4a, 0x7a3a34));
            if (mal(0.4f)) { for (int i = 0; i < 2; i++) q(-0.95f + i * 0.12f, 0.1f, 0.08f, 0.34f, 0.075f, 0.17f, WAREN[z.nextInt(8)]); }
        }
    }

    private void moebel(Zimmer q) {
        float f = q.flaeche(); boolean viel = f > 16;
        boolean leute = q.wohnung == 0 || mal(0.6f);
        switch (q.art) {
            case KORRIDOR -> { topf(z.nextInt(5)); if (mal(0.6f)) konsoltisch(); if (q.v1 - q.v0 > 4) { velo(); topf(z.nextInt(5)); } grossesBild(); if (mal(0.5f)) grossesBild(); return; }
            case FLUR -> { garderobe(); if (mal(0.7f)) spiegel(); if (f > 8) { if (mal(0.6f)) konsoltisch(); if (s == Stil.OMA || s == Stil.ALTBAU) standuhr(); if (s == Stil.STUDENT || s == Stil.POP) velo(); if (viel) { buecherwand(1.5f); topf(z.nextInt(5)); } if (s == Stil.UMZUG) kartonstapel(); schmuck(); schmuck(); } }
            case NISCHE -> { if (!buecherwand(Math.min(1.7f, zu1 - zu0 - 0.2f))) topf(z.nextInt(5)); if (f > 4 && mal(0.6f)) arbeitsplatz(false); else topf(z.nextInt(5)); schmuck(); }
            case BAD -> badezimmer();
            case ABSTELL -> { kartonstapel(); kartonstapel(); }
            case KUECHE -> { zeile(); if (f > 9) esstisch(f > 15 ? 4 : 2, leute); if (s == Stil.OMA || s == Stil.ALTBAU || s == Stil.CHALET) vertiko(); else if (viel && (s == Stil.LUXUS || s == Stil.SUEDEN)) weinregal(); if (mal(0.5f)) topf(z.nextInt(5)); schmuck(); }
            case ESSEN -> { esstisch(viel ? 6 : 4, leute); vertiko(); if (s == Stil.LUXUS || s == Stil.CHALET || s == Stil.SUEDEN) weinregal(); if (s == Stil.LUXUS || s == Stil.ALTBAU) konzertfluegel(); topf(z.nextInt(5)); schmuck(); schmuck(); }
            case WOHNKUECHE -> { zeile(); if (f > 24 && (s == Stil.MODERN || s == Stil.LUXUS || s == Stil.INDUSTRIE || s == Stil.POP || mal(0.3f))) theke(); esstisch(f > 20 ? 6 : f > 13 ? 4 : 2, leute); if (f > 26 && plan.plan != Plan.HALBGESCHOSS && plan.plan != Plan.MITTELFLUR) sitzgruppe(leute); extra(); if (viel) buecherwand(1.6f); topf(z.nextInt(5)); schmuck(); schmuck(); }
            case WOHNEN -> { sitzgruppe(leute); boolean kueche = kuecheFehlt(q); if (kueche) zeile(); buecherwand(f > 20 ? 2.4f : 1.6f); if (f > 18) leseecke(); if (f > 24 && (kueche || !essplatz(q))) esstisch(4, leute); extra(); if (f > 20) extra(); topf(z.nextInt(5)); if (viel) topf(z.nextInt(5)); schmuck(); schmuck(); if (viel) schmuck(); if (r.t.vorlage == Vorlage.PENTHOUSE && q.wohnung == 0) { konzertfluegel(); wandtresor(); if (f > 40) billard(); aquarium(); } }
            case SCHLAFEN -> { schlafplatz(true); if (s == Stil.UMZUG || s == Stil.STUDENT) { kleiderstange(); if (s == Stil.UMZUG) kartonstapel(); } else kleiderschrank(f > 15 ? 2.2f : 1.6f); if (f > 11) lade(); if (f > 16) { if (mal(0.5f)) leseecke(); else arbeitsplatz(false); } if (f > 24) { if (mal(0.5f)) heimtrainer(); else yogaecke(); buecherwand(1.6f); } if (mal(0.5f)) topf(z.nextInt(5)); schmuck(); schmuck(); }
            case KIND -> { if (mal(0.45f)) etagenbett(); else schlafplatz(false); spielteppich(); spielzeugregal(); if (mal(0.6f)) tipi(); arbeitsplatz(leute); if (f > 13) kleiderschrank(1.2f); lichterkette(); if (haengen(1f)) { q(0, 0.9f, 0, 0.01f, 1.2f, 1.9f, 0x9ad0e8); q(-0.2f, 0.3f, 0.01f, 0.014f, 1.3f, 1.6f, 0xe8a838); q(0.2f, 0.2f, 0.01f, 0.014f, 1.5f, 1.75f, 0xd84a3a); } }
            case WGZIMMER -> { // Jedes WG-Zimmer gehört jemand anderem
                schlafplatz(f > 14 && mal(0.6f)); arbeitsplatz(leute); if (mal(0.5f)) kleiderstange(); else kleiderschrank(1.2f);
                switch (z.nextInt(4)) { case 0 -> { gitarrenstaender(); plattenspieler(); } case 1 -> { heimtrainer(); yogaecke(); } case 2 -> { spielkasten(); lichterkette(); } default -> { buecherwand(1.6f); topf(0); topf(2); } } plakate(2); }
            case ARBEIT -> { arbeitsplatz(leute); buecherwand(f > 12 ? 2.4f : 1.6f); if (f > 12) switch (z.nextInt(4)) { case 0 -> heimtrainer(); case 1 -> naehtisch(); case 2 -> leseecke(); default -> { schlafplatz(false); } } if (mal(0.5f)) gitarrenstaender(); topf(z.nextInt(5)); schmuck(); }
            case ANKLEIDE -> { kleiderschrank(2.2f); kleiderstange(); lade(); spiegel(); spiegel(); if (viel) kleiderschrank(1.6f); }
            case ATELIER -> { for (int i = 0; i < (f > 60 ? 5 : f > 30 ? 3 : 2); i++) staffelei(); werkbank(); gemaelde(f > 60 ? 4 : 2); if (f > 55) { sitzgruppe(leute); schlafplatz(true); esstisch(4, leute); buecherwand(2.4f); raumteiler(1.7f); naehtisch(); extra(); extra(); sockel(3); topf(z.nextInt(5)); topf(z.nextInt(5)); schmuck(); schmuck(); } if (f > 25 && f <= 55) sitzgruppe(leute); if (f > 40 && f <= 55) { schlafplatz(false); sockel(2); } if (plan.plan != Plan.HALBGESCHOSS) zeile(); leiter(); topf(z.nextInt(5)); schmuck(); }
            case STUDIO -> { if (f > 45) schlafplatz(true); else schlafplatz(false); if (kuecheFehlt(q)) zeile(); sitzgruppe(leute); if (f > 20) raumteiler(1.7f); if (f > 18) esstisch(f > 40 ? 4 : 2, leute); if (f > 26) buecherwand(1.6f); if (mal(0.6f)) kleiderschrank(1.2f); else kleiderstange(); if (f > 35) { arbeitsplatz(false); extra(); extra(); leseecke(); } extra(); topf(z.nextInt(5)); schmuck(); schmuck(); }
            case LOFT -> { zeile(); theke(); schlafplatz(true); sitzgruppe(leute); esstisch(6, leute); raumteiler(1.7f); buecherwand(2.4f); arbeitsplatz(false); leseecke(); extra(); extra(); extra(); topf(z.nextInt(5)); topf(z.nextInt(5)); schmuck(); schmuck(); schmuck(); }
            case HOTEL -> { schlafplatz(true); fernseher(); arbeitsplatz(false); kleiderschrank(1.2f); if (f > 16) leseecke(); grossesBild(); if (mal(0.4f)) grossesBild(); }
            case SUITE -> { schlafplatz(true); sitzgruppe(leute); wandtresor(); weinregal(); if (f > 35) { whirlpool(); esstisch(2, leute); } leseecke(); kleiderschrank(1.6f); topf(z.nextInt(5)); schmuck(); schmuck(); }
        }
        if (q.art == Art.BAD || q.art == Art.HOTEL || q.art == Art.SUITE || q.art == Art.KORRIDOR) return;
        if (s == Stil.STUDENT || s == Stil.GAMER) kram(q.art == Art.FLUR ? 1 : viel ? 5 : 3); else if (s == Stil.UMZUG) { kram(q.art == Art.FLUR ? 1 : viel ? 6 : 3); if (viel) kartonstapel(); } else if (q.art == Art.WGZIMMER) kram(3);
        if (f > 26) for (int i = 0; i < f / 26; i++) raummitte();
        if ((s == Stil.POP || s == Stil.GAMER || s == Stil.STUDENT) && f > 10 && mal(0.6f)) lichterkette();
    }
    /** Etwas für die Raummitte, damit grosse Zimmer nicht leer wirken. */
    private void raummitte() {
        switch (z.nextInt(4)) {
            case 0 -> { if (insel(2.4f, 1.8f)) { vorleger(2.4f, 0, 1.8f); for (int i = -1; i <= 1; i += 2) { int k = stoff(); q(i * 0.6f, 0.62f, 0.55f, 1.2f, 0.09f, 0.36f, k); q(i * 0.6f, 0.5f, 0.6f, 1.15f, 0.36f, 0.42f, heller(k, 1.12f)); fest(i * 0.6f, 0.62f, 0.55f, 1.2f, 0.42f); } } }
            case 1 -> schachtisch();
            case 2 -> { if (s == Stil.UMZUG) leiter(); else yogaecke(); }
            default -> { if (insel(1.1f, 1.1f)) { q(0, 1f, 0.05f, 1.05f, 0.07f, 0.42f, stoff()); q(0, 0.94f, 0.08f, 1.02f, 0.42f, 0.47f, heller(polster, 1.15f)); q(0.1f, 0.3f, 0.3f, 0.52f, 0.47f, 0.5f, deko()); fest(0, 1f, 0.05f, 1.05f, 0.5f); } }
        }
    }
    private void plakate(int n) { for (int i = 0; i < n; i++) schmuck(); }
    /** Hat diese Wohnung sonst nirgends eine Küche? */
    private boolean kuecheFehlt(Zimmer q) {
        if (r.t.vorlage == Vorlage.SCHLAFZIMMER) return false;
        for (Zimmer x : plan.zimmer) if (x.wohnung == q.wohnung && (x.art == Art.KUECHE || x.art == Art.WOHNKUECHE)) return false;
        return true;
    }
    private boolean essplatz(Zimmer q) { for (Zimmer x : plan.zimmer) if (x.wohnung == q.wohnung && (x.art == Art.ESSEN || x.art == Art.WOHNKUECHE || x.art == Art.KUECHE && x.flaeche() > 12)) return true; return false; }

    /** Ein Stück mit Charakter, passend zum Stil. */
    private void extra() {
        int k = z.nextInt(3);
        switch (s) {
            case MODERN -> { if (k == 0) heimtrainer(); else if (k == 1) yogaecke(); else kratzbaum(); }
            case ALTBAU -> { if (k == 0) konzertfluegel(); else if (k == 1) schachtisch(); else standuhr(); }
            case SIEBZIGER -> { if (k == 0) plattenspieler(); else if (k == 1) hundekorb(); else gitarrenstaender(); }
            case INDUSTRIE -> { if (k == 0) velo(); else if (k == 1) werkbank(); else plattenspieler(); }
            case CHALET -> { if (k == 0) schachtisch(); else if (k == 1) hundekorb(); else weinregal(); }
            case STUDENT -> { if (k == 0) velo(); else if (k == 1) spielkasten(); else waeschestaender(); }
            case OMA -> { if (k == 0) standuhr(); else if (k == 1) naehtisch(); else kratzbaum(); }
            case LUXUS -> { if (k == 0) konzertfluegel(); else if (k == 1) aquarium(); else sockel(1); }
            case UMZUG -> { if (k == 0) leiter(); else kartonstapel(); }
            case DSCHUNGEL -> { if (k == 0) haengematte(); else if (k == 1) kratzbaum(); topf(z.nextInt(5)); topf(z.nextInt(5)); topf(z.nextInt(5)); }
            case SUEDEN -> { if (k == 0) gitarrenstaender(); else if (k == 1) haengematte(); else weinregal(); }
            case GAMER -> { if (k == 0) spielkasten(); else if (k == 1) gitarrenstaender(); else aquarium(); }
            case POP -> { if (k == 0) plattenspieler(); else if (k == 1) spielkasten(); else hundekorb(); }
            default -> topf(z.nextInt(5));
        }
    }
}
