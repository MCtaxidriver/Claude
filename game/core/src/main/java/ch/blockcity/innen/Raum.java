package ch.blockcity.innen;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import java.util.Random;

/**
 * Ein eingerichteter Raum hinter einer {@link Tuer}. Ich rechne in Raumkoordinaten: u läuft der Fassade entlang
 * (0 = Türmitte), v ins Haus hinein, y nach oben. Diese Klasse braucht keine Grafik und ist darum testbar.
 */
public final class Raum {
    /** Rasterweite für die Wegsuche. */
    public static final float R = 0.5f;
    /** Sichtbarer Quader in Raumkoordinaten. */
    public static final class Kasten {
        public final float u0, y0, v0, u1, y1, v1; public final int farbe; public final boolean licht;
        /** Bewegliches Teil (Tresortür, Zellengitter), das nach dem Aufbrechen verschwindet. */
        public boolean beweglich;
        /** Nur eine Seite zeichnen: 0 alle, 1 oben, 2 unten, 3 nach +v, 4 nach -v, 5 nach +u, 6 nach -u. */
        byte seite;
        /** Farbe an der Unterkante als Anteil. Wände werden gegen den Boden dunkler. */
        float unten = 1;
        Kasten(float u0, float y0, float v0, float u1, float y1, float v1, int farbe, boolean licht) {
            this.u0 = Math.min(u0, u1); this.u1 = Math.max(u0, u1); this.y0 = y0; this.y1 = y1;
            this.v0 = Math.min(v0, v1); this.v1 = Math.max(v0, v1); this.farbe = farbe; this.licht = licht;
        }
    }
    /** Standort einer Figur. */
    public static final class Platz {
        public float u, v, yaw; public boolean sitzt, personal, wache, haeftling;
    }

    public final Tuer t;
    /** Treppenhaus hinter der Rückwand (Erdgeschoss) oder hinter der Wohnungstür (oben), sonst null. */
    public final Treppenhaus treppe;
    /** Im Erdgeschoss: Mitte der Tür zum Treppenhaus in der Rückwand. */
    public final float treppeU;
    /** Raum: u0..u1 breit, 0..d tief, h hoch. */
    public final float u0, u1, d, h;
    /** Umriss des Hauses in Raumkoordinaten. */
    public final float hu0, hu1, hd, dach;
    public final Array<Kasten> kaesten = new Array<>();
    /** Feste Körper in Weltkoordinaten, je 6 Werte: x0,y0,z0,x1,y1,z1. Zuerst kommen die Wände, danach die Möbel. */
    public final FloatArray koerper = new FloatArray();
    public int waende;
    public final Array<Ding> dinge = new Array<>();
    public final Array<Platz> plaetze = new Array<>();
    /** Wohin Gäste flüchten, wenn sie nicht zur Tür kommen. */
    public final int gu, gv;
    final boolean[] belegt;
    private final int[] abstand, liste;
    private final Array<float[]> fest = new Array<>(), offen = new Array<>();
    /** Ein Zimmer der Wohnung, für Prüfungen und Rundgänge. */
    public static final class Bereich { public String art, stil; public int wohnung; public float u0, v0, u1, v1, hoch; Stil.Belag belag; }
    public final Array<Bereich> bereiche = new Array<>();
    /** Name des Grundrisses, leer bei Läden und Büros. */
    public String grundriss = "";
    final Random z;
    public int wand, boden, akzent;
    /** Grundlicht rot, grün, blau. */
    public final float[] licht = {0.6f, 0.59f, 0.57f};

    public Raum(Tuer t, long seed) {
        this.t = t;
        z = new Random(seed * 131 + t.nr * 104729L);
        z.nextInt();
        float ua = t.u(t.x0, t.z0), ub = t.u(t.x1, t.z1), va = t.v(t.x0, t.z0), vb = t.v(t.x1, t.z1);
        hu0 = Math.min(ua, ub); hu1 = Math.max(ua, ub); hd = Math.max(va, vb);
        dach = t.haus.height - t.basis;
        treppe = t.stock > 0 ? t.treppe : Treppenhaus.fuer(t);
        treppeU = treppe != null && t.stock == 0 ? t.u(treppe.a.x, treppe.a.z) : 0;
        float w = Math.min(Wohnen.breite(t), hu1 - hu0 - 2 * Tuer.WAND);
        d = treppe != null ? treppe.raumTiefe : t.raumTiefe > 0 ? t.raumTiefe : Math.min(t.vorlage.tiefe, hd - Tuer.WAND);
        float links = -w / 2;
        if (treppe != null) links = MathUtils.clamp(links, treppeU + 1.3f - w, treppeU - 1.3f); // beide Türen müssen in den Raum passen
        u0 = MathUtils.clamp(links, hu0 + Tuer.WAND, hu1 - Tuer.WAND - w);
        u1 = u0 + w;
        float hoch = t.vorlage == Vorlage.HANGAR || t.vorlage == Vorlage.STALL || t.vorlage == Vorlage.LAGER ? 5f : w > 12 ? 3.6f : 3.2f;
        if (t.stock > 0) hoch = t.vorlage == Vorlage.PENTHOUSE || t.vorlage == Vorlage.SKYBAR ? 3.6f : 3.1f;
        else if (t.vorlage == Vorlage.KAPELLE || t.vorlage == Vorlage.KINO || t.vorlage == Vorlage.BRAUEREI) hoch = 5f;
        else if (t.vorlage == Vorlage.MUSEUM || t.vorlage == Vorlage.BOXCLUB || t.vorlage == Vorlage.SCHREINEREI) hoch = 4.2f;
        h = Math.min(hoch, dach - 0.3f);
        gu = MathUtils.floor((u1 - u0) / R + 0.01f); gv = MathUtils.floor(d / R + 0.01f);
        belegt = new boolean[gu * gv]; grund = new boolean[gu * gv]; abstand = new int[gu * gv]; liste = new int[gu * gv];
        rohbau();
        waende = koerper.size;
        new Wohnen(this).einrichten();
        rasterBauen();
        zugaengeRichten();
    }

    /** Freistehende Stücke benutze ich von der Seite, die noch frei ist. Ist keine frei, bleibt das Stück Dekoration. */
    private void zugaengeRichten() {
        for (int i = dinge.size - 1; i >= 0; i--) {
            Ding q = dinge.get(i);
            if (erreichbar(q.vorU, q.vorV)) continue;
            float u = t.u(q.x, q.z), v = t.v(q.x, q.z), hu = t.tx != 0 ? q.hx : q.hz, hv = t.tx != 0 ? q.hz : q.hx;
            boolean ok = false;
            for (int k = 0; k < 4 && !ok; k++) {
                float a = u + (k == 0 ? hu + 0.6f : k == 1 ? -hu - 0.6f : 0), b = v + (k == 2 ? hv + 0.6f : k == 3 ? -hv - 0.6f : 0);
                if (a < u0 + 0.3f || a > u1 - 0.3f || b < 0.3f || b > d - 0.3f || !erreichbar(a, b)) continue;
                q.vorU = a; q.vorV = b; ok = true;
            }
            if (!ok) dinge.removeIndex(i);
        }
    }

    // ---------- Rohbau ----------
    private void rohbau() {
        float w = Tuer.WAND, b = t.breite / 2;
        if (treppe != null) {
            float hinten = t.stock > 0 ? hd : d;
            treppe.huelle(koerper, t.stock);
            wandKoerper(hu0, 0, -w, u0, dach, hinten);
            wandKoerper(u1, 0, -w, hu1, dach, hinten);
            wandKoerper(u0, 0, d, u1, dach, hinten);
            wandKoerper(hu0, -t.basis, -w, hu1, -0.3f, hinten); // die Stockwerke darunter sind massiv
            if (t.stock == 0) { // Tür zum Treppenhaus freihalten
                offen.add(new float[]{treppeU - 0.8f, d - 1.3f, treppeU + 0.8f, d});
            }
        } else {
            wandKoerper(hu0, 0, -w, u0, dach, hd);
            wandKoerper(u1, 0, -w, hu1, dach, hd);
            wandKoerper(u0, 0, d, u1, dach, hd);
        }
        wandKoerper(u0, 0, -w, -b, dach, 0);
        wandKoerper(b, 0, -w, u1, dach, 0);
        wandKoerper(-b, t.hoehe, -w, b, dach, 0);
        wandKoerper(u0, h, 0, u1, dach, d);
        if (t.stock > 0) wandKoerper(u0, -0.3f, -w, u1, 0, d); // Zwischenboden
    }

    private void wandKoerper(float a, float y0, float v0, float b, float y1, float v1) { if (b - a > 0.01f && v1 - v0 > 0.01f && y1 - y0 > 0.01f) koerper(a, y0, v0, b, y1, v1); }

    void koerper(float a, float y0, float v0, float b, float y1, float v1) {
        float xa = t.weltX(a, v0), xb = t.weltX(b, v1), za = t.weltZ(a, v0), zb = t.weltZ(b, v1);
        koerper.add(Math.min(xa, xb)); koerper.add(y0 + t.basis); koerper.add(Math.min(za, zb));
        koerper.add(Math.max(xa, xb)); koerper.add(y1 + t.basis); koerper.add(Math.max(za, zb));
    }

    // ---------- Podeste ----------
    /** Erhöhte Flächen: u0, v0, u1, v1, Höhe. Am Rand laufe ich über eine Stufe hinauf. */
    final Array<float[]> podeste = new Array<>();
    float podest(float u, float v) {
        float best = 0;
        for (int i = 0; i < podeste.size; i++) {
            float[] p = podeste.get(i);
            float du = Math.max(0, Math.max(p[0] - u, u - p[2])), dv = Math.max(0, Math.max(p[1] - v, v - p[3])), weg = Math.max(du, dv);
            if (weg < 0.35f) best = Math.max(best, p[4] * (weg <= 0 ? 1 : 0.5f));
        }
        return best;
    }

    // ---------- Platz suchen ----------
    /**
     * Prüft ein Rechteck. Es muss im Raum liegen, den Eingang freilassen und darf nichts überdecken.
     * Danach muss jeder Gegenstand von der Tür aus noch erreichbar sein.
     */
    /** So weit vor dem Lift stehe ich nach der Fahrt, damit die Kamera hinter mir Platz hat. */
    float ankunft() { return Math.max(1.4f, Math.min(2.6f, d * 0.3f)); }

    boolean passt(float a0, float v0, float a1, float v1, float[] frei) {
        if (a0 < u0 - 0.01f || a1 > u1 + 0.01f || v0 < -0.01f || v1 > d + 0.01f) return false;
        if (a0 < 1.35f && a1 > -1.35f && v0 < (t.stock == 0 ? 2.1f : treppe != null ? 1.5f : ankunft() + 0.4f)) return false;
        for (float[] f : fest) if (schneidet(f, a0, v0, a1, v1)) return false;
        for (float[] f : offen) if (schneidet(f, a0, v0, a1, v1)) return false;
        if (frei != null) {
            if (frei[0] < u0 - 0.01f || frei[2] > u1 + 0.01f || frei[1] < -0.01f || frei[3] > d + 0.01f) return false;
            for (float[] f : fest) if (schneidet(f, frei[0], frei[1], frei[2], frei[3])) return false;
        }
        fest.add(new float[]{a0, v0, a1, v1});
        if (frei != null) offen.add(frei);
        if (offeneErreichbar()) { System.arraycopy(belegt, 0, grund, 0, belegt.length); imRaster = fest.size; return true; }
        fest.pop();
        if (frei != null) offen.pop();
        return false;
    }

    // ---------- Zwischenwände ----------
    private int merkFest, merkOffen, merkKoerper;
    /** Merkt den Stand vor einem Grundriss, damit ich ihn verwerfen kann. */
    void merken() { merkFest = fest.size; merkOffen = offen.size; merkKoerper = koerper.size; }
    void verwerfen() { imRaster = Integer.MAX_VALUE; fest.truncate(merkFest); offen.truncate(merkOffen); koerper.size = merkKoerper; }
    void mauer(float a0, float v0, float a1, float v1) {
        if (a1 - a0 < 0.02f || v1 - v0 < 0.02f) return;
        fest.add(new float[]{a0, v0, a1, v1}); koerper(a0, -0.05f, v0, a1, h, v1);
    }
    void sturz(float a0, float v0, float a1, float v1, float y) { koerper(a0, y, v0, a1, h, v1); }
    /** Hier darf kein Möbel stehen, laufen kann man trotzdem. */
    void sperrzone(float a0, float v0, float a1, float v1) { fest.add(new float[]{a0, v0, a1, v1}); }
    /** Diese Stelle muss frei und von der Tür aus erreichbar bleiben. */
    void freihalten(float a0, float v0, float a1, float v1) { offen.add(new float[]{a0, v0, a1, v1}); }
    /** Auf dieser Seite einer Tür muss man stehen können. */
    void schwelle(float a0, float v0, float a1, float v1) { offen.add(new float[]{a0, v0, a1, v1, 1}); }
    boolean allesErreichbar() { return offeneErreichbar(); }

    /** Freie Stelle im Durchgang, an der jemand stehen kann. */
    boolean stehplatz(float u, float v) {
        if (Math.abs(u) < 1.3f && v < 2.5f) return false;
        for (float[] f : fest) if (schneidet(f, u - 0.45f, v - 0.45f, u + 0.45f, v + 0.45f)) return false;
        for (Platz p : plaetze) if (Math.abs(p.u - u) + Math.abs(p.v - v) < 1.2f) return false;
        offeneErreichbar();
        return abstand[zelle(u, v)] >= 0;
    }

    private static boolean schneidet(float[] f, float a0, float v0, float a1, float v1) {
        return f[0] < a1 - 0.02f && f[2] > a0 + 0.02f && f[1] < v1 - 0.02f && f[3] > v0 + 0.02f;
    }

    /** Raster der festen Stücke 0..imRaster-1. */
    private final boolean[] grund;
    private int imRaster;
    private boolean offeneErreichbar() {
        // Was schon steht, bleibt im Grundraster. So muss ich nur Neues eintragen
        if (imRaster > fest.size) { java.util.Arrays.fill(grund, false); imRaster = 0; }
        System.arraycopy(grund, 0, belegt, 0, belegt.length);
        for (int i = imRaster; i < fest.size; i++) { float[] f = fest.get(i); sperren(f[0], f[1], f[2], f[3]); }
        fluten(zelleU(0), zelleV(0.6f));
        for (float[] f : offen) if (!betretbar(f)) return false;
        return true;
    }

    /** Erreiche ich die Mitte dieses Freiraums auf Schrittlänge? */
    private boolean betretbar(float[] f) {
        if (f.length == 5) { // Türschwelle: Auf dieser Seite muss wirklich eine Zelle frei sein
            for (int j = zelleV(f[1]); j <= zelleV(f[3]); j++) for (int i = zelleU(f[0]); i <= zelleU(f[2]); i++) {
                float u = u0 + (i + 0.5f) * R, v = (j + 0.5f) * R;
                if (u > f[0] && u < f[2] && v > f[1] && v < f[3] && abstand[j * gu + i] >= 0) return true;
            }
            return false;
        }
        float u = (f[0] + f[2]) / 2, v = (f[1] + f[3]) / 2, eu = (f[2] - f[0]) / 2 - 0.3f, ev = (f[3] - f[1]) / 2 - 0.3f;
        // Vor breiten Regalen müssen auch die äussersten Waren in Griffweite liegen
        if (eu > 0.45f && !(betretbar(u - eu, v) && betretbar(u + eu, v))) return false;
        if (ev > 0.45f && !(betretbar(u, v - ev) && betretbar(u, v + ev))) return false;
        return betretbar(u, v);
    }

    private boolean betretbar(float u, float v) {
        for (float du = -R; du <= R; du += R) for (float dv = -R; dv <= R; dv += R) {
            int c = zelle(u + du, v + dv);
            float a = u0 + (c % gu + 0.5f) * R - u, b = (c / gu + 0.5f) * R - v;
            if (abstand[c] >= 0 && a * a + b * b < 0.45f) return true;
        }
        return false;
    }

    private void sperren(float a0, float v0, float a1, float v1) {
        float r = 0.36f;
        int i0 = Math.max(0, MathUtils.floor((a0 - r - u0) / R - 0.5f)), i1 = Math.min(gu - 1, MathUtils.floor((a1 + r - u0) / R + 0.5f)), j0 = Math.max(0, MathUtils.floor((v0 - r) / R - 0.5f)), j1 = Math.min(gv - 1, MathUtils.floor((v1 + r) / R + 0.5f));
        for (int j = j0; j <= j1; j++) for (int i = i0; i <= i1; i++) {
            float u = u0 + (i + 0.5f) * R, v = (j + 0.5f) * R;
            float du = u - MathUtils.clamp(u, a0, a1), dv = v - MathUtils.clamp(v, v0, v1);
            if (du * du + dv * dv < r * r) belegt[j * gu + i] = true;
        }
    }

    private void rasterBauen() {
        java.util.Arrays.fill(belegt, false);
        float[] k = koerper.items;
        for (int i = waende; i < koerper.size; i += 6) {
            if (k[i + 1] > t.basis + 1.7f) continue;
            float ua = t.u(k[i], k[i + 2]), ub = t.u(k[i + 3], k[i + 5]), va = t.v(k[i], k[i + 2]), vb = t.v(k[i + 3], k[i + 5]);
            sperren(Math.min(ua, ub), Math.min(va, vb), Math.max(ua, ub), Math.max(va, vb));
        }
    }

    // ---------- Wegsuche ----------
    int zelleU(float u) { return MathUtils.clamp(MathUtils.floor((u - u0) / R), 0, gu - 1); }
    int zelleV(float v) { return MathUtils.clamp(MathUtils.floor(v / R), 0, gv - 1); }
    private int zelle(float u, float v) { return zelleV(v) * gu + zelleU(u); }

    private void fluten(int su, int sv) {
        java.util.Arrays.fill(abstand, -1);
        int n = 0, start = sv * gu + su;
        abstand[start] = 0; liste[n++] = start;
        for (int i = 0; i < n; i++) {
            int c = liste[i], x = c % gu, y = c / gu;
            for (int k = 0; k < 4; k++) {
                int nx = x + (k == 0 ? 1 : k == 1 ? -1 : 0), ny = y + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (nx < 0 || ny < 0 || nx >= gu || ny >= gv) continue;
                int m = ny * gu + nx;
                if (belegt[m] || abstand[m] >= 0) continue;
                abstand[m] = abstand[c] + 1; liste[n++] = m;
            }
        }
    }

    /** Nächste freie Zelle zu einem Punkt oder -1. */
    private int freieZelle(float u, float v) {
        int c = zelle(u, v);
        if (!belegt[c]) return c;
        int best = -1; float bd = 9f;
        for (int i = 0; i < belegt.length; i++) {
            if (belegt[i]) continue;
            float du = u0 + (i % gu + 0.5f) * R - u, dv = (i / gu + 0.5f) * R - v, q = du * du + dv * dv;
            if (q < bd) { bd = q; best = i; }
        }
        return best;
    }

    /** Schreibt den nächsten Schritt von (x,z) nach (zx,zz) in out (Welt). false, wenn kein Weg existiert. */
    public boolean schritt(float x, float zz0, float zx, float zz, Vector3 out) {
        int ziel = freieZelle(t.u(zx, zz), t.v(zx, zz)), von = freieZelle(t.u(x, zz0), t.v(x, zz0));
        if (ziel < 0 || von < 0) return false;
        fluten(ziel % gu, ziel / gu);
        if (abstand[von] < 0) return false;
        int c = von;
        for (int s = 0; s < 2 && abstand[c] > 0; s++) {
            int x0 = c % gu, y0 = c / gu;
            for (int k = 0; k < 4; k++) {
                int nx = x0 + (k == 0 ? 1 : k == 1 ? -1 : 0), ny = y0 + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (nx < 0 || ny < 0 || nx >= gu || ny >= gv) continue;
                int m = ny * gu + nx;
                if (abstand[m] == abstand[c] - 1) { c = m; break; }
            }
        }
        float u = u0 + (c % gu + 0.5f) * R, v = (c / gu + 0.5f) * R;
        out.set(t.weltX(u, v), 0, t.weltZ(u, v));
        return true;
    }

    /** Liegt dieser Punkt selber auf einer freien Zelle, die von der Tür aus erreichbar ist? */
    public boolean begehbar(float u, float v) {
        int c = zelle(u, v);
        if (belegt[c]) return false;
        fluten(zelleU(0), zelleV(0.6f));
        return abstand[c] >= 0;
    }
    /** Kommt eine Figur von der Tür bis auf Armlänge an diesen Punkt heran? */
    public boolean erreichbar(float u, float v) {
        fluten(zelleU(0), zelleV(0.6f));
        for (int i = 0; i < abstand.length; i++) {
            if (abstand[i] < 0) continue;
            float du = u0 + (i % gu + 0.5f) * R - u, dv = (i / gu + 0.5f) * R - v;
            if (du * du + dv * dv < 0.6f) return true;
        }
        return false;
    }

    /**
     * Zwischenziel für Figuren, die durch die Haustür müssen oder sich im Raum bewegen.
     * Rückgabe: 0 = normaler Weg, 1 = direkt zu out laufen, 2 = zuerst auf normalem Weg bis out gehen.
     */
    public int wegpunkt(Vector3 von, float zx, float zz, Vector3 out) {
        if (treppe != null) {
            boolean auf = treppe.drin(von), zielAuf = zielHoehe(zx, zz) > -0.5f && treppe.drin(zx, zielHoehe, zz);
            if (auf) {
                treppe.schritt(von, zielAuf ? zielHoehe : t.basis, !zielAuf, zx, zz, out);
                return 1;
            }
            if (zielAuf && drin(von)) { // im Raum zuerst zur Tür des Treppenhauses
                float tu = treppeU, tv = t.stock > 0 ? 0.6f : d - 0.6f, du = t.u(von.x, von.z) - tu, dv = t.v(von.x, von.z) - tv;
                if (Math.abs(du) < 0.5f && Math.abs(dv) < 1f) punkt(tu, t.stock > 0 ? -1.4f : d + 1.4f, out);
                else if (!schritt(von.x, von.z, t.weltX(tu, tv), t.weltZ(tu, tv), out)) punkt(tu, tv, out);
                return 1;
            }
        }
        boolean da = drin(von), dort = imHaus(zx, zz);
        if (t.stock > 0 && !da) { // Wer unten steht, geht bis vor die Haustür und wartet dort
            if (!dort) return 0;
            Tuer e = t.unten;
            float a = e.u(von.x, von.z), b = e.v(von.x, von.z) + 1.6f, q = a * a + b * b;
            if (q < 6.25f) out.set(von); else out.set(e.weltX(0, -1.6f), 0, e.weltZ(0, -1.6f));
            return q > 64f ? 2 : 1;
        }
        if (!da && !dort) return 0;
        float u = t.u(von.x, von.z), v = t.v(von.x, von.z);
        if (da && dort) return schritt(von.x, von.z, zx, zz, out) ? 1 : 0;
        if (da) {
            if (Math.abs(u) < 0.7f && v < 1.3f) { tuerRuf = true; punkt(0, -2.2f, out); }
            else if (!schritt(von.x, von.z, t.weltX(0, 0.6f), t.weltZ(0, 0.6f), out)) punkt(0, 0.6f, out);
            return 1;
        }
        if (Math.abs(u) < 0.6f && v > -3f) { tuerRuf = true; punkt(0, 0.8f, out); return 1; }
        punkt(0, -2.2f, out);
        return u * u + v * v > 64f ? 2 : 1;
    }
    /** Das Ziel der Verfolger, meistens der Spieler. Damit weiss ich auf der Treppe auch seine Höhe. */
    public Vector3 verfolgt;
    private float zielHoehe;
    private float zielHoehe(float x, float z) {
        zielHoehe = verfolgt != null && Math.abs(verfolgt.x - x) + Math.abs(verfolgt.z - z) < 3f ? verfolgt.y : t.basis;
        return zielHoehe;
    }
    /** Liegt das Ziel zwar nahe, aber auf einem anderen Treppenlauf oder Stock? */
    public boolean andereHoehe(Vector3 von, float zx, float zz) {
        return treppe != null && (treppe.drin(von) || treppe.drin(zx, zielHoehe(zx, zz), zz)) && Math.abs(zielHoehe(zx, zz) - von.y) > 0.8f;
    }
    private void punkt(float u, float v, Vector3 out) { out.set(t.weltX(u, v), 0, t.weltZ(u, v)); }
    /** Eine Figur möchte durch die Haustür. */
    public boolean tuerRuf;

    // ---------- Kollision ----------
    /** Liegt diese Höhe in meinem Stockwerk? */
    public boolean hier(float y) {
        return y < t.basis + h && (t.stock == 0 || y > t.basis - 0.7f);
    }
    /** Ersetzen meine festen Körper auf dieser Höhe die Zellen des Hauses? Mit Treppenhaus gilt das für das ganze Haus. */
    public boolean hohl(float y) { return treppe != null || hier(y); }
    /** Bodenhöhe im geladenen Haus oder -1, wenn ich dafür nicht zuständig bin. */
    public float bodenhoehe(float x, float y, float zz) {
        if (treppe != null && treppe.drin(x, y, zz)) return treppe.boden(x, zz, y);
        if (hier(y) && imHaus(x, zz)) { float p = podest(t.u(x, zz), t.v(x, zz)); if (t.stock > 0 || p > 0) return t.basis + p; }
        return -1;
    }
    /** Auf einem Treppenlauf oder Zwischenpodest, also nicht vor einer Tür. */
    public boolean aufStufen(Vector3 p) { return aufTreppe(p) && treppe.e(p.x, p.z) > Treppenhaus.F0 - 0.2f; }
    public boolean aufTreppe(Vector3 p) { return treppe != null && treppe.drin(p); }
    public float oben() { return t.basis + dach; }
    /** Untergrund für den Schrittklang, Nummern wie in audio/Klaenge: 0 Beton, 4 Holz, 5 Teppich, 6 Fliesen. */
    public int bodenklang(Vector3 p) {
        if (aufTreppe(p)) return 6;
        float u = t.u(p.x, p.z), v = t.v(p.x, p.z);
        for (int i = 0; i < bereiche.size; i++) {
            Bereich b = bereiche.get(i);
            if (u < b.u0 || u > b.u1 || v < b.v0 || v > b.v1) continue;
            if (b.art.startsWith("BAD") || b.art.contains("KUECHE") || b.art.equals("KORRIDOR")) return 6;
            if (b.belag == null) for (Stil s : Stil.values()) if (s.titel.equals(b.stil)) b.belag = s.belag;
            if (b.belag == null) return 4;
            return switch (b.belag) { case TEPPICH, ORIENT -> 5; case MARMOR, TERRAKOTTA, SCHACHBRETT, PLAETTLI -> 6; case BETON -> 0; default -> 4; };
        }
        if (t.vorlage.halle()) return 0;
        return switch (t.vorlage) {
            case BUERO, GROSSRAUM, SITZUNG, CHEFBUERO, KINO, HOTEL, HOTELZIMMER, SUITE, BIBLIOTHEK, BUCHLADEN, KLEIDER, CLUB, KITA, STUDIO -> 5;
            case SUPERMARKT, SPITAL, BANK, POLIZEI, PRAXIS, WASCHKUECHE, LOBBY, WARTEHALLE, POST, APOTHEKE, TANKSTELLE, KIOSK, STATION, OP, LABOR, WELLNESS, KANTINE, SERVER, MUSEUM, ELEKTRONIK, AUTOS, WAFFEN, BAECKEREI, COIFFEUR, PIZZERIA -> 6;
            default -> 4;
        };
    }
    public boolean imHaus(float x, float zz) { return x > t.x0 && x < t.x1 && zz > t.z0 && zz < t.z1; }
    /** Steht jemand hinter der Türschwelle? */
    public boolean drin(Vector3 p) { return hier(p.y) && imHaus(p.x, p.z) && t.v(p.x, p.z) > -Tuer.WAND * 0.5f || aufTreppe(p); }

    /** Strahl gegen Wände und Möbel. Für die Kamera lasse ich niedrige Möbel weg. */
    public float strahl(float ox, float oy, float oz, float dx, float dy, float dz, float max, boolean kamera, boolean zu) {
        float best = max;
        float[] k = koerper.items;
        for (int i = 0; i < koerper.size; i += 6) {
            if (kamera && i >= waende && k[i + 4] < t.basis + 1.4f) continue;
            float oben = kamera && i >= waende && k[i + 4] < t.basis + 2.2f ? k[i + 4] + 0.6f : k[i + 4]; // nicht dicht über ein Autodach fahren
            // Die Kamera ist kein Punkt: ich halte Abstand zu Kanten, ausser der Strahl beginnt schon so nah
            float r = kamera ? i >= waende ? 0.26f : 0.1f : 0;
            if (r > 0 && ox > k[i] - r && ox < k[i + 3] + r && oz > k[i + 2] - r && oz < k[i + 5] + r) r = 0;
            best = quader(ox, oy, oz, dx, dy, dz, k[i] - r, k[i + 1], k[i + 2] - r, k[i + 3] + r, oben, k[i + 5] + r, best);
        }
        if (treppe != null) best = treppe.strahl(ox, oy, oz, dx, dy, dz, best);
        if (zu) {
            float xa = t.weltX(-t.breite / 2, -Tuer.WAND), xb = t.weltX(t.breite / 2, -0.15f), za = t.weltZ(-t.breite / 2, -Tuer.WAND), zb = t.weltZ(t.breite / 2, -0.15f);
            best = quader(ox, oy, oz, dx, dy, dz, Math.min(xa, xb), t.basis, Math.min(za, zb), Math.max(xa, xb), t.basis + t.hoehe, Math.max(za, zb), best);
        }
        return best;
    }

    public static float quader(float ox, float oy, float oz, float dx, float dy, float dz, float x0, float y0, float z0, float x1, float y1, float z1, float best) {
        float a = 0, b = best;
        for (int k = 0; k < 3; k++) {
            float o = k == 0 ? ox : k == 1 ? oy : oz, r = k == 0 ? dx : k == 1 ? dy : dz, lo = k == 0 ? x0 : k == 1 ? y0 : z0, hi = k == 0 ? x1 : k == 1 ? y1 : z1;
            if (Math.abs(r) < 1e-6f) { if (o < lo || o > hi) return best; continue; }
            float p = (lo - o) / r, q = (hi - o) / r;
            a = Math.max(a, Math.min(p, q)); b = Math.min(b, Math.max(p, q));
            if (a > b) return best;
        }
        return a;
    }
}
